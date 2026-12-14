"""End-to-end checks of the built Spring Boot JARs; uses only Python stdlib."""
import contextlib
import json
import os
from pathlib import Path
import re
import socket
import subprocess
import tempfile
import threading
import time
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.error import HTTPError
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]
VERSION = "1.0.0"
PORTS = [8081, 8181, 8082, 8083, 8084, 8085, 8086, 8087, 8090]


def http(port, path, method="GET", data=None):
    body = None if data is None else json.dumps(data).encode()
    req = Request(f"http://127.0.0.1:{port}{path}", data=body,
                  headers={"Content-Type": "application/json"}, method=method)
    try:
        response = urlopen(req, timeout=60)
    except HTTPError as error:
        response = error
    with response:
        return response.status, response.headers, response.read().decode()


def wait_for(check, timeout=60):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            if check():
                return
        except (OSError, TimeoutError):
            pass
        time.sleep(.25)
    raise AssertionError("Timed out waiting for expected result")


def open_port(port):
    with socket.create_connection(("127.0.0.1", port), timeout=.5):
        return True


@contextlib.contextmanager
def service(module, port, work, env=None):
    artifact = module.split("/")[-1]
    jar = ROOT / module / "target" / f"{artifact}-{VERSION}.jar"
    if not jar.is_file():
        raise FileNotFoundError(f"Build first: missing {jar}")
    work.mkdir(parents=True, exist_ok=True)
    log = work / "console.log"
    with log.open("wb") as out:
        proc = subprocess.Popen(
            ["java", "-Xmx256m", "-jar", str(jar)], cwd=work,
            stdout=out, stderr=subprocess.STDOUT,
            env={**os.environ, **(env or {})}
        )
        try:
            def ready():
                if proc.poll() is not None:
                    raise RuntimeError(f"{artifact} stopped:\n{log.read_text(errors='replace')[-4000:]}")
                return open_port(port)
            wait_for(ready)
            yield log
        finally:
            if proc.poll() is None:
                proc.terminate()
                try:
                    proc.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    proc.kill()
                    proc.wait()


def text(log):
    return log.read_text(encoding="utf-8", errors="replace")


def run(work):
    for port in PORTS:
        try:
            if open_port(port):
                raise RuntimeError(f"Port {port} already in use; stop existing services first.")
        except OSError:
            pass

    with service("bai1-dynamic-log", 8081, work / "b1") as log:
        wait_for(lambda: open_port(8181))
        assert http(8081, "/payments/BEFORE")[0] == 200
        assert "DEBUG: validating payment BEFORE" not in text(log)
        level = "/actuator/loggers/com.storex.payment"
        assert http(8181, level, "POST", {"configuredLevel": "DEBUG"})[0] == 204
        assert json.loads(http(8181, level)[2])["effectiveLevel"] == "DEBUG"
        assert http(8081, "/payments/AFTER")[0] == 200
        wait_for(lambda: "DEBUG: validating payment AFTER" in text(log))
        assert http(8181, level, "POST", {"configuredLevel": "INFO"})[0] == 204
    print("PASS B1: dynamic DEBUG without restart")

    with service("bai2-mdc", 8082, work / "b2") as log:
        a = http(8082, "/transactions/T001?fail=true")
        b = http(8082, "/transactions/T002")
        assert a[0] == 500 and b[0] == 200
        ids = [a[1]["X-Request-Id"], b[1]["X-Request-Id"]]
        assert ids[0] and ids[1] and ids[0] != ids[1]
        for id_, txn in zip(ids, ["T001", "T002"]):
            lines = [line for line in text(log).splitlines() if txn in line]
            assert len(lines) >= 4 and all(line.startswith("[" + id_ + "]") for line in lines), lines
    print("PASS B2: separate request UUIDs, shared within each request")

    payloads = []
    class Hook(BaseHTTPRequestHandler):
        def do_POST(self):
            payloads.append(json.loads(self.rfile.read(int(self.headers["Content-Length"]))))
            self.send_response(204)
            self.end_headers()
        def log_message(self, *args):
            pass

    server = HTTPServer(("127.0.0.1", 8090), Hook)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    try:
        with service("bai3-discord-appender", 8083, work / "b3",
                     {"DISCORD_WEBHOOK_URL": "http://127.0.0.1:8090/webhook"}):
            assert http(8083, "/demo/info", "POST")[0] == 200
            assert not payloads
            assert http(8083, "/demo/error", "POST")[0] == 500
            wait_for(lambda: len(payloads) == 1)
            embed = payloads[0]["embeds"][0]
            assert embed["color"] == 15158332 and embed["description"] == "Lỗi DB"
    finally:
        server.shutdown()
        server.server_close()
        thread.join()
    print("PASS B3: ERROR-only red webhook embed (local receiver)")

    with service("bai4-log-rotation", 8084, work / "b4"):
        assert http(8084, "/demo/generate?lines=6000", "POST")[0] == 200
        logs = work / "b4" / "logs"
        wait_for(lambda: list(logs.glob("application-*.log")))
        assert (logs / "application.log").exists()
        assert all(p.stat().st_size > 0 for p in logs.glob("application-*.log"))
    print("PASS B4: log archive by size")

    base = "bai5-distributed-tracing/"
    with contextlib.ExitStack() as stack:
        logs = {}
        for name, port in [("user-service", 8087), ("order-service", 8086), ("gateway", 8085)]:
            logs[name] = stack.enter_context(service(base + name, port, work / name))
        assert http(8085, "/api/orders/U001")[0] == 200
        assert http(8085, "/api/orders/U002?fail=true")[0] == 502
        previous = set()
        for marker in ("U001", "U002"):
            traces = set()
            spans = set()
            for name, log in logs.items():
                lines = [line for line in text(log).splitlines() if marker in line]
                matches = [re.search(r"\[" + name + r",([0-9a-f]+),([0-9a-f]+)\]", line)
                           for line in lines]
                assert matches and all(matches), lines
                traces.update(m.group(1) for m in matches)
                spans.add(matches[0].group(2))
            assert len(traces) == 1 and len(spans) >= 2 and not (traces & previous), traces
            previous.update(traces)
    print("PASS B5: traceId propagated across all three services, including failure")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="storex-smoke-") as path:
        run(Path(path))
    print("All five smoke tests passed.")
