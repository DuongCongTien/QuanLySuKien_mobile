# Smart Event Hub – QuanLySuKien_mobile (Nhóm 7)

Hệ thống quản lý và trải nghiệm sự kiện thông minh trên nền tảng **Android (Kotlin)** kết hợp **Backend Spring Boot 3.4 + Microsoft SQL Server**.

- **Môn học:** Lập trình trên điện thoại di động – Lớp `126LTTD01`
- **Giảng viên hướng dẫn:** Th.S Đỗ Phú Huy
- **Thiết kế Figma:** [Xem bản thiết kế UI/UX trên Figma](https://www.figma.com/make/XuMvXUDDt2NDjg8b0wJf9E/Li%C3%AAn-k%E1%BA%BFt-c%C3%A1c-m%C3%A0n-h%C3%ACnh-th%C3%A0nh-project?fullscreen=1&t=o2z8k9g52AWqLw3y-1&code-node-id=0-6)

---

## Mục lục

1. [Tính năng chính](#1-tính-năng-chính)
2. [Kiến trúc & Công nghệ sử dụng](#2-kiến-trúc--công-nghệ-sử-dụng)
3. [Cấu trúc thư mục](#3-cấu-trúc-thư-mục)
4. [Yêu cầu môi trường trên máy mới](#4-yêu-cầu-môi-trường-trên-máy-mới)
5. [Hướng dẫn cài đặt nhanh (Khuyến nghị dùng Docker)](#5-hướng-dẫn-cài-đặt-nhanh-khuyến-nghị-dùng-docker)
6. [Cách chạy Backend không dùng Docker (Local SQL Server)](#6-cách-chạy-backend-không-dùng-docker-local-sql-server)
7. [Cấu hình và chạy ứng dụng Android](#7-cấu-hình-và-chạy-ứng-dụng-android)
8. [Cấu hình các dịch vụ mở rộng (Tùy chọn)](#8-cấu-hình-các-dịch-vụ-mở-rộng-tùy-chọn)
9. [Tài khoản demo & API Docs](#9-tài-khoản-demo--api-docs)
10. [Kiểm thử (Unit Test & Build Release .aab)](#10-kiểm-thử-unit-test--build-release-aab)
11. [Xử lý các lỗi thường gặp trên máy mới](#11-xử-lý-các-lỗi-thường-gặp-trên-máy-mới)

---

## 1. Tính năng chính

### Dành cho Người tham dự (Attendee)
- **Xác thực & Hồ sơ:** Đăng ký, đăng nhập JWT (duy trì phiên qua `EncryptedSharedPreferences`), quên/đặt lại mật khẩu qua Email + Deep Link (`eventhub://reset-password?token=...`), chỉnh sửa sở thích & quan tâm (chọn mẫu + tự nhập).
- **Khám phá & Đăng ký sự kiện:** Trang chủ cá nhân hóa, tìm kiếm tiếng Việt không dấu, lọc theo danh mục/trạng thái/hình thức, tự động đồng bộ trạng thái theo thời gian thực (**Sắp diễn ra → Đang diễn ra** khi đến giờ bắt đầu; tự động **ẩn khỏi giao diện** khi đã kết thúc nhưng vẫn lưu trong CSDL).
- **Vé QR & Danh sách chờ (Waitlist):** Sinh mã QR có chữ ký HMAC-SHA256, hủy vé tự động nhường chỗ kèm ưu đãi có thời hạn cho hàng đợi.
- **Trải nghiệm thông minh tại sự kiện:**
  - **Lịch trình cá nhân hóa (AI Journey):** Gợi ý các phiên phù hợp mục tiêu và phương án thay thế khi trùng lịch.
  - **Nhiệm vụ (Quest) & Bảng xếp hạng:** Hoàn thành nhiệm vụ tích điểm thưởng.
  - **Mật vụ bí mật (Secret Mission):** Mở khóa gợi ý, tải lên minh chứng và nhận huy hiệu.
  - **Sơ đồ mặt bằng 2D (Live Map):** Bản đồ tương tác hiển thị sân khấu, phòng hội thảo, gian hàng và hoạt động hiện tại.
  - **Trợ lý sự kiện AI:** Hỏi đáp thông minh dựa trên dữ liệu chính thức của sự kiện (hỗ trợ Gemini LLM và tự động fallback rule-based).
  - **Hộp thời gian (Time Capsule) & Kỷ niệm (Event Memory):** Gửi thông điệp khóa theo thời gian, đính kèm tệp, phản hồi, chia sẻ liên kết công khai.
- **Kết nối & Nhắn tin (Smart Match & MultiChat):** Tìm kiếm bạn bè theo tên/email/sở thích, gửi/duyệt lời mời kết bạn, nhắn tin 1-1 & tạo nhóm chat (`#hex`), trả lời (reply), chuyển tiếp, nhắc tên (`@mention`), thả 8 biểu cảm, sticker, ghim tin, thu hồi, tin nhắn tự hủy (TTL), gửi ảnh/video/tệp/ghi âm thoại (kèm kiểm tra toàn vẹn SHA-256), chặn người dùng, đổi giao diện Sáng/Tối & 6 bảng màu nhấn.

### Dành cho Ban tổ chức / Admin (Organizer)
- **Đăng ký trực tiếp vai trò Ban tổ chức:** Chọn vai trò `Người tham dự` hoặc `Ban tổ chức` ngay trên màn hình Đăng ký (`RegisterFragment`).
- **Dashboard thống kê thực tế:** Tổng số đăng ký, đã check-in, chờ check-in, đã hủy, tỷ lệ tham dự và doanh thu tính trực tiếp từ dữ liệu thật trong SQL Server.
- **Trình tạo & sửa sự kiện đầy đủ (7 phần):** Thông tin cơ bản & tải ảnh bìa trực tiếp từ bộ sưu tập điện thoại, Thời gian & Địa điểm, **Diễn giả & Khách mời (Speakers)**, Bật/tắt 7 tiện ích thông minh, Lịch trình phiên (Sessions), Sơ đồ mặt bằng 2D (Map Markers) và FAQ cho Trợ lý AI.
- **Điều hành tại chỗ:** Quét mã QR trực tiếp bằng **CameraX + ML Kit Barcode Scanning** (hoạt động offline trên thiết bị, kèm đèn flash) hoặc check-in thủ công bằng mã vé (`POST /api/v1/checkin/manual`), quản lý danh sách người tham dự, quản lý Quest, duyệt Secret Mission và điều phối Waitlist.

---

## 2. Kiến trúc & Công nghệ sử dụng

| Lớp | Công nghệ & Phiên bản |
|---|---|
| **Android App** | Kotlin, XML ViewBinding, Material Design 3, Adaptive Icon (Vector + Material You Monochrome), MVVM + Coroutines/Flow, Navigation Component (`2.8.4`), Retrofit (`2.11.0`) + OkHttp (`4.12.0`), Coil (`2.7.0`), `EncryptedSharedPreferences`, Firebase Cloud Messaging, **CameraX (`1.4.1`) + ML Kit Barcode Scanning (`17.3.0`)** |
| **Android SDK / Gradle** | AGP `9.3.3`, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26` (Android 8.0+), Java 17 target, tự dò IP LAN khi build (`ApiEndpointManager`) chạy song song Giả lập & Điện thoại thật không cần sửa IP/ID |
| **Backend API** | Spring Boot `3.4.3`, Kotlin `2.1.20`, Java `21`, Spring Security + JJWT `0.12.6`, Spring Data JPA (Hibernate 6), Spring Mail, Firebase Admin SDK `9.4.3`, ZXing QR, SpringDoc OpenAPI / Swagger UI |
| **Database** | Microsoft SQL Server 2022 (`mcr.microsoft.com/mssql/server:2022-latest`), Flyway Migrations **`V1` – `V13`** (50 bảng & view, tự động migrate và seed đầy đủ sự kiện, diễn giả, lịch trình, bản đồ 2D, FAQ, Quest, Secret Mission) |
| **Triển khai** | Docker & Docker Compose (`docker-compose.yml`) |

---

## 3. Cấu trúc thư mục

```text
QuanLySuKien_mobile/
├── app/                              # Mã nguồn ứng dụng Android (com.group29.eventapp)
│   ├── google-services.json          # Cấu hình Firebase phía Android (đã kèm sẵn để build ngay)
│   ├── build.gradle.kts              # Cấu hình API_BASE_URL và dependencies Android
│   └── src/
│       ├── main/                     # Màn hình, ViewModel, Repository, Layout XML, Resources
│       ├── debug/res/xml/            # network_security_config.xml cho môi trường dev
│       └── test/                     # Android Unit Tests
├── backend/                          # Mã nguồn Backend Spring Boot + Kotlin
│   ├── Dockerfile                    # Multi-stage build (Gradle + Eclipse Temurin JRE 21)
│   ├── db/init/                      # Script khởi tạo database SmartEventHub cho Docker
│   ├── docs/                         # Tài liệu ERD, API contract, Postman collection
│   └── src/
│       ├── main/kotlin/              # Controllers, Services, Entities, Repositories, Security
│       ├── main/resources/
│       │   ├── application.yml       # Cấu hình chính (đọc từ biến môi trường / .env)
│       │   └── db/migration/         # 13 file Flyway SQL (V1__... đến V13__...)
│       └── test/                     # 64+ Unit & MockMvc Tests
├── docs/                             # Tài liệu kiến trúc & thiết kế dự án
├── docker-compose.yml                # Chạy đồng thời SQL Server 2022 + Backend Spring Boot
├── .env.example                      # Mẫu biến môi trường cho Backend & Docker
└── README.md                         # File hướng dẫn này
```

---

## 4. Yêu cầu môi trường trên máy mới

Trước khi bắt đầu, cài đặt các công cụ sau trên máy mới (Windows 10/11, macOS hoặc Linux):

| Công cụ | Phiên bản khuyến nghị | Ghi chú |
|---|---|---|
| **Git** | Mới nhất | Để clone mã nguồn |
| **Docker Desktop** | Mới nhất (khuyên dùng) | Chạy SQL Server 2022 + Backend chỉ bằng 1 lệnh, **không cần cài SQL Server hay JDK 21 thủ công** |
| **Android Studio** | Ladybug / Meerkat trở lên | Đã đi kèm sẵn **Android SDK** và **JDK 21 nhúng (`jbr-21`)** |
| **Android SDK Platforms** | Android 15 (API 35) + Build-Tools | Cài qua *Android Studio → Settings → Languages & Frameworks → Android SDK* |
| **Android Emulator** *(hoặc điện thoại Android)* | API 26 trở lên (khuyên dùng **Pixel 7 / API 34–35** có Google APIs) | Tạo qua *Device Manager* trong Android Studio |

> **Lưu ý quan trọng về JDK:**
> - **Android App:** Chỉ cần dùng **Embedded JDK (`jbr-21`)** có sẵn trong Android Studio. **Không** cần cài JDK 25 và **không** được dùng JRE thiếu `jlink.exe` (ví dụ JRE đi kèm extension Java của VS Code).
> - **Backend:** Nếu chạy bằng Docker thì Docker tự dùng JDK 21 bên trong container. Nếu chạy trực tiếp trên máy (`bootRun`/`test`), cần **JDK 21** (hoặc Gradle sẽ dùng `jbr-21` của Android Studio).

---

## 5. Hướng dẫn cài đặt nhanh (Khuyến nghị dùng Docker)

Cách này nhanh nhất trên máy mới: chỉ cần **Docker Desktop** và **Android Studio**.

### Bước 1: Clone mã nguồn
```powershell
git clone https://github.com/DuongCongTien/QuanLySuKien_mobile.git
cd QuanLySuKien_mobile
```

### Bước 2: Tạo file cấu hình `.env` ở thư mục gốc
Trên **Windows (PowerShell)**:
```powershell
Copy-Item .env.example .env
```
Trên **macOS / Linux**:
```bash
cp .env.example .env
```

Mở file `.env` vừa tạo. Với môi trường chạy thử/báo cáo cục bộ, bạn có thể giữ nguyên hầu hết các giá trị mặc định trong `.env.example` và chỉ cần kiểm tra 4 dòng quan trọng sau:
```dotenv
# Cổng SQL Server Docker ánh xạ ra máy host (1435 để không trùng SQL Server local cổng 1433)
MSSQL_PORT=1435
MSSQL_SA_PASSWORD=SmartEventHub@2026!

# Tài khoản kết nối DB (để mặc định sa hoặc đổi tài khoản tùy thích - mssql-init sẽ tự tạo login!)
DB_USERNAME=sa
DB_PASSWORD=SmartEventHub@2026!
```
> **Mẹo:** Bạn **không bắt buộc** phải điền SMTP Email, Gemini API Key hay Firebase Admin JSON ngay ở bước này — nếu để trống, Backend vẫn khởi động bình thường và tự kích hoạt chế độ fallback an toàn (log email ra console, AI dùng dữ liệu chính thức trong DB, thông báo realtime qua SSE).

### Bước 3: Khởi động SQL Server + Backend bằng Docker
Mở **Docker Desktop** (chờ biểu tượng Docker chuyển sang trạng thái *Running*), sau đó chạy lệnh sau tại **thư mục gốc dự án** (`QuanLySuKien_mobile/`):

```powershell
docker compose up -d --build
```

> **Lưu ý:** Lần đầu tiên chạy sẽ mất khoảng **3–5 phút** để tải image `mcr.microsoft.com/mssql/server:2022-latest`, tải thư viện Gradle và build Backend JAR. Docker sẽ tự động:
> 1. Khởi chạy SQL Server 2022 (`smart-event-hub-mssql`).
> 2. Tự tạo database `SmartEventHub` và tài khoản DB (`smart-event-hub-mssql-init`).
> 3. Tự chạy toàn bộ 10 migration Flyway `V1..V10` và nạp sẵn dữ liệu sự kiện/tài khoản demo (`smart-event-hub-backend`).

### Bước 4: Kiểm tra Backend đã hoạt động
Chờ khoảng 15–30 giây sau khi container chạy, kiểm tra trạng thái:
```powershell
docker compose ps
```
Mở trình duyệt (hoặc gọi bằng terminal) để xác nhận:
- **Health Check:** http://localhost:8080/actuator/health → trả về `{"status":"UP"}`
- **Swagger API Docs:** http://localhost:8080/swagger-ui.html

Xem log Backend nếu cần theo dõi quá trình khởi động:
```powershell
docker logs -f smart-event-hub-backend
```

*(Các lệnh hữu ích khi làm việc với Docker: dừng dịch vụ `docker compose down`; dừng và xóa toàn bộ dữ liệu DB để nạp lại từ đầu `docker compose down -v`.)*

---

## 6. Cách chạy Backend không dùng Docker (Local SQL Server)

Chỉ dùng cách này nếu máy mới không cài Docker và bạn đã cài sẵn **Microsoft SQL Server** + **JDK 21** trên máy:

1. Mở SQL Server Management Studio (SSMS) và tạo cơ sở dữ liệu trống tên `SmartEventHub` (hoặc chạy file `backend/db/init/01-create-database.sql`).
2. Đảm bảo SQL Server đã bật **SQL Server and Windows Authentication mode** và giao thức **TCP/IP** trên cổng `1433`.
3. Tạo file `.env` từ `.env.example` ở thư mục gốc và điền thông tin SQL Server local:
   ```dotenv
   DB_HOST=localhost
   DB_PORT=1433
   DB_NAME=SmartEventHub
   DB_USERNAME=sa
   DB_PASSWORD=<mat-khau-sql-server-cua-ban>
   ```
4. Chạy Backend từ thư mục `backend/`:
   ```powershell
   cd backend
   .\gradlew.bat bootRun
   ```
   *(Trên macOS/Linux: `./gradlew bootRun`)*

---

## 7. Cấu hình và chạy ứng dụng Android

### Bước 1: Mở dự án trong Android Studio
1. Mở **Android Studio** → **Open** → chọn thư mục gốc `QuanLySuKien_mobile`.
2. Kiểm tra Gradle JDK trước khi sync:
   - Vào **File → Settings** *(macOS: Android Studio → Settings)* → **Build, Execution, Deployment → Build Tools → Gradle**.
   - Ở mục **Gradle JDK**, chọn **jbr-21 (JetBrains Runtime / Embedded JDK)** → **Apply** → **OK**.
3. Nhấn **File → Sync Project with Gradle Files** và chờ Gradle tải xong dependencies.

### Bước 2: Chạy trên Máy ảo (Android Emulator) — Khuyên dùng
- File `app/build.gradle.kts` đã cấu hình mặc định:
  ```kotlin
  buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080/\"")
  ```
  Địa chỉ `10.0.2.2` là địa chỉ loopback tự động trỏ từ Android Emulator về `localhost:8080` của máy tính host.
- Chọn máy ảo Android 8.0+ (khuyên dùng **Pixel 7 – API 34/35**) trên thanh công cụ Android Studio và nhấn **Run ▶**.

### Bước 3: Chạy trên Điện thoại Android thật (Real Device)
Có 2 cách kết nối điện thoại thật tới Backend đang chạy trên máy tính:

#### Cách A: Kết nối qua cáp USB bằng `adb reverse` (Khuyên dùng, không cần sửa file bảo mật mạng)
1. Bật **USB Debugging** trên điện thoại và cắm cáp USB vào máy tính.
2. Chạy lệnh chuyển tiếp cổng `8080` (tùy chọn khi dùng cáp USB):
   ```powershell
   adb reverse tcp:8080 tcp:8080
   ```
3. **Không cần sửa `API_BASE_URL` hay `applicationId`!** Nhấn **Run ▶** lên điện thoại: `ApiEndpointManager` tự động nhận diện đang chạy trên điện thoại thật và kết nối ngay tới `http://127.0.0.1:8080/`.

#### Cách B: Kết nối không dây qua cùng mạng Wi-Fi (Không cần cáp USB, không cần sửa code)
1. Đảm bảo điện thoại và máy tính chạy Backend kết nối **cùng một mạng Wi-Fi**.
2. Khi nhấn **Run ▶** từ Android Studio, Gradle tự động dò địa chỉ IPv4 LAN của máy tính (`LAN_API_BASE_URL`) và ứng dụng tự động chuyển sang IP Wi-Fi LAN đó (bản Debug đã cho phép HTTP LAN trong `app/src/debug/res/xml/network_security_config.xml`, bản Release vẫn chặn HTTP chuẩn bảo mật OWASP).
3. Nếu điện thoại chưa gọi được máy chủ qua Wi-Fi, kiểm tra **Windows Defender Firewall** cho phép Inbound TCP cổng `8080` trên mạng Private.
4. *(Mẹo khi đổi mạng Wi-Fi sau khi đã cài APK Debug)*: Nhấn giữ vào **logo `Smart Event Hub`** ở góc trên màn hình Đăng nhập để xem hoặc đổi nhanh địa chỉ máy chủ mà không cần build lại.

---

## 8. Cấu hình các dịch vụ mở rộng (Tùy chọn)

Mọi cấu hình bên dưới đều điền vào file `.env` (ở thư mục gốc). Sau khi sửa `.env`, khởi động lại Backend bằng `docker compose up -d --force-recreate backend`.

### 8.1. Gửi Email thật cho tính năng Quên mật khẩu (Gmail SMTP)
1. Bật **Xác minh 2 bước (2-Step Verification)** trên tài khoản Google.
2. Tạo **Mật khẩu ứng dụng (App Password)** tại: https://myaccount.google.com/apppasswords (16 ký tự).
3. Điền vào `.env`:
   ```dotenv
   MAIL_HOST=smtp.gmail.com
   MAIL_PORT=587
   MAIL_USERNAME=email-cua-ban@gmail.com
   MAIL_PASSWORD=<app-password-16-ky-tu-khong-dau-cach>
   MAIL_FROM=email-cua-ban@gmail.com
   ```

### 8.2. Kích hoạt Trợ lý AI bằng Google Gemini (LLM thật)
1. Lấy API Key miễn phí tại **Google AI Studio**: https://aistudio.google.com/apikey
2. Điền vào `.env`:
   ```dotenv
   AI_PROVIDER=llm
   AI_API_KEY=<gemini-api-key-cua-ban>
   AI_MODEL=gemini-2.5-flash-lite
   AI_BASE_URL=https://generativelanguage.googleapis.com/v1beta/openai
   ```
   *(Nếu không điền hoặc hết quota, hệ thống tự động fallback sang chế độ `rule` dựa trên dữ liệu chính thức của sự kiện trong DB.)*

### 8.3. Kích hoạt Push Notification qua Firebase (FCM)
- File `app/google-services.json` đã có sẵn trong repo nên app Android luôn build được ngay.
- Nếu muốn Backend gửi thông báo đẩy FCM thật khi app đã tắt:
  1. Vào **Firebase Console → Project Settings → Service Accounts → Generate new private key** để tải file `*-firebase-adminsdk-*.json` (**không commit file này lên Git**).
  2. Mã hóa file JSON sang Base64 (PowerShell):
     ```powershell
     [Convert]::ToBase64String([IO.File]::ReadAllBytes("duong-dan-toi-firebase-adminsdk.json"))
     ```
  3. Dán chuỗi Base64 vừa tạo vào `.env`:
     ```dotenv
     FIREBASE_CREDENTIALS_JSON=<chuoi-base64>
     ```

---

## 9. Tài khoản demo & API Docs

Sau khi Backend chạy thành công, Flyway (`V5`, `V7`, `V8`, `V9`, `V11`, `V12`, `V13`) tự động nạp đầy đủ dữ liệu sự kiện (kèm Diễn giả, Lịch trình, Bản đồ 2D, FAQ, Quest, Secret Mission) và tài khoản mẫu sẵn sàng trải nghiệm:

| Vai trò | Email | Mật khẩu | Chức năng chính |
|---|---|---|---|
| **Người tham dự (Attendee)** | `attendee@group7.vn` | `Demo@123456` | Đăng ký sự kiện, nhận vé QR, Journey, Quest, Secret Mission, AI, Live Map, Time Capsule, MultiChat |
| **Ban tổ chức (Organizer / Admin)** | `organizer@group7.vn` | `Demo@123456` | Dashboard KPI thật, Tạo/Sửa/Hủy sự kiện (7 phần), Quét QR CameraX / Check-in thủ công, Quản lý Quest/Mission/Map/Waitlist |

Ngoài ra bạn có thể nhấn **"Đăng ký ngay"** trên màn hình đăng nhập và chọn vai trò **Người tham dự** hoặc **Ban tổ chức** để tạo tài khoản mới hoàn toàn.

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs
- **Postman Collection:** `backend/docs/`

---

## 10. Kiểm thử (Unit Test & Build Release .aab)

### Chạy toàn bộ Unit Test Backend (64+ tests)
```powershell
cd backend
.\gradlew.bat test --no-daemon
```

### Chạy Unit Test & Build Debug APK cho Android
Tại thư mục gốc dự án:
```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon
```
File APK được xuất tại: `app/build/outputs/apk/debug/app-debug.apk`.

### Build file phát hành `.aab` (Google Play)
1. Trong Android Studio: **Build → Generate Signed App Bundle / APK…**
2. Chọn **Android App Bundle** → tạo hoặc chọn keystore → chọn build variant **`release`**.
3. Lưu ý: Bản `release` cần trỏ `API_BASE_URL` sang domain **HTTPS** (do `app/src/main/res/xml/network_security_config.xml` chặn HTTP cleartext ở bản phát hành).

---

## 11. Xử lý các lỗi thường gặp trên máy mới

| Lỗi gặp phải | Nguyên nhân | Cách khắc phục |
|---|---|---|
| `jlink executable ... does not exist` khi build Android | Gradle đang trỏ nhầm sang JRE của VS Code / RedHat Java thay vì JDK đầy đủ | Trong Android Studio: **Settings → Build Tools → Gradle → Gradle JDK → chọn `jbr-21`**. Nếu chạy lệnh Gradle ngoài terminal, đặt `JAVA_HOME` tới `C:\Program Files\Android\Android Studio\jbr` (hoặc cấu hình `org.gradle.java.home` trong `C:\Users\<User>\.gradle\gradle.properties`). |
| `./gradlew: not found` khi `docker compose build` trên Windows | File `backend/gradlew` có ký tự xuống dòng CRLF của Windows | `backend/Dockerfile` đã có bước `sed -i 's/\r$//' gradlew`. Hãy chắc chắn bạn chạy `docker compose up -d --build` từ **thư mục gốc** và đã pull code mới nhất. |
| App báo `Không thể kết nối máy chủ` / timeout | Backend chưa khởi động xong, sai `API_BASE_URL` hoặc bị Firewall chặn | Kiểm tra http://localhost:8080/actuator/health trả về `UP`. Với Emulator dùng `http://10.0.2.2:8080/`; với điện thoại thật dùng `adb reverse tcp:8080 tcp:8080` + `http://127.0.0.1:8080/`. |
| Lỗi `CLEARTEXT communication to <IP> not permitted` trên điện thoại thật | Android chặn HTTP ở bản dev cho các IP ngoài `10.0.2.2` / `127.0.0.1` | Dùng `adb reverse` (Cách A mục 7) hoặc thêm IP LAN vào `app/src/debug/res/xml/network_security_config.xml`. |
| Cổng `1433` hoặc `8080` bị chiếm | Máy đã có dịch vụ SQL Server hoặc ứng dụng web khác đang dùng cổng đó | Đổi `MSSQL_PORT=1435` (hoặc cổng trống khác) và/hoặc `SERVER_PORT` trong file `.env`, rồi chạy lại `docker compose up -d`. |
| `docker compose` báo lỗi proxy khi kéo image | Biến môi trường `HTTP_PROXY`/`HTTPS_PROXY` cục bộ đang trỏ sai | Tắt proxy trong phiên terminal trước khi chạy Docker: `$env:http_proxy=$null; $env:https_proxy=$null; docker compose up -d --build`. |
