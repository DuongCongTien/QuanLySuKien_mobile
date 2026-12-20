-- ============================================================================
-- V12__seed_dec21_2026_events.sql
-- Thêm 3 sự kiện đầy đủ (Diễn giả, Lịch trình, Bản đồ 2D, FAQ, Tiện ích)
-- cho ngày 21/12/2026 bắt đầu lúc 07:00, 09:00 và 10:00 sáng (GMT+7 / UTC+7).
-- Quy đổi sang UTC lưu trong SQL Server:
--   07:00 GMT+7 = 2026-12-21 00:00:00 UTC
--   09:00 GMT+7 = 2026-12-21 02:00:00 UTC
--   10:00 GMT+7 = 2026-12-21 03:00:00 UTC
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

DECLARE @uOrganizer UNIQUEIDENTIFIER = (
    SELECT TOP 1 id FROM dbo.users
    WHERE email IN (N'organizer@group7.vn', N'organizer@group29.vn') AND deleted_at IS NULL
    ORDER BY created_at ASC
);
IF @uOrganizer IS NULL
    SET @uOrganizer = '11111111-1111-7111-8111-000000000002';

DECLARE @catTech    UNIQUEIDENTIFIER = '20000000-0000-7000-8000-000000000001';
DECLARE @catAi      UNIQUEIDENTIFIER = '20000000-0000-7000-8000-000000000002';
DECLARE @catStartup UNIQUEIDENTIFIER = '20000000-0000-7000-8000-000000000006';

DECLARE @ev11 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000011';
DECLARE @ev12 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000012';
DECLARE @ev13 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000013';

-- ==================== SỰ KIỆN 11: 07:00 - 11:00 NGÀY 21/12/2026 ====================
IF NOT EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev11)
BEGIN
    INSERT INTO dbo.events (
        id, legacy_code, category_id, organizer_id, organizer_display_name,
        title, description, cover_url, location, is_online,
        start_time, end_time, capacity, registered_count, ticket_price,
        status, is_featured, requirements
    )
    VALUES (
        @ev11, N'event_11', @catTech, @uOrganizer, N'Khoa Công nghệ Số – ĐH Sư phạm Kỹ thuật Đà Nẵng',
        N'Tech Morning Coffee & Android Kotlin Architecture 2026',
        N'Buổi giao lưu công nghệ buổi sáng dành cho sinh viên và lập trình viên di động: chia sẻ kiến trúc MVVM chuẩn, tích hợp CameraX + ML Kit quét QR thời gian thực và bảo mật ứng dụng Android.',
        N'https://images.unsplash.com/photo-1517245386807-bb43f82c33c4?w=1200&q=80',
        N'Hội trường Khu A – 48 Cao Thắng, Hải Châu, Đà Nẵng', 0,
        CAST('2026-12-21T00:00:00.000' AS DATETIME2(3)),
        CAST('2026-12-21T04:00:00.000' AS DATETIME2(3)),
        120, 0, 0.00, N'PUBLISHED', 1,
        N'Có mặt từ 06:45 để check-in vé QR và nhận cà phê sáng miễn phí tại sảnh Khu A.'
    );

    INSERT INTO dbo.event_utilities (event_id, enable_map, enable_quests, enable_ai, enable_capsule, enable_journey, enable_secret_mission, enable_waitlist)
    VALUES (@ev11, 1, 1, 1, 1, 1, 1, 1);

    INSERT INTO dbo.speakers (id, full_name, title_org, bio) VALUES
    ('55555555-5555-7555-8555-000000001101', N'ThS. Nguyễn Minh Tuấn', N'Mobile Tech Lead – FPT Software', N'Hơn 10 năm kinh nghiệm xây dựng ứng dụng Android quy mô triệu người dùng.'),
    ('55555555-5555-7555-8555-000000001102', N'KS. Lê Hoàng Phúc', N'Senior Android Architect', N'Chuyên gia tối ưu hiệu năng 60fps, CameraX và bảo mật Android Keystore.');

    INSERT INTO dbo.event_speakers (event_id, speaker_id, speaker_role, sort_order) VALUES
    (@ev11, '55555555-5555-7555-8555-000000001101', N'Diễn giả chính', 1),
    (@ev11, '55555555-5555-7555-8555-000000001102', N'Khách mời chuyên môn', 2);

    INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
    ('33333333-3333-7333-8333-000000001101', N's11_1', @ev11, N'Check-in QR & Giao lưu Cà phê Công nghệ buổi sáng', N'ThS. Nguyễn Minh Tuấn', N'Sảnh Hội trường A', CAST('2026-12-21T00:00:00.000' AS DATETIME2(3)), CAST('2026-12-21T01:00:00.000' AS DATETIME2(3)), 1, 1),
    ('33333333-3333-7333-8333-000000001102', N's11_2', @ev11, N'Thực hành Kiến trúc MVVM, CameraX & Bảo mật Android', N'KS. Lê Hoàng Phúc', N'Hội trường Khu A', CAST('2026-12-21T01:15:00.000' AS DATETIME2(3)), CAST('2026-12-21T04:00:00.000' AS DATETIME2(3)), 1, 2);

    INSERT INTO dbo.map_markers (id, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
    ('77777777-7777-7777-8777-000000001101', @ev11, N'Sân khấu Hội trường A', N'STAGE', 0.50, 0.22, N'Chia sẻ Android Kotlin Architecture 2026'),
    ('77777777-7777-7777-8777-000000001102', @ev11, N'Khu Cà phê & Điểm tâm sáng', N'FOOD', 0.20, 0.58, N'Phục vụ cà phê & bánh sáng miễn phí'),
    ('77777777-7777-7777-8777-000000001103', @ev11, N'Bàn Check-in QR & Hỗ trợ', N'SUPPORT', 0.50, 0.80, N'Quét vé QR & phát thẻ tên'),
    ('77777777-7777-7777-8777-000000001104', @ev11, N'Lối thoát hiểm Khu A', N'EXIT', 0.86, 0.86, N'Cửa ra hướng đường Cao Thắng');

    INSERT INTO dbo.ai_quick_suggestions (legacy_code, event_id, category, question_text, answer_text, source_reference, sort_order) VALUES
    (N'faq_ev11_1', @ev11, N'Thời gian & Check-in', N'Sự kiện Tech Morning Coffee bắt đầu mấy giờ?', N'Sự kiện bắt đầu lúc 07:00 sáng ngày 21/12/2026 (mở cửa check-in từ 06:45) và kết thúc lúc 11:00 tại Hội trường Khu A.', N'Lịch trình Tech Morning Coffee 21/12/2026', 1),
    (N'faq_ev11_2', @ev11, N'Tiện ích', N'Tham gia sự kiện có cần mang laptop không?', N'Khuyến khích mang laptop cài sẵn Android Studio để thực hành trực tiếp phần CameraX và bảo mật TokenStore.', N'Hướng dẫn tham dự sự kiện 11', 2);
END
GO

-- ==================== SỰ KIỆN 12: 09:00 - 15:00 NGÀY 21/12/2026 ====================
DECLARE @uOrganizer2 UNIQUEIDENTIFIER = (
    SELECT TOP 1 id FROM dbo.users
    WHERE email IN (N'organizer@group7.vn', N'organizer@group29.vn') AND deleted_at IS NULL
    ORDER BY created_at ASC
);
IF @uOrganizer2 IS NULL
    SET @uOrganizer2 = '11111111-1111-7111-8111-000000000002';

DECLARE @catAi2 UNIQUEIDENTIFIER = '20000000-0000-7000-8000-000000000002';
DECLARE @ev12   UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000012';

IF NOT EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev12)
BEGIN
    INSERT INTO dbo.events (
        id, legacy_code, category_id, organizer_id, organizer_display_name,
        title, description, cover_url, location, is_online,
        start_time, end_time, capacity, registered_count, ticket_price,
        status, is_featured, requirements
    )
    VALUES (
        @ev12, N'event_12', @catAi2, @uOrganizer2, N'Cộng đồng AI & Chuyển đổi Số Đà Nẵng',
        N'Diễn đàn Trí tuệ Nhân tạo & Chuyển đổi Số Đà Nẵng 2026',
        N'Diễn đàn quy tụ các chuyên gia AI, doanh nghiệp công nghệ và sinh viên nghiên cứu về ứng dụng Gemini LLM, Edge AI trên thiết bị di động và tự động hóa quy trình chuyển đổi số.',
        N'https://images.unsplash.com/photo-1505373877841-8d25f7d46678?w=1200&q=80',
        N'Trung tâm Hội nghị Quốc tế Ariyana, 107 Võ Nguyên Giáp, Đà Nẵng', 0,
        CAST('2026-12-21T02:00:00.000' AS DATETIME2(3)),
        CAST('2026-12-21T08:00:00.000' AS DATETIME2(3)),
        250, 0, 0.00, N'PUBLISHED', 1,
        N'Đăng ký vé điện tử trên ứng dụng Smart Event Hub trước 08:30 ngày 21/12/2026 để nhận chỗ ngồi khu vực trung tâm.'
    );

    INSERT INTO dbo.event_utilities (event_id, enable_map, enable_quests, enable_ai, enable_capsule, enable_journey, enable_secret_mission, enable_waitlist)
    VALUES (@ev12, 1, 1, 1, 1, 1, 1, 1);

    INSERT INTO dbo.speakers (id, full_name, title_org, bio) VALUES
    ('55555555-5555-7555-8555-000000001201', N'TS. Trần Bảo Long', N'Viện Nghiên cứu AI Quốc gia', N'Chuyên gia nghiên cứu Mô hình Ngôn ngữ Lớn (LLM) và hệ thống đa tác tử.'),
    ('55555555-5555-7555-8555-000000001202', N'Bà Phạm Thu Hà', N'Giám đốc Sản phẩm GenAI – VietCloud', N'Dẫn dắt các dự án chuyển đổi số ứng dụng AI cho hơn 50 doanh nghiệp Việt Nam.');

    INSERT INTO dbo.event_speakers (event_id, speaker_id, speaker_role, sort_order) VALUES
    (@ev12, '55555555-5555-7555-8555-000000001201', N'Diễn giả Keynote', 1),
    (@ev12, '55555555-5555-7555-8555-000000001202', N'Diễn giả tọa đàm', 2);

    INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
    ('33333333-3333-7333-8333-000000001201', N's12_1', @ev12, N'Keynote: Ứng dụng LLM & Edge AI trong Doanh nghiệp 2026', N'TS. Trần Bảo Long', N'Grand Ballroom', CAST('2026-12-21T02:00:00.000' AS DATETIME2(3)), CAST('2026-12-21T04:00:00.000' AS DATETIME2(3)), 1, 1),
    ('33333333-3333-7333-8333-000000001202', N's12_2', @ev12, N'Triển lãm Giải pháp AI & Tọa đàm Hỏi đáp cùng Chuyên gia', N'Bà Phạm Thu Hà', N'Phòng Hội thảo AI Lab', CAST('2026-12-21T06:00:00.000' AS DATETIME2(3)), CAST('2026-12-21T08:00:00.000' AS DATETIME2(3)), 0, 2);

    INSERT INTO dbo.map_markers (id, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
    ('77777777-7777-7777-8777-000000001201', @ev12, N'Grand Ballroom (Sân khấu chính)', N'STAGE', 0.50, 0.20, N'Keynote AI & Chuyển đổi số lúc 09:00'),
    ('77777777-7777-7777-8777-000000001202', @ev12, N'Phòng Hội thảo AI Lab', N'ROOM', 0.24, 0.48, N'Tọa đàm thực chiến GenAI buổi chiều'),
    ('77777777-7777-7777-8777-000000001203', @ev12, N'Khu Gian hàng Demo AI', N'BOOTH', 0.76, 0.48, N'Trải nghiệm 15 sản phẩm AI trực tiếp'),
    ('77777777-7777-7777-8777-000000001204', @ev12, N'Quầy Lễ tân & Check-in QR', N'SUPPORT', 0.50, 0.80, N'Hỗ trợ check-in và phát tài liệu');

    INSERT INTO dbo.ai_quick_suggestions (legacy_code, event_id, category, question_text, answer_text, source_reference, sort_order) VALUES
    (N'faq_ev12_1', @ev12, N'Lịch trình', N'Diễn đàn AI ngày 21/12 diễn ra vào khung giờ nào?', N'Chương trình khai mạc lúc 09:00 sáng và kéo dài đến 15:00 chiều ngày 21/12/2026 tại Trung tâm Hội nghị Ariyana.', N'Lịch trình Diễn đàn AI 21/12/2026', 1),
    (N'faq_ev12_2', @ev12, N'Chứng nhận', N'Tham dự Diễn đàn có được cấp chứng nhận số không?', N'Có. Sau khi check-in QR thành công tại cổng, chứng nhận tham dự số sẽ tự động lưu trong mục Event Memory.', N'Quy chế cấp chứng nhận Diễn đàn AI', 2);
END
GO

-- ==================== SỰ KIỆN 13: 10:00 - 17:00 NGÀY 21/12/2026 ====================
DECLARE @uOrganizer3 UNIQUEIDENTIFIER = (
    SELECT TOP 1 id FROM dbo.users
    WHERE email IN (N'organizer@group7.vn', N'organizer@group29.vn') AND deleted_at IS NULL
    ORDER BY created_at ASC
);
IF @uOrganizer3 IS NULL
    SET @uOrganizer3 = '11111111-1111-7111-8111-000000000002';

DECLARE @catStartup3 UNIQUEIDENTIFIER = '20000000-0000-7000-8000-000000000006';
DECLARE @ev13        UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000013';

IF NOT EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev13)
BEGIN
    INSERT INTO dbo.events (
        id, legacy_code, category_id, organizer_id, organizer_display_name,
        title, description, cover_url, location, is_online,
        start_time, end_time, capacity, registered_count, ticket_price,
        status, is_featured, requirements
    )
    VALUES (
        @ev13, N'event_13', @catStartup3, @uOrganizer3, N'Trung tâm Hỗ trợ Khởi nghiệp Đổi mới Sáng tạo Đà Nẵng',
        N'Ngày hội Khởi nghiệp Sáng tạo & Gọi vốn Sinh viên Miền Trung 2026',
        N'Sân chơi kết nối Top 10 đội thi khởi nghiệp sinh viên xuất sắc nhất Miền Trung trình bày gọi vốn trực tiếp trước các quỹ đầu tư thiên thần, kèm phiên cố vấn 1-1 và trao giải thưởng.',
        N'https://images.unsplash.com/photo-1552664730-d307ca884978?w=1200&q=80',
        N'Không gian Đổi mới Sáng tạo TP. Đà Nẵng, 02 Quang Trung, Đà Nẵng', 0,
        CAST('2026-12-21T03:00:00.000' AS DATETIME2(3)),
        CAST('2026-12-21T10:00:00.000' AS DATETIME2(3)),
        180, 0, 0.00, N'PUBLISHED', 1,
        N'Mở cửa miễn phí cho sinh viên, nhà sáng lập trẻ và khách mời quan tâm hệ sinh thái khởi nghiệp.'
    );

    INSERT INTO dbo.event_utilities (event_id, enable_map, enable_quests, enable_ai, enable_capsule, enable_journey, enable_secret_mission, enable_waitlist)
    VALUES (@ev13, 1, 1, 1, 1, 1, 1, 1);

    INSERT INTO dbo.speakers (id, full_name, title_org, bio) VALUES
    ('55555555-5555-7555-8555-000000001301', N'Ông Đặng Quốc Việt', N'Giám đốc Đầu tư – NextGen Ventures', N'Nhà đầu tư hạt giống cho hơn 25 startup công nghệ tại Đông Nam Á.'),
    ('55555555-5555-7555-8555-000000001302', N'ThS. Võ Thị Thanh Thảo', N'Cố vấn Khởi nghiệp Quốc gia', N'Chuyên gia huấn luyện mô hình kinh doanh Lean Startup và kỹ năng Pitching.');

    INSERT INTO dbo.event_speakers (event_id, speaker_id, speaker_role, sort_order) VALUES
    (@ev13, '55555555-5555-7555-8555-000000001301', N'Trưởng Ban Giám khảo', 1),
    (@ev13, '55555555-5555-7555-8555-000000001302', N'Diễn giả & Cố vấn', 2);

    INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
    ('33333333-3333-7333-8333-000000001301', N's13_1', @ev13, N'Chung kết Pitching Top 10 Dự án Khởi nghiệp Sinh viên', N'Ông Đặng Quốc Việt', N'Sân khấu Pitching Tầng 2', CAST('2026-12-21T03:00:00.000' AS DATETIME2(3)), CAST('2026-12-21T05:00:00.000' AS DATETIME2(3)), 1, 1),
    ('33333333-3333-7333-8333-000000001302', N's13_2', @ev13, N'Kết nối Nhà đầu tư 1-1, Mentor Clinic & Lễ Trao giải', N'ThS. Võ Thị Thanh Thảo', N'Khu Networking Tầng 3', CAST('2026-12-21T07:00:00.000' AS DATETIME2(3)), CAST('2026-12-21T10:00:00.000' AS DATETIME2(3)), 0, 2);

    INSERT INTO dbo.map_markers (id, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
    ('77777777-7777-7777-8777-000000001301', @ev13, N'Sân khấu Pitching', N'STAGE', 0.50, 0.22, N'Top 10 Startup gọi vốn từ 10:00'),
    ('77777777-7777-7777-8777-000000001302', @ev13, N'Khu Kết nối Nhà đầu tư 1-1', N'ROOM', 0.74, 0.50, N'Tư vấn & kết nối quỹ đầu tư'),
    ('77777777-7777-7777-8777-000000001303', @ev13, N'Quầy Tea-break & Cà phê', N'FOOD', 0.22, 0.62, N'Phục vụ đồ uống miễn phí'),
    ('77777777-7777-7777-8777-000000001304', @ev13, N'Bàn Lễ tân & Quét mã QR', N'SUPPORT', 0.50, 0.80, N'Check-in vé QR & hướng dẫn');

    INSERT INTO dbo.ai_quick_suggestions (legacy_code, event_id, category, question_text, answer_text, source_reference, sort_order) VALUES
    (N'faq_ev13_1', @ev13, N'Thời gian', N'Ngày hội Khởi nghiệp ngày 21/12 bắt đầu lúc mấy giờ?', N'Chương trình bắt đầu lúc 10:00 sáng và kết thúc lúc 17:00 chiều ngày 21/12/2026 tại 02 Quang Trung, Đà Nẵng.', N'Lịch trình Ngày hội Khởi nghiệp 21/12', 1),
    (N'faq_ev13_2', @ev13, N'Quyền lợi', N'Khán giả tham dự có thể bình chọn và kết nối với các đội thi không?', N'Có, bạn có thể sử dụng tính năng Smart Match và Nhiệm vụ Quest trên ứng dụng để giao lưu cùng các đội thi và nhà đầu tư.', N'Thể lệ Ngày hội Khởi nghiệp 2026', 2);
END
GO
