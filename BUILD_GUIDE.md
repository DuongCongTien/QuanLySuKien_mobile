# BUILD_GUIDE – Smart Event Hub (QuanLySuKien_mobile)

Tài liệu hướng dẫn cài đặt môi trường, chạy Backend, build và chạy ứng dụng Android từ source code của dự án.

> **Kiến trúc dự án:** Android native viết bằng Kotlin/XML + Backend Spring Boot 3.4.3 (Kotlin) + Microsoft SQL Server 2022.

## 1. Tổng quan cấu trúc

```text
QuanLySuKien_mobile/
├── app/                    # Ứng dụng Android
├── backend/                # Backend Spring Boot
├── docs/                   # Tài liệu dự án
├── docker-compose.yml      # SQL Server + Backend
├── .env.example            # Mẫu cấu hình môi trường
├── gradlew                 # Gradle Wrapper cho Android
└── README.md
```

## 2. Yêu cầu phần mềm

| Công cụ | Yêu cầu |
|---|---|
| Git | Dùng để clone và quản lý source |
| Android Studio | Bản hỗ trợ Android Gradle Plugin đang khai báo trong dự án |
| Android SDK | Android SDK Platform 35 và Android Build-Tools tương ứng |
| JDK | Gradle Wrapper có cấu hình JVM toolchain; Backend sử dụng Java 21. Nên mở dự án bằng Android Studio và để Gradle Wrapper tải/cấu hình toolchain theo cấu hình repo. |
| Docker Desktop | Khuyến nghị để chạy SQL Server và Backend |
| Android Emulator hoặc điện thoại Android | Thiết bị chạy app, Android 8.0 (API 26) trở lên |

**Lưu ý về Java/Gradle:** Dự án dùng Gradle Wrapper 9.5.0 và Android Gradle Plugin 9.3.3. Backend khai báo Java toolchain 21; file `gradle/gradle-daemon-jvm.properties` của repo cũng khai báo JVM cho Gradle daemon. Không tự ý sửa các phiên bản Gradle/JDK nếu chưa kiểm tra tương thích.

## 3. Lấy source code

Nếu clone từ Git:

```powershell
git clone <URL_REPOSITORY>
cd QuanLySuKien_mobile
```

Nếu đã tải ZIP, giải nén và mở terminal tại thư mục gốc `QuanLySuKien_mobile`.

**Quan trọng:** Các lệnh `docker compose` chạy tại thư mục gốc có file `docker-compose.yml`. Các lệnh `.\gradlew.bat` của ứng dụng Android cũng chạy tại thư mục gốc.

## 4. Cấu hình biến môi trường

Tạo file `.env` từ file mẫu.

**Windows PowerShell:**

```powershell
Copy-Item .env.example .env
```

**macOS/Linux:**

```bash
cp .env.example .env
```

Mở `.env` và kiểm tra các biến cơ bản:

```dotenv
MSSQL_PORT=1435
MSSQL_SA_PASSWORD=<MAT_KHAU_SQL_SERVER>

DB_USERNAME=sa
DB_PASSWORD=<MAT_KHAU_SQL_SERVER>

SERVER_PORT=8080
SPRING_PROFILES_ACTIVE=dev
```

- `MSSQL_PORT`: cổng SQL Server trên máy host. File mẫu đặt `1435` để tránh xung đột với SQL Server cài sẵn trên máy.
- `MSSQL_SA_PASSWORD`: mật khẩu tài khoản `sa` của SQL Server trong Docker.
- `DB_USERNAME` và `DB_PASSWORD`: tài khoản Backend dùng để kết nối SQL Server. Nếu dùng `sa`, `DB_PASSWORD` phải khớp mật khẩu `MSSQL_SA_PASSWORD`.
- `SERVER_PORT`: cổng Backend trên máy host, mặc định `8080`.

Các cấu hình SMTP, Firebase Admin và AI có thể để trống khi chỉ cần chạy các chức năng cơ bản theo chế độ fallback được cấu hình trong Backend. Khi triển khai thật, hãy cấu hình thông tin riêng và không dùng mật khẩu mẫu.

## 5. Chạy Backend và SQL Server bằng Docker (khuyến nghị)

### 5.1. Khởi động Docker Desktop

Mở Docker Desktop và chờ Docker Engine ở trạng thái Running.

### 5.2. Build và chạy các dịch vụ

Tại thư mục gốc dự án:

```powershell
docker compose up -d --build
```

Docker Compose sẽ:
1. Khởi chạy SQL Server 2022.
2. Chạy service khởi tạo database/tài khoản (`mssql-init`).
3. Build và khởi chạy Backend Spring Boot.

Lần chạy đầu cần tải image và Gradle dependencies nên có thể mất vài phút.

### 5.3. Kiểm tra trạng thái

```powershell
docker compose ps
```

Xem log:

```powershell
docker compose logs -f backend
docker compose logs -f mssql
```

Kiểm tra API trên trình duyệt:

- Health check: <http://localhost:8080/actuator/health>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>

Chỉ chạy ứng dụng Android sau khi Backend đã khởi động và health check trả trạng thái `UP`.

### 5.4. Lệnh Docker thường dùng

```powershell
# Build lại và tạo lại các container
docker compose up -d --build

# Xem trạng thái
docker compose ps

# Theo dõi log Backend
docker compose logs -f backend

# Dừng container, giữ dữ liệu volume
docker compose down

# Dừng container và xóa cả dữ liệu SQL Server trong volume
docker compose down -v
```

> `docker compose down -v` sẽ xóa dữ liệu database lưu trong volume. Chỉ sử dụng khi thực sự muốn reset dữ liệu.

## 6. Chạy Backend trực tiếp, không dùng Docker (tùy chọn)

Cách này yêu cầu đã cài Microsoft SQL Server trên máy và có JDK 21.

1. Khởi động SQL Server và tạo database `SmartEventHub` (có thể dùng script trong `backend/db/init/`).
2. Tạo/cập nhật file `.env` ở thư mục gốc với thông tin kết nối local:

```dotenv
DB_HOST=localhost
DB_PORT=1433
DB_NAME=SmartEventHub
DB_USERNAME=sa
DB_PASSWORD=<MAT_KHAU_SQL_SERVER>
```

3. Mở terminal tại thư mục `backend` và chạy:

```powershell
.\gradlew.bat bootRun
```

macOS/Linux:

```bash
./gradlew bootRun
```

Backend mặc định chạy tại `http://localhost:8080`.

## 7. Mở và build ứng dụng Android

### 7.1. Mở dự án

1. Mở Android Studio.
2. Chọn **Open** và chọn thư mục gốc `QuanLySuKien_mobile` (thư mục chứa `settings.gradle.kts`).
3. Chờ Gradle Sync hoàn tất.
4. Trong **Settings → Build, Execution, Deployment → Build Tools → Gradle**, kiểm tra Gradle JDK/toolchain theo cấu hình dự án. Nếu Android Studio yêu cầu tải JDK/toolchain, cho phép Gradle tải theo cấu hình Wrapper/repo.

Không mở riêng thư mục `app` vì đây là module con của dự án Gradle gốc.

### 7.2. Kiểm tra địa chỉ Backend

Trong `app/build.gradle.kts`, cấu hình mặc định là:

```kotlin
buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080/\"")
```

`10.0.2.2` là địa chỉ để Android Emulator truy cập `localhost` trên máy tính.

### 7.3. Chạy trên Android Emulator

1. Mở **Device Manager** trong Android Studio.
2. Tạo hoặc khởi động máy ảo Android API 26 trở lên.
3. Đảm bảo Backend Docker đang chạy và health check hoạt động.
4. Chọn emulator trên thanh thiết bị.
5. Nhấn **Run ▶** hoặc chạy lệnh:

```powershell
.\gradlew.bat :app:installDebug
```

### 7.4. Chạy trên điện thoại Android thật qua USB

1. Bật **Developer options** và **USB debugging** trên điện thoại.
2. Kết nối điện thoại với máy tính và chấp nhận hộp thoại cấp quyền USB debugging.
3. Kiểm tra thiết bị:

```powershell
adb devices
```

4. Tạo chuyển tiếp cổng:

```powershell
adb reverse tcp:8080 tcp:8080
```

5. Trong `app/build.gradle.kts`, đổi `API_BASE_URL` sang:

```kotlin
buildConfigField("String", "API_BASE_URL", "\"http://127.0.0.1:8080/\"")
```

6. Sync Gradle, sau đó cài/chạy lại app:

```powershell
.\gradlew.bat :app:installDebug
```

Nếu đổi địa chỉ API, hãy build/cài lại ứng dụng. Khi dùng `adb reverse`, điện thoại cần tiếp tục kết nối USB và lệnh reverse cần được thiết lập lại nếu kết nối bị ngắt.

### 7.5. Chạy qua Wi-Fi LAN (tùy chọn)

1. Cho điện thoại và máy tính cùng kết nối một mạng Wi-Fi.
2. Tìm IPv4 của máy tính bằng:

```powershell
ipconfig
```

3. Đổi `API_BASE_URL` thành địa chỉ máy tính, ví dụ:

```kotlin
buildConfigField("String", "API_BASE_URL", "\"http://192.168.1.15:8080/\"")
```

4. Cho phép địa chỉ IP đó trong cấu hình bảo mật mạng debug tại `app/src/debug/res/xml/network_security_config.xml`, vì cấu hình hiện tại chỉ cho phép HTTP tới `10.0.2.2`, `localhost` và `127.0.0.1`.
5. Nếu cần, mở inbound TCP port `8080` trong Windows Defender Firewall.
6. Build/cài lại ứng dụng.

Không bật HTTP cleartext cho bản release. Bản phát hành nên dùng API domain HTTPS.

## 8. Build APK và chạy kiểm thử

Tại thư mục gốc dự án:

### 8.1. Build Debug APK

```powershell
.\gradlew.bat :app:assembleDebug
```

APK đầu ra:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 8.2. Chạy Unit Test Android

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

### 8.3. Build và chạy test Android trong một lần

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

### 8.4. Test Backend

Tại thư mục `backend`:

```powershell
.\gradlew.bat test
```

Hoặc build JAR:

```powershell
.\gradlew.bat test bootJar
```

Một số integration test dùng Testcontainers và cần Docker Engine hoạt động.

## 9. Build bản Release

Để tạo APK hoặc Android App Bundle ký phát hành:

1. Mở dự án bằng Android Studio.
2. Chọn **Build → Generate Signed App Bundle / APK**.
3. Chọn **Android App Bundle** (để phát hành Google Play) hoặc **APK**.
4. Tạo/chọn keystore và nhập thông tin ký.
5. Chọn build variant `release` và hoàn tất wizard.

Trước khi phát hành:
- Đổi `API_BASE_URL` sang domain Backend HTTPS thật.
- Kiểm tra cấu hình Firebase cho đúng ứng dụng/môi trường.
- Không đưa mật khẩu, API key, Firebase Admin service-account JSON hoặc keystore lên Git.
- Lưu trữ keystore và mật khẩu ở nơi an toàn; mất keystore có thể ảnh hưởng việc cập nhật ứng dụng đã phát hành.

## 10. Tài khoản demo và API

Theo tài liệu Backend trong source, dữ liệu demo được seed trong các migration. Tài khoản demo được ghi trong `backend/README.md`:

| Vai trò | Email | Mật khẩu |
|---|---|---|
| Người tham dự | `attendee@group7.vn` | `Demo@123456` |
| Ban tổ chức | `organizer@group7.vn` | `Demo@123456` |

Nếu đăng nhập không được, kiểm tra Backend đã chạy hết migration và dữ liệu seed đã được tạo trong database.

API:
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Health check: <http://localhost:8080/actuator/health>

## 11. Xử lý lỗi thường gặp

| Hiện tượng | Cách kiểm tra/khắc phục |
|---|---|
| `docker compose` không tìm thấy cấu hình | Chạy lệnh tại đúng thư mục gốc có `docker-compose.yml`. |
| Backend không kết nối SQL Server | Kiểm tra container `mssql` đã healthy; kiểm tra `DB_USERNAME`, `DB_PASSWORD`, `MSSQL_SA_PASSWORD` và cổng trong `.env`. |
| Cổng 1433/1435 hoặc 8080 bị chiếm | Đổi `MSSQL_PORT` hoặc `SERVER_PORT` trong `.env`, rồi chạy lại Compose. |
| Emulator không gọi được API | Dùng `http://10.0.2.2:8080/`, không dùng `localhost` trong URL của emulator. |
| Điện thoại thật không gọi được API qua USB | Kiểm tra `adb devices`, chạy lại `adb reverse tcp:8080 tcp:8080` và dùng `http://127.0.0.1:8080/`. |
| `CLEARTEXT communication ... not permitted` | HTTP IP LAN chưa được cho phép trong `app/src/debug/res/xml/network_security_config.xml`. Chỉ cấu hình ngoại lệ cho debug; release phải dùng HTTPS. |
| Gradle Sync hoặc build lỗi do JDK | Kiểm tra Gradle JDK/toolchain, dùng Gradle Wrapper có sẵn (`gradlew.bat`), không tự nâng/hạ Gradle hoặc AGP tùy tiện. |
| Build lần đầu lâu | Gradle cần tải distribution, Android SDK components và dependencies. Đảm bảo mạng ổn định và chờ hoàn tất. |
| API trả lỗi sau khi đổi `.env` | Tạo lại Backend: `docker compose up -d --force-recreate backend`; nếu thay đổi cấu hình SQL Server/init, kiểm tra lại container và volume tương ứng. |

## 12. Lưu ý bảo mật trước khi commit/push Git

- Không commit file `.env` thật. Chỉ commit `.env.example` với giá trị mẫu không nhạy cảm.
- Không commit Firebase Admin service-account JSON, private key, keystore hoặc file chứa mật khẩu.
- ZIP source ban đầu có chứa file cấu hình môi trường và một số file cấu hình nhạy cảm. Trước khi push, hãy kiểm tra `git status` và `git ls-files` để chắc chắn các file bí mật không bị Git theo dõi.
- Nếu thông tin bí mật đã từng được commit/push, chỉ xóa file ở commit mới là chưa đủ: cần thu hồi/đổi khóa hoặc mật khẩu đã lộ và xử lý lịch sử Git khi cần.
- Không dùng các mật khẩu mặc định trong tài liệu cho môi trường production.

---

**Kết thúc:** Sau khi Backend trả health status `UP`, Android app có thể chạy trên emulator hoặc điện thoại thật theo cấu hình `API_BASE_URL` tương ứng.
