-- ============================================================================
-- V11__rename_group29_to_group7.sql
-- Cap nhat cac thong tin hien thi & tai khoan seed tu Nhom 29 sang Nhom 7
-- (Idempotent, an toan khi chay tren DB da co du lieu tu V5..V10)
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- 1. Doi email tai khoan seed attendee@group29.vn -> attendee@group7.vn
IF EXISTS (SELECT 1 FROM dbo.users WHERE email = N'attendee@group29.vn')
   AND NOT EXISTS (SELECT 1 FROM dbo.users WHERE email = N'attendee@group7.vn')
BEGIN
    UPDATE dbo.users
    SET email = N'attendee@group7.vn',
        updated_at = SYSUTCDATETIME()
    WHERE email = N'attendee@group29.vn';
END;
GO

-- 2. Doi email tai khoan seed organizer@group29.vn -> organizer@group7.vn
IF EXISTS (SELECT 1 FROM dbo.users WHERE email = N'organizer@group29.vn')
   AND NOT EXISTS (SELECT 1 FROM dbo.users WHERE email = N'organizer@group7.vn')
BEGIN
    UPDATE dbo.users
    SET email = N'organizer@group7.vn',
        updated_at = SYSUTCDATETIME()
    WHERE email = N'organizer@group29.vn';
END;
GO

-- 3. Cap nhat ten cong ty / nhom trong user_profiles
UPDATE dbo.user_profiles
SET company = REPLACE(REPLACE(company, N'Group 29', N'Group 7'), N'Nhóm 29', N'Nhóm 7'),
    updated_at = SYSUTCDATETIME()
WHERE company LIKE N'%Group 29%' OR company LIKE N'%Nhóm 29%';
GO

-- 4. Cap nhat trich dan nguon FAQ trong ai_quick_suggestions
UPDATE dbo.ai_quick_suggestions
SET source_reference = REPLACE(REPLACE(source_reference, N'Nhóm 29', N'Nhóm 7'), N'Group 29', N'Group 7')
WHERE source_reference LIKE N'%Nhóm 29%' OR source_reference LIKE N'%Group 29%';
GO

-- 5. Cap nhat chung nhan tham du trong event_memories
UPDATE dbo.event_memories
SET certificate_title = REPLACE(REPLACE(certificate_title, N'Nhóm 29', N'Nhóm 7'), N'Group 29', N'Group 7'),
    updated_at = SYSUTCDATETIME()
WHERE certificate_title LIKE N'%Nhóm 29%' OR certificate_title LIKE N'%Group 29%';
GO
