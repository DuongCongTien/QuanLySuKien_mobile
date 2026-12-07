-- ============================================================================
-- V6: Time Capsule Attachments, Replies & Public Share Links
-- Giữ nguyên cột dbo.capsules.attachments_json (deprecated) và chuyển đổi an toàn nếu có dữ liệu
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- 1. Bảng tệp đính kèm Hộp thời gian
CREATE TABLE dbo.capsule_attachments (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_capsule_att_id DEFAULT NEWSEQUENTIALID(),
    capsule_id UNIQUEIDENTIFIER NOT NULL,
    owner_user_id UNIQUEIDENTIFIER NOT NULL,
    file_name NVARCHAR(255) NOT NULL,
    content_type NVARCHAR(120) NOT NULL,
    size_bytes BIGINT NOT NULL,
    storage_key NVARCHAR(500) NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_capsule_att_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_capsule_attachments PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_capsule_att_capsule FOREIGN KEY (capsule_id) REFERENCES dbo.capsules(id) ON DELETE NO ACTION,
    CONSTRAINT FK_capsule_att_owner FOREIGN KEY (owner_user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_capsule_att_size CHECK (size_bytes >= 0)
);
GO

CREATE NONCLUSTERED INDEX ix_capsule_attachments_capsule
    ON dbo.capsule_attachments (capsule_id, created_at ASC, id)
    INCLUDE (file_name, content_type, size_bytes, storage_key);
GO

-- Chuyển đổi an toàn dữ liệu cũ từ dbo.capsules.attachments_json (mảng JSON object hoặc mảng chuỗi) sang dbo.capsule_attachments
INSERT INTO dbo.capsule_attachments (capsule_id, owner_user_id, file_name, content_type, size_bytes, storage_key, created_at)
SELECT
    c.id,
    c.creator_id,
    LEFT(
        COALESCE(
            JSON_VALUE(j.[value], '$.fileName'),
            JSON_VALUE(j.[value], '$.name'),
            CASE WHEN j.[type] = 1 THEN j.[value] ELSE N'legacy-attachment.bin' END
        ),
        255
    ) AS file_name,
    LEFT(
        COALESCE(
            JSON_VALUE(j.[value], '$.contentType'),
            N'application/octet-stream'
        ),
        120
    ) AS content_type,
    COALESCE(TRY_CAST(JSON_VALUE(j.[value], '$.sizeBytes') AS BIGINT), 0) AS size_bytes,
    LEFT(
        COALESCE(
            JSON_VALUE(j.[value], '$.storageKey'),
            JSON_VALUE(j.[value], '$.url'),
            CASE WHEN j.[type] = 1 THEN j.[value] ELSE N'legacy/unknown' END
        ),
        500
    ) AS storage_key,
    c.created_at
FROM dbo.capsules c
CROSS APPLY OPENJSON(c.attachments_json) j
WHERE c.attachments_json IS NOT NULL
  AND ISJSON(c.attachments_json) = 1
  AND LEFT(LTRIM(c.attachments_json), 1) = N'['
  AND NOT EXISTS (
      SELECT 1 FROM dbo.capsule_attachments ca WHERE ca.capsule_id = c.id
  );
GO

-- 2. Bảng phản hồi thông điệp Hộp thời gian (không lồng cấp)
CREATE TABLE dbo.capsule_replies (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_capsule_rep_id DEFAULT NEWSEQUENTIALID(),
    capsule_id UNIQUEIDENTIFIER NOT NULL,
    author_user_id UNIQUEIDENTIFIER NOT NULL,
    content NVARCHAR(2000) NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_capsule_rep_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_capsule_replies PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_capsule_rep_capsule FOREIGN KEY (capsule_id) REFERENCES dbo.capsules(id) ON DELETE NO ACTION,
    CONSTRAINT FK_capsule_rep_author FOREIGN KEY (author_user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION
);
GO

CREATE NONCLUSTERED INDEX ix_capsule_replies_capsule_created
    ON dbo.capsule_replies (capsule_id, created_at ASC, id)
    INCLUDE (author_user_id);
GO

-- 3. Bảng chia sẻ liên kết công khai Hộp thời gian (chỉ lưu SHA-256 token_hash)
CREATE TABLE dbo.capsule_shares (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_capsule_sh_id DEFAULT NEWSEQUENTIALID(),
    capsule_id UNIQUEIDENTIFIER NOT NULL,
    token_hash NVARCHAR(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
    created_by UNIQUEIDENTIFIER NOT NULL,
    expires_at DATETIME2(3) NULL,
    revoked_at DATETIME2(3) NULL,
    view_count BIGINT NOT NULL CONSTRAINT DF_capsule_sh_views DEFAULT 0,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_capsule_sh_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_capsule_shares PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_capsule_sh_capsule FOREIGN KEY (capsule_id) REFERENCES dbo.capsules(id) ON DELETE NO ACTION,
    CONSTRAINT FK_capsule_sh_creator FOREIGN KEY (created_by) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT UQ_capsule_sh_token_hash UNIQUE (token_hash),
    CONSTRAINT CK_capsule_sh_views CHECK (view_count >= 0)
);
GO

CREATE NONCLUSTERED INDEX ix_capsule_shares_capsule
    ON dbo.capsule_shares (capsule_id, created_at DESC, id)
    INCLUDE (expires_at, revoked_at, view_count);
GO
