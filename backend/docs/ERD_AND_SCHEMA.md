# Thiết kế Cơ sở Dữ liệu SQL Server - Smart Event Hub (Nhóm 29)

## 1. Quy ước kiến trúc SQL Server đã áp dụng
- **Collation cơ sở dữ liệu:** `Vietnamese_100_CI_AI` (sắp xếp theo chuẩn tiếng Việt và không phân biệt dấu thanh `sắc/huyền/hỏi/ngã/nặng`). *Lưu ý thực nghiệm trên SQL Server:* `Vietnamese_100_CI_AI` vẫn phân biệt chữ cái gốc có mũ/móc như `ô/ơ/ư/ê/ă/â/đ` với `o/u/e/a/d`, do đó ở truy vấn tìm kiếm không dấu (`LIKE`), tầng truy vấn kết hợp `COLLATE Latin1_General_100_CI_AI` cùng `REPLACE(..., N'đ', N'd')` để tìm `"hoi thao"` khớp `"Hội thảo"` và `"da nang"` khớp `"Đà Nẵng"`. Các cột token/mật khẩu/mã vé so sánh nhị phân chính xác (`password_hash`, `qr_token`, `ticket_code`, `token_hash`) dùng `COLLATE Latin1_General_100_BIN2`.
- **Chiến lược Khóa chính (`UNIQUEIDENTIFIER`):** Kết hợp **UUIDv7 sinh ở tầng ứng dụng (Kotlin)** với fallback **`DEFAULT NEWSEQUENTIALID()`** ở DB. Cả hai đều tăng dần theo thời gian, giúp Clustered Index ghi tuần tự, tránh phân mảnh trang dữ liệu (page split) như `NEWID()`.
- **Thời gian:** Lưu bằng `DATETIME2(3)` chuẩn UTC (`DEFAULT SYSUTCDATETIME()`), chuyển đổi sang múi giờ `Asia/Ho_Chi_Minh` ở tầng API/hiển thị.
- **Toàn vẹn tham chiếu & Cascade:** Tất cả khóa ngoại đặt `ON DELETE NO ACTION` để tránh lỗi *"multiple cascade paths"* của SQL Server. Xóa dữ liệu nghiệp vụ xử lý qua **soft delete** (`deleted_at DATETIME2(3) NULL`) hoặc ở tầng Service.
- **Unique có điều kiện:** Sử dụng **Filtered Unique Index** (`WHERE ... IS NOT NULL` hoặc `WHERE status <> 'CANCELLED' AND deleted_at IS NULL`) thay cho partial index, luôn bật `SET ANSI_NULLS ON` và `SET QUOTED_IDENTIFIER ON`.
- **Cô lập giao dịch:** Bật `READ_COMMITTED_SNAPSHOT ON` ở mức Database để reader không bị writer chặn, kết hợp `UPDLOCK, ROWLOCK` / `READPAST` ở các điểm tranh chấp (đăng ký vé & scheduler hàng đợi).

---

## 2. Sơ đồ Thực thể Quan hệ (ERD)

```mermaid
erDiagram
    users ||--|| user_profiles : has
    users ||--|| privacy_settings : has
    users ||--o{ user_interests : has
    users ||--o{ refresh_tokens : owns
    users ||--o{ password_reset_tokens : requests
    users ||--o{ device_tokens : registers

    categories ||--o{ events : classifies
    users ||--o{ events : organizes
    events ||--|| event_utilities : configures
    events ||--o{ event_sessions : schedules
    events ||--o{ event_speakers : features
    speakers ||--o{ event_speakers : speaks_at

    events ||--o{ registrations : receives
    users ||--o{ registrations : holds
    registrations ||--o| check_ins : verifies
    registrations o|--o{ scan_logs : logs

    events ||--o{ waitlist_entries : queues
    users ||--o{ waitlist_entries : waits_in
    waitlist_entries ||--o{ seat_offers : triggers

    events ||--o{ quests : defines
    quests ||--o{ quest_completions : tracks
    events ||--o{ exp_ledger : records_exp
    users ||--o{ exp_ledger : earns_exp
    badges ||--o{ user_badges : granted_to
    users ||--o{ user_badges : collects

    events ||--o{ secret_missions : hosts
    secret_missions ||--o{ secret_mission_hints : reveals
    secret_missions ||--o{ mission_submissions : receives

    events ||--o{ journey_profiles : builds
    journey_profiles ||--o{ journey_steps : contains
    journey_steps ||--o{ journey_alternatives : suggests
    events ||--o{ schedule_change_notices : broadcasts

    events ||--o{ capsules : binds
    capsules ||--o{ capsule_recipients : addresses

    events ||--o{ match_scores : computes
    events ||--o{ connection_invitations : facilitates
    users ||--o{ notifications : receives
    events ||--o{ map_markers : plots
    events ||--o{ event_memories : summarizes
```

---

## 3. Danh sách Script Migration & Khởi tạo
1. [01-create-database.sql](file:///e:/HK_126/LapTrinhDiDong/QuanLySuKien_mobile/backend/db/init/01-create-database.sql): Tạo Database `SmartEventHub` với `Vietnamese_100_CI_AI` và bật `READ_COMMITTED_SNAPSHOT ON`.
2. [V1__init_auth_and_users.sql](file:///e:/HK_126/LapTrinhDiDong/QuanLySuKien_mobile/backend/src/main/resources/db/migration/V1__init_auth_and_users.sql): 7 bảng nhóm Người dùng & Bảo mật.
3. [V2__init_events_and_registrations.sql](file:///e:/HK_126/LapTrinhDiDong/QuanLySuKien_mobile/backend/src/main/resources/db/migration/V2__init_events_and_registrations.sql): 11 bảng nhóm Sự kiện, Đăng ký vé, Check-in & Waitlist FIFO.
4. [V3__init_gamification_journey_capsule.sql](file:///e:/HK_126/LapTrinhDiDong/QuanLySuKien_mobile/backend/src/main/resources/db/migration/V3__init_gamification_journey_capsule.sql): 14 bảng nhóm Quest, EXP Ledger, Badges, Secret Mission, Event Journey & Time Capsule.
5. [V4__init_social_ai_map_audit_and_indexes.sql](file:///e:/HK_126/LapTrinhDiDong/QuanLySuKien_mobile/backend/src/main/resources/db/migration/V4__init_social_ai_map_audit_and_indexes.sql): 8 bảng nhóm Smart Match, Notifications, AI Assistant, Live Map, Event Memory, Audit Logs + Covering Indexes (`INCLUDE`) + View `v_event_leaderboard` (`RANK() OVER`).
6. [V5__seed_demo_data.sql](file:///e:/HK_126/LapTrinhDiDong/QuanLySuKien_mobile/backend/src/main/resources/db/migration/V5__seed_demo_data.sql): Toàn bộ dữ liệu mẫu tiếng Việt khớp 100% với app Android.
