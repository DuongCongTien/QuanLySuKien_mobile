# QuanLySuKien_mobile – Smart Event Hub (Nhóm 29)

Hệ thống quản lý và trải nghiệm sự kiện thông minh trên Android.
Môn Lập trình trên điện thoại di động – lớp 126LTTD01 – GVHD: Th.S Đỗ Phú Huy.

Thiết kế Figma: https://www.figma.com/make/XuMvXUDDt2NDjg8b0wJf9E/Li%C3%AAn-k%E1%BA%BFt-c%C3%A1c-m%C3%A0n-h%C3%ACnh-th%C3%A0nh-project?fullscreen=1&t=o2z8k9g52AWqLw3y-1&code-node-id=0-6

## Cấu trúc
| Thư mục | Nội dung |
|---|---|
| `app/` | Ứng dụng Android (Kotlin, XML, MVVM, Retrofit, Navigation) |
| `backend/` | REST API Spring Boot 3.4 + Kotlin + SQL Server (Flyway V1–V6) |
| `docker-compose.yml` | Chạy SQL Server + backend bằng Docker |
| `docs/`, `backend/docs/` | Tài liệu API, ERD, Postman collection |

## Yêu cầu môi trường (QUAN TRỌNG – về JDK)
| Thành phần | JDK cần dùng |
|---|---|
| App Android | JDK 17 trở lên. Dùng JDK nhúng của Android Studio (jbr-21) là đủ, **không cần cài JDK 25** |
| Backend | JDK 21 (Gradle tự tìm/tải JDK 21 nhờ `backend/gradle/gradle-daemon-jvm.properties`) |

Nếu Android Studio báo lỗi JDK: **File → Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK**
→ chọn **jbr-21 (Embedded JDK)** → Apply → **File → Sync Project with Gradle Files**.
Không đặt `org.gradle.java.home` trong `gradle.properties` của repo (đường dẫn đó chỉ đúng trên một máy).

## Chạy backend
```powershell
copy .env.example .env     # điền MSSQL_SA_PASSWORD, JWT_SECRET, QR_HMAC_SECRET
docker compose up --build -d
```
Swagger UI: http://localhost:8080/swagger-ui.html

Tài khoản demo (mật khẩu `Demo@123456`): `attendee@group29.vn` (người tham dự), `organizer@group29.vn` (ban tổ chức).

## Chạy ứng dụng
1. Mở thư mục gốc bằng Android Studio, chờ Gradle sync.
2. Máy ảo dùng `http://10.0.2.2:8080/`. Máy thật: sửa `API_BASE_URL` trong `app/build.gradle.kts` thành `http://<IP-máy-backend>:8080/`.
3. Run ▶ trên thiết bị Android 8.0+ (minSdk 26).

## Build file .aab
Build → Generate Signed App Bundle / APK… → Android App Bundle → tạo keystore → chọn `release`.

## Kiểm thử backend
```powershell
cd backend
.\gradlew.bat test
```
