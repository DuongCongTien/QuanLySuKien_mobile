# Smart Event Hub Backend (Nhóm 29 - 2026)

Backend REST API & Realtime SSE cho ứng dụng Android **Smart Event Hub**, xây dựng bằng **Spring Boot 3.4 + Kotlin + Java 21 + Microsoft SQL Server**.

## 1. Kiến trúc & Công nghệ chính
- **Framework:** Spring Boot 3.4.3, Kotlin 2.1.20, Gradle Kotlin DSL, Java 21
- **Cơ sở dữ liệu:** Microsoft SQL Server 2022/2025, collation `Vietnamese_100_CI_AI`, `READ_COMMITTED_SNAPSHOT ON`
- **Migration:** Flyway (`flyway-sqlserver`) quản lý `V1..V5` (40 bảng chuẩn 3NF + view `dbo.v_event_leaderboard`), Hibernate `ddl-auto=validate`
- **Bảo mật:** Spring Security, JWT HS512 (Access 15 phút, Refresh 7 ngày với rotation), BCrypt, Rate limiting đăng nhập/quên mật khẩu, ký QR HMAC-SHA256
- **Realtime & Scheduler:** Server-Sent Events (`/api/v1/notifications/stream`), thu hồi ghế Waitlist FIFO (`WITH (UPDLOCK, ROWLOCK, READPAST)` + hết hạn mỗi 30 giây), mở khóa Time Capsule theo lịch
- **Lưu trữ file:** `StorageService` (mặc định `LocalStorageService`, tách interface sẵn để thay bằng S3)

## 2. Khởi chạy nhanh bằng Docker Compose (khuyến nghị)
1. Tạo `.env` ở thư mục gốc repo từ `.env.example` và điền mật khẩu SA + JWT secret.
2. Chạy:
   ```powershell
   docker compose up --build -d
   ```
3. Kiểm tra tài liệu API:
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - OpenAPI JSON: `http://localhost:8080/v3/api-docs`
   - Postman Collection: [SmartEventHub.postman_collection.json](docs/SmartEventHub.postman_collection.json)

## 3. Tài khoản demo được seed sẵn (`V5__seed_demo_data.sql`)
- **Người tham dự (Attendee):** `attendee@group29.vn` / `Demo@123456`
- **Ban tổ chức (Organizer):** `organizer@group29.vn` / `Demo@123456`
- Ở profile `dev`, hỗ trợ thêm `POST /api/v1/auth/demo-login` với `{"role":"ATTENDEE"}` hoặc `{"role":"ORGANIZER"}`.

## 4. Kết nối từ Android Emulator
- Backend chạy trên host port `8080`.
- Trên Android App (`app/build.gradle.kts`), biến `BuildConfig.API_BASE_URL` ở bản `debug` được cấu hình sẵn là `http://10.0.2.2:8080/`.
- Lớp `ServiceLocator` điều phối giữa `Remote*Repository` (Retrofit + OkHttp + JWT Auto-Refresh) và `Fake*Repository` (fallback offline/demo).

## 5. Lệnh kiểm thử
- Unit tests + build JAR:
  ```powershell
  cd backend
  .\gradlew.bat test bootJar
  ```
- Integration test với SQL Server thật (`SqlServerIntegrationTest` qua Testcontainers): khởi động Docker Desktop trước khi chạy `.\gradlew.bat test`.
