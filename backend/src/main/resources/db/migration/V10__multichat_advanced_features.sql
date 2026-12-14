-- ============================================================================
-- V10: Nâng cấp đầy đủ các tính năng MultiChat cho hệ thống Kết nối & Nhắn tin:
--      - Mã phòng hex #xxxxxx (room_code)
--      - Ghim hội thoại (is_pinned), Tắt chuông (is_muted), Biệt danh (nickname),
--        Xóa lịch sử cục bộ (cleared_before_at) trên chat_room_members
--      - Tin nhắn tự hủy TTL (ttl_seconds, expires_at), Chuyển tiếp (forwarded_from_name),
--        Thời lượng tin nhắn thoại (duration_seconds), SHA-256 checksum (file_sha256),
--        Chia sẻ danh thiếp (shared_user_id) trên chat_messages
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

IF COL_LENGTH(N'dbo.chat_rooms', N'room_code') IS NULL
BEGIN
    ALTER TABLE dbo.chat_rooms ADD room_code NVARCHAR(16) NULL;
END
GO

UPDATE dbo.chat_rooms
SET room_code = N'#' + UPPER(RIGHT(REPLACE(CONVERT(NVARCHAR(36), id), N'-', N''), 6))
WHERE room_code IS NULL AND room_type = N'GROUP';
GO

IF COL_LENGTH(N'dbo.chat_room_members', N'is_pinned') IS NULL
BEGIN
    ALTER TABLE dbo.chat_room_members ADD is_pinned BIT NOT NULL CONSTRAINT DF_crm_pinned DEFAULT 0;
END
IF COL_LENGTH(N'dbo.chat_room_members', N'is_muted') IS NULL
BEGIN
    ALTER TABLE dbo.chat_room_members ADD is_muted BIT NOT NULL CONSTRAINT DF_crm_muted DEFAULT 0;
END
IF COL_LENGTH(N'dbo.chat_room_members', N'nickname') IS NULL
BEGIN
    ALTER TABLE dbo.chat_room_members ADD nickname NVARCHAR(100) NULL;
END
IF COL_LENGTH(N'dbo.chat_room_members', N'cleared_before_at') IS NULL
BEGIN
    ALTER TABLE dbo.chat_room_members ADD cleared_before_at DATETIME2(3) NULL;
END
GO

IF COL_LENGTH(N'dbo.chat_messages', N'ttl_seconds') IS NULL
BEGIN
    ALTER TABLE dbo.chat_messages ADD ttl_seconds INT NULL;
END
IF COL_LENGTH(N'dbo.chat_messages', N'expires_at') IS NULL
BEGIN
    ALTER TABLE dbo.chat_messages ADD expires_at DATETIME2(3) NULL;
END
IF COL_LENGTH(N'dbo.chat_messages', N'forwarded_from_name') IS NULL
BEGIN
    ALTER TABLE dbo.chat_messages ADD forwarded_from_name NVARCHAR(120) NULL;
END
IF COL_LENGTH(N'dbo.chat_messages', N'duration_seconds') IS NULL
BEGIN
    ALTER TABLE dbo.chat_messages ADD duration_seconds INT NULL;
END
IF COL_LENGTH(N'dbo.chat_messages', N'file_sha256') IS NULL
BEGIN
    ALTER TABLE dbo.chat_messages ADD file_sha256 NVARCHAR(64) NULL;
END
IF COL_LENGTH(N'dbo.chat_messages', N'shared_user_id') IS NULL
BEGIN
    ALTER TABLE dbo.chat_messages ADD shared_user_id UNIQUEIDENTIFIER NULL;
END
GO
