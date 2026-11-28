-- ============================================================================
-- Script khởi tạo Database SmartEventHub trên Microsoft SQL Server (2019 - 2025)
-- Chạy riêng trước khi Flyway thực thi V1..Vn
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

IF NOT EXISTS (SELECT 1 FROM sys.databases WHERE name = N'SmartEventHub')
BEGIN
    CREATE DATABASE [SmartEventHub]
    COLLATE Vietnamese_100_CI_AI;
END
GO

-- Bật READ_COMMITTED_SNAPSHOT ON để tránh reader bị block bởi writer,
-- kết hợp UPDLOCK/ROWLOCK tại các điểm tranh chấp (capacity / waitlist).
IF EXISTS (SELECT 1 FROM sys.databases WHERE name = N'SmartEventHub' AND is_read_committed_snapshot_on = 0)
BEGIN
    ALTER DATABASE [SmartEventHub] SET READ_COMMITTED_SNAPSHOT ON WITH ROLLBACK IMMEDIATE;
END
GO
