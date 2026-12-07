# Tài liệu Thay đổi & Tích hợp Backend API (`Smart Event Hub`)

Tài liệu này mô tả chi tiết toàn bộ các API được bổ sung, chuẩn hóa hợp đồng, và rà soát sẵn sàng để ứng dụng **Android (`app/`)** kết nối.

- **Base URL (dev):** `http://localhost:8080` (Android Emulator: `http://10.0.2.2:8080`)
- **Swagger UI / OpenAPI:** `http://localhost:8080/swagger-ui.html` | `/v3/api-docs`
- **Định dạng lỗi chuẩn (`ApiErrorResponse`):**
  ```json
  {
    "code": "PERMISSION_DENIED",
    "message": "Bạn không có quyền thực hiện thao tác này.",
    "details": null,
    "timestamp": "2026-12-07T08:00:00Z"
  }
  ```

---

## 1. Thay đổi Hợp đồng API (Phase 1)

### 1.1 Chuẩn hóa `RegistrationDto.checkInStatus`
- **Áp dụng tại:** `GET /api/v1/registrations/my`, `POST /api/v1/registrations`, `POST /api/v1/registrations/{id}/cancel`, `GET /api/v1/registrations/{idOrEventCode}/ticket`, `GET /api/v1/organizer/events/{eventIdOrCode}/attendees`.
- **Giá trị mới (`UPPER_SNAKE_CASE`):**
  - `"CHECKED_IN"` (trước đây: `"CheckedIn"`)
  - `"NOT_CHECKED_IN"` (trước đây: `"NotCheckedIn"`)

### 1.2 Chuẩn hóa `NetworkingMatchDto.connectionStatus`
- **Áp dụng tại:** `GET /api/v1/events/{eventIdOrCode}/networking/matches`, `GET /api/v1/networking/invitations`, `POST /api/v1/networking/invitations`, `POST /api/v1/networking/users/{targetUserIdOrCode}/respond`.
- **Tập giá trị Enum `ConnectionStatusDto`:**
  - `"NONE"` — Chưa có lời mời kết nối nào giữa hai người dùng
  - `"PENDING"` — Đang chờ phản hồi (`direction`: `"SENT"` hoặc `"RECEIVED"`)
  - `"ACCEPTED"` — Đã kết nối thành công
  - `"DECLINED"` — Đã từ chối
  - `"BLOCKED"` — Đã chặn

### 1.3 Check-in thủ công & Quét QR
#### `POST /api/v1/checkin/manual`
- **Quyền:** `Bearer JWT` — `ROLE_ORGANIZER` (phải là Organizer sở hữu sự kiện).
- **Request:**
  ```json
  {
    "ticketCode": "SEH-2026-TECH999",
    "eventId": "event_1",
    "notes": "Check-in tại bàn hỗ trợ"
  }
  ```
- **Response (`200 OK`, cùng cấu trúc `ScanQrResponse` với `/scan`, idempotent khi gọi lặp lại):**
  ```json
  {
    "scanResult": "VALID",
    "detailCode": "OK",
    "message": "Check-in thủ công thành công!",
    "attendeeName": "Nguyễn Văn A",
    "attendeeEmail": "attendee@group29.vn",
    "ticketCode": "SEH-2026-TECH999",
    "checkedInAtMillis": 1796630400000
  }
  ```
- **Các giá trị `scanResult` / `detailCode`:**
  - `VALID` / `OK`
  - `ALREADY_CHECKED_IN` / `ALREADY_CHECKED_IN` (idempotent, trả kèm `checkedInAtMillis` cũ)
  - `INVALID_TICKET` / `TICKET_NOT_FOUND` | `WRONG_EVENT` | `CANCELLED_TICKET`
  - `EVENT_ENDED` / `EVENT_ENDED`
  - Lỗi `403 PERMISSION_DENIED` nếu Organizer không sở hữu sự kiện.
- **Lưu ý `/api/v1/checkin/scan`:** Vẫn chỉ nhận `qrToken` đã ký HMAC; nếu truyền `ticketCode` thô sẽ trả `scanResult: "INVALID_TICKET"`, `detailCode: "RAW_TICKET_CODE_NOT_ALLOWED"` kèm thông báo hướng dẫn gọi `/api/v1/checkin/manual`.
- **Ví dụ `curl`:**
  ```bash
  curl -X POST http://localhost:8080/api/v1/checkin/manual \
    -H "Authorization: Bearer <ORGANIZER_JWT>" \
    -H "Content-Type: application/json" \
    -d '{"ticketCode":"SEH-2026-TECH999","eventId":"event_1"}'
  ```

### 1.4 Đăng xuất & Gỡ FCM Token
#### `POST /api/v1/auth/logout`
- **Quyền:** `permitAll` (chấp nhận có hoặc không có `Bearer JWT`, idempotent).
- **Request (tùy chọn):**
  ```json
  {
    "refreshToken": "<REFRESH_TOKEN>",
    "fcmToken": "<DEVICE_FCM_TOKEN>"
  }
  ```
- **Hành vi:** Thu hồi toàn bộ refresh token family (hoặc tất cả refresh token của user) và xóa `fcmToken` tương ứng của user khỏi `device_tokens`.
- **Response (`200 OK`):** `{"message": "Đăng xuất thành công"}`

---

## 2. Time Capsule: Tệp đính kèm, Phản hồi & Chia sẻ (Phase 2)

> `TimeCapsuleDto` hiện trả thêm `attachmentCount: Int` và `attachments: List<CapsuleAttachmentDto>` (ẩn `attachments = []` khi `isLocked == true`).

### 2.1 Tệp đính kèm (`Attachments`)

#### `POST /api/v1/capsules/{capsuleIdOrCode}/attachments`
- **Quyền:** `Bearer JWT` — Chỉ **chủ sở hữu (`creatorId`)** của capsule.
- **Request:** `multipart/form-data` với field `files` (nhiều file; mặc định tối đa `5` file/capsule, `10MB`/file; whitelist: `jpg, jpeg, png, webp, gif, pdf, mp4, mp3, txt` khớp MIME).
- **Response (`201 Created`):**
  ```json
  [
    {
      "id": "0193a1b2-0000-7000-8000-000000000001",
      "fileName": "anh-ky-niem.png",
      "contentType": "image/png",
      "size": 245120,
      "downloadUrl": "/api/v1/capsules/99999999-9999-7999-8999-000000000003/attachments/0193a1b2-0000-7000-8000-000000000001/download",
      "createdAtMillis": 1796630500000
    }
  ]
  ```
- **Ví dụ `curl`:**
  ```bash
  curl -X POST http://localhost:8080/api/v1/capsules/tc_3/attachments \
    -H "Authorization: Bearer <JWT>" \
    -F "files=@./photo.png;type=image/png"
  ```

#### `GET /api/v1/capsules/{capsuleIdOrCode}/attachments`
- **Quyền:** `Bearer JWT` — Người tạo, người nhận hoặc thành viên xem capsule `COMMUNITY` công khai; **yêu cầu capsule đã đến thời điểm `unlockAt`** (nếu chưa mở khóa trả `400 BAD_REQUEST`).

#### `GET /api/v1/capsules/{capsuleIdOrCode}/attachments/{attId}/download`
- **Quyền:** Như `GET /attachments` (chặn tải trước `unlockAt`).
- **Response:** Stream binary file với `Content-Type`, `Content-Disposition: attachment; filename*=UTF-8''...`, `Accept-Ranges: bytes` (hỗ trợ tải lại và HTTP `Range` `206 Partial Content`).
- **Ví dụ `curl`:**
  ```bash
  curl -L http://localhost:8080/api/v1/capsules/tc_3/attachments/<ATT_ID>/download \
    -H "Authorization: Bearer <JWT>" -o downloaded.png
  ```

#### `DELETE /api/v1/capsules/{capsuleIdOrCode}/attachments/{attId}`
- **Quyền:** `Bearer JWT` — Chỉ chủ sở hữu capsule (`403` nếu không phải chủ).
- **Response (`200 OK`):** `{"message": "Đã xóa tệp đính kèm"}`

### 2.2 Phản hồi thông điệp (`Replies`)

#### `POST /api/v1/capsules/{capsuleIdOrCode}/replies`
- **Quyền:** `Bearer JWT` — Người có quyền xem capsule và capsule **đã mở khóa**. Tự động gửi thông báo `TIME_CAPSULE` cho chủ capsule khi có người khác phản hồi.
- **Request:**
  ```json
  { "content": "Đọc lại lời nhắn này thấy bồi hồi quá!" }
  ```
- **Response (`201 Created`):**
  ```json
  {
    "id": "0193a1b2-0000-7000-8000-000000000010",
    "capsuleId": "99999999-9999-7999-8999-000000000003",
    "authorUserId": "11111111-1111-7111-8111-000000000001",
    "authorName": "Nguyễn Văn A",
    "content": "Đọc lại lời nhắn này thấy bồi hồi quá!",
    "createdAtMillis": 1796630600000
  }
  ```

#### `GET /api/v1/capsules/{capsuleIdOrCode}/replies?page=0&size=20`
- **Quyền:** Như trên.
- **Response (`200 OK`):** `PagedResponse<CapsuleReplyDto>`.

### 2.3 Chia sẻ liên kết công khai (`Shares`)

#### `POST /api/v1/capsules/{capsuleIdOrCode}/share`
- **Quyền:** `Bearer JWT` — Chỉ chủ sở hữu capsule.
- **Request (tùy chọn):** `{"expiresInHours": 168}` (`1..8760`).
- **Response (`201 Created` — token gốc chỉ trả 1 lần duy nhất trong `shareUrl`):**
  ```json
  {
    "id": "0193a1b2-0000-7000-8000-000000000020",
    "capsuleId": "99999999-9999-7999-8999-000000000003",
    "shareUrl": "http://localhost:8080/api/v1/public/capsules/9xK2...base64url",
    "expiresAtMillis": 1797235200000,
    "createdAtMillis": 1796630400000
  }
  ```

#### `GET /api/v1/capsules/{capsuleIdOrCode}/shares`
- **Quyền:** Chỉ chủ sở hữu capsule. Trả danh sách metadata (`id`, `expiresAtMillis`, `revokedAtMillis`, `viewCount`, `isActive`, `createdAtMillis`).

#### `DELETE /api/v1/capsules/{capsuleIdOrCode}/shares/{shareId}`
- **Quyền:** Chỉ chủ sở hữu capsule. Thu hồi liên kết ngay lập tức (`{"message": "Đã thu hồi liên kết chia sẻ"}`).

#### `GET /api/v1/public/capsules/{token}` *(Public, Rate-limited)*
- **Quyền:** `permitAll` (không cần JWT; giới hạn `30` req/phút/IP).
- **Bảo mật:** Trả `404 RESOURCE_NOT_FOUND` đồng nhất nếu token không tồn tại, đã hết hạn, đã thu hồi, hoặc **capsule chưa tới thời điểm mở khóa**. Không tiết lộ email hay UUID người dùng.
- **Response (`200 OK`):**
  ```json
  {
    "title": "Lời cảm ơn Ban tổ chức Diễn đàn 2025",
    "message": "Cảm ơn Ban tổ chức...",
    "type": "COMMUNITY",
    "creatorDisplayName": "Nguyễn Văn A",
    "eventTitle": "Diễn đàn Đổi mới Sáng tạo Sinh viên 2025",
    "createdAtMillis": 1796500000000,
    "unlockAtMillis": 1796540000000,
    "openedAtMillis": 1796540000000,
    "attachments": []
  }
  ```

---

## 3. Quên mật khẩu & Đặt lại mật khẩu qua Email (Phase 3)

### `POST /api/v1/auth/forgot-password`
- **Quyền:** `permitAll` (Rate limit theo cả IP và Email).
- **Request:** `{"email": "attendee@group29.vn"}`
- **Hành vi:** Vô hiệu các token đặt lại mật khẩu cũ chưa dùng, tạo token ngẫu nhiên mới (SHA-256 hash, TTL mặc định 20 phút), gửi email tiếng Việt HTML + plain text bất đồng bộ chứa liên kết theo mẫu `RESET_PASSWORD_URL_TEMPLATE` (mặc định `eventhub://reset-password?token={token}`). Không trả `devResetToken` trừ khi đồng thời chạy profile `dev` và đặt `AUTH_EXPOSE_DEV_RESET_TOKEN=true`.
- **Response (`200 OK`):**
  ```json
  {
    "message": "Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi.",
    "devResetToken": null
  }
  ```

### `POST /api/v1/auth/reset-password`
- **Quyền:** `permitAll`.
- **Request:**
  ```json
  {
    "token": "<RESET_TOKEN_FROM_EMAIL>",
    "newPassword": "NewPassword2026"
  }
  ```
  *(Yêu cầu mật khẩu: `8..128` ký tự, có ít nhất 1 chữ cái và 1 chữ số).*
- **Hành vi:** Đánh dấu token đã dùng (1 lần duy nhất), cập nhật mật khẩu BCrypt, và thu hồi toàn bộ refresh token hiện có của user.
- **Response (`200 OK`):** `{"message": "Đổi mật khẩu thành công"}`
- **Mã lỗi:** `400 VALIDATION_ERROR` (mật khẩu yếu), `401 INVALID_TOKEN` (token sai/hết hạn/đã dùng).

---

## 4. Push Notification (FCM) & SSE Stream (Phase 4)

### `POST /api/v1/profile/device-token`
- **Quyền:** `Bearer JWT`.
- **Request:** `{"fcmToken": "<FCM_TOKEN>", "platform": "ANDROID"}` (`ANDROID` | `IOS` | `WEB`).
- **Response (`200 OK`):** `{"message": "Đã lưu device token"}`

### `DELETE /api/v1/profile/device-token?fcmToken=<FCM_TOKEN>`
- **Quyền:** `Bearer JWT` (nếu bỏ trống `fcmToken` sẽ xóa toàn bộ device token của user hiện tại).
- **Response (`200 OK`):** `{"message": "Đã gỡ device token"}`

### `GET /api/v1/notifications/stream`
- **Quyền:** `Bearer JWT` (`Accept: text/event-stream`).
- **Sự kiện SSE:** `CONNECTED` khi mới mở, `HEARTBEAT` định kỳ mỗi `25s`, và các sự kiện thông báo theo `type` (`SEAT_OFFER`, `MISSION`, `TIME_CAPSULE`, `NETWORKING`, `EVENT_UPDATE`, `SYSTEM`) chỉ phát sau khi DB transaction đã commit.
- **Payload `data` của FCM khi app chạy nền/tắt:** `type`, `notificationId`, `targetId`, `eventId`, `deepLink` (ví dụ `eventhub://waitlist/offer?targetId=...`).

---

## 5. Trợ lý AI dùng LLM với Fallback Rule-Based (Phase 5)

### `POST /api/v1/assistant/ask`
- **Quyền:** `Bearer JWT` (Rate limit `20` req/phút/user).
- **Request:**
  ```json
  {
    "question": "Lịch trình các phiên buổi sáng ở đâu?",
    "eventId": "event_2"
  }
  ```
- **Response (`200 OK` — tương thích ngược hoàn toàn, thêm trường tùy chọn `source`):**
  ```json
  {
    "id": "0193a1b2-0000-7000-8000-000000000099",
    "eventId": "22222222-2222-7222-8222-000000000002",
    "sender": "AI Assistant",
    "message": "Lịch trình chính thức của 'AI Vietnam Hackathon & Seminar 2026': ...",
    "timestampMillis": 1796630800000,
    "isFromAi": true,
    "sourceReference": "Trợ lý AI (Dữ liệu chính thức: AI Vietnam Hackathon & Seminar 2026)",
    "source": "LLM"
  }
  ```
  *(`source` nhận giá trị `"LLM"` hoặc `"RULE_BASED"` khi chạy chế độ `rule` hoặc tự động fallback).*

---

## 6. Ảnh QR Vé Điện Tử & Các API sẵn sàng chờ Mobile kết nối (Phase 6)

### 6.1 Ảnh PNG mã QR của vé
#### `GET /api/v1/registrations/{idOrEventCode}/qr.png?size=512`
- **Quyền:** `Bearer JWT` — Chỉ **chủ sở hữu vé** (`403` nếu khác user, `400` nếu vé đã hủy).
- **Response (`200 OK`):** Ảnh `image/png` (`Cache-Control: no-store`) mã hóa trực tiếp `qrToken` chữ ký HMAC của vé để Ban tổ chức quét qua `/api/v1/checkin/scan`.
- **Ví dụ `curl`:**
  ```bash
  curl http://localhost:8080/api/v1/registrations/event_1/qr.png?size=512 \
    -H "Authorization: Bearer <ATTENDEE_JWT>" -o ticket-qr.png
  ```

### 6.2 Nhóm API đã kiểm thử sẵn sàng để Mobile nối
| Chức năng | Method & Path | Quyền | Ghi chú Request / Response |
|---|---|---|---|
| Upload ảnh minh chứng Secret Mission | `POST /api/v1/missions/{id}/evidence/upload` *(hoặc `/evidence-file`)* | `Bearer JWT` | `multipart/form-data` field `file` (ảnh/PDF <= 10MB) → `{"fileUrl": "/uploads/mission-evidence/..."}`, sau đó truyền `evidenceFileUrl` vào `POST /api/v1/missions/{id}/submit`. |
| Áp dụng phương án thay thế Journey | `POST /api/v1/journey/steps/{stepIdOrCode}/apply-alternative` | `Bearer JWT` (chủ Journey) | Body: `{"alternativeId": "<UUID>"}` → trả `UserJourneyDto` đã cập nhật và chuyển `NEEDS_UPDATE` về `ACTIVE`. |
| Tham gia / Xem / Rời Waitlist | `POST /api/v1/waitlist/join`<br>`GET /api/v1/waitlist/status/{eventId}`<br>`DELETE /api/v1/waitlist/entries/{entryId}` | `Bearer JWT` | Body join: `{"eventId": "event_4"}` → `201 Created` trả `WaitlistEntryDto(queuePosition, status)`. |
| Sửa / Xóa Quest của Organizer | `PUT /api/v1/organizer/quests/{questIdOrCode}`<br>`DELETE /api/v1/organizer/quests/{questIdOrCode}` | `ROLE_ORGANIZER` (chủ sự kiện) | Body PUT: `CreateQuestRequest` → `QuestDto`; DELETE → `{"message": "Đã xóa nhiệm vụ"}`. |
| CRUD Map Markers của Organizer | `POST /api/v1/organizer/events/{eventId}/map/markers`<br>`PUT /api/v1/organizer/map/markers/{markerId}`<br>`DELETE /api/v1/organizer/map/markers/{markerId}` | `ROLE_ORGANIZER` (chủ sự kiện) | Body: `{"title": "...", "markerType": "STAGE|ROOM|BOOTH|FOOD|WC|SUPPORT|EXIT", "xPercent": 0.5, "yPercent": 0.25, "currentActivity": "..."}`. |

---

## 7. Việc cần làm ở Android (`app/`) tương ứng (Checklist cho lượt cập nhật Mobile)

1. **Check-in thủ công (`OrganizerAttendeesFragment` / `RemoteRegistrationRepository`):**
   - Khai báo `@POST("api/v1/checkin/manual")` trong `EventHubApiService` và gọi `/checkin/manual` khi check-in theo `ticketCode` ở danh sách người tham dự (giữ `/checkin/scan` cho quét mã QR thật chứa `qrToken`).
2. **Đồng bộ `checkInStatus`:**
   - Backend đã chuẩn hóa trả `"CHECKED_IN"` / `"NOT_CHECKED_IN"`, khớp trực tiếp với `RemoteMappers.kt` và `OrganizerScannerFragment.kt` hiện tại.
3. **Bổ sung trạng thái `ConnectionStatus.None` trên Smart Match:**
   - Thêm `None` vào enum `ConnectionStatus` ở `Models.kt`, map `"NONE" -> ConnectionStatus.None` trong `RemoteMappers.kt`, và cập nhật `SmartMatchAdapter` để hiển thị nút `"Kết nối"` cho `None` thay vì gộp chung với `Pending`.
4. **Màn hình Đặt lại mật khẩu (`Reset Password`) & Deep Link:**
   - Đăng ký intent-filter deep link `eventhub://reset-password?token=...`, tạo màn hình nhập mật khẩu mới (hoặc nhập mã token từ email) và gọi `POST /api/v1/auth/reset-password`.
5. **Đăng ký / Gỡ FCM Token & Kết nối SSE:**
   - Tích hợp Firebase Messaging trên Android, gọi `POST /api/v1/profile/device-token` sau khi đăng nhập / `onNewToken`, xử lý `deepLink` trong notification data payload.
   - Khi bấm Đăng xuất ở `ProfileFragment`, gọi `POST /api/v1/auth/logout` truyền kèm `refreshToken` và `fcmToken` trước khi xóa `TokenStore` cục bộ.
   - (Tùy chọn khi mở app) Kết nối SSE `GET /api/v1/notifications/stream` để nhận thông báo & `SeatOffer` tức thời.
6. **Time Capsule (`CapsuleCreateFragment` & `CapsuleDetailFragment`):**
   - Nối nút đính kèm tệp với photo/file picker và gọi `POST /api/v1/capsules/{id}/attachments` sau khi tạo capsule.
   - Nối nút tải tệp với `GET /api/v1/capsules/{id}/attachments/{attId}/download`, nút phản hồi với dialog gọi `POST`/`GET /api/v1/capsules/{id}/replies`, và nút chia sẻ gọi `POST /api/v1/capsules/{id}/share` rồi copy `shareUrl` vào Clipboard / Android Share Sheet.
7. **Secret Mission (`SecretMissionDetailFragment`):**
   - Thay `btnMockUploadPhoto` bằng chọn ảnh thật gọi `POST /api/v1/missions/{id}/evidence/upload`, lấy `fileUrl` gửi vào `POST /api/v1/missions/{id}/submit`; thay `btnMockScanQr` bằng camera scanner (CameraX / ML Kit Barcode).
8. **User Journey (`JourneyOverviewFragment`):**
   - Hiển thị danh sách `step.alternatives` thật trong `BottomSheetJourneyAlternative` và gọi `POST /api/v1/journey/steps/{stepId}/apply-alternative` khi bấm chấp nhận.
9. **Waitlist (`WaitlistJoinFragment`):**
   - Bổ sung nút `"Tham gia danh sách chờ"` khi `entryState` đang `Empty`, gọi `POST /api/v1/waitlist/join`.
10. **Hiển thị ảnh QR thật trên Vé (`TicketFragment`) & Camera Scanner (`OrganizerScannerFragment`):**
    - Load ảnh QR thật từ `GET /api/v1/registrations/{eventId}/qr.png` (kèm header `Authorization: Bearer <accessToken>`) hoặc sinh bitmap từ `reg.qrToken` vào `ivQrCode`; tích hợp camera quét QR thật ở `OrganizerScannerFragment`.
11. **Quản trị Quest & Sơ đồ cho Organizer (`OrganizerQuestEditorFragment`, `LiveMapFragment`):**
    - Nối thêm dialog sửa/xóa Quest (`PUT`/`DELETE /api/v1/organizer/quests/{id}`) và giao diện thêm/sửa/xóa điểm bản đồ cho vai trò `ORGANIZER`.
