# Trạng thái kiểm tra

- Đã đối chiếu yêu cầu từ 5 đề PDF với mã nguồn và cấu hình.
- Đã kiểm tra khả năng đọc XML (POM và Logback), YAML, JSON Postman và cú pháp Python.
- Đã thử build Maven nhưng môi trường không kết nối được kho Maven Central bằng Maven để tải dependency.
- Vì vậy chưa xác nhận biên dịch Java hoặc kết quả chạy end-to-end. Script smoke_test.py được cung cấp để kiểm tra khi có Maven và mạng tải dependency.
- Bài 3 không chứa webhook Discord thật; có mock webhook để thử cục bộ.
