-- ============================================================================
-- V7: Bổ sung đầy đủ thông tin chi tiết cho toàn bộ 8 sự kiện mẫu
-- (Ảnh bìa, mô tả chi tiết, yêu cầu, lịch trình phiên, diễn giả, nhiệm vụ Quest,
--  Secret Mission, bản đồ Live Map và FAQ theo từng sự kiện)
-- An toàn chạy trên cả DB mới lẫn DB đã có dữ liệu (idempotent).
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

DECLARE @now DATETIME2(3) = SYSUTCDATETIME();
DECLARE @ev1 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000001';
DECLARE @ev2 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000002';
DECLARE @ev3 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000003';
DECLARE @ev4 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000004';
DECLARE @ev5 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000005';
DECLARE @ev6 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000006';
DECLARE @ev7 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000007';
DECLARE @ev8 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000008';

-- ==================== 1. CẬP NHẬT ẢNH BÌA, MÔ TẢ & YÊU CẦU ĐẦY ĐỦ ====================
UPDATE dbo.events
SET cover_url = N'https://images.unsplash.com/photo-1540575467063-178a50c2df87?auto=format&fit=crop&w=1080&q=80',
    description = N'Hội nghị công nghệ thường niên lớn nhất miền Trung quy tụ hơn 1.000 chuyên gia, kỹ sư phần mềm và lãnh đạo công nghệ từ Google, Microsoft, FPT và cộng đồng DSA. Chương trình gồm 4 phiên chuyên đề sâu về GenAI, Kiến trúc Cloud Native, Mobile Performance và Panel thảo luận xu hướng tuyển dụng 2026–2028, kèm khu triển lãm 20+ gian hàng công nghệ và tiệc kết nối Networking.',
    requirements = N'• Xuất trình vé QR điện tử trên ứng dụng Smart Event Hub tại bàn check-in Sảnh Grand Ballroom (mở cổng từ 07:30).
• Trang phục công sở / Smart Casual; miễn phí tea-break sáng, chiều và bộ quà tặng Welcome Kit.
• Wifi sự kiện: Danang_Tech_Summit_Guest (mật khẩu cấp tại bàn lễ tân hoặc hỏi Trợ lý AI).',
    updated_at = @now
WHERE id = @ev1;

UPDATE dbo.events
SET cover_url = N'https://images.unsplash.com/photo-1504384308090-c894fdcc538d?auto=format&fit=crop&w=1080&q=80',
    description = N'Chuỗi Hackathon 24 giờ kết hợp hội thảo chuyên đề ứng dụng Trí tuệ nhân tạo tạo sinh (GenAI & Edge AI) giải quyết các bài toán thực tiễn về giao thông thông minh, giáo dục số và y tế cộng đồng. Các đội thi được cố vấn 1-1 bởi chuyên gia VinAI, AWS và nhận tổng giá trị giải thưởng lên đến 150 triệu đồng cùng chứng nhận số trên Event Memory.',
    requirements = N'• Thí sinh mang theo laptop cá nhân, bộ sạc và vé QR điện tử để vào khu vực Lab Hackathon Tầng 2–3.
• Khuyến khích hoàn thành lộ trình User Journey và tham gia Quest/Secret Mission để tích điểm EXP nhận quà công nghệ.
• Ban tổ chức hỗ trợ đồ ăn nhẹ, cà phê miễn phí xuyên suốt thời gian thi đấu.',
    updated_at = @now
WHERE id = @ev2;

UPDATE dbo.events
SET cover_url = N'https://images.unsplash.com/photo-1451187580459-43490279c0fa?auto=format&fit=crop&w=1080&q=80',
    description = N'Hội thảo trực tuyến chuyên sâu dành cho kỹ sư Backend, DevOps và SRE về cách thiết kế hạ tầng Cloud Native đạt độ sẵn sàng 99.99%. Nội dung bao gồm thực hành live demo Kubernetes Multi-cluster, GitOps với ArgoCD, Observability (OpenTelemetry + Prometheus) và chiến lược tối ưu 40% chi phí Cloud cho hệ thống hàng triệu người dùng.',
    requirements = N'• Sự kiện diễn ra trực tuyến qua Google Meet & Hub Live; đường dẫn phòng họp mở trước 15 phút trong mục Vé của tôi.
• Chuẩn bị sẵn môi trường Docker Desktop / kubectl nếu muốn thực hành theo phần Live Lab cùng diễn giả.
• Người tham dự check-in đủ 80% thời lượng sẽ nhận slide tài liệu và repo mẫu qua email.',
    updated_at = @now
WHERE id = @ev3;

UPDATE dbo.events
SET cover_url = N'https://images.unsplash.com/photo-1517245386807-bb43f82c33c4?auto=format&fit=crop&w=1080&q=80',
    description = N'Workshop thực hành cường độ cao giới hạn 50 học viên, tập trung vào thiết kế hệ thống End-to-End cho ứng dụng di động hiện đại: kiến trúc Offline-first, đồng bộ dữ liệu thời gian thực (SSE/WebSocket/FCM), phân tầng Microservices, chống quá tải (Rate Limit & Caching) và bảo mật JWT/Keystore chuẩn OWASP Mobile.',
    requirements = N'• Sự kiện ĐÃ HẾT CHỖ chính thức (50/50). Hãy tham gia Danh sách chờ (Waitlist FIFO) để nhận lời mời tự động trong 15 phút khi có học viên hủy vé.
• Học viên tham dự cần có kinh nghiệm cơ bản với Android/iOS hoặc Spring Boot/Node.js và mang theo laptop cá nhân.
• Vé bao gồm tài liệu bản in, chứng nhận hoàn thành Workshop và tea-break tại Khách sạn Mường Thanh Luxury.',
    updated_at = @now
WHERE id = @ev4;

UPDATE dbo.events
SET cover_url = N'https://images.unsplash.com/photo-1523580494863-6f3031224c94?auto=format&fit=crop&w=1080&q=80',
    description = N'Diễn đàn thường niên kết nối sinh viên ngành CNTT, Khoa học Dữ liệu và Kỹ thuật Phần mềm với hơn 30 doanh nghiệp ICT hàng đầu khu vực miền Trung. Sự kiện trưng bày 45 đề tài đồ án tốt nghiệp xuất sắc, tọa đàm định hướng nghề nghiệp cùng CTO và phiên phỏng vấn thực tập trực tiếp ngay tại gian hàng.',
    requirements = N'• Sự kiện đã kết thúc tốt đẹp với 188/200 người tham dự check-in thành công.
• Người tham dự có thể mở mục Event Memory để xem lại thống kê điểm EXP, huy hiệu, tải chứng nhận tham dự số và mở Hộp thời gian (Time Capsule).',
    updated_at = @now
WHERE id = @ev5;

UPDATE dbo.events
SET cover_url = N'https://images.unsplash.com/photo-1559136555-9303baea8ebd?auto=format&fit=crop&w=1080&q=80',
    description = N'Ngày hội giao lưu hệ sinh thái khởi nghiệp trẻ miền Trung với hơn 35 gian hàng trưng bày sản phẩm công nghệ xanh, du lịch thông minh và thương mại số. Chương trình có cuộc thi gọi vốn nhanh Startup Pitching 5 phút trước 10 quỹ đầu tư thiên thần và đêm nhạc giao lưu cộng đồng.',
    requirements = N'• Sự kiện tạm hoãn do điều kiện thời tiết bão đổ bộ khu vực biển Đông.
• Toàn bộ vé đã đăng ký được bảo lưu tự động; Ban tổ chức sẽ gửi thông báo lịch tổ chức mới qua ứng dụng và email đăng ký.',
    updated_at = @now
WHERE id = @ev6;

UPDATE dbo.events
SET cover_url = N'https://images.unsplash.com/photo-1551288049-bebda4e38f71?auto=format&fit=crop&w=1080&q=80',
    description = N'Diễn đàn cấp cao thảo luận về hạ tầng thanh toán không tiền mặt, an ninh mạng ngân hàng số, định danh điện tử eKYC và ứng dụng công nghệ sổ cái phân tán minh bạch trong tài chính doanh nghiệp. Quy tụ đại diện ngân hàng thương mại, công ty Fintech và chuyên gia pháp lý công nghệ.',
    requirements = N'• Bản nháp nội bộ dành cho Ban tổ chức rà soát chương trình và danh sách diễn giả trước khi mở bán vé công khai.
• Dự kiến hỗ trợ đầy đủ Check-in QR, Live Map, Quests, AI Assistant và Time Capsule.',
    updated_at = @now
WHERE id = @ev7;

UPDATE dbo.events
SET cover_url = N'https://images.unsplash.com/photo-1522071820081-009f0129c71c?auto=format&fit=crop&w=1080&q=80',
    description = N'Chương trình huấn luyện thực chiến kéo dài 4 giờ giúp sinh viên năm cuối và kỹ sư Junior/Middle chinh phục vòng phỏng vấn tại các tập đoàn công nghệ quốc tế. Bao gồm 3 học phần: Review & tối ưu CV chuẩn ATS 1-1 cùng Tech Recruiter, chiến lược giải thuật Coding Interview và thực hành Mock Interview System Design trực tiếp.',
    requirements = N'• Học viên chuẩn bị sẵn 1 bản CV cá nhân (file PDF hoặc bản in giấy) để được chuyên gia HR & Tech Lead góp ý trực tiếp.
• Mang theo vé QR điện tử trên app để check-in và nhận bộ tài liệu 100 câu hỏi phỏng vấn Mobile/Backend chọn lọc.
• Miễn phí tham dự, hỗ trợ kết nối hồ sơ tới 15 doanh nghiệp đối tác.',
    updated_at = @now
WHERE id = @ev8;

-- ==================== 2. BỔ SUNG LỊCH TRÌNH PHIÊN (EVENT SESSIONS) CHO CẢ 8 SỰ KIỆN ====================
DECLARE @s1_3 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000103';
DECLARE @s1_4 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000104';
DECLARE @s3_1 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000301';
DECLARE @s3_2 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000302';
DECLARE @s3_3 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000303';
DECLARE @s4_1 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000401';
DECLARE @s4_2 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000402';
DECLARE @s4_3 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000403';
DECLARE @s5_1 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000501';
DECLARE @s5_2 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000502';
DECLARE @s5_3 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000503';
DECLARE @s6_1 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000601';
DECLARE @s6_2 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000602';
DECLARE @s7_1 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000701';
DECLARE @s7_2 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000702';
DECLARE @s8_1 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000801';
DECLARE @s8_2 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000802';
DECLARE @s8_3 UNIQUEIDENTIFIER = '33333333-3333-7333-8333-000000000803';

-- Event 1: thêm 2 phiên chiều (tổng 4 phiên)
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev1) AND NOT EXISTS (SELECT 1 FROM dbo.event_sessions WHERE id = @s1_3)
INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
(@s1_3, N's1_3', @ev1, N'Kiến trúc Microservices & High-Availability cho 10 triệu người dùng', N'ThS. Nguyễn Quốc Bảo', N'Phòng Hội thảo B2', DATEADD(HOUR, 52, @now), DATEADD(MINUTE, 3210, @now), 0, 3),
(@s1_4, N's1_4', @ev1, N'Panel Talk: Tương lai Kỹ sư Phần mềm trong kỷ nguyên AI Agent', N'Hội đồng Diễn giả Tech Summit', N'Hội trường Grand Ballroom', DATEADD(HOUR, 54, @now), DATEADD(HOUR, 56, @now), 1, 4);

-- Event 3: Cloud Native & DevOps Mastery (3 phiên)
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev3) AND NOT EXISTS (SELECT 1 FROM dbo.event_sessions WHERE id = @s3_1)
INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
(@s3_1, N's3_1', @ev3, N'Thiết kế Cluster Kubernetes Production-ready & Zero-Downtime Deploy', N'Ông Phạm Đức Huy', N'Phòng Google Meet #1 (Main Stage)', DATEADD(HOUR, 24, @now), DATEADD(MINUTE, 1515, @now), 1, 1),
(@s3_2, N's3_2', @ev3, N'Live Lab: Tự động hóa GitOps với ArgoCD & GitHub Actions', N'Nguyễn Hoàng Minh', N'Phòng Google Meet #1 (Main Stage)', DATEADD(MINUTE, 1530, @now), DATEADD(MINUTE, 1605, @now), 1, 2),
(@s3_3, N's3_3', @ev3, N'Observability toàn diện với OpenTelemetry, Grafana & Tối ưu FinOps', N'Bà Trần Thanh Thảo', N'Phòng Google Meet #1 (Q&A)', DATEADD(MINUTE, 1615, @now), DATEADD(HOUR, 28, @now), 0, 3);

-- Event 4: Workshop Thiết kế Hệ thống Di động & Microservices (3 phiên)
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev4) AND NOT EXISTS (SELECT 1 FROM dbo.event_sessions WHERE id = @s4_1)
INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
(@s4_1, N's4_1', @ev4, N'Clean Architecture, Offline-first & Đồng bộ hóa dữ liệu Mobile', N'Lê Bảo Ngọc', N'Phòng Hội nghị Sơn Trà - Tầng 4', DATEADD(HOUR, 72, @now), DATEADD(HOUR, 74, @now), 1, 1),
(@s4_2, N's4_2', @ev4, N'Thiết kế API Gateway, Rate Limiting & Real-time Push (SSE + FCM)', N'ThS. Nguyễn Quốc Bảo', N'Phòng Hội nghị Sơn Trà - Tầng 4', DATEADD(MINUTE, 4455, @now), DATEADD(HOUR, 76, @now), 1, 2),
(@s4_3, N's4_3', @ev4, N'Bảo mật ứng dụng di động chuẩn OWASP Mobile & Case Study Review', N'TS. Võ Minh Trí', N'Phòng Hội nghị Sơn Trà - Tầng 4', DATEADD(MINUTE, 4575, @now), DATEADD(HOUR, 78, @now), 1, 3);

-- Event 5: Diễn đàn Đổi mới Sáng tạo Sinh viên (3 phiên)
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev5) AND NOT EXISTS (SELECT 1 FROM dbo.event_sessions WHERE id = @s5_1)
INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
(@s5_1, N's5_1', @ev5, N'Khai mạc & Triển lãm 45 Đề tài Tốt nghiệp Xuất sắc', N'Ban Tổ chức Diễn đàn ICT', N'Sảnh Triển lãm Tầng 1', DATEADD(DAY, -10, @now), DATEADD(HOUR, -237, @now), 1, 1),
(@s5_2, N's5_2', @ev5, N'Tọa đàm: Từ Đồ án Sinh viên đến Sản phẩm Thương mại hóa', N'Bà Đặng Thùy Linh', N'Hội trường Trung tâm Tầng 3', DATEADD(HOUR, -236, @now), DATEADD(HOUR, -234, @now), 1, 2),
(@s5_3, N's5_3', @ev5, N'Phiên Phỏng vấn nhanh & Trao học bổng Doanh nghiệp', N'Đại diện 15 Doanh nghiệp ICT', N'Khu vực Networking Tầng 2', DATEADD(HOUR, -233, @now), DATEADD(DAY, -9, @now), 0, 3);

-- Event 6: Lễ hội Khởi nghiệp Trẻ Miền Trung (2 phiên)
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev6) AND NOT EXISTS (SELECT 1 FROM dbo.event_sessions WHERE id = @s6_1)
INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
(@s6_1, N's6_1', @ev6, N'Khai hội & Trưng bày 35 Gian hàng Startup Xanh', N'Hội Liên hiệp Thanh niên ĐN', N'Sân khấu Chính Biển Đông', DATEADD(DAY, 7, @now), DATEADD(HOUR, 172, @now), 1, 1),
(@s6_2, N's6_2', @ev6, N'Startup Pitching 5 phút cùng Quỹ Đầu tư Thiên thần', N'Ông Huỳnh Tấn Phát', N'Khu vực Pitching Arena', DATEADD(HOUR, 173, @now), DATEADD(HOUR, 177, @now), 0, 2);

-- Event 7: Hội nghị Thượng đỉnh Fintech & Web3 Vietnam (2 phiên)
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev7) AND NOT EXISTS (SELECT 1 FROM dbo.event_sessions WHERE id = @s7_1)
INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
(@s7_1, N's7_1', @ev7, N'An ninh Thanh toán Số, eKYC sinh trắc học & Chống gian lận AI', N'TS. Võ Minh Trí', N'Grand Hall - Tầng 2', DATEADD(DAY, 30, @now), DATEADD(HOUR, 723, @now), 1, 1),
(@s7_2, N's7_2', @ev7, N'Quản trị Rủi ro & Tuân thủ Pháp lý cho Nền tảng Fintech 2026', N'Bà Nguyễn Ngọc Trâm', N'Grand Hall - Tầng 2', DATEADD(HOUR, 724, @now), DATEADD(HOUR, 727, @now), 1, 2);

-- Event 8: Workshop Kỹ năng Phỏng vấn & Xây dựng CV IT (3 phiên)
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev8) AND NOT EXISTS (SELECT 1 FROM dbo.event_sessions WHERE id = @s8_1)
INSERT INTO dbo.event_sessions (id, legacy_code, event_id, title, speaker_name, room, start_time, end_time, is_mandatory, sort_order) VALUES
(@s8_1, N's8_1', @ev8, N'Giải phẫu CV IT chuẩn ATS & Bí quyết vượt vòng lọc hồ sơ trong 30 giây', N'Bùi Thanh Trúc', N'Phòng Seminar 201', DATEADD(DAY, 5, @now), DATEADD(MINUTE, 7275, @now), 1, 1),
(@s8_2, N's8_2', @ev8, N'Chiến thuật Giải thuật LeetCode & Live Coding không áp lực', N'Ông Trần Gia Khánh', N'Phòng Seminar 201', DATEADD(MINUTE, 7290, @now), DATEADD(MINUTE, 7365, @now), 1, 2),
(@s8_3, N's8_3', @ev8, N'Thực hành Mock Interview 1-1 & Sửa CV trực tiếp cùng Mentor', N'Đội ngũ Tech Lead & HR Partner', N'Khu vực Co-working Tầng 2', DATEADD(MINUTE, 7380, @now), DATEADD(HOUR, 124, @now), 1, 3);

-- ==================== 3. BỔ SUNG DIỄN GIẢ (SPEAKERS) CHO TOÀN BỘ SỰ KIỆN ====================
DECLARE @sp4 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000004';
DECLARE @sp5 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000005';
DECLARE @sp6 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000006';
DECLARE @sp7 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000007';
DECLARE @sp8 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000008';
DECLARE @sp9 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000009';
DECLARE @sp10 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000010';
DECLARE @sp11 UNIQUEIDENTIFIER = '34444444-4444-7444-8444-000000000011';

IF NOT EXISTS (SELECT 1 FROM dbo.speakers WHERE id = @sp4)
INSERT INTO dbo.speakers (id, full_name, title_org, bio) VALUES
(@sp4,  N'ThS. Nguyễn Quốc Bảo',  N'Staff Backend Architect @ VNG Cloud',    N'12 năm kinh nghiệm thiết kế hệ thống phân tán chịu tải cao và thanh toán thời gian thực.'),
(@sp5,  N'Ông Phạm Đức Huy',      N'CNCF Ambassador & Principal SRE',      N'Chuyên gia Kubernetes, hạ tầng Multi-cloud và tối ưu vận hành DevOps quy mô doanh nghiệp.'),
(@sp6,  N'Bà Trần Thanh Thảo',    N'Lead Cloud Architect @ AWS Partner',   N'Tư vấn kiến trúc Observability, bảo mật đám mây và chiến lược tối ưu chi phí FinOps.'),
(@sp7,  N'TS. Võ Minh Trí',       N'Giám đốc An toàn Thông tin @ CyberVN', N'Chuyên gia kiểm thử xâm nhập OWASP Mobile, bảo mật giao dịch Fintech và mật mã ứng dụng.'),
(@sp8,  N'Bà Đặng Thùy Linh',     N'Co-Founder @ Danang Tech Incubator',   N'Cố vấn khởi nghiệp đổi mới sáng tạo cho hơn 60 nhóm dự án sinh viên miền Trung.'),
(@sp9,  N'Ông Huỳnh Tấn Phát',    N'Investment Partner @ Central Ventures',N'Nhà đầu tư thiên thần tập trung vào SaaS, EdTech và giải pháp chuyển đổi số.'),
(@sp10, N'Bà Nguyễn Ngọc Trâm',   N'Head of Risk & Compliance @ PayFlow',  N'Chuyên gia quản trị rủi ro thanh toán số và khung pháp lý tài chính công nghệ.'),
(@sp11, N'Ông Trần Gia Khánh',    N'Senior Software Engineer @ Grab',      N'Mentor phỏng vấn kỹ thuật, tác giả chuỗi bài viết về Cấu trúc dữ liệu & System Design.');

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev1) AND NOT EXISTS (SELECT 1 FROM dbo.event_speakers WHERE event_id = @ev1 AND speaker_id = @sp4)
    INSERT INTO dbo.event_speakers (event_id, speaker_id, session_id, speaker_role, sort_order) VALUES (@ev1, @sp4, @s1_3, N'Diễn giả chuyên đề', 3);
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev3) AND NOT EXISTS (SELECT 1 FROM dbo.event_speakers WHERE event_id = @ev3 AND speaker_id = @sp5)
    INSERT INTO dbo.event_speakers (event_id, speaker_id, session_id, speaker_role, sort_order) VALUES (@ev3, @sp5, @s3_1, N'Keynote Speaker', 1), (@ev3, @sp6, @s3_3, N'Diễn giả chuyên đề', 2);
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev4) AND NOT EXISTS (SELECT 1 FROM dbo.event_speakers WHERE event_id = @ev4 AND speaker_id = @sp4)
    INSERT INTO dbo.event_speakers (event_id, speaker_id, session_id, speaker_role, sort_order) VALUES (@ev4, @sp4, @s4_2, N'Giảng viên chính', 1), (@ev4, @sp7, @s4_3, N'Chuyên gia Bảo mật', 2);
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev5) AND NOT EXISTS (SELECT 1 FROM dbo.event_speakers WHERE event_id = @ev5 AND speaker_id = @sp8)
    INSERT INTO dbo.event_speakers (event_id, speaker_id, session_id, speaker_role, sort_order) VALUES (@ev5, @sp8, @s5_2, N'Diễn giả Tọa đàm', 1);
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev6) AND NOT EXISTS (SELECT 1 FROM dbo.event_speakers WHERE event_id = @ev6 AND speaker_id = @sp9)
    INSERT INTO dbo.event_speakers (event_id, speaker_id, session_id, speaker_role, sort_order) VALUES (@ev6, @sp9, @s6_2, N'Trưởng ban Giám khảo', 1);
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev7) AND NOT EXISTS (SELECT 1 FROM dbo.event_speakers WHERE event_id = @ev7 AND speaker_id = @sp7)
    INSERT INTO dbo.event_speakers (event_id, speaker_id, session_id, speaker_role, sort_order) VALUES (@ev7, @sp7, @s7_1, N'Keynote Speaker', 1), (@ev7, @sp10, @s7_2, N'Diễn giả chính', 2);
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev8) AND NOT EXISTS (SELECT 1 FROM dbo.event_speakers WHERE event_id = @ev8 AND speaker_id = @sp11)
    INSERT INTO dbo.event_speakers (event_id, speaker_id, session_id, speaker_role, sort_order) VALUES (@ev8, @sp11, @s8_2, N'Mentor Kỹ thuật', 1);

-- ==================== 4. BỔ SUNG QUESTS CHO CÁC SỰ KIỆN KHÁC ====================
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev1) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE legacy_code = N'q_ev1_1')
INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
('66666666-6666-7666-8666-000000000101', N'q_ev1_1', @ev1, N'Check-in sớm tại Grand Ballroom', N'Quét vé QR trước giờ khai mạc Tech Summit để nhận huy hiệu Người tiên phong.', 60, 1, N'Quét mã QR tại sảnh chính', N'ACTIVE'),
('66666666-6666-7666-8666-000000000102', N'q_ev1_2', @ev1, N'Tham dự phiên Keynote GenAI', N'Tham gia đầy đủ phiên Keynote buổi sáng và gửi 1 câu hỏi cho diễn giả.', 90, 1, N'Xác nhận qua ứng dụng', N'ACTIVE'),
('66666666-6666-7666-8666-000000000103', N'q_ev1_3', @ev1, N'Trải nghiệm 4 gian hàng triển lãm', N'Ghé thăm khu vực gian hàng công nghệ đối tác tại sảnh Ariyana.', 120, 2, N'Quét QR tại gian hàng', N'ACTIVE'),
('66666666-6666-7666-8666-000000000104', N'q_ev1_4', @ev1, N'Kết nối 3 chuyên gia qua Smart Match', N'Gửi lời mời kết nối với ít nhất 3 khách mời cùng lĩnh vực công nghệ.', 100, 1, N'Tự động ghi nhận Smart Match', N'ACTIVE');

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev3) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE legacy_code = N'q_ev3_1')
INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
('66666666-6666-7666-8666-000000000301', N'q_ev3_1', @ev3, N'Tham gia phòng họp trực tuyến đúng giờ', N'Điểm danh trong 10 phút đầu tiên của phiên Cloud Native & DevOps.', 50, 1, N'Điểm danh trực tuyến', N'ACTIVE'),
('66666666-6666-7666-8666-000000000302', N'q_ev3_2', @ev3, N'Hoàn thành bài thực hành GitOps Live Lab', N'Triển khai thành công ứng dụng mẫu trên cluster demo cùng diễn giả.', 120, 2, N'Gửi link repo hoặc xác nhận hoàn thành', N'ACTIVE'),
('66666666-6666-7666-8666-000000000303', N'q_ev3_3', @ev3, N'Đặt câu hỏi Q&A cho chuyên gia SRE', N'Gửi câu hỏi thảo luận về Kubernetes hoặc FinOps qua Trợ lý AI.', 70, 1, N'Gửi qua giao diện AI Assistant', N'ACTIVE');

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev5) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE legacy_code = N'q_ev5_1')
INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
('66666666-6666-7666-8666-000000000501', N'q_ev5_1', @ev5, N'Bình chọn Đề tài Sinh viên Ấn tượng nhất', N'Tham quan gian trưng bày đồ án và bình chọn đội thi yêu thích.', 80, 1, N'Bình chọn trên ứng dụng', N'ACTIVE'),
('66666666-6666-7666-8666-000000000502', N'q_ev5_2', @ev5, N'Lưu giữ kỷ niệm trên Event Memory', N'Chia sẻ cảm nhận sau diễn đàn vào Hộp thời gian cộng đồng.', 70, 1, N'Tạo Time Capsule', N'ACTIVE');

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev8) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE legacy_code = N'q_ev8_1')
INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
('66666666-6666-7666-8666-000000000801', N'q_ev8_1', @ev8, N'Hoàn thiện Review CV 1-1 cùng Recruiter', N'Nhận góp ý chỉnh sửa trực tiếp bản CV cá nhân tại bàn HR Link.', 100, 1, N'Xác nhận tại bàn tư vấn', N'ACTIVE'),
('66666666-6666-7666-8666-000000000802', N'q_ev8_2', @ev8, N'Hoàn thành thử thách Mock Interview 15 phút', N'Trả lời trực tiếp 1 bài toán thuật toán hoặc thiết kế hệ thống cùng Mentor.', 150, 1, N'Mentor xác nhận', N'ACTIVE'),
('66666666-6666-7666-8666-000000000803', N'q_ev8_3', @ev8, N'Kết nối với 2 bạn cùng mục tiêu nghề nghiệp', N'Mở rộng mạng lưới bạn học luyện phỏng vấn qua Smart Match.', 75, 1, N'Smart Match tự động ghi nhận', N'ACTIVE');

-- ==================== 5. BỔ SUNG SECRET MISSIONS CHO EVENT 1 & GIA HẠN EVENT 2 ====================
UPDATE dbo.secret_missions
SET deadline_at = DATEADD(DAY, 7, @now),
    updated_at = @now
WHERE legacy_code IN (N'sm_1', N'sm_2', N'sm_3') AND deadline_at < @now;

DECLARE @sm1_1 UNIQUEIDENTIFIER = '77777777-7777-7777-8777-000000000101';
DECLARE @sm1_2 UNIQUEIDENTIFIER = '77777777-7777-7777-8777-000000000102';
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev1) AND NOT EXISTS (SELECT 1 FROM dbo.secret_missions WHERE id = @sm1_1)
BEGIN
    INSERT INTO dbo.secret_missions (id, legacy_code, event_id, title, description, target_action, difficulty, reward_points, badge_name, deadline_at) VALUES
    (@sm1_1, N'sm_ev1_1', @ev1, N'Mật vụ: Dấu ấn Kiến trúc sư Tech Summit', N'Tìm bảng sơ đồ kiến trúc hệ thống đặt gần khu vực triển lãm đối tác và ghi lại 3 từ khóa chính được tô đậm.', N'Nhập 3 từ khóa hoặc chụp ảnh bảng kiến trúc', N'MEDIUM', 200, N'Kiến trúc sư Tinh anh', DATEADD(DAY, 5, @now)),
    (@sm1_2, N'sm_ev1_2', @ev1, N'Mật vụ: Câu hỏi Vàng cho Keynote', N'Đặt một câu hỏi chuyên sâu trong phiên Panel Talk buổi chiều và chụp ảnh check-in tại Grand Ballroom.', N'Tải ảnh minh chứng tại Grand Ballroom', N'EASY', 150, N'Khách mời Năng nổ', DATEADD(DAY, 5, @now));

    INSERT INTO dbo.secret_mission_hints (mission_id, hint_level, hint_text) VALUES
    (@sm1_1, 1, N'Gợi ý 1: Di chuyển về phía sảnh triển lãm bên trái lối vào Grand Ballroom.'),
    (@sm1_1, 2, N'Gợi ý 2: Bảng kiến trúc nằm ngay cạnh gian hàng Cloud & AI Showcase.'),
    (@sm1_1, 3, N'Gợi ý 3: Chú ý 3 từ khóa màu tím ở trung tâm sơ đồ: Scalable, Resilient, Intelligent.'),
    (@sm1_2, 1, N'Gợi ý 1: Phiên Panel Talk diễn ra từ khung giờ chiều tại Hội trường Grand Ballroom.'),
    (@sm1_2, 2, N'Gợi ý 2: Bạn có thể đặt câu hỏi trực tiếp qua micro hoặc qua mục Trợ lý AI.'),
    (@sm1_2, 3, N'Gợi ý 3: Chụp ảnh check-in tại hội trường và gửi bằng chứng để BTC duyệt thưởng.');
END

-- ==================== 6. BỔ SUNG BẢN ĐỒ LIVE MAP CHO EVENT 1, 4, 5, 8 ====================
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev1) AND NOT EXISTS (SELECT 1 FROM dbo.map_markers WHERE legacy_code = N'm_ev1_1')
INSERT INTO dbo.map_markers (legacy_code, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
(N'm_ev1_1', @ev1, N'Hội trường Grand Ballroom',           N'STAGE',   0.5000, 0.2000, N'Keynote khai mạc & Panel Talk Xu hướng 2026'),
(N'm_ev1_2', @ev1, N'Phòng Hội thảo A1 (GenAI Mobile)',    N'ROOM',    0.2400, 0.4400, N'Chuyên đề GenAI trong phát triển di động'),
(N'm_ev1_3', @ev1, N'Phòng Hội thảo B2 (Microservices)',   N'ROOM',    0.7600, 0.4400, N'Kiến trúc chịu tải 10 triệu người dùng'),
(N'm_ev1_4', @ev1, N'Khu Triển lãm 20+ Gian hàng ICT',     N'BOOTH',   0.5000, 0.5600, N'Trải nghiệm demo sản phẩm & săn quà Quest'),
(N'm_ev1_5', @ev1, N'Khu Tea-break & Cà phê Ariyana',      N'FOOD',    0.1800, 0.7200, N'Phục vụ bánh ngọt, trái cây và cà phê miễn phí'),
(N'm_ev1_6', @ev1, N'Quầy Lễ tân & Hỗ trợ Check-in QR',    N'SUPPORT', 0.5000, 0.8600, N'Hỗ trợ check-in, cấp thẻ và giải đáp thắc mắc'),
(N'm_ev1_7', @ev1, N'Khu Vệ sinh & Thang máy sảnh Đông',   N'WC',      0.8500, 0.7400, N'Gần lối ra bãi giữ xe tầng hầm');

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev4) AND NOT EXISTS (SELECT 1 FROM dbo.map_markers WHERE legacy_code = N'm_ev4_1')
INSERT INTO dbo.map_markers (legacy_code, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
(N'm_ev4_1', @ev4, N'Phòng Hội nghị Sơn Trà - Tầng 4',     N'STAGE',   0.5000, 0.2800, N'Workshop Thực hành Kiến trúc Di động & Microservices'),
(N'm_ev4_2', @ev4, N'Bàn Check-in & Nhận Tài liệu In',     N'SUPPORT', 0.5000, 0.8200, N'Quét vé QR & xác nhận danh sách chờ Waitlist'),
(N'm_ev4_3', @ev4, N'Khu Tea-break Tầng 4',                N'FOOD',    0.2000, 0.6200, N'Cà phê & bánh ngọt giữa giờ'),
(N'm_ev4_4', @ev4, N'Khu Vệ sinh Tầng 4',                  N'WC',      0.8400, 0.6200, N'Cuối hành lang phía Nam'),
(N'm_ev4_5', @ev4, N'Lối Thoát hiểm & Thang máy',          N'EXIT',    0.1500, 0.8800, N'Thang máy khách sạn Mường Thanh Luxury');

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev5) AND NOT EXISTS (SELECT 1 FROM dbo.map_markers WHERE legacy_code = N'm_ev5_1')
INSERT INTO dbo.map_markers (legacy_code, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
(N'm_ev5_1', @ev5, N'Hội trường Trung tâm Tầng 3',         N'STAGE',   0.5000, 0.2400, N'Tọa đàm Khởi nghiệp & Trao giải Đồ án'),
(N'm_ev5_2', @ev5, N'Sảnh Triển lãm 45 Đề tài Sinh viên',  N'BOOTH',   0.5000, 0.5400, N'Trưng bày sản phẩm công nghệ & bình chọn'),
(N'm_ev5_3', @ev5, N'Khu Phỏng vấn Doanh nghiệp Tầng 2',   N'ROOM',    0.2600, 0.4800, N'Phỏng vấn thực tập trực tiếp với 15 công ty ICT'),
(N'm_ev5_4', @ev5, N'Quầy Hỗ trợ & Cấp Chứng nhận',        N'SUPPORT', 0.5000, 0.8400, N'Hỗ trợ sinh viên & xác nhận Event Memory');

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev8) AND NOT EXISTS (SELECT 1 FROM dbo.map_markers WHERE legacy_code = N'm_ev8_1')
INSERT INTO dbo.map_markers (legacy_code, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
(N'm_ev8_1', @ev8, N'Phòng Seminar 201 (Học phần chính)',  N'STAGE',   0.5000, 0.2500, N'Workshop Giải phẫu CV & Chiến thuật LeetCode'),
(N'm_ev8_2', @ev8, N'Khu Co-working Sửa CV 1-1',           N'BOOTH',   0.3000, 0.5600, N'Chuyên gia HR Link & Tech Lead góp ý trực tiếp'),
(N'm_ev8_3', @ev8, N'Phòng Mock Interview 202',            N'ROOM',    0.7400, 0.5600, N'Phỏng vấn thử 15 phút cùng Mentor'),
(N'm_ev8_4', @ev8, N'Khu Nước uống & Nghỉ giải lao',       N'FOOD',    0.2000, 0.7800, N'Nước suối, trà và cà phê miễn phí'),
(N'm_ev8_5', @ev8, N'Bàn Đón tiếp & Check-in QR',          N'SUPPORT', 0.5000, 0.8800, N'Nhận bộ tài liệu 100 câu hỏi phỏng vấn');

-- ==================== 7. BỔ SUNG FAQ THEO TỪNG SỰ KIỆN CHO TRỢ LÝ AI ====================
IF NOT EXISTS (SELECT 1 FROM dbo.ai_quick_suggestions WHERE legacy_code = N'faq_ev1_1')
INSERT INTO dbo.ai_quick_suggestions (legacy_code, event_id, category, question_text, answer_text, source_reference, sort_order) VALUES
(N'faq_ev1_1', @ev1, N'Lịch trình Tech Summit', N'Tech Summit Danang 2026 có những phiên nào nổi bật?', N'Sự kiện có 4 phiên chính: Khai mạc & Xu hướng Công nghệ 2026 (TS. Lê Anh Tuấn), Ứng dụng GenAI vào Mobile (Bà Hoàng Mai Linh), Kiến trúc Microservices 10M users (ThS. Nguyễn Quốc Bảo) và Panel Talk AI Agent tại Grand Ballroom.', N'Chương trình chính thức Tech Summit 2026', 11),
(N'faq_ev3_1', @ev3, N'Tham dự trực tuyến', N'Làm sao lấy link Google Meet cho Hội thảo Cloud Native?', N'Sau khi đăng ký vé, đường dẫn Google Meet & Hub Live sẽ mở khóa trước giờ bắt đầu 15 phút ngay trong mục Vé của tôi và gửi nhắc nhở qua thông báo đẩy.', N'Hướng dẫn sự kiện trực tuyến Cloud Native', 12),
(N'faq_ev4_1', @ev4, N'Danh sách chờ Workshop', N'Workshop Thiết kế Hệ thống Di động hết chỗ thì làm sao đăng ký?', N'Bạn hãy bấm vào nút Tham gia Danh sách chờ (Waitlist) ngay tại trang chi tiết sự kiện. Khi có người hủy vé, hệ thống tự động gửi lời mời nhận chỗ (Seat Offer) giữ ghế trong 15 phút theo thứ tự FIFO.', N'Chính sách Smart Seat Recovery - Workshop Event 4', 13),
(N'faq_ev8_1', @ev8, N'Chuẩn bị Workshop CV', N'Tham dự Workshop Phỏng vấn & CV IT cần chuẩn bị gì?', N'Bạn chỉ cần mang theo 1 bản CV cá nhân (PDF trên điện thoại/laptop hoặc in giấy) và vé QR điện tử trên app để được Tech Recruiter và Mentor góp ý 1-1 miễn phí.', N'Thông báo chuẩn bị Workshop Kỹ năng Phỏng vấn', 14);
GO
