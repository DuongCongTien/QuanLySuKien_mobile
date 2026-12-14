-- ============================================================================
-- V9: Hệ thống nhắn tin 1-1 & Nhóm chat (lấy cảm hứng từ MultiChat: phòng chat,
--     thành viên, tin nhắn text/sticker/ảnh/file, reaction, thu hồi, ghim, chặn)
--     + Làm mới thời gian dữ liệu mẫu sự kiện đầy đủ mọi trạng thái (chỉ ẩn sự
--     kiện đã kết thúc event_5 trên giao diện, vẫn giữ nguyên trong database).
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- ==================== 1. SCHEMA CHAT 1-1, NHÓM & CHẶN ====================

IF OBJECT_ID(N'dbo.chat_rooms', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.chat_rooms (
        id                   UNIQUEIDENTIFIER NOT NULL PRIMARY KEY,
        room_type            NVARCHAR(20)     NOT NULL, -- DIRECT | GROUP
        name                 NVARCHAR(200)    NULL,
        avatar_url           NVARCHAR(500)    NULL,
        direct_pair_key      NVARCHAR(100)    NULL,
        created_by           UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.users(id),
        pinned_message_id    UNIQUEIDENTIFIER NULL,
        last_message_preview NVARCHAR(300)    NULL,
        last_message_at      DATETIME2(3)     NULL,
        created_at           DATETIME2(3)     NOT NULL DEFAULT SYSUTCDATETIME(),
        updated_at           DATETIME2(3)     NOT NULL DEFAULT SYSUTCDATETIME()
    );
    CREATE UNIQUE INDEX UX_chat_rooms_direct_pair
        ON dbo.chat_rooms(direct_pair_key)
        WHERE direct_pair_key IS NOT NULL;
    CREATE INDEX IX_chat_rooms_last_msg ON dbo.chat_rooms(last_message_at DESC);
END
GO

IF OBJECT_ID(N'dbo.chat_room_members', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.chat_room_members (
        room_id      UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.chat_rooms(id) ON DELETE CASCADE,
        user_id      UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.users(id),
        role         NVARCHAR(20)     NOT NULL DEFAULT N'MEMBER', -- OWNER | ADMIN | MEMBER
        last_read_at DATETIME2(3)     NULL,
        joined_at    DATETIME2(3)     NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT PK_chat_room_members PRIMARY KEY (room_id, user_id)
    );
    CREATE INDEX IX_chat_room_members_user ON dbo.chat_room_members(user_id);
END
GO

IF OBJECT_ID(N'dbo.chat_messages', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.chat_messages (
        id                  UNIQUEIDENTIFIER NOT NULL PRIMARY KEY,
        room_id             UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.chat_rooms(id) ON DELETE CASCADE,
        sender_id           UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.users(id),
        message_type        NVARCHAR(20)     NOT NULL DEFAULT N'TEXT', -- TEXT | STICKER | IMAGE | FILE | SYSTEM
        content             NVARCHAR(MAX)    NOT NULL,
        media_url           NVARCHAR(500)    NULL,
        file_name           NVARCHAR(255)    NULL,
        file_size_bytes     BIGINT           NULL,
        reply_to_message_id UNIQUEIDENTIFIER NULL,
        is_recalled         BIT              NOT NULL DEFAULT 0,
        is_pinned           BIT              NOT NULL DEFAULT 0,
        created_at          DATETIME2(3)     NOT NULL DEFAULT SYSUTCDATETIME()
    );
    CREATE INDEX IX_chat_messages_room_time ON dbo.chat_messages(room_id, created_at ASC);
END
GO

IF OBJECT_ID(N'dbo.chat_message_reactions', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.chat_message_reactions (
        message_id UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.chat_messages(id) ON DELETE CASCADE,
        user_id    UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.users(id),
        emoji      NVARCHAR(16)     NOT NULL,
        created_at DATETIME2(3)     NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT PK_chat_message_reactions PRIMARY KEY (message_id, user_id)
    );
END
GO

IF OBJECT_ID(N'dbo.user_blocks', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.user_blocks (
        blocker_id UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.users(id),
        blocked_id UNIQUEIDENTIFIER NOT NULL REFERENCES dbo.users(id),
        created_at DATETIME2(3)     NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT PK_user_blocks PRIMARY KEY (blocker_id, blocked_id)
    );
END
GO

-- ==================== 2. LÀM MỚI DỮ LIỆU MẪU SỰ KIỆN ĐẦY ĐỦ ====================
-- Giữ event_5 (ENDED) trong quá khứ -> CHỈ lưu DB, ẩn khỏi UI.
-- Đẩy các sự kiện đang mở / sắp tới / đang diễn ra / đã tham gia sang mốc thời gian hiện tại.

DECLARE @now DATETIME2(3) = SYSUTCDATETIME();
DECLARE @uAttendee  UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000001';
DECLARE @uOrganizer UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000002';
DECLARE @u1         UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000101';
DECLARE @u2         UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000102';
DECLARE @u3         UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000103';

DECLARE @catTech    UNIQUEIDENTIFIER = '20000000-0000-7000-8000-000000000001';
DECLARE @catCareer  UNIQUEIDENTIFIER = '20000000-0000-7000-8000-000000000008';

DECLARE @ev1 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000001';
DECLARE @ev2 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000002';
DECLARE @ev3 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000003';
DECLARE @ev4 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000004';
DECLARE @ev5 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000005';
DECLARE @ev6 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000006';
DECLARE @ev7 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000007';
DECLARE @ev8 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000008';
DECLARE @ev9 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000009';
DECLARE @ev10 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000010';

-- Sự kiện đang diễn ra (user_demo_attendee đã check-in ATTENDED)
UPDATE dbo.events
SET status = N'ONGOING',
    start_time = DATEADD(HOUR, -2, @now),
    end_time   = DATEADD(HOUR, 10, @now),
    is_featured = 1,
    updated_at = @now
WHERE id = @ev2;

-- Sự kiện sắp tới đang mở (user_demo_attendee đã đăng ký REGISTERED -> Sắp tham gia)
UPDATE dbo.events
SET status = N'PUBLISHED',
    start_time = DATEADD(DAY, 3, @now),
    end_time   = DATEADD(HOUR, 8, DATEADD(DAY, 3, @now)),
    is_featured = 1,
    updated_at = @now
WHERE id = @ev1;

-- Sự kiện trực tuyến sắp tới đang mở
UPDATE dbo.events
SET status = N'PUBLISHED',
    start_time = DATEADD(DAY, 5, @now),
    end_time   = DATEADD(HOUR, 4, DATEADD(DAY, 5, @now)),
    is_featured = 1,
    updated_at = @now
WHERE id = @ev3;

-- Sự kiện sắp tới đã đóng đăng ký (test Waitlist)
UPDATE dbo.events
SET status = N'REGISTRATION_CLOSED',
    start_time = DATEADD(DAY, 7, @now),
    end_time   = DATEADD(HOUR, 6, DATEADD(DAY, 7, @now)),
    is_featured = 0,
    updated_at = @now
WHERE id = @ev4;

-- Sự kiện sắp tới đang mở (Workshop CV)
UPDATE dbo.events
SET status = N'PUBLISHED',
    start_time = DATEADD(DAY, 9, @now),
    end_time   = DATEADD(HOUR, 4, DATEADD(DAY, 9, @now)),
    is_featured = 0,
    updated_at = @now
WHERE id = @ev8;

-- Sự kiện bị hủy (vẫn giữ mốc tương lai để hiển thị ở tab "Đã hủy" của user)
UPDATE dbo.events
SET status = N'CANCELLED',
    start_time = DATEADD(DAY, 11, @now),
    end_time   = DATEADD(DAY, 12, @now),
    updated_at = @now
WHERE id = @ev6;

-- Sự kiện bản nháp cho BTC
UPDATE dbo.events
SET status = N'DRAFT',
    start_time = DATEADD(DAY, 20, @now),
    end_time   = DATEADD(DAY, 21, @now),
    updated_at = @now
WHERE id = @ev7;

-- Sự kiện đã kết thúc -> GIỮ NGUYÊN TRONG DB, ẨN KHỎI UI
UPDATE dbo.events
SET status = N'ENDED',
    start_time = DATEADD(DAY, -15, @now),
    end_time   = DATEADD(DAY, -14, @now),
    updated_at = @now
WHERE id = @ev5;

-- Cập nhật thời gian các phiên của event_1 & event_2 khớp ngày mới
UPDATE dbo.event_sessions SET start_time = DATEADD(DAY, 3, @now), end_time = DATEADD(MINUTE, 90, DATEADD(DAY, 3, @now)) WHERE legacy_code = N's1_1';
UPDATE dbo.event_sessions SET start_time = DATEADD(MINUTE, 105, DATEADD(DAY, 3, @now)), end_time = DATEADD(HOUR, 3, DATEADD(DAY, 3, @now)) WHERE legacy_code = N's1_2';
UPDATE dbo.event_sessions SET start_time = DATEADD(HOUR, -2, @now), end_time = DATEADD(HOUR, -1, @now) WHERE legacy_code = N's2_1';
UPDATE dbo.event_sessions SET start_time = DATEADD(MINUTE, -30, @now), end_time = DATEADD(HOUR, 1, @now) WHERE legacy_code = N's2_2';
UPDATE dbo.event_sessions SET start_time = DATEADD(HOUR, 2, @now), end_time = DATEADD(HOUR, 4, @now) WHERE legacy_code = N's2_3';
UPDATE dbo.event_sessions SET start_time = DATEADD(HOUR, 5, @now), end_time = DATEADD(HOUR, 8, @now) WHERE legacy_code = N's2_4';

-- Thêm sự kiện mẫu #9: Đang diễn ra & Đang mở đăng ký trực tiếp
IF NOT EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev9)
BEGIN
    INSERT INTO dbo.events (id, legacy_code, category_id, organizer_id, organizer_display_name, title, description, cover_url, location, is_online, start_time, end_time, capacity, registered_count, ticket_price, status, is_featured, requirements)
    VALUES (
        @ev9, N'event_9', @catCareer, @uOrganizer, N'Hiệp hội Công nghệ Thông tin Miền Trung',
        N'Ngày hội Việc làm & Kết nối Doanh nghiệp IT 2026',
        N'Sự kiện đang diễn ra với hơn 40 gian hàng tuyển dụng trực tiếp từ các tập đoàn công nghệ hàng đầu, phỏng vấn nhanh tại chỗ và chia sẻ lộ trình sự nghiệp.',
        N'https://images.unsplash.com/photo-1515187029135-18ee286d815b?w=1200&q=80',
        N'Cung Thể thao Tiên Sơn, Hải Châu, Đà Nẵng', 0,
        DATEADD(HOUR, -1, @now), DATEADD(HOUR, 9, @now), 400, 0, 0.00, N'ONGOING', 1,
        N'Mang theo CV bản mềm hoặc bản in và mở sẵn mã QR vé trên ứng dụng Smart Event Hub.'
    );
    INSERT INTO dbo.event_utilities (event_id, enable_map, enable_quests, enable_ai, enable_capsule, enable_journey, enable_secret_mission, enable_waitlist)
    VALUES (@ev9, 1, 1, 1, 1, 1, 1, 1);

    INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
    ('33333333-3333-7333-8333-000000000901', N's9_1', @ev9, N'Khai mạc & Giới thiệu 40 Doanh nghiệp đối tác', N'Ông Trần Quốc Bảo', N'Sân khấu Chính', DATEADD(HOUR, -1, @now), DATEADD(HOUR, 1, @now), 1, 1),
    ('33333333-3333-7333-8333-000000000902', N's9_2', @ev9, N'Phỏng vấn nhanh 1-1 & Review CV trực tiếp', N'Đội ngũ Tech Recruiter', N'Khu Gian hàng A1-A20', DATEADD(HOUR, 1, @now), DATEADD(HOUR, 6, @now), 0, 2);

    INSERT INTO dbo.map_markers (id, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
    ('77777777-7777-7777-8777-000000000901', @ev9, N'Sân khấu Chính', N'STAGE', 0.50, 0.22, N'Đang diễn ra: Tọa đàm tuyển dụng IT'),
    ('77777777-7777-7777-8777-000000000902', @ev9, N'Khu Gian hàng Doanh nghiệp', N'BOOTH', 0.76, 0.48, N'40 doanh nghiệp nhận CV trực tiếp'),
    ('77777777-7777-7777-8777-000000000903', @ev9, N'Quầy Check-in & Hỗ trợ', N'SUPPORT', 0.50, 0.78, N'Quét QR vé & phát bản đồ gian hàng');
END

-- Thêm sự kiện mẫu #10: Sắp tới & Đang mở đăng ký (Mobile & Flutter)
IF NOT EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev10)
BEGIN
    INSERT INTO dbo.events (id, legacy_code, category_id, organizer_id, organizer_display_name, title, description, cover_url, location, is_online, start_time, end_time, capacity, registered_count, ticket_price, status, is_featured, requirements)
    VALUES (
        @ev10, N'event_10', @catTech, @uOrganizer, N'Vietnam Mobile Developers Community',
        N'Vietnam Mobile & Kotlin Multiplatform Summit 2026',
        N'Hội nghị chuyên sâu về phát triển ứng dụng Android hiện đại, Kotlin Multiplatform, Jetpack Compose, tối ưu hiệu năng 60fps và bảo mật di động.',
        N'https://images.unsplash.com/photo-1540575467063-178a50c2df87?w=1200&q=80',
        N'Trung tâm Hội nghị Ariyana, Đà Nẵng', 0,
        DATEADD(DAY, 12, @now), DATEADD(HOUR, 7, DATEADD(DAY, 12, @now)), 200, 0, 0.00, N'PUBLISHED', 1,
        N'Miễn phí tham dự cho sinh viên và kỹ sư lập trình di động. Đăng ký trước để giữ chỗ.'
    );
    INSERT INTO dbo.event_utilities (event_id, enable_map, enable_quests, enable_ai, enable_capsule, enable_journey, enable_secret_mission, enable_waitlist)
    VALUES (@ev10, 1, 1, 1, 1, 1, 1, 1);

    INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
    ('33333333-3333-7333-8333-000000001001', N's10_1', @ev10, N'Keynote: Tương lai Android & Kotlin Multiplatform', N'TS. Nguyễn Minh Hoàng', N'Grand Ballroom', DATEADD(DAY, 12, @now), DATEADD(HOUR, 2, DATEADD(DAY, 12, @now)), 1, 1),
    ('33333333-3333-7333-8333-000000001002', N's10_2', @ev10, N'Workshop: Bảo mật Keystore & Tối ưu 60fps trên Mobile', N'KS. Phạm Gia Huy', N'Phòng Lab B1', DATEADD(HOUR, 3, DATEADD(DAY, 12, @now)), DATEADD(HOUR, 5, DATEADD(DAY, 12, @now)), 0, 2);
END

-- Đăng ký mẫu thêm cho user_demo_attendee ở sự kiện đang diễn ra event_9 (đang tham gia)
IF EXISTS (SELECT 1 FROM dbo.users WHERE id = @uAttendee)
   AND NOT EXISTS (SELECT 1 FROM dbo.registrations WHERE user_id = @uAttendee AND event_id = @ev9 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.registrations (id, legacy_code, event_id, user_id, status, ticket_code, qr_token, registered_at)
    VALUES ('44444444-4444-7444-8444-000000000009', N'reg_demo_9', @ev9, @uAttendee, N'REGISTERED', N'SEH-2026-JOB999', N'qr_sig_demo_event9_attendee_v1_valid', DATEADD(DAY, -1, @now));
END

-- Đồng bộ lại registered_count thực tế từ dbo.registrations
UPDATE e
SET e.registered_count = ISNULL(r.real_count, 0),
    e.updated_at = @now
FROM dbo.events e
LEFT JOIN (
    SELECT event_id, COUNT(*) AS real_count
    FROM dbo.registrations
    WHERE deleted_at IS NULL
      AND status <> N'CANCELLED'
    GROUP BY event_id
) r ON r.event_id = e.id;

-- ==================== 3. KẾT NỐI MẪU & PHÒNG CHAT 1-1 / NHÓM ====================
IF EXISTS (SELECT 1 FROM dbo.users WHERE id = @uAttendee)
   AND EXISTS (SELECT 1 FROM dbo.users WHERE id = @u1)
   AND EXISTS (SELECT 1 FROM dbo.users WHERE id = @u2)
BEGIN
    -- Đảm bảo user_demo_attendee đã kết nối ACCEPTED với u_1 và u_2
    IF NOT EXISTS (
        SELECT 1 FROM dbo.connection_invitations
        WHERE event_id = @ev2 AND ((sender_id = @uAttendee AND receiver_id = @u1) OR (sender_id = @u1 AND receiver_id = @uAttendee))
    )
    BEGIN
        INSERT INTO dbo.connection_invitations (id, event_id, sender_id, receiver_id, status, created_at, responded_at)
        VALUES ('91111111-1111-7111-8111-000000000001', @ev2, @u1, @uAttendee, N'ACCEPTED', DATEADD(HOUR, -6, @now), DATEADD(HOUR, -5, @now));
    END
    ELSE
    BEGIN
        UPDATE dbo.connection_invitations SET status = N'ACCEPTED', responded_at = COALESCE(responded_at, @now)
        WHERE event_id = @ev2 AND ((sender_id = @uAttendee AND receiver_id = @u1) OR (sender_id = @u1 AND receiver_id = @uAttendee));
    END

    IF NOT EXISTS (
        SELECT 1 FROM dbo.connection_invitations
        WHERE event_id = @ev2 AND ((sender_id = @uAttendee AND receiver_id = @u2) OR (sender_id = @u2 AND receiver_id = @uAttendee))
    )
    BEGIN
        INSERT INTO dbo.connection_invitations (id, event_id, sender_id, receiver_id, status, created_at, responded_at)
        VALUES ('91111111-1111-7111-8111-000000000002', @ev2, @uAttendee, @u2, N'ACCEPTED', DATEADD(HOUR, -4, @now), DATEADD(HOUR, -3, @now));
    END

    -- Phòng chat 1-1 mẫu giữa user_demo_attendee và u_1 (Lê Minh Ngọc)
    DECLARE @roomDirect UNIQUEIDENTIFIER = '92222222-2222-7222-8222-000000000001';
    DECLARE @pairKey NVARCHAR(100) = LOWER(CONVERT(NVARCHAR(36), @uAttendee)) + N'_' + LOWER(CONVERT(NVARCHAR(36), @u1));
    IF NOT EXISTS (SELECT 1 FROM dbo.chat_rooms WHERE id = @roomDirect OR direct_pair_key = @pairKey)
    BEGIN
        INSERT INTO dbo.chat_rooms (id, room_type, name, direct_pair_key, created_by, last_message_preview, last_message_at, created_at, updated_at)
        VALUES (@roomDirect, N'DIRECT', NULL, @pairKey, @u1, N'Chào bạn! Hẹn gặp bạn ở hội thảo AI & Android chiều nay nhé!', DATEADD(MINUTE, -18, @now), DATEADD(HOUR, -2, @now), DATEADD(MINUTE, -18, @now));

        INSERT INTO dbo.chat_room_members (room_id, user_id, role, last_read_at, joined_at) VALUES
        (@roomDirect, @uAttendee, N'MEMBER', DATEADD(HOUR, -1, @now), DATEADD(HOUR, -2, @now)),
        (@roomDirect, @u1, N'OWNER', DATEADD(MINUTE, -18, @now), DATEADD(HOUR, -2, @now));

        INSERT INTO dbo.chat_messages (id, room_id, sender_id, message_type, content, created_at) VALUES
        ('93333333-3333-7333-8333-000000000001', @roomDirect, @u1, N'TEXT', N'Xin chào! Mình thấy tụi mình cùng quan tâm Android & AI/ML nè.', DATEADD(MINUTE, -35, @now)),
        ('93333333-3333-7333-8333-000000000002', @roomDirect, @uAttendee, N'TEXT', N'Chào Ngọc! Rất vui được kết nối với bạn trên Smart Event Hub.', DATEADD(MINUTE, -25, @now)),
        ('93333333-3333-7333-8333-000000000003', @roomDirect, @u1, N'TEXT', N'Chào bạn! Hẹn gặp bạn ở hội thảo AI & Android chiều nay nhé!', DATEADD(MINUTE, -18, @now));
    END

    -- Nhóm chat mẫu: Nhóm AI & Mobile Tech Summit
    DECLARE @roomGroup UNIQUEIDENTIFIER = '92222222-2222-7222-8222-000000000002';
    IF NOT EXISTS (SELECT 1 FROM dbo.chat_rooms WHERE id = @roomGroup)
    BEGIN
        INSERT INTO dbo.chat_rooms (id, room_type, name, direct_pair_key, created_by, pinned_message_id, last_message_preview, last_message_at, created_at, updated_at)
        VALUES (@roomGroup, N'GROUP', N'Nhóm AI & Mobile Tech Summit', NULL, @uAttendee, '93333333-3333-7333-8333-000000000101', N'Mọi người nhớ mang laptop tới phòng Demo Lab lúc 14:00 nhé!', DATEADD(MINUTE, -10, @now), DATEADD(HOUR, -3, @now), DATEADD(MINUTE, -10, @now));

        INSERT INTO dbo.chat_room_members (room_id, user_id, role, last_read_at, joined_at) VALUES
        (@roomGroup, @uAttendee, N'OWNER', DATEADD(MINUTE, -15, @now), DATEADD(HOUR, -3, @now)),
        (@roomGroup, @u1, N'MEMBER', DATEADD(MINUTE, -12, @now), DATEADD(HOUR, -3, @now)),
        (@roomGroup, @u2, N'MEMBER', DATEADD(MINUTE, -10, @now), DATEADD(HOUR, -3, @now));

        INSERT INTO dbo.chat_messages (id, room_id, sender_id, message_type, content, is_pinned, created_at) VALUES
        ('93333333-3333-7333-8333-000000000101', @roomGroup, @uAttendee, N'TEXT', N'Chào mừng cả nhóm! Chúng ta cùng trao đổi lịch trình và lập team Hackathon ở đây nhé.', 1, DATEADD(HOUR, -2, @now)),
        ('93333333-3333-7333-8333-000000000102', @roomGroup, @u2, N'TEXT', N'Mọi người nhớ mang laptop tới phòng Demo Lab lúc 14:00 nhé!', 0, DATEADD(MINUTE, -10, @now));

        INSERT INTO dbo.chat_message_reactions (message_id, user_id, emoji) VALUES
        ('93333333-3333-7333-8333-000000000101', @u1, N'❤️'),
        ('93333333-3333-7333-8333-000000000101', @u2, N'👍');
    END
END
GO
