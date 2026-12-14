# StoreX — Bài tập Logging & Monitoring (1–5)

Dự án gồm 5 bài độc lập, sử dụng Java 17+, Spring Boot 3.4.5 và Maven 3.9+.
Bài 5 có 3 microservice chạy độc lập. Dữ liệu giao dịch và người dùng trong demo là giả lập; không cần database, Kibana hay Zipkin.

## 1. Cài đặt và chạy

Tại thư mục chứa pom.xml gốc:

```bash
mvn clean package
```

Mỗi bài có một JAR riêng. Chạy mỗi lệnh `java -jar` bên dưới ở một terminal riêng, dừng bằng Ctrl+C. Có thể chạy trực tiếp module bằng `mvn -pl <đường-dẫn-module> spring-boot:run`.

| Bài | Module | Cổng |
|---|---|---|
| 1 | bai1-dynamic-log | 8081 (API), 8181 (Actuator chỉ localhost) |
| 2 | bai2-mdc | 8082 |
| 3 | bai3-discord-appender | 8083 |
| 4 | bai4-log-rotation | 8084 |
| 5 | bai5-distributed-tracing/gateway | 8085 |
| 5 | bai5-distributed-tracing/order-service | 8086 |
| 5 | bai5-distributed-tracing/user-service | 8087 |

Các ví dụ curl dưới đây dành cho Bash; trên Windows dùng Postman hoặc curl.exe với cú pháp quote tương ứng.

## Bài 1 — Dynamic Log Level bằng Actuator

`application.yml` expose `health,info,loggers`; package `com.storex.payment` mặc định INFO. Controller ghi cả INFO và DEBUG.

```bash
java -jar bai1-dynamic-log/target/bai1-dynamic-log-1.0.0.jar
```

Import collection `bai1-dynamic-log/postman/Bai1.postman_collection.json` vào Postman và chạy các request theo thứ tự:

| Phương thức | URL | Body |
|---|---|---|
| GET | http://localhost:8081/payments/P001 | |
| GET | http://localhost:8181/actuator/loggers/com.storex.payment | |
| POST | http://localhost:8181/actuator/loggers/com.storex.payment | {"configuredLevel":"DEBUG"} |
| GET | http://localhost:8081/payments/P001 | |
| GET | http://localhost:8181/actuator/loggers/com.storex.payment | |
| POST | http://localhost:8181/actuator/loggers/com.storex.payment | {"configuredLevel":"INFO"} |

POST dùng Content-Type: application/json; kết quả HTTP 204. Từ lần GET payments sau khi đổi cấp độ, console xuất thêm DEBUG mà không restart ứng dụng. Request cuối trả về INFO ban đầu.

Actuator chỉ mở trên loopback để tránh công khai endpoint thay đổi cấp độ log; trong production cần phân quyền trước khi mở cho quản trị từ xa.

## Bài 2 — Theo vết Request với MDC

```bash
java -jar bai2-mdc/target/bai2-mdc-1.0.0.jar
curl -i 'http://localhost:8082/transactions/T001?fail=true'
curl -i 'http://localhost:8082/transactions/T002'
```

- `RequestIdFilter`: sinh UUID riêng cho mỗi request, put vào MDC và truyền lại header X-Request-Id; dọn context trong finally, kể cả khi có lỗi.
- `logback-spring.xml`: đặt `%X{requestId:-no-request}` ở đầu mỗi dòng.
- Controller và Service ghi log trên cùng request. T001 trả 500, T002 trả 200. Các dòng log xử lý T001 có chung UUID, T002 có UUID khác.
- Log ngoài request hiển thị no-request.

Ví dụ định dạng console (minh họa, UUID thực tế được sinh ngẫu nhiên):

```text
[abc...] INFO  ...TransactionController - Received transaction T001
[abc...] INFO  ...TransactionService - Validating transaction T001
[abc...] ERROR ...TransactionService - Transaction Failed: T001
[abc...] INFO  ...TransactionController - Finished transaction T001
```

## Bài 3 — Custom Discord Appender

Tạo Discord webhook trong Server Settings → Integrations → Webhooks. Không commit URL webhook lên GitHub.

```bash
export DISCORD_WEBHOOK_URL='https://discord.com/api/webhooks/ID/TOKEN'
java -jar bai3-discord-appender/target/bai3-discord-appender-1.0.0.jar
curl -i -X POST http://localhost:8083/demo/info
curl -i -X POST http://localhost:8083/demo/error
```

PowerShell: đặt biến bằng `$env:DISCORD_WEBHOOK_URL = 'URL_WEBHOOK_CUA_BAN'` trước khi chạy JAR.

- `DiscordAppender` extends AppenderBase và chỉ gửi ERROR qua Java HttpClient.
- Payload JSON chứa embed màu đỏ, tiêu đề StoreX - ERROR và nội dung Lỗi DB; INFO không gửi.
- /demo/error cố ý trả 500. Webhook có timeout, không làm ứng dụng dừng khi gửi thất bại; có cảnh báo nội bộ Logback thay vì gọi lại SLF4J để tránh đệ quy.
- Không có URL thực thì appender không gửi thông báo. Có thể chạy thử không cần Discord bằng mock webhook: `python3 scripts/mock_webhook.py`, rồi đặt URL thành http://localhost:8090/webhook.

Demo gửi đồng bộ với timeout hữu hạn. Hệ thống nhiều lưu lượng nên dùng queue/worker, lọc dữ liệu nhạy cảm và xử lý retry/rate limit thích hợp.

## Bài 4 — Log Rotation

```bash
java -jar bai4-log-rotation/target/bai4-log-rotation-1.0.0.jar
curl -X POST 'http://localhost:8084/demo/generate?lines=6000'
ls -lh logs/
```

`RollingFileAppender` kết hợp `SizeAndTimeBasedRollingPolicy`:

- File đang ghi: logs/application.log.
- File lưu trữ: logs/application-yyyy-MM-dd.i.log.
- Quay vòng theo ngày và kích thước 10MB (có thể vượt nhẹ do một bản ghi).
- maxHistory = 30 ngày; totalSizeCap = 1GB cho file lưu trữ (bảo vệ thêm).
- cleanHistoryOnStart = true, để dọn log cũ khi ứng dụng khởi động.

API demo sinh 6000 dòng, mỗi dòng hơn 4KB, đủ tạo các file archive trong thư mục logs tính từ thư mục chạy Java. Có thể chuyển console sang file khi kiểm tra để không bị ngập màn hình.

## Bài 5 — Distributed Tracing

Chạy 3 terminal, theo thứ tự:

```bash
java -jar bai5-distributed-tracing/user-service/target/user-service-1.0.0.jar
java -jar bai5-distributed-tracing/order-service/target/order-service-1.0.0.jar
java -jar bai5-distributed-tracing/gateway/target/gateway-1.0.0.jar
```

Luồng: Client → Gateway :8085 → Order Service :8086 → User Service :8087.

```bash
curl -i 'http://localhost:8085/api/orders/U001'
curl -i 'http://localhost:8085/api/orders/U002?fail=true'
```

Ba service cùng tích hợp Actuator và micrometer-tracing-bridge-brave, sampling probability=1.0. Sử dụng RestClient.Builder được Spring Boot auto-configure để tạo HTTP client có hỗ trợ truyền trace context giữa các service. Không cần server Zipkin.

So sánh log ở ba terminal:
- Định dạng chứa [Service-Name,traceId,spanId].
- Với một request, traceId giống nhau ở cả 3 service, spanId thể hiện các span tương ứng.
- Request U002 mô phỏng lỗi tại User Service: User trả HTTP 500, Order và Gateway trả HTTP 502 và ghi ERROR; traceId giúp xác định cả chuỗi lỗi.
- Request U001 trả HTTP 200.

Có thể thay URL downstream với ORDER_SERVICE_URL và USER_SERVICE_URL.

## Kiểm thử tự động

Sau khi build JAR, chạy `python3 scripts/smoke_test.py` (Python 3, không cần package bên ngoài). Script chạy từng bài, tự dựng webhook giả lập và kiểm tra 3 service của bài tracing. Không chạy sẵn các service khác trên các cổng ở bảng trên. Kết quả log kiểm thử nằm trong thư mục tạm; script tự dừng Java process khi hoàn tất.

## Nộp GitHub

Giải nén ZIP, vào thư mục StoreX_Logging và đưa toàn bộ source lên repository của bạn. Không commit target/, logs/, file .env hoặc webhook bí mật. Dán link repo vào LMS.
