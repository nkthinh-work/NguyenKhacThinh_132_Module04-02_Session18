"""Local Discord-compatible receiver for testing without a real webhook."""
from http.server import BaseHTTPRequestHandler, HTTPServer
import json

class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        payload = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        print(json.dumps(payload, ensure_ascii=False), flush=True)
        self.send_response(204)
        self.end_headers()

if __name__ == "__main__":
    print("Mock webhook: http://localhost:8090/webhook", flush=True)
    HTTPServer(("127.0.0.1", 8090), Handler).serve_forever()
