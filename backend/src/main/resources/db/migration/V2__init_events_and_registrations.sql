-- ============================================================================
-- V2: Sự kiện, Phiên, Diễn giả, Đăng ký vé, Check-in & Waitlist FIFO (Nhóm B, C, D)
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- -------------------- NHÓM B: SỰ KIỆN --------------------
CREATE TABLE dbo.categories (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_categories_id DEFAULT NEWSEQUENTIALID(),
    slug NVARCHAR(80) NOT NULL,
    name NVARCHAR(100) NOT NULL,
    icon_name NVARCHAR(80) NULL,
    sort_order INT NOT NULL CONSTRAINT DF_categories_sort DEFAULT 0,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_categories_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_categories PRIMARY KEY CLUSTERED (id),
    CONSTRAINT UQ_categories_slug UNIQUE (slug),
    CONSTRAINT UQ_categories_name UNIQUE (name)
);
GO

CREATE TABLE dbo.events (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_events_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    category_id UNIQUEIDENTIFIER NOT NULL,
    organizer_id UNIQUEIDENTIFIER NOT NULL,
    organizer_display_name NVARCHAR(150) NOT NULL,
    title NVARCHAR(250) NOT NULL,
    description NVARCHAR(MAX) NULL,
    cover_url NVARCHAR(500) NULL,
    location NVARCHAR(300) NOT NULL,
    is_online BIT NOT NULL CONSTRAINT DF_events_is_online DEFAULT 0,
    start_time DATETIME2(3) NOT NULL,
    end_time DATETIME2(3) NOT NULL,
    capacity INT NOT NULL,
    registered_count INT NOT NULL CONSTRAINT DF_events_registered_count DEFAULT 0,
    ticket_price DECIMAL(12, 2) NOT NULL CONSTRAINT DF_events_ticket_price DEFAULT 0.00,
    status NVARCHAR(30) NOT NULL CONSTRAINT DF_events_status DEFAULT N'DRAFT',
    is_featured BIT NOT NULL CONSTRAINT DF_events_is_featured DEFAULT 0,
    requirements NVARCHAR(MAX) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_events_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_events_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_events PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_events_category FOREIGN KEY (category_id) REFERENCES dbo.categories(id) ON DELETE NO ACTION,
    CONSTRAINT FK_events_organizer FOREIGN KEY (organizer_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_events_capacity CHECK (capacity > 0),
    CONSTRAINT CK_events_registered_count CHECK (registered_count >= 0),
    CONSTRAINT CK_events_ticket_price CHECK (ticket_price >= 0),
    CONSTRAINT CK_events_time_range CHECK (end_time >= start_time),
    CONSTRAINT CK_events_status CHECK (status IN (N'DRAFT', N'PUBLISHED', N'REGISTRATION_CLOSED', N'ONGOING', N'ENDED', N'CANCELLED'))
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_events_legacy_code
    ON dbo.events (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.event_sessions (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_event_sessions_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    title NVARCHAR(250) NOT NULL,
    speaker_name NVARCHAR(150) NOT NULL,
    room NVARCHAR(120) NOT NULL,
    start_time DATETIME2(3) NOT NULL,
    end_time DATETIME2(3) NOT NULL,
    is_mandatory BIT NOT NULL CONSTRAINT DF_event_sessions_mandatory DEFAULT 0,
    sort_order INT NOT NULL CONSTRAINT DF_event_sessions_sort DEFAULT 0,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_event_sessions_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_event_sessions_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_event_sessions PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_event_sessions_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT CK_event_sessions_time CHECK (end_time >= start_time)
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_event_sessions_legacy_code
    ON dbo.event_sessions (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.speakers (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_speakers_id DEFAULT NEWSEQUENTIALID(),
    full_name NVARCHAR(150) NOT NULL,
    title_org NVARCHAR(200) NULL,
    bio NVARCHAR(1000) NULL,
    avatar_url NVARCHAR(500) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_speakers_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_speakers PRIMARY KEY CLUSTERED (id)
);
GO

CREATE TABLE dbo.event_speakers (
    event_id UNIQUEIDENTIFIER NOT NULL,
    speaker_id UNIQUEIDENTIFIER NOT NULL,
    session_id UNIQUEIDENTIFIER NULL,
    speaker_role NVARCHAR(80) NOT NULL CONSTRAINT DF_event_speakers_role DEFAULT N'Diễn giả',
    sort_order INT NOT NULL CONSTRAINT DF_event_speakers_sort DEFAULT 0,
    CONSTRAINT PK_event_speakers PRIMARY KEY CLUSTERED (event_id, speaker_id),
    CONSTRAINT FK_event_speakers_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_event_speakers_speaker FOREIGN KEY (speaker_id) REFERENCES dbo.speakers(id) ON DELETE NO ACTION,
    CONSTRAINT FK_event_speakers_session FOREIGN KEY (session_id) REFERENCES dbo.event_sessions(id) ON DELETE NO ACTION
);
GO

CREATE TABLE dbo.event_utilities (
    event_id UNIQUEIDENTIFIER NOT NULL,
    enable_map BIT NOT NULL CONSTRAINT DF_util_map DEFAULT 1,
    enable_quests BIT NOT NULL CONSTRAINT DF_util_quests DEFAULT 1,
    enable_ai BIT NOT NULL CONSTRAINT DF_util_ai DEFAULT 1,
    enable_capsule BIT NOT NULL CONSTRAINT DF_util_capsule DEFAULT 1,
    enable_journey BIT NOT NULL CONSTRAINT DF_util_journey DEFAULT 1,
    enable_secret_mission BIT NOT NULL CONSTRAINT DF_util_secret_mission DEFAULT 1,
    enable_waitlist BIT NOT NULL CONSTRAINT DF_util_waitlist DEFAULT 1,
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_util_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_event_utilities PRIMARY KEY CLUSTERED (event_id),
    CONSTRAINT FK_event_utilities_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION
);
GO

-- -------------------- NHÓM C: ĐĂNG KÝ, VÉ & CHECK-IN --------------------
CREATE TABLE dbo.registrations (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_registrations_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_registrations_status DEFAULT N'REGISTERED',
    ticket_code NVARCHAR(64) COLLATE Latin1_General_100_BIN2 NOT NULL,
    qr_token NVARCHAR(512) COLLATE Latin1_General_100_BIN2 NOT NULL,
    registered_at DATETIME2(3) NOT NULL CONSTRAINT DF_registrations_registered_at DEFAULT SYSUTCDATETIME(),
    cancelled_at DATETIME2(3) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_registrations_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_registrations_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_registrations PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_registrations_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_registrations_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_registrations_status CHECK (status IN (N'REGISTERED', N'CANCELLED', N'ATTENDED')),
    CONSTRAINT UQ_registrations_ticket_code UNIQUE (ticket_code),
    CONSTRAINT UQ_registrations_qr_token UNIQUE (qr_token)
);
GO

-- Filtered unique index: chỉ cho phép 1 đăng ký đang hoạt động cho mỗi (user_id, event_id)
CREATE UNIQUE NONCLUSTERED INDEX uq_registrations_active_user_event
    ON dbo.registrations (user_id, event_id)
    WHERE status <> N'CANCELLED' AND deleted_at IS NULL;
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_registrations_legacy_code
    ON dbo.registrations (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.check_ins (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_check_ins_id DEFAULT NEWSEQUENTIALID(),
    registration_id UNIQUEIDENTIFIER NOT NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    checked_in_at DATETIME2(3) NOT NULL CONSTRAINT DF_check_ins_at DEFAULT SYSUTCDATETIME(),
    method NVARCHAR(20) NOT NULL,
    performed_by_user_id UNIQUEIDENTIFIER NOT NULL,
    notes NVARCHAR(300) NULL,
    CONSTRAINT PK_check_ins PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_check_ins_registration FOREIGN KEY (registration_id) REFERENCES dbo.registrations(id) ON DELETE NO ACTION,
    CONSTRAINT FK_check_ins_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_check_ins_performer FOREIGN KEY (performed_by_user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_check_ins_method CHECK (method IN (N'QR', N'MANUAL')),
    CONSTRAINT UQ_check_ins_registration UNIQUE (registration_id)
);
GO

CREATE TABLE dbo.scan_logs (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_scan_logs_id DEFAULT NEWSEQUENTIALID(),
    event_id UNIQUEIDENTIFIER NULL,
    registration_id UNIQUEIDENTIFIER NULL,
    scanned_token NVARCHAR(512) COLLATE Latin1_General_100_BIN2 NOT NULL,
    scan_result NVARCHAR(30) NOT NULL,
    detail_code NVARCHAR(60) NULL,
    detail_message NVARCHAR(500) NULL,
    scanner_user_id UNIQUEIDENTIFIER NOT NULL,
    scanned_at DATETIME2(3) NOT NULL CONSTRAINT DF_scan_logs_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_scan_logs PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_scan_logs_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_scan_logs_registration FOREIGN KEY (registration_id) REFERENCES dbo.registrations(id) ON DELETE NO ACTION,
    CONSTRAINT FK_scan_logs_scanner FOREIGN KEY (scanner_user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_scan_logs_result CHECK (scan_result IN (N'VALID', N'ALREADY_CHECKED_IN', N'INVALID_TICKET', N'EVENT_ENDED'))
);
GO

-- -------------------- NHÓM D: WAITLIST & THU HỒI GHẾ FIFO --------------------
CREATE TABLE dbo.waitlist_entries (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_waitlist_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    position INT NOT NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_waitlist_status DEFAULT N'WAITING',
    joined_at DATETIME2(3) NOT NULL CONSTRAINT DF_waitlist_joined_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_waitlist_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_waitlist_entries PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_waitlist_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_waitlist_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_waitlist_position CHECK (position > 0),
    CONSTRAINT CK_waitlist_status CHECK (status IN (N'WAITING', N'OFFERED', N'ACCEPTED', N'DECLINED', N'EXPIRED', N'LEFT'))
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_waitlist_active_user_event
    ON dbo.waitlist_entries (user_id, event_id)
    WHERE status IN (N'WAITING', N'OFFERED') AND deleted_at IS NULL;
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_waitlist_legacy_code
    ON dbo.waitlist_entries (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.seat_offers (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_seat_offers_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    waitlist_entry_id UNIQUEIDENTIFIER NOT NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    offered_at DATETIME2(3) NOT NULL CONSTRAINT DF_seat_offers_offered_at DEFAULT SYSUTCDATETIME(),
    expires_at DATETIME2(3) NOT NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_seat_offers_status DEFAULT N'PENDING',
    responded_at DATETIME2(3) NULL,
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_seat_offers_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_seat_offers PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_seat_offers_waitlist FOREIGN KEY (waitlist_entry_id) REFERENCES dbo.waitlist_entries(id) ON DELETE NO ACTION,
    CONSTRAINT FK_seat_offers_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_seat_offers_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_seat_offers_status CHECK (status IN (N'PENDING', N'ACCEPTED', N'DECLINED', N'EXPIRED', N'REVOKED'))
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_seat_offers_legacy_code
    ON dbo.seat_offers (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO
