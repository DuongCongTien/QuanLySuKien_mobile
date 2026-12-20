-- ============================================================================
-- V13__fill_missing_event_details_quests_missions.sql
-- Bổ sung toàn bộ thông tin còn thiếu cho các sự kiện đang hiển thị:
--   - event_10: Diễn giả, Sơ đồ mặt bằng 2D, FAQ, Nhiệm vụ Quest, Secret Mission
--   - event_11, event_12, event_13 (ngày 21/12/2026): Nhiệm vụ Quest & Secret Mission
--   - event_4, event_8: Nhiệm vụ Quest & Secret Mission
--   - event_6: Sơ đồ mặt bằng 2D & FAQ
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

DECLARE @ev4  UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000004';
DECLARE @ev6  UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000006';
DECLARE @ev8  UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000008';
DECLARE @ev10 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000010';
DECLARE @ev11 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000011';
DECLARE @ev12 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000012';
DECLARE @ev13 UNIQUEIDENTIFIER = '22222222-2222-7222-8222-000000000013';

-- ==================== 1. BỔ SUNG DIỄN GIẢ, BẢN ĐỒ, FAQ CHO event_10 ====================
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev10)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.event_speakers WHERE event_id = @ev10)
    BEGIN
        IF NOT EXISTS (SELECT 1 FROM dbo.speakers WHERE id = '55555555-5555-7555-8555-000000001001')
            INSERT INTO dbo.speakers (id, full_name, title_org, bio) VALUES
            ('55555555-5555-7555-8555-000000001001', N'TS. Nguyễn Minh Hoàng', N'Google Developer Expert – Android & Kotlin', N'Chuyên gia kiến trúc Kotlin Multiplatform và tối ưu hiệu năng ứng dụng di động.'),
            ('55555555-5555-7555-8555-000000001002', N'KS. Phạm Gia Huy', N'Principal Mobile Security Engineer', N'Chuyên gia bảo mật OWASP Mobile, Android Keystore và CI/CD cho đội ngũ lớn.');

        INSERT INTO dbo.event_speakers (event_id, speaker_id, speaker_role, sort_order) VALUES
        (@ev10, '55555555-5555-7555-8555-000000001001', N'Diễn giả Keynote', 1),
        (@ev10, '55555555-5555-7555-8555-000000001002', N'Diễn giả Workshop', 2);
    END

    IF NOT EXISTS (SELECT 1 FROM dbo.map_markers WHERE event_id = @ev10)
    BEGIN
        INSERT INTO dbo.map_markers (id, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
        ('77777777-7777-7777-8777-000000001001', @ev10, N'Grand Ballroom (Keynote)', N'STAGE', 0.50, 0.22, N'Keynote: Tương lai Android & Kotlin Multiplatform'),
        ('77777777-7777-7777-8777-000000001002', @ev10, N'Phòng Lab B1 (Security)', N'ROOM', 0.25, 0.48, N'Workshop thực hành Android Keystore & 60fps'),
        ('77777777-7777-7777-8777-000000001003', @ev10, N'Khu Demo Ứng dụng Mobile', N'BOOTH', 0.75, 0.48, N'Trải nghiệm trực tiếp các dự án Kotlin & Compose'),
        ('77777777-7777-7777-8777-000000001004', @ev10, N'Quầy Check-in & Quà tặng', N'SUPPORT', 0.50, 0.80, N'Quét mã QR vé & nhận áo thun sự kiện');
    END

    IF NOT EXISTS (SELECT 1 FROM dbo.ai_quick_suggestions WHERE event_id = @ev10)
    BEGIN
        INSERT INTO dbo.ai_quick_suggestions (legacy_code, event_id, category, question_text, answer_text, source_reference, sort_order) VALUES
        (N'faq_ev10_1', @ev10, N'Nội dung', N'Hội nghị Kotlin Multiplatform Summit có phiên thực hành trực tiếp không?', N'Có. Phiên Workshop thực hành bảo mật Keystore & tối ưu 60fps diễn ra tại Phòng Lab B1 ngay sau phiên Keynote.', N'Chương trình Vietnam Mobile Summit 2026', 1),
        (N'faq_ev10_2', @ev10, N'Vé tham dự', N'Sinh viên tham dự Vietnam Mobile Summit có mất phí không?', N'Sự kiện hoàn toàn miễn phí cho sinh viên và kỹ sư công nghệ đăng ký vé QR trên Smart Event Hub.', N'Thông báo BTC Mobile Summit', 2);
    END
END

-- ==================== 2. BỔ SUNG BẢN ĐỒ & FAQ CHO event_6 ====================
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev6)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM dbo.map_markers WHERE event_id = @ev6)
    BEGIN
        INSERT INTO dbo.map_markers (id, event_id, title, marker_type, x_percent, y_percent, current_activity) VALUES
        ('77777777-7777-7777-8777-000000000601', @ev6, N'Sân khấu Chính', N'STAGE', 0.50, 0.24, N'Sự kiện đã tạm hoãn/hủy theo thông báo BTC'),
        ('77777777-7777-7777-8777-000000000602', @ev6, N'Khu Triển lãm Startup', N'BOOTH', 0.74, 0.52, N'Đã đóng cửa'),
        ('77777777-7777-7777-8777-000000000603', @ev6, N'Bàn Hỗ trợ Thông tin', N'SUPPORT', 0.50, 0.80, N'Hỗ trợ hoàn đổi vé & giải đáp');
    END

    IF NOT EXISTS (SELECT 1 FROM dbo.ai_quick_suggestions WHERE event_id = @ev6)
    BEGIN
        INSERT INTO dbo.ai_quick_suggestions (legacy_code, event_id, category, question_text, answer_text, source_reference, sort_order) VALUES
        (N'faq_ev6_1', @ev6, N'Trạng thái', N'Vì sao Lễ hội Khởi nghiệp Trẻ Miền Trung có trạng thái Đã hủy?', N'Sự kiện tạm hủy do thay đổi kế hoạch địa điểm của Ban tổ chức. Người tham dự sẽ được ưu tiên chuyển sang Ngày hội Khởi nghiệp ngày 21/12/2026.', N'Thông báo điều chỉnh lịch BTC', 1);
    END
END

-- ==================== 3. BỔ SUNG QUEST CHO event_4, event_8, event_10, event_11, event_12, event_13 ====================
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev11) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE event_id = @ev11 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
    ('61111111-1111-7111-8111-000000001101', N'q_ev11_1', @ev11, N'Check-in sớm nhận Cà phê sáng', N'Quét mã QR vé tại Sảnh Hội trường Khu A trước 07:15 sáng ngày 21/12/2026.', 50, 1, N'Tự động xác nhận khi BTC quét mã QR vé', N'ACTIVE'),
    ('61111111-1111-7111-8111-000000001102', N'q_ev11_2', @ev11, N'Đặt câu hỏi cho Diễn giả Android', N'Gửi ít nhất 1 câu hỏi kỹ thuật về MVVM hoặc CameraX trong phiên thảo luận.', 80, 1, N'Xác nhận tại bàn điều phối hoặc trên ứng dụng', N'ACTIVE');
END

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev12) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE event_id = @ev12 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
    ('61111111-1111-7111-8111-000000001201', N'q_ev12_1', @ev12, N'Khám phá 3 Gian hàng Demo AI', N'Tham quan và trải nghiệm ít nhất 3 sản phẩm tại Khu Gian hàng Demo AI.', 100, 1, N'Check-in tại khu triển lãm AI', N'ACTIVE'),
    ('61111111-1111-7111-8111-000000001202', N'q_ev12_2', @ev12, N'Kết nối 2 người bạn cùng quan tâm AI', N'Sử dụng Smart Match để kết nối thành công với 2 người tham dự mới.', 70, 1, N'Xác nhận qua Smart Match', N'ACTIVE');
END

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev13) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE event_id = @ev13 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
    ('61111111-1111-7111-8111-000000001301', N'q_ev13_1', @ev13, N'Cổ vũ Chung kết Pitching Top 10', N'Tham dự trọn vẹn phiên Pitching từ 10:00 đến 12:00 tại Sân khấu Tầng 2.', 80, 1, N'Xác nhận check-in tại sân khấu', N'ACTIVE'),
    ('61111111-1111-7111-8111-000000001302', N'q_ev13_2', @ev13, N'Gửi lời chúc Time Capsule cho Startup', N'Tạo 1 Hộp thời gian (Time Capsule) gửi thông điệp tới đội khởi nghiệp bạn yêu thích.', 90, 1, N'Hoàn tất niêm phong Time Capsule', N'ACTIVE');
END

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev10) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE event_id = @ev10 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
    ('61111111-1111-7111-8111-000000001001', N'q_ev10_1', @ev10, N'Check-in Mobile Summit 2026', N'Quét vé QR tại Quầy Check-in để nhận áo thun và bộ sticker Kotlin.', 60, 1, N'Quét mã QR tại cổng', N'ACTIVE'),
    ('61111111-1111-7111-8111-000000001002', N'q_ev10_2', @ev10, N'Hoàn thành bài Lab Bảo mật Keystore', N'Tham gia thực hành cùng KS. Phạm Gia Huy tại Phòng Lab B1.', 120, 1, N'Xác nhận hoàn thành bài Lab', N'ACTIVE');
END

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev4) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE event_id = @ev4 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
    ('61111111-1111-7111-8111-000000000401', N'q_ev4_1', @ev4, N'Check-in Workshop Microservices', N'Hoàn tất quét mã QR tại sảnh đón khách của Workshop.', 50, 1, N'Quét QR check-in', N'ACTIVE'),
    ('61111111-1111-7111-8111-000000000402', N'q_ev4_2', @ev4, N'Vẽ sơ đồ kiến trúc hệ thống', N'Tham gia thảo luận nhóm thiết kế kiến trúc chịu tải cao cùng diễn giả.', 100, 1, N'Xác nhận từ điều phối viên', N'ACTIVE');
END

IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev8) AND NOT EXISTS (SELECT 1 FROM dbo.quests WHERE event_id = @ev8 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.quests (id, legacy_code, event_id, title, description, points, max_attempts, verification_method, status) VALUES
    ('61111111-1111-7111-8111-000000000801', N'q_ev8_1', @ev8, N'Review CV 1-1 cùng Mentor', N'Hoàn thành phiên góp ý CV chuẩn quốc tế với chuyên gia nhân sự.', 80, 1, N'Xác nhận tại bàn Mentor', N'ACTIVE'),
    ('61111111-1111-7111-8111-000000000802', N'q_ev8_2', @ev8, N'Thử sức Phỏng vấn thử (Mock Interview)', N'Tham gia 1 lượt phỏng vấn kỹ thuật 15 phút tại Phòng Thực hành.', 110, 1, N'Xác nhận từ Mentor phỏng vấn', N'ACTIVE');
END

-- ==================== 4. BỔ SUNG SECRET MISSIONS + GỢI Ý CHO CÁC SỰ KIỆN TRÊN ====================
DECLARE @sm11 UNIQUEIDENTIFIER = '62222222-2222-7222-8222-000000001101';
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev11) AND NOT EXISTS (SELECT 1 FROM dbo.secret_missions WHERE event_id = @ev11 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.secret_missions (id, legacy_code, event_id, title, description, target_action, difficulty, reward_points, badge_name, badge_icon, deadline_at, is_active)
    VALUES (@sm11, N'sm_ev11_1', @ev11, N'Mật mã Cà phê Công nghệ', N'Tìm biểu tượng QR ẩn tại Khu Cà phê sáng và chụp ảnh check-in cùng 1 người bạn mới.', N'Gửi ảnh check-in hoặc mã bí mật tìm được tại quầy cà phê sáng', N'EASY', 120, N'Thợ săn Bình minh Tech', N'ic_badge_detective', CAST('2026-12-21T04:00:00.000' AS DATETIME2(3)), 1);

    INSERT INTO dbo.secret_mission_hints (mission_id, hint_level, hint_text) VALUES
    (@sm11, 1, N'Hãy nhìn lên bản đồ 2D để tìm khu vực phục vụ cà phê và điểm tâm buổi sáng.'),
    (@sm11, 2, N'Mật mã được in trên tấm standee nhỏ ngay cạnh quầy pha chế.');
END

DECLARE @sm12 UNIQUEIDENTIFIER = '62222222-2222-7222-8222-000000001201';
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev12) AND NOT EXISTS (SELECT 1 FROM dbo.secret_missions WHERE event_id = @ev12 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.secret_missions (id, legacy_code, event_id, title, description, target_action, difficulty, reward_points, badge_name, badge_icon, deadline_at, is_active)
    VALUES (@sm12, N'sm_ev12_1', @ev12, N'Truy tìm Tác tử AI Bí ẩn', N'Trải nghiệm demo tại Khu Gian hàng AI và tìm ra từ khóa bí mật của diễn đàn.', N'Gửi ảnh chụp tại gian hàng AI hoặc từ khóa bí mật từ Trợ lý AI', N'MEDIUM', 160, N'Nhà Tiên phong GenAI', N'ic_badge_detective', CAST('2026-12-21T08:00:00.000' AS DATETIME2(3)), 1);

    INSERT INTO dbo.secret_mission_hints (mission_id, hint_level, hint_text) VALUES
    (@sm12, 1, N'Ghé thăm Khu Gian hàng Demo AI ở phía Đông trên Sơ đồ mặt bằng 2D.'),
    (@sm12, 2, N'Chụp ảnh cùng bảng trưng bày giải pháp AI và gửi minh chứng trên ứng dụng.');
END

DECLARE @sm13 UNIQUEIDENTIFIER = '62222222-2222-7222-8222-000000001301';
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev13) AND NOT EXISTS (SELECT 1 FROM dbo.secret_missions WHERE event_id = @ev13 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.secret_missions (id, legacy_code, event_id, title, description, target_action, difficulty, reward_points, badge_name, badge_icon, deadline_at, is_active)
    VALUES (@sm13, N'sm_ev13_1', @ev13, N'Nhà Đầu tư Bí mật', N'Giao lưu với 1 đội thi Startup bất kỳ và ghi lại ý tưởng ấn tượng nhất bạn nghe được.', N'Gửi mô tả ngắn hoặc ảnh chụp cùng gian hàng đội thi Startup', N'MEDIUM', 150, N'Thiên thần Khởi nghiệp', N'ic_badge_detective', CAST('2026-12-21T10:00:00.000' AS DATETIME2(3)), 1);

    INSERT INTO dbo.secret_mission_hints (mission_id, hint_level, hint_text) VALUES
    (@sm13, 1, N'Các đội thi trưng bày sản phẩm xung quanh Sân khấu Pitching Tầng 2.'),
    (@sm13, 2, N'Hỏi đội thi về bài toán họ đang giải quyết và gửi tóm tắt làm minh chứng.');
END

DECLARE @sm10 UNIQUEIDENTIFIER = '62222222-2222-7222-8222-000000001001';
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev10) AND NOT EXISTS (SELECT 1 FROM dbo.secret_missions WHERE event_id = @ev10 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.secret_missions (id, legacy_code, event_id, title, description, target_action, difficulty, reward_points, badge_name, badge_icon, deadline_at, is_active)
    VALUES (@sm10, N'sm_ev10_1', @ev10, N'Thử thách Kotlin Master', N'Ghé Khu Demo Ứng dụng Mobile, trải nghiệm ứng dụng mẫu và chụp ảnh check-in.', N'Gửi ảnh chụp tại Khu Demo Mobile hoặc chia sẻ tính năng ấn tượng nhất', N'MEDIUM', 140, N'Chiến binh Kotlin', N'ic_badge_detective', CAST('2026-12-30T10:00:00.000' AS DATETIME2(3)), 1);

    INSERT INTO dbo.secret_mission_hints (mission_id, hint_level, hint_text) VALUES
    (@sm10, 1, N'Tìm vị trí Khu Demo Ứng dụng Mobile trên Sơ đồ mặt bằng 2D.'),
    (@sm10, 2, N'Gửi ảnh check-in hoặc dòng mô tả ngắn về trải nghiệm của bạn.');
END

DECLARE @sm4 UNIQUEIDENTIFIER = '62222222-2222-7222-8222-000000000401';
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev4) AND NOT EXISTS (SELECT 1 FROM dbo.secret_missions WHERE event_id = @ev4 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.secret_missions (id, legacy_code, event_id, title, description, target_action, difficulty, reward_points, badge_name, badge_icon, deadline_at, is_active)
    VALUES (@sm4, N'sm_ev4_1', @ev4, N'Giải mã Kiến trúc Microservices', N'Ghi lại 1 bài học quan trọng nhất từ phiên thiết kế hệ thống chịu tải cao.', N'Gửi ảnh ghi chú hoặc tóm tắt ngắn gửi BTC duyệt thưởng', N'EASY', 110, N'Kiến trúc sư Hệ thống', N'ic_badge_detective', CAST('2026-12-28T10:00:00.000' AS DATETIME2(3)), 1);

    INSERT INTO dbo.secret_mission_hints (mission_id, hint_level, hint_text) VALUES
    (@sm4, 1, N'Tập trung theo dõi phần chia sẻ về Caching và Message Queue của diễn giả.'),
    (@sm4, 2, N'Chụp lại slide hoặc ghi 2 câu tóm tắt gửi vào ô minh chứng.');
END

DECLARE @sm8 UNIQUEIDENTIFIER = '62222222-2222-7222-8222-000000000801';
IF EXISTS (SELECT 1 FROM dbo.events WHERE id = @ev8) AND NOT EXISTS (SELECT 1 FROM dbo.secret_missions WHERE event_id = @ev8 AND deleted_at IS NULL)
BEGIN
    INSERT INTO dbo.secret_missions (id, legacy_code, event_id, title, description, target_action, difficulty, reward_points, badge_name, badge_icon, deadline_at, is_active)
    VALUES (@sm8, N'sm_ev8_1', @ev8, N'Chinh phục Nhà Tuyển dụng', N'Nhận lời khuyên từ Mentor và cập nhật kỹ năng mới nhất lên Hồ sơ cá nhân Smart Event Hub.', N'Gửi ảnh chụp màn hình hồ sơ đã cập nhật hoặc ghi chú từ Mentor', N'EASY', 100, N'Ứng viên Sáng giá', N'ic_badge_detective', CAST('2026-12-29T10:00:00.000' AS DATETIME2(3)), 1);

    INSERT INTO dbo.secret_mission_hints (mission_id, hint_level, hint_text) VALUES
    (@sm8, 1, N'Mở tab Cá nhân để thêm sở thích & kỹ năng chuyên môn của bạn.'),
    (@sm8, 2, N'Gửi minh chứng xác nhận đã hoàn thiện hồ sơ để nhận 100 điểm EXP.');
END
GO
