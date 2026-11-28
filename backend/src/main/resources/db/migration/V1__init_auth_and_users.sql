-- ============================================================================
-- V1: Người dùng, Hồ sơ, Sở thích, Quyền riêng tư & Bảo mật (Nhóm A)
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

CREATE TABLE dbo.users (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_users_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    email NVARCHAR(150) NOT NULL,
    password_hash NVARCHAR(255) COLLATE Latin1_General_100_BIN2 NOT NULL,
    role NVARCHAR(20) NOT NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_users_status DEFAULT N'ACTIVE',
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_users_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_users_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_users PRIMARY KEY CLUSTERED (id),
    CONSTRAINT CK_users_role CHECK (role IN (N'ATTENDEE', N'ORGANIZER', N'ADMIN')),
    CONSTRAINT CK_users_status CHECK (status IN (N'ACTIVE', N'INACTIVE', N'SUSPENDED'))
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_users_email_active
    ON dbo.users (email)
    WHERE deleted_at IS NULL;
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_users_legacy_code
    ON dbo.users (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.user_profiles (
    user_id UNIQUEIDENTIFIER NOT NULL,
    full_name NVARCHAR(150) NOT NULL,
    avatar_url NVARCHAR(500) NULL,
    company NVARCHAR(150) NULL,
    job_title NVARCHAR(150) NULL,
    bio NVARCHAR(1000) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_user_profiles_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_user_profiles_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_user_profiles PRIMARY KEY CLUSTERED (user_id),
    CONSTRAINT FK_user_profiles_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION
);
GO

CREATE TABLE dbo.user_interests (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_user_interests_id DEFAULT NEWSEQUENTIALID(),
    user_id UNIQUEIDENTIFIER NOT NULL,
    interest_type NVARCHAR(20) NOT NULL CONSTRAINT DF_user_interests_type DEFAULT N'INTEREST',
    interest_name NVARCHAR(100) NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_user_interests_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_user_interests PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_user_interests_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_user_interests_type CHECK (interest_type IN (N'INTEREST', N'GOAL', N'SKILL')),
    CONSTRAINT UQ_user_interests_item UNIQUE (user_id, interest_type, interest_name)
);
GO

CREATE TABLE dbo.privacy_settings (
    user_id UNIQUEIDENTIFIER NOT NULL,
    is_profile_searchable BIT NOT NULL CONSTRAINT DF_privacy_searchable DEFAULT 1,
    show_email_to_connections BIT NOT NULL CONSTRAINT DF_privacy_show_email DEFAULT 0,
    allow_smart_match BIT NOT NULL CONSTRAINT DF_privacy_smart_match DEFAULT 1,
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_privacy_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_privacy_settings PRIMARY KEY CLUSTERED (user_id),
    CONSTRAINT FK_privacy_settings_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION
);
GO

CREATE TABLE dbo.refresh_tokens (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_refresh_tokens_id DEFAULT NEWSEQUENTIALID(),
    user_id UNIQUEIDENTIFIER NOT NULL,
    token_hash NVARCHAR(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
    family_id UNIQUEIDENTIFIER NOT NULL,
    expires_at DATETIME2(3) NOT NULL,
    revoked_at DATETIME2(3) NULL,
    replaced_by_token_id UNIQUEIDENTIFIER NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_refresh_tokens_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_refresh_tokens PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT UQ_refresh_tokens_hash UNIQUE (token_hash)
);
GO

CREATE NONCLUSTERED INDEX ix_refresh_tokens_user_family
    ON dbo.refresh_tokens (user_id, family_id)
    INCLUDE (expires_at, revoked_at);
GO

CREATE TABLE dbo.password_reset_tokens (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_password_reset_tokens_id DEFAULT NEWSEQUENTIALID(),
    user_id UNIQUEIDENTIFIER NOT NULL,
    token_hash NVARCHAR(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
    expires_at DATETIME2(3) NOT NULL,
    used_at DATETIME2(3) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_password_reset_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_password_reset_tokens PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_password_reset_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT UQ_password_reset_hash UNIQUE (token_hash)
);
GO

CREATE TABLE dbo.device_tokens (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_device_tokens_id DEFAULT NEWSEQUENTIALID(),
    user_id UNIQUEIDENTIFIER NOT NULL,
    fcm_token NVARCHAR(512) COLLATE Latin1_General_100_BIN2 NOT NULL,
    platform NVARCHAR(20) NOT NULL CONSTRAINT DF_device_tokens_platform DEFAULT N'ANDROID',
    is_active BIT NOT NULL CONSTRAINT DF_device_tokens_active DEFAULT 1,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_device_tokens_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_device_tokens_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_device_tokens PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_device_tokens_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_device_tokens_platform CHECK (platform IN (N'ANDROID', N'IOS', N'WEB')),
    CONSTRAINT UQ_device_tokens_fcm UNIQUE (fcm_token)
);
GO
