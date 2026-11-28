-- ============================================================================
-- V5: Dữ liệu Seed mẫu tiếng Việt (GUID cố định, mọi chuỗi hiển thị dùng N'...')
-- Khớp dữ liệu demo trong MockData.kt của ứng dụng Android Smart Event Hub
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

DECLARE @now DATETIME2(3) = SYSUTCDATETIME();
-- Mật khẩu demo chung cho tài khoản test: Demo@123456
DECLARE @demoPassHash NVARCHAR(255) = N'$2a$10$5hxmNhgYFSjlxM3fpzgtN.oPfqm2dX.5uWU6xkZsqSE18GT9q6oXW';

-- ==================== 1. USERS & PROFILES ====================
DECLARE @uAttendee UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000001';
DECLARE @uOrganizer UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000002';
DECLARE @u1 UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000101';
DECLARE @u2 UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000102';
DECLARE @u3 UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000103';
DECLARE @u4 UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000104';
DECLARE @u5 UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000105';
DECLARE @u6 UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000106';
DECLARE @u7 UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000107';
DECLARE @u8 UNIQUEIDENTIFIER = '11111111-1111-7111-8111-000000000108';

INSERT INTO dbo.users (id, legacy_code, email, password_hash, role, status) VALUES
(@uAttendee,  N'user_demo_attendee',  N'attendee@group29.vn',        @demoPassHash, N'ATTENDEE',  N'ACTIVE'),
(@uOrganizer, N'user_demo_organizer', N'organizer@group29.vn',       @demoPassHash, N'ORGANIZER', N'ACTIVE'),
(@u1,         N'u_1',                 N'ngoc.le@techcorp.vn',        @demoPassHash, N'ATTENDEE',  N'ACTIVE'),
(@u2,         N'u_2',                 N'khang.tran@startup.io',      @demoPassHash, N'ATTENDEE',  N'ACTIVE'),
(@u3,         N'u_3',                 N'nga.pham@edu.vn',            @demoPassHash, N'ATTENDEE',  N'ACTIVE'),
(@u4,         N'u_4',                 N'minh.nguyen@cloud.com',      @demoPassHash, N'ATTENDEE',  N'ACTIVE'),
(@u5,         N'u_5',                 N'oanh.hoang@designhub.vn',    @demoPassHash, N'ATTENDEE',  N'ACTIVE'),
(@u6,         N'u_6',                 N'thang.do@corp.vn',           @demoPassHash, N'ATTENDEE',  N'ACTIVE'),
(@u7,         N'u_7',                 N'truc.bui@hrlink.com',        @demoPassHash, N'ATTENDEE',  N'ACTIVE'),
(@u8,         N'u_8',                 N'huy.vu@student.dut.udn.vn',  @demoPassHash, N'ATTENDEE',  N'ACTIVE');

INSERT INTO dbo.user_profiles (user_id, full_name, company, job_title, bio) VALUES
(@uAttendee,  N'Nguyễn Văn A',            N'Group 29 Tech',          N'Kỹ sư phần mềm Di động', N'Đam mê phát triển ứng dụng Android Kotlin, AI và kiến trúc hệ thống di động.'),
(@uOrganizer, N'Trần Thị B (Ban tổ chức)',N'Hiệp hội Phần mềm ĐN',   N'Trưởng ban Tổ chức',     N'Điều phối các sự kiện công nghệ và đổi mới sáng tạo khu vực miền Trung.'),
(@u1,         N'Lê Bảo Ngọc',             N'Fintech Solutions',      N'Android Lead Developer', N'Đam mê kiến trúc Jetpack Compose, Clean Architecture và Kotlin Multiplatform.'),
(@u2,         N'Trần Đình Khang',         N'DataMind Lab',           N'AI Research Engineer',   N'Nghiên cứu về mô hình ngôn ngữ lớn trên Edge Devices và thị giác máy tính.'),
(@u3,         N'Phạm Thị Quỳnh Nga',      N'EdTech Vietnam',         N'Product Manager',        N'Quản lý sản phẩm ứng dụng học tập cá nhân hóa trải nghiệm bằng AI.'),
(@u4,         N'Nguyễn Hoàng Minh',       N'Viettel IDC',            N'DevOps & Cloud Engineer',N'Chuyên về tự động hóa hạ tầng, CI/CD và kiến trúc microservices Kubernetes.'),
(@u5,         N'Hoàng Kim Oanh',          N'Freelancer Studio',      N'Senior UI/UX Designer',  N'Thiết kế giao diện người dùng theo chuẩn Material 3 cho ứng dụng di động thông minh.'),
(@u6,         N'Đỗ Văn Thắng',            N'FPT Telecom',            N'Data Analyst',           N'Phân tích hành vi người dùng và xây dựng pipeline dữ liệu thời gian thực.'),
(@u7,         N'Bùi Thanh Trúc',          N'HR Link Asia',           N'Technical Recruiter',    N'Tìm kiếm lập trình viên tài năng mảng Mobile & AI tại Đà Nẵng.'),
(@u8,         N'Vũ Gia Huy',              N'ĐH Bách Khoa - ĐHĐN',    N'Sinh viên năm 4 CNTT',   N'Sinh viên đam mê phát triển ứng dụng di động Android.');

INSERT INTO dbo.privacy_settings (user_id, is_profile_searchable, show_email_to_connections, allow_smart_match) VALUES
(@uAttendee, 1, 0, 1), (@uOrganizer, 0, 0, 0),
(@u1, 1, 0, 1), (@u2, 1, 0, 1), (@u3, 1, 0, 1), (@u4, 1, 0, 1),
(@u5, 1, 0, 1), (@u6, 1, 0, 1), (@u7, 1, 0, 1), (@u8, 1, 0, 1);

INSERT INTO dbo.user_interests (user_id, interest_type, interest_name) VALUES
(@uAttendee, N'INTEREST', N'Android'), (@uAttendee, N'INTEREST', N'Kotlin'), (@uAttendee, N'INTEREST', N'AI/ML'),
(@u1, N'INTEREST', N'Android'), (@u1, N'INTEREST', N'Kotlin'), (@u1, N'INTEREST', N'AI/ML'), (@u1, N'SKILL', N'System Design'),
(@u2, N'INTEREST', N'AI/ML'), (@u2, N'INTEREST', N'Edge Computing'), (@u2, N'SKILL', N'PyTorch'),
(@u3, N'INTEREST', N'Product Management'), (@u3, N'INTEREST', N'UX/UI'), (@u3, N'INTEREST', N'AI/ML'),
(@u4, N'INTEREST', N'Cloud Computing'), (@u4, N'INTEREST', N'DevOps'), (@u4, N'SKILL', N'Kubernetes');

-- ==================== 2. CATEGORIES & EVENTS (8 SỰ KIỆN) ====================
DECLARE @catTech UNIQUEIDENTIFIER     = '20000000-0000-7000-8000-000000000001';
DECLARE @catAi UNIQUEIDENTIFIER       = '20000000-0000-7000-8000-000000000002';
DECLARE @catCloud UNIQUEIDENTIFIER    = '20000000-0000-7000-8000-000000000003';
DECLARE @catSys UNIQUEIDENTIFIER      = '20000000-0000-7000-8000-000000000004';
DECLARE @catEdu UNIQUEIDENTIFIER      = '20000000-0000-7000-8000-000000000005';
DECLARE @catStartup UNIQUEIDENTIFIER  = '20000000-0000-7000-8000-000000000006';
DECLARE @catFintech UNIQUEIDENTIFIER  = '20000000-0000-7000-8000-000000000007';
DECLARE @catCareer UNIQUEIDENTIFIER   = '20000000-0000-7000-8000-000000000008';

INSERT INTO dbo.categories (id, slug, name, icon_name, sort_order) VALUES
(@catTech,    N'cong-nghe',              N'Công nghệ',                N'ic_cat_tech',    1),
(@catAi,      N'tri-tue-nhan-tao',       N'Trí tuệ nhân tạo',         N'ic_cat_ai',      2),
(@catCloud,   N'dien-toan-dam-may',      N'Điện toán đám mây',        N'ic_cat_cloud',   3),
(@catSys,     N'thiet-ke-he-thong',      N'Thiết kế hệ thống',        N'ic_cat_system',  4),
(@catEdu,     N'giao-duc-huong-nghiep',  N'Giáo dục & Hướng nghiệp',  N'ic_cat_edu',     5),
(@catStartup, N'khoi-nghiep',            N'Khởi nghiệp',              N'ic_cat_startup', 6),
(@catFintech, N'fintech',                N'Fintech',                  N'ic_cat_fintech', 7),
(@catCareer,  N'ky-nang-nghe-nghiep',    N'Kỹ năng nghề nghiệp',      N'ic_cat_career',  8);

DECLARE @ev1 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000001';
DECLARE @ev2 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000002';
DECLARE @ev3 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000003';
DECLARE @ev4 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000004';
DECLARE @ev5 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000005';
DECLARE @ev6 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000006';
DECLARE @ev7 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000007';
DECLARE @ev8 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000008';

INSERT INTO dbo.events (id, legacy_code, category_id, organizer_id, organizer_display_name, title, description, location, is_online, start_time, end_time, capacity, registered_count, ticket_price, status, is_featured, requirements) VALUES
(@ev1, N'event_1', @catTech, @uOrganizer, N'Hiệp hội Phần mềm Đà Nẵng (DSA)',
 N'Tech Summit Danang 2026',
 N'Hội nghị công nghệ thường niên lớn nhất miền Trung quy tụ hơn 1.000 chuyên gia, kỹ sư phần mềm và lãnh đạo công nghệ chia sẻ về AI, Cloud Computing và Kiến trúc phần mềm hiện đại.',
 N'Trung tâm Hội nghị Quốc tế Ariyana, 107 Võ Nguyên Giáp, Đà Nẵng', 0,
 DATEADD(HOUR, 48, @now), DATEADD(HOUR, 56, @now), 150, 92, 0.00, N'PUBLISHED', 1,
 N'Yêu cầu mang theo vé QR điện tử trên app khi check-in tại cổng chính. Trang phục lịch sự.'),

(@ev2, N'event_2', @catAi, @uOrganizer, N'Cộng đồng AI Vietnam & Danang Innovation',
 N'AI Vietnam Hackathon & Seminar 2026',
 N'Chuỗi sự kiện Hackathon 24h và chuỗi hội thảo chuyên đề ứng dụng Trí tuệ nhân tạo tạo sinh giải quyết các bài toán giao thông, giáo dục và y tế thông minh.',
 N'Không gian Đổi mới Sáng tạo TP. Đà Nẵng, 02 Quang Trung, Đà Nẵng', 0,
 DATEADD(HOUR, -2, @now), DATEADD(HOUR, 6, @now), 100, 100, 0.00, N'ONGOING', 1,
 N'Thí sinh mang theo laptop cá nhân, vé QR để vào phòng Lab Hackathon.'),

(@ev3, N'event_3', @catCloud, @uOrganizer, N'Cloud Native Danang Group',
 N'Hội thảo Cloud Native & DevOps Mastery',
 N'Chuyên đề chia sẻ kinh nghiệm triển khai Kubernetes, CI/CD Pipeline tự động và quản lý hạ tầng đám mây cho các hệ thống triệu người dùng.',
 N'Trực tuyến qua Google Meet & Hub Live', 1,
 DATEADD(HOUR, 24, @now), DATEADD(HOUR, 28, @now), 300, 185, 0.00, N'PUBLISHED', 0,
 N'Đường link phòng họp Google Meet sẽ được mở trước giờ bắt đầu 15 phút.'),

(@ev4, N'event_4', @catSys, @uOrganizer, N'Mobile Architecture Club',
 N'Workshop: Thiết kế Hệ thống Di động & Microservices',
 N'Buổi thực hành chuyên sâu giới hạn số lượng học viên về thiết kế hệ thống backend phục vụ ứng dụng di động chịu tải cao.',
 N'Khách sạn Mường Thanh Luxury, 270 Võ Nguyên Giáp, Đà Nẵng', 0,
 DATEADD(HOUR, 72, @now), DATEADD(HOUR, 78, @now), 50, 50, 150000.00, N'REGISTRATION_CLOSED', 1,
 N'Sự kiện ĐÃ HẾT CHỖ. Bạn có thể đăng ký vào Danh sách chờ để nhận cơ hội tham gia khi có người hủy vé.'),

(@ev5, N'event_5', @catEdu, @uOrganizer, N'Trung tâm Hỗ trợ Khởi nghiệp Đổi mới Sáng tạo',
 N'Diễn đàn Đổi mới Sáng tạo Sinh viên 2025',
 N'Diễn đàn kết nối sinh viên công nghệ với các doanh nghiệp ICT hàng đầu miền Trung, triển lãm các đề tài tốt nghiệp xuất sắc.',
 N'Không gian Đổi mới Sáng tạo TP. Đà Nẵng, 02 Quang Trung, Đà Nẵng', 0,
 DATEADD(DAY, -10, @now), DATEADD(DAY, -9, @now), 200, 188, 0.00, N'ENDED', 0,
 N'Sự kiện đã kết thúc tốt đẹp. Người tham dự có thể xem lại kỷ niệm tại mục Event Memory.'),

(@ev6, N'event_6', @catStartup, @uOrganizer, N'Hội Liên hiệp Thanh niên Đà Nẵng',
 N'Lễ hội Khởi nghiệp Trẻ Miền Trung',
 N'Sự kiện ngoài trời nhằm tôn vinh các dự án khởi nghiệp sinh viên và thanh niên năng động.',
 N'Công viên Biển Đông, TP. Đà Nẵng', 0,
 DATEADD(DAY, 7, @now), DATEADD(DAY, 8, @now), 500, 210, 0.00, N'CANCELLED', 0,
 N'Sự kiện tạm hoãn do điều kiện thời tiết bão đổ bộ. Ban tổ chức sẽ thông báo thời gian mới qua email.'),

(@ev7, N'event_7', @catFintech, @uOrganizer, N'Hiệp hội Blockchain & Fintech',
 N'Hội nghị Thượng đỉnh Fintech & Web3 Vietnam (Bản nháp)',
 N'Bản nháp dự thảo kế hoạch tổ chức diễn đàn an toàn tài chính số, quản trị rủi ro thanh toán điện tử.',
 N'Khách sạn Mường Thanh Luxury, 270 Võ Nguyên Giáp, Đà Nẵng', 0,
 DATEADD(DAY, 30, @now), DATEADD(DAY, 31, @now), 250, 0, 250000.00, N'DRAFT', 0,
 N'Bản nháp nội bộ đang xin phê duyệt của cơ quan chủ quản.'),

(@ev8, N'event_8', @catCareer, @uOrganizer, N'Câu lạc bộ Lập trình Trẻ',
 N'Workshop Kỹ năng Phỏng vấn & Xây dựng CV IT Chuẩn Quốc Tế',
 N'Chương trình huấn luyện kỹ năng mềm, giải thuật LeetCode và thiết kế hệ thống dành cho lập trình viên.',
 N'Không gian Đổi mới Sáng tạo TP. Đà Nẵng, 02 Quang Trung, Đà Nẵng', 0,
 DATEADD(DAY, 5, @now), DATEADD(HOUR, 124, @now), 80, 45, 0.00, N'PUBLISHED', 0,
 N'Học viên chuẩn bị sẵn 1 bản CV cá nhân (PDF hoặc in giấy) để được sửa trực tiếp.');

INSERT INTO dbo.event_utilities (event_id, enable_map, enable_quests, enable_ai, enable_capsule, enable_journey, enable_secret_mission, enable_waitlist) VALUES
(@ev1, 1, 1, 1, 1, 1, 1, 1),
(@ev2, 1, 1, 1, 1, 1, 1, 1),
(@ev3, 0, 1, 1, 1, 1, 0, 1),
(@ev4, 1, 0, 1, 0, 1, 0, 1),
(@ev5, 1, 1, 1, 1, 1, 1, 0),
(@ev6, 0, 0, 0, 0, 0, 0, 0),
(@ev7, 1, 1, 1, 1, 1, 1, 1),
(@ev8, 1, 1, 1, 0, 1, 0, 1);

-- Sessions cho các sự kiện chính
DECLARE @s1_1 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000101';
DECLARE @s1_2 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000102';
DECLARE @s2_1 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000201';
DECLARE @s2_2 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000202';
DECLARE @s2_3 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000203';
DECLARE @s2_4 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000204';

INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
(@s1_1, N's1_1', @ev1, N'Khai mạc & Toàn cảnh Xu hướng Công nghệ 2026', N'TS. Lê Anh Tuấn', N'Hội trường Grand Ballroom', DATEADD(HOUR, 48, @now), DATEADD(MINUTE, 2970, @now), 1, 1),
(@s1_2, N's1_2', @ev1, N'Ứng dụng GenAI vào phát triển phần mềm di động', N'Bà Hoàng Mai Linh', N'Phòng Hội thảo A1', DATEADD(MINUTE, 2985, @now), DATEADD(HOUR, 51, @now), 0, 2),
(@s2_1, N's2_1', @ev2, N'Check-in & Khởi động Hackathon AI', N'Ban tổ chức AI Vietnam', N'Sảnh Tầng 1', DATEADD(HOUR, -2, @now), DATEADD(HOUR, -1, @now), 1, 1),
(@s2_2, N's2_2', @ev2, N'Hội thảo: Edge AI trên thiết bị di động Android', N'ThS. Vũ Hoài Nam', N'Hội trường Tầng 3', DATEADD(MINUTE, -45, @now), DATEADD(MINUTE, 45, @now), 1, 2),
(@s2_3, N's2_3', @ev2, N'Pitching: Trình bày dự án Vòng 1', N'Hội đồng Giám khảo', N'Phòng Demo Lab', DATEADD(HOUR, 1, @now), DATEADD(HOUR, 3, @now), 1, 3),
(@s2_4, N's2_4', @ev2, N'Công bố kết quả & Trao giải thưởng Hackathon', N'PGS.TS. Đặng Minh Quân', N'Hội trường Tầng 3', DATEADD(HOUR, 4, @now), DATEADD(HOUR, 6, @now), 1, 4);

DECLARE @sp1 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000001';
DECLARE @sp2 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000002';
DECLARE @sp3 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000003';
INSERT INTO dbo.speakers (id, full_name, title_org, bio) VALUES
(@sp1, N'TS. Lê Anh Tuấn', N'Google Developer Expert', N'Chuyên gia kiến trúc AI và hệ thống phân tán.'),
(@sp2, N'Bà Hoàng Mai Linh', N'Principal Engineer @ Microsoft', N'Tiên phong phát triển công cụ GenAI cho Mobile Developer.'),
(@sp3, N'ThS. Vũ Hoài Nam', N'VinAI Research', N'Nghiên cứu tối ưu hóa mô hình LLM trên thiết bị biên (Edge AI).');

INSERT INTO dbo.event_speakers (event_id, speaker_id, session_id, speaker_role, sort_order) VALUES
(@ev1, @sp1, @s1_1, N'Keynote Speaker', 1),
(@ev1, @sp2, @s1_2, N'Diễn giả chính', 2),
(@ev2, @sp3, @s2_2, N'Diễn giả chuyên đề', 1);

-- ==================== 3. REGISTRATIONS, CHECK-INS & SCAN LOGS ====================
DECLARE @reg1 UNIQUEIDENTIFIER = '44444444-4444-7444-8444-000000000001';
DECLARE @reg2 UNIQUEIDENTIFIER = '44444444-4444-7444-8444-000000000002';
DECLARE @reg3 UNIQUEIDENTIFIER = '44444444-4444-7444-8444-000000000003';
DECLARE @reg4 UNIQUEIDENTIFIER = '44444444-4444-7444-8444-000000000004';

INSERT INTO dbo.registrations (id, legacy_code, event_id, user_id, status, ticket_code, qr_token, registered_at, cancelled_at) VALUES
(@reg1, N'reg_demo_1', @ev2, @uAttendee, N'ATTENDED',   N'SEH-2026-AI888',   N'qr_sig_demo_event2_attendee_v1_valid', DATEADD(DAY, -3, @now), NULL),
(@reg2, N'reg_demo_2', @ev1, @uAttendee, N'REGISTERED', N'SEH-2026-TECH999', N'qr_sig_demo_event1_attendee_v1_valid', DATEADD(DAY, -2, @now), NULL),
(@reg3, N'reg_demo_3', @ev5, @uAttendee, N'ATTENDED',   N'SEH-2025-SV777',   N'qr_sig_demo_event5_attendee_v1_ended', DATEADD(DAY, -15, @now), NULL),
(@reg4, N'reg_demo_4', @ev6, @uAttendee, N'CANCELLED',  N'SEH-2026-KN000',   N'qr_sig_demo_event6_attendee_v1_cancelled', DATEADD(DAY, -5, @now), DATEADD(DAY, -4, @now));

INSERT INTO dbo.check_ins (id, registration_id, event_id, checked_in_at, method, performed_by_user_id, notes) VALUES
('45555555-5555-7555-8555-000000000001', @reg1, @ev2, DATEADD(HOUR, -1, @now), N'QR', @uOrganizer, N'Check-in tại Sảnh Tầng 1'),
('45555555-5555-7555-8555-000000000002', @reg3, @ev5, DATEADD(DAY, -10, @now), N'QR', @uOrganizer, N'Check-in thành công');

INSERT INTO dbo.scan_logs (event_id, registration_id, scanned_token, scan_result, detail_code, detail_message, scanner_user_id, scanned_at) VALUES
(@ev2, @reg1, N'qr_sig_demo_event2_attendee_v1_valid', N'VALID', N'OK', N'Check-in thành công tại cổng chính', @uOrganizer, DATEADD(HOUR, -1, @now)),
(@ev2, @reg1, N'qr_sig_demo_event2_attendee_v1_valid', N'ALREADY_CHECKED_IN', N'DUPLICATE_SCAN', N'Vé đã được check-in trước đó', @uOrganizer, DATEADD(MINUTE, -50, @now)),
(@ev2, NULL,  N'qr_sig_invalid_fake_token',            N'INVALID_TICKET', N'SIGNATURE_MISMATCH', N'Mã QR không hợp lệ hoặc không tồn tại', @uOrganizer, DATEADD(MINUTE, -40, @now)),
(@ev5, @reg3, N'qr_sig_demo_event5_attendee_v1_ended', N'EVENT_ENDED', N'EVENT_COMPLETED', N'Sự kiện đã kết thúc', @uOrganizer, DATEADD(DAY, -8, @now));

-- ==================== 4. WAITLIST & SEAT OFFER (EVENT 4) ====================
DECLARE @wl1 UNIQUEIDENTIFIER = '55555555-5555-7555-8555-000000000001';
INSERT INTO dbo.waitlist_entries (id, legacy_code, event_id, user_id, position, status, joined_at) VALUES
(@wl1,                                   N'wl_1', @ev4, @uAttendee, 1, N'OFFERED', DATEADD(HOUR, -2, @now)),
('55555555-5555-7555-8555-000000000002', N'wl_2', @ev4, @u2,        2, N'WAITING', DATEADD(MINUTE, -90, @now)),
('55555555-5555-7555-8555-000000000003', N'wl_3', @ev4, @u3,        3, N'WAITING', DATEADD(MINUTE, -60, @now)),
('55555555-5555-7555-8555-000000000004', N'wl_4', @ev4, @u4,        4, N'WAITING', DATEADD(MINUTE, -45, @now)),
('55555555-5555-7555-8555-000000000005', N'wl_5', @ev4, @u5,        5, N'WAITING', DATEADD(MINUTE, -20, @now)),
('55555555-5555-7555-8555-000000000006', N'wl_6', @ev4, @u8,        6, N'WAITING', DATEADD(MINUTE, -10, @now));

INSERT INTO dbo.seat_offers (id, legacy_code, waitlist_entry_id, event_id, user_id, offered_at, expires_at, status) VALUES
('56666666-6666-7666-8666-000000000001', N'offer_1', @wl1, @ev4, @uAttendee, @now, DATEADD(MINUTE, 15, @now), N'PENDING');

-- ==================== 5. QUESTS, EXP LEDGER, BADGES & SECRET MISSIONS ====================
DECLARE @q1 UNIQUEIDENTIFIER = '66666666-6666-7666-8666-000000000001';
DECLARE @q2 UNIQUEIDENTIFIER = '66666666-6666-7666-8666-000000000002';
DECLARE @q3 UNIQUEIDENTIFIER = '66666666-6666-7666-8666-000000000003';
DECLARE @q4 UNIQUEIDENTIFIER = '66666666-6666-7666-8666-000000000004';
DECLARE @q5 UNIQUEIDENTIFIER = '66666666-6666-7666-8666-000000000005';
DECLARE @q6 UNIQUEIDENTIFIER = '66666666-6666-7666-8666-000000000006';

INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
(@q1, N'q_1', @ev2, N'Check-in sự kiện sớm', N'Có mặt tại cổng và quét mã QR check-in trước giờ khai mạc 15 phút.', 50, 1, N'Quét mã QR tại cổng', N'ACTIVE'),
(@q2, N'q_2', @ev2, N'Khám phá 3 gian hàng công nghệ', N'Ghé thăm ít nhất 3 gian hàng triển lãm và quét mã QR tại mỗi gian hàng.', 100, 3, N'Quét mã QR gian hàng', N'ACTIVE'),
(@q3, N'q_3', @ev2, N'Gửi câu hỏi cho diễn giả qua Trợ lý AI', N'Sử dụng tính năng Trợ lý sự kiện AI để đặt câu hỏi thảo luận.', 60, 2, N'Gửi qua giao diện AI', N'ACTIVE'),
(@q4, N'q_4', @ev2, N'Mở rộng mạng lưới kết nối', N'Kết nối thành công với ít nhất 2 bạn đồng hành qua Smart Match.', 120, 1, N'Hệ thống tự động duyệt khi đối phương chấp nhận', N'ACTIVE'),
(@q5, N'q_5', @ev2, N'Gửi thông điệp vào Hộp thời gian', N'Tạo và niêm phong một thông điệp kỷ niệm cho sự kiện.', 80, 1, N'Tạo xong Time Capsule', N'ACTIVE'),
(@q6, N'q_6', @ev2, N'Hoàn thành khảo sát phản hồi sự kiện', N'Đánh giá chất lượng các phiên hội thảo và đóng góp ý kiến.', 90, 1, N'Biểu mẫu khảo sát', N'ACTIVE');

INSERT INTO dbo.quest_completions (quest_id, user_id, attempt_count, status, completed_at) VALUES
(@q1, @uAttendee, 1, N'COMPLETED', DATEADD(HOUR, -1, @now)),
(@q3, @uAttendee, 1, N'PENDING_VERIFICATION', NULL),
(@q5, @uAttendee, 1, N'COMPLETED', DATEADD(MINUTE, -30, @now));

DECLARE @sm1 UNIQUEIDENTIFIER = '77777777-7777-7777-8777-000000000001';
DECLARE @sm2 UNIQUEIDENTIFIER = '77777777-7777-7777-8777-000000000002';
DECLARE @sm3 UNIQUEIDENTIFIER = '77777777-7777-7777-8777-000000000003';
DECLARE @sm4 UNIQUEIDENTIFIER = '77777777-7777-7777-8777-000000000004';

INSERT INTO dbo.secret_missions (id, legacy_code, event_id, title, description, target_action, difficulty, reward_points, badge_name, deadline_at) VALUES
(@sm1, N'sm_1', @ev2, N'Mật vụ: Mật mã Khởi nguồn AI', N'Tìm kiếm tấm bảng chứa thuật toán bí ẩn được giấu tại phòng Lab Hackathon tầng 3 và giải mã từ khóa cốt lõi.', N'Quét mã QR ẩn tại Lab 302', N'HARD', 200, N'Thám tử AI Xuất chúng', DATEADD(HOUR, 4, @now)),
(@sm2, N'sm_2', @ev2, N'Mật vụ: Bắt tay Chuyên gia Thầm lặng', N'Tìm kiếm và bắt chuyện với diễn giả giấu mặt đang ngồi tại khu vực cà phê có huy hiệu màu tím.', N'Nhập mã xác nhận nhận từ diễn giả giấu mặt', N'MEDIUM', 250, N'Bậc thầy Networking', DATEADD(HOUR, 3, @now)),
(@sm3, N'sm_3', @ev2, N'Mật vụ: Bức ảnh Sáng tạo Cùng Đội ngũ', N'Chụp một bức ảnh check-in sáng tạo cùng ít nhất 4 thành viên mới quen tại khu vực Photobooth trung tâm.', N'Tải ảnh nhóm tại Photobooth', N'EASY', 180, N'Đồng đội Vàng', DATEADD(HOUR, 5, @now)),
(@sm4, N'sm_4', @ev2, N'Mật vụ: Người đi đầu Xu hướng', N'Là một trong 20 người đầu tiên hoàn thành thiết lập User Journey cá nhân hóa trong sự kiện.', N'Tạo User Journey trước thời hạn', N'EASY', 150, N'Người tiên phong', DATEADD(HOUR, -1, @now));

INSERT INTO dbo.secret_mission_hints (mission_id, hint_level, hint_text) VALUES
(@sm1, 1, N'Gợi ý 1: Vị trí nằm gần góc bảng thông tin cạnh cửa sổ phòng Lab 302.'),
(@sm1, 2, N'Gợi ý 2: Chú ý công thức gradient descent viết bằng phấn màu vàng.'),
(@sm1, 3, N'Gợi ý 3: Quét mã QR ẩn dưới góc phải tấm bảng giải thuật.'),
(@sm2, 1, N'Gợi ý 1: Chuyên gia đang mặc áo thun polo màu xanh than và đeo thẻ có viền tím.'),
(@sm2, 2, N'Gợi ý 2: Câu hỏi mở đầu: "Xin chào, anh/chị có phải tác giả mô hình TinyLLM không?"'),
(@sm2, 3, N'Gợi ý 3: Nhờ diễn giả ký xác nhận số hoặc quét mã trao đổi trên app.'),
(@sm3, 1, N'Gợi ý 1: Photobooth nằm ngay giữa Sảnh chính tầng 1.'),
(@sm3, 2, N'Gợi ý 2: Bức ảnh phải thể hiện rõ biểu tượng tay chữ "AI".'),
(@sm3, 3, N'Gợi ý 3: Tải ảnh bằng chứng lên để Ban tổ chức phê duyệt thủ công.'),
(@sm4, 1, N'Gợi ý 1: Truy cập mục Journey từ chi tiết sự kiện.'),
(@sm4, 2, N'Gợi ý 2: Chọn mục tiêu và hoàn tất lộ trình trước 09:00 sáng.'),
(@sm4, 3, N'Gợi ý 3: Hệ thống tự động đối chiếu dấu thời gian tạo Journey.');

INSERT INTO dbo.mission_submissions (id, mission_id, user_id, unlocked_hints_count, evidence_text, status, reward_claimed, claimed_at) VALUES
('78888888-8888-7888-8888-000000000001', @sm1, @uAttendee, 0, NULL, N'AVAILABLE', 0, NULL),
('78888888-8888-7888-8888-000000000002', @sm2, @uAttendee, 2, NULL, N'IN_PROGRESS', 0, NULL),
('78888888-8888-7888-8888-000000000003', @sm3, @uAttendee, 3, N'Đã tải lên ảnh photobooth_team_ai_2026.png (chờ BTC kiểm tra).', N'PENDING', 0, NULL),
('78888888-8888-7888-8888-000000000004', @sm4, @uAttendee, 2, N'Hệ thống tự động ghi nhận User Journey đã tạo lúc 08:45.', N'APPROVED', 1, DATEADD(HOUR, -2, @now));

-- Sổ cái EXP (Dùng cho Leaderboard View)
INSERT INTO dbo.exp_ledger (user_id, event_id, source_type, source_id, points, description, created_at) VALUES
(@uAttendee, @ev2, N'QUEST',          @q1,  50,  N'Hoàn thành Quest Check-in sớm', DATEADD(HOUR, -1, @now)),
(@uAttendee, @ev2, N'QUEST',          @q5,  80,  N'Hoàn thành Quest Time Capsule', DATEADD(MINUTE, -30, @now)),
(@uAttendee, @ev2, N'SECRET_MISSION', @sm4, 150, N'Hoàn thành Mật vụ Người đi đầu Xu hướng', DATEADD(HOUR, -2, @now)),
(@u1,        @ev2, N'BONUS',          @ev2, 420, N'Top đóng góp Hackathon & Quest', DATEADD(HOUR, -3, @now)),
(@u2,        @ev2, N'BONUS',          @ev2, 360, N'Điểm tích lũy chuyên đề Edge AI', DATEADD(HOUR, -2, @now)),
(@u3,        @ev2, N'BONUS',          @ev2, 210, N'Hoạt động Networking & Workshop', DATEADD(HOUR, -1, @now)),
(@u4,        @ev2, N'BONUS',          @ev2, 180, N'Hoạt động triển lãm Cloud', DATEADD(MINUTE, -40, @now));

DECLARE @b1 UNIQUEIDENTIFIER = '79999999-9999-7999-8999-000000000001';
DECLARE @b2 UNIQUEIDENTIFIER = '79999999-9999-7999-8999-000000000002';
DECLARE @b3 UNIQUEIDENTIFIER = '79999999-9999-7999-8999-000000000003';
DECLARE @b4 UNIQUEIDENTIFIER = '79999999-9999-7999-8999-000000000004';
DECLARE @b5 UNIQUEIDENTIFIER = '79999999-9999-7999-8999-000000000005';

INSERT INTO dbo.badges (id, legacy_code, name, description, icon_name) VALUES
(@b1, N'b_1', N'Người tiên phong',       N'Đăng ký và check-in trong nhóm 50 người đầu tiên', N'ic_badge_pioneer'),
(@b2, N'b_2', N'Thợ săn Nhiệm vụ',       N'Hoàn thành xuất sắc 5 nhiệm vụ Quest sự kiện',     N'ic_badge_hunter'),
(@b3, N'b_3', N'Bậc thầy Kết nối',       N'Gửi lời mời và kết nối thành công với 5 bạn mới', N'ic_badge_connector'),
(@b4, N'b_4', N'Thám tử AI',             N'Giải mã thành công Secret Mission khó nhất sự kiện', N'ic_badge_detective'),
(@b5, N'b_5', N'Nhà du hành Thời gian',  N'Tạo và mở ít nhất một Hộp thời gian Time Capsule',  N'ic_badge_timetraveler');

INSERT INTO dbo.user_badges (user_id, badge_id, event_id, earned_at) VALUES
(@uAttendee, @b1, @ev5, DATEADD(DAY, -10, @now)),
(@uAttendee, @b2, @ev5, DATEADD(DAY, -10, @now)),
(@uAttendee, @b5, @ev5, DATEADD(DAY, -1, @now));

-- ==================== 6. EVENT JOURNEY (8 STEPS CÓ CẶP TRÙNG GIỜ) ====================
DECLARE @j1 UNIQUEIDENTIFIER = '88888888-8888-7888-8888-000000000001';
INSERT INTO dbo.journey_profiles (id, legacy_code, event_id, user_id, goal, topics_json, available_time, priority, status, progress_percent) VALUES
(@j1, N'journey_demo', @ev2, @uAttendee,
 N'Học hỏi công nghệ AI & Mở rộng quan hệ kết nối',
 N'["Trí tuệ nhân tạo","Android","Kiến trúc hệ thống"]',
 N'Cả ngày (08:00 - 17:00)', N'Ưu tiên phiên chuyên sâu kỹ thuật', N'ACTIVE', 35);

DECLARE @js3 UNIQUEIDENTIFIER = '88888888-8888-7888-8888-000000000103';
DECLARE @js4 UNIQUEIDENTIFIER = '88888888-8888-7888-8888-000000000104';
INSERT INTO dbo.journey_steps (id, legacy_code, journey_id, event_id, session_id, step_order, title, location, start_time, end_time, duration_minutes, is_mandatory, progress_status, match_score, recommendation_reason, requires_check_in, is_checked_in) VALUES
('88888888-8888-7888-8888-000000000101', N'js_1', @j1, @ev2, @s2_1, 1, N'Check-in & Nhận tài liệu tại Cổng đón khách', N'Sảnh Tầng 1 - Bàn tiếp đón', DATEADD(HOUR, -2, @now), DATEADD(MINUTE, -90, @now), 30, 1, N'COMPLETED', 100, N'Bước bắt buộc để xác thực quyền tham dự', 1, 1),
('88888888-8888-7888-8888-000000000102', N'js_2', @j1, @ev2, NULL,  2, N'Tham quan Triển lãm Giải pháp AI Thông minh', N'Gian hàng triển lãm A1-A6', DATEADD(MINUTE, -75, @now), DATEADD(MINUTE, -45, @now), 30, 0, N'COMPLETED', 88, N'Phù hợp với mục tiêu Khám phá sản phẩm', 0, 1),
(@js3,                                   N'js_3', @j1, @ev2, @s2_2, 3, N'Hội thảo: Edge AI trên thiết bị di động Android', N'Hội trường Tầng 3', DATEADD(MINUTE, -30, @now), DATEADD(MINUTE, 45, @now), 75, 1, N'IN_PROGRESS', 95, N'Khớp 100% với mục tiêu Học hỏi công nghệ AI của bạn', 1, 1),
(@js4,                                   N'js_4', @j1, @ev2, NULL,  4, N'Tọa đàm song song: Tối ưu Pin & Hiệu năng On-Device ML', N'Phòng Hội thảo B1', DATEADD(MINUTE, -15, @now), DATEADD(MINUTE, 45, @now), 60, 1, N'PLANNED', 89, N'Cùng khung giờ chuyên sâu kỹ thuật với phiên Edge AI', 1, 0),
('88888888-8888-7888-8888-000000000105', N'js_5', @j1, @ev2, NULL,  5, N'Giao lưu Networking & Thảo luận tự do', N'Khu vực Coffee Lounge Tầng 2', DATEADD(HOUR, 1, @now), DATEADD(MINUTE, 105, @now), 45, 0, N'RECOMMENDED', 85, N'Khung giờ vàng kết nối các chuyên gia', 0, 0),
('88888888-8888-7888-8888-000000000106', N'js_6', @j1, @ev2, @s2_3, 6, N'Pitching: Trình bày dự án Vòng 1', N'Phòng Demo Lab Tầng 2', DATEADD(HOUR, 2, @now), DATEADD(MINUTE, 210, @now), 90, 0, N'PLANNED', 82, N'Quan sát các đội thi trình bày mô hình thực tế', 0, 0),
('88888888-8888-7888-8888-000000000107', N'js_7', @j1, @ev2, NULL,  7, N'Niêm phong Hộp thời gian sự kiện (Time Capsule)', N'Khu vực Kỷ niệm số', DATEADD(MINUTE, 225, @now), DATEADD(HOUR, 4, @now), 15, 0, N'PLANNED', 80, N'Lưu lại bài học kinh nghiệm sau một ngày trải nghiệm', 0, 0),
('88888888-8888-7888-8888-000000000108', N'js_8', @j1, @ev2, @s2_4, 8, N'Lễ Công bố kết quả & Bế mạc Hackathon', N'Hội trường Tầng 3', DATEADD(MINUTE, 255, @now), DATEADD(HOUR, 6, @now), 105, 1, N'PLANNED', 92, N'Hoạt động trọng tâm kết thúc sự kiện', 1, 0);

INSERT INTO dbo.journey_alternatives (step_id, alternative_session_id, alternative_title, alternative_location, start_time, end_time, reason, fit_score) VALUES
(@js4, @s2_3, N'Chuyển sang phiên Thực hành Demo Lab buổi chiều', N'Phòng Demo Lab Tầng 2', DATEADD(HOUR, 1, @now), DATEADD(HOUR, 2, @now), N'Tránh trùng giờ với hội thảo Edge AI đang tham dự', 90);

-- ==================== 7. TIME CAPSULES (5 CAPSULE) ====================
DECLARE @tc1 UNIQUEIDENTIFIER = '99999999-9999-7999-8999-000000000001';
DECLARE @tc2 UNIQUEIDENTIFIER = '99999999-9999-7999-8999-000000000002';
DECLARE @tc3 UNIQUEIDENTIFIER = '99999999-9999-7999-8999-000000000003';
DECLARE @tc4 UNIQUEIDENTIFIER = '99999999-9999-7999-8999-000000000004';
DECLARE @tc5 UNIQUEIDENTIFIER = '99999999-9999-7999-8999-000000000005';

INSERT INTO dbo.capsules (id, legacy_code, event_id, creator_id, type, title, content, unlock_at, opened_at, status, is_public) VALUES
(@tc1, N'tc_1', @ev2, @uAttendee, N'PERSONAL',  N'Mục tiêu trở thành Senior Mobile AI Engineer',
 N'Gửi tôi của tương lai: Hôm nay tham gia Hackathon AI tại Đà Nẵng, mình đã học được rất nhiều về Edge AI.',
 DATEADD(DAY, 3, @now), NULL, N'LOCKED', 0),
(@tc2, N'tc_2', @ev2, @u1, N'FRIEND', N'Lời hẹn cà phê công nghệ sau sự kiện',
 N'Chào bạn Văn A! Rất vui vì đã kết nối được tại bàn Hackathon. Hẹn bạn một buổi cà phê giao lưu Kotlin nhé!',
 DATEADD(SECOND, 60, @now), NULL, N'UPCOMING', 0),
(@tc3, N'tc_3', @ev5, @uAttendee, N'COMMUNITY', N'Lời cảm ơn Ban tổ chức Diễn đàn 2025',
 N'Cảm ơn Ban tổ chức và các anh chị diễn giả đã chia sẻ những kinh nghiệm phỏng vấn vô giá.',
 DATEADD(DAY, -1, @now), DATEADD(DAY, -1, @now), N'OPENED', 1),
(@tc4, N'tc_4', @ev1, @uAttendee, N'COMMUNITY', N'Dự đoán xu hướng công nghệ 2027',
 N'Tôi dự đoán trong năm 2027 các thiết bị di động sẽ tích hợp chip NPU chạy mô hình 7B tham số mượt mà.',
 DATEADD(DAY, 30, @now), NULL, N'LOCKED', 1),
(@tc5, N'tc_5', @ev5, @u2, N'FRIEND', N'Chia sẻ tài liệu slides AI Seminar',
 N'Đã gửi link slides bài giảng và mã nguồn demo cho bạn. Chúc bạn ứng dụng thành công!',
 DATEADD(DAY, -8, @now), DATEADD(DAY, -8, @now), N'ARCHIVED', 0);

INSERT INTO dbo.capsule_recipients (capsule_id, recipient_user_id, recipient_name) VALUES
(@tc1, @uAttendee, N'Bản thân tôi trong tương lai'),
(@tc2, @uAttendee, N'Nguyễn Văn A'),
(@tc3, NULL,       N'Cộng đồng Sinh viên Sáng tạo'),
(@tc4, NULL,       N'Cộng đồng Tech Summit'),
(@tc5, @uAttendee, N'Nguyễn Văn A');

-- ==================== 8. SMART MATCH, NOTIFICATIONS, AI, MAP, MEMORY ====================
INSERT INTO dbo.match_scores (event_id, user_id, target_user_id, score_percent, reason) VALUES
(@ev2, @uAttendee, @u1, 96, N'Trùng 4/4 sở thích (Android, Kotlin, AI, System Design) và cùng mục tiêu tìm cộng sự'),
(@ev2, @uAttendee, @u2, 91, N'Trùng sở thích AI/ML và mục tiêu học hỏi công nghệ sâu'),
(@ev2, @uAttendee, @u3, 84, N'Cùng quan tâm đến trải nghiệm sản phẩm và ứng dụng AI'),
(@ev2, @uAttendee, @u4, 78, N'Cùng tham gia phiên kiến trúc hệ thống và quan tâm backend'),
(@ev2, @uAttendee, @u5, 75, N'Trùng sở thích giao diện người dùng và thiết kế ứng dụng di động'),
(@ev2, @uAttendee, @u6, 70, N'Cùng hướng tới phát triển giải pháp dữ liệu thông minh'),
(@ev2, @uAttendee, @u7, 65, N'Cung cấp cơ hội việc làm và tư vấn lộ trình sự nghiệp'),
(@ev2, @uAttendee, @u8, 62, N'Cùng tham gia sự kiện và quan tâm đến lập trình di động');

INSERT INTO dbo.connection_invitations (event_id, sender_id, receiver_id, status) VALUES
(@ev2, @u1, @uAttendee, N'PENDING'),
(@ev2, @uAttendee, @u2, N'PENDING');

INSERT INTO dbo.notifications (legacy_code, user_id, type, title, summary, target_id, is_read, created_at) VALUES
(N'notif_1', @uAttendee, N'EVENT_UPDATE', N'Nhắc nhở phiên sắp bắt đầu', N'Phiên Edge AI trên thiết bị di động sẽ diễn ra sau 15 phút tại Hội trường Tầng 3.', N'event_2', 0, DATEADD(MINUTE, -15, @now)),
(N'notif_2', @uAttendee, N'MISSION',      N'Nhiệm vụ bí mật mới!', N'Bạn có một nhiệm vụ bí mật mới phù hợp với mục tiêu học tập.', N'sm_1', 0, DATEADD(MINUTE, -40, @now)),
(N'notif_3', @uAttendee, N'SEAT_OFFER',   N'Lời mời nhận chỗ từ Danh sách chờ', N'Chúc mừng! Có chỗ trống cho sự kiện Thiết kế Hệ thống Di động. Xác nhận trong 15 phút.', N'offer_1', 0, DATEADD(MINUTE, -5, @now)),
(N'notif_4', @uAttendee, N'NETWORKING',   N'Lời mời kết nối mới', N'Lê Bảo Ngọc vừa gửi lời mời kết nối trên Smart Event Match.', N'u_1', 1, DATEADD(HOUR, -1, @now)),
(N'notif_5', @uAttendee, N'TIME_CAPSULE', N'Thông báo Hộp thời gian', N'Bạn có 1 hộp thời gian sắp đến thời hạn mở khóa.', N'tc_2', 1, DATEADD(HOUR, -2, @now)),
(N'notif_6', @uAttendee, N'SYSTEM',       N'Check-in thành công!', N'Bạn đã check-in thành công tại sự kiện AI Vietnam Hackathon 2026.', N'event_2', 1, DATEADD(HOUR, -3, @now));

INSERT INTO dbo.ai_quick_suggestions (legacy_code, event_id, category, question_text, answer_text, source_reference, sort_order) VALUES
(N'faq_1',  NULL, N'Tiện ích & Cơ sở vật chất', N'Wifi của sự kiện tên gì và mật khẩu là gì?', N'Mạng Wifi: Danang_Tech_Summit_Guest. Mật khẩu: Danang2026!. Vui lòng không tải tệp dung lượng lớn qua mạng này.', N'Sổ tay hướng dẫn người tham gia mục 1.3', 1),
(N'faq_2',  NULL, N'Sơ đồ & Tiện ích', N'Khu vực ăn uống và phòng vệ sinh nằm ở đâu?', N'Khu vực cà phê/tea-break nằm tại sảnh tầng 1 và hành lang tầng 3. Phòng vệ sinh nằm cạnh thang máy phía Tây các tầng.', N'Bản đồ sơ đồ sự kiện Ariyana - Tầng 1 & 3', 2),
(N'faq_3',  NULL, N'Check-in & Vé', N'Quy trình check-in sự kiện diễn ra như thế nào?', N'Bạn mở mục Vé của tôi trên ứng dụng, đưa mã QR cho tình nguyện viên tại bàn tiếp đón quét mã.', N'Quy định tham dự sự kiện Điều 4', 3),
(N'faq_4',  NULL, N'Chứng nhận & Kỷ niệm', N'Tôi có thể nhận chứng nhận tham gia sự kiện ở đâu?', N'Sau khi sự kiện kết thúc và bạn đã check-in, chứng nhận số tự động xuất hiện tại mục Event Memory.', N'Quy chế cấp chứng nhận số BTC', 4),
(N'faq_5',  NULL, N'Danh sách chờ', N'Danh sách chờ (Waitlist) hoạt động theo nguyên tắc nào?', N'Hệ thống áp dụng cơ chế FIFO. Khi có người hủy vé, lời mời nhận chỗ gửi đến người đầu hàng đợi trong 15 phút.', N'Chính sách Smart Seat Recovery - Nhóm 29', 5),
(N'faq_6',  NULL, N'Time Capsule', N'Hộp thời gian (Time Capsule) là gì và khi nào mở được?', N'Time Capsule cho phép bạn niêm phong lời nhắn và hẹn giờ mở. Trước unlockAt hộp sẽ được khóa an toàn.', N'Quy định bảo mật Time Capsule', 6),
(N'faq_7',  NULL, N'Secret Mission', N'Làm thế nào để nhận thưởng từ Nhiệm vụ bí mật?', N'Thực hiện theo gợi ý và gửi bằng chứng. Khi được duyệt bạn bấm Nhận thưởng (1 lần duy nhất).', N'Hướng dẫn Gamification V2.0', 7),
(N'faq_8',  NULL, N'User Journey', N'Tôi có thể đổi lịch trình cá nhân trong User Journey không?', N'Có, bạn có thể bỏ qua bước tùy chọn hoặc chọn phương án thay thế nếu BTC thay đổi lịch.', N'Hướng dẫn User Journey', 8),
(N'faq_9',  NULL, N'Kết nối Networking', N'Điểm phù hợp trong Smart Match được tính như thế nào?', N'Tính dựa trên sở thích chung, mục tiêu tương đồng, kỹ năng bổ trợ và sự kiện tham gia.', N'Thuật toán Smart Match v2', 9),
(N'faq_10', NULL, N'Hỗ trợ khẩn cấp', N'Nếu tôi gặp sự cố khẩn cấp hoặc mất đồ thì liên hệ ai?', N'Bàn hỗ trợ kỹ thuật & y tế tại Sảnh lễ tân tầng 1 hoặc hotline khẩn cấp: 0905.123.456.', N'Kế hoạch an ninh & y tế 2026', 10);

INSERT INTO dbo.ai_chat_messages (user_id, event_id, sender_label, message, is_from_ai, source_reference) VALUES
(@uAttendee, @ev2, N'AI Assistant', N'Xin chào! Tôi là Trợ lý sự kiện thông minh. Bạn có thể hỏi tôi về lịch trình, vị trí gian hàng, mật khẩu wifi hoặc quy định check-in.', 1, N'Hệ thống AI Event Hub');

INSERT INTO dbo.map_markers (legacy_code, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
(N'm_1', @ev2, N'Sân khấu Grand Ballroom',           N'STAGE',   0.5000, 0.2200, N'Đang diễn ra: Khai mạc sự kiện'),
(N'm_2', @ev2, N'Phòng Hội thảo A1 (Edge AI)',       N'ROOM',    0.2500, 0.4500, N'Đang diễn ra: Báo cáo chuyên đề AI'),
(N'm_3', @ev2, N'Phòng Hội thảo B2 (Cloud Native)',  N'ROOM',    0.7500, 0.4500, N'Sắp diễn ra: Báo cáo Kubernetes'),
(N'm_4', @ev2, N'Gian hàng Triển lãm Công nghệ',     N'BOOTH',   0.5000, 0.5500, N'Hoạt động: Trải nghiệm sản phẩm & Minigame'),
(N'm_5', @ev2, N'Khu vực Cà phê & Tea-break',        N'FOOD',    0.1800, 0.7200, N'Mở cửa phục vụ miễn phí'),
(N'm_6', @ev2, N'Phòng Vệ sinh (Nam/Nữ)',            N'WC',      0.8500, 0.7200, N'Cạnh thang máy phía Đông'),
(N'm_7', @ev2, N'Bàn Thông tin & Hỗ trợ Y tế',       N'SUPPORT', 0.5000, 0.8500, N'Trực tiếp hỗ trợ người tham dự'),
(N'm_8', @ev2, N'Cửa Thoát hiểm số 1',               N'EXIT',    0.1000, 0.9000, N'Lối thoát hiểm khẩn cấp hành lang Tây'),
(N'm_9', @ev2, N'Cửa Thoát hiểm số 2',               N'EXIT',    0.9000, 0.9000, N'Lối thoát hiểm khẩn cấp hành lang Đông');

INSERT INTO dbo.event_memories (legacy_code, event_id, user_id, check_in_time, completed_quests_count, earned_points, badge_summary, certificate_title, connected_users_json, is_public) VALUES
(N'mem_1', @ev5, @uAttendee, DATEADD(DAY, -10, @now), 5, 420,
 N'Thợ săn Nhiệm vụ & Người tiên phong',
 N'Chứng nhận Tham dự Xuất sắc - Nhóm 29',
 N'["Lê Bảo Ngọc","Trần Đình Khang","Bùi Thanh Trúc"]',
 1);
GO
