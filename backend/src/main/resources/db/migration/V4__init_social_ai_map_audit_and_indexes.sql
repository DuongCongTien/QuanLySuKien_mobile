-- ============================================================================
-- V4: Smart Match, Thông báo, AI, Map, Memory, Audit, Covering Indexes & View (Nhóm I, J)
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- -------------------- NHÓM I: SMART MATCH & KẾT NỐI --------------------
CREATE TABLE dbo.match_scores (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_match_scores_id DEFAULT NEWSEQUENTIALID(),
    event_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    target_user_id UNIQUEIDENTIFIER NOT NULL,
    score_percent INT NOT NULL,
    reason NVARCHAR(500) NOT NULL,
    computed_at DATETIME2(3) NOT NULL CONSTRAINT DF_match_scores_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_match_scores PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_match_scores_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_match_scores_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT FK_match_scores_target FOREIGN KEY (target_user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_match_scores_percent CHECK (score_percent BETWEEN 0 AND 100),
    CONSTRAINT UQ_match_scores_pair UNIQUE (event_id, user_id, target_user_id)
);
GO

CREATE TABLE dbo.connection_invitations (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_conn_inv_id DEFAULT NEWSEQUENTIALID(),
    event_id UNIQUEIDENTIFIER NOT NULL,
    sender_id UNIQUEIDENTIFIER NOT NULL,
    receiver_id UNIQUEIDENTIFIER NOT NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_conn_inv_status DEFAULT N'PENDING',
    responded_at DATETIME2(3) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_conn_inv_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_conn_inv_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_connection_invitations PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_conn_inv_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_conn_inv_sender FOREIGN KEY (sender_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT FK_conn_inv_receiver FOREIGN KEY (receiver_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_conn_inv_status CHECK (status IN (N'PENDING', N'ACCEPTED', N'DECLINED')),
    CONSTRAINT UQ_conn_inv_pair UNIQUE (event_id, sender_id, receiver_id)
);
GO

-- -------------------- NHÓM J: THÔNG BÁO, AI, SƠ ĐỒ, KỶ NIỆM & AUDIT --------------------
CREATE TABLE dbo.notifications (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_notifications_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    type NVARCHAR(30) NOT NULL,
    title NVARCHAR(200) NOT NULL,
    summary NVARCHAR(500) NOT NULL,
    target_id NVARCHAR(100) NULL,
    payload_json NVARCHAR(MAX) NULL,
    is_read BIT NOT NULL CONSTRAINT DF_notifications_is_read DEFAULT 0,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_notifications_created_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_notifications PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_notifications_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_notifications_type CHECK (type IN (N'SYSTEM', N'EVENT_UPDATE', N'MISSION', N'TIME_CAPSULE', N'SEAT_OFFER', N'NETWORKING')),
    CONSTRAINT CK_notifications_payload_json CHECK (payload_json IS NULL OR ISJSON(payload_json) = 1)
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_notifications_legacy_code
    ON dbo.notifications (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.ai_chat_messages (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_ai_chat_id DEFAULT NEWSEQUENTIALID(),
    user_id UNIQUEIDENTIFIER NOT NULL,
    event_id UNIQUEIDENTIFIER NULL,
    sender_label NVARCHAR(80) NOT NULL,
    message NVARCHAR(MAX) NOT NULL,
    is_from_ai BIT NOT NULL,
    source_reference NVARCHAR(250) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_ai_chat_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_ai_chat_messages PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_ai_chat_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT FK_ai_chat_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION
);
GO

CREATE TABLE dbo.ai_quick_suggestions (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_ai_faq_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NULL,
    category NVARCHAR(100) NOT NULL,
    question_text NVARCHAR(300) NOT NULL,
    answer_text NVARCHAR(MAX) NOT NULL,
    source_reference NVARCHAR(250) NOT NULL,
    sort_order INT NOT NULL CONSTRAINT DF_ai_faq_sort DEFAULT 0,
    is_active BIT NOT NULL CONSTRAINT DF_ai_faq_active DEFAULT 1,
    CONSTRAINT PK_ai_quick_suggestions PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_ai_faq_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION
);
GO

CREATE TABLE dbo.map_markers (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_map_markers_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    title NVARCHAR(200) NOT NULL,
    marker_type NVARCHAR(20) NOT NULL,
    x_percent DECIMAL(5, 4) NOT NULL,
    y_percent DECIMAL(5, 4) NOT NULL,
    current_activity NVARCHAR(300) NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_map_markers_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_map_markers_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_map_markers PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_map_markers_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT CK_map_markers_type CHECK (marker_type IN (N'STAGE', N'ROOM', N'BOOTH', N'FOOD', N'WC', N'SUPPORT', N'EXIT')),
    CONSTRAINT CK_map_markers_coords CHECK (x_percent BETWEEN 0 AND 1 AND y_percent BETWEEN 0 AND 1)
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_map_markers_legacy_code
    ON dbo.map_markers (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.event_memories (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_event_memories_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    check_in_time DATETIME2(3) NOT NULL,
    completed_quests_count INT NOT NULL CONSTRAINT DF_memories_quests DEFAULT 0,
    earned_points INT NOT NULL CONSTRAINT DF_memories_points DEFAULT 0,
    badge_summary NVARCHAR(250) NULL,
    certificate_title NVARCHAR(250) NULL,
    connected_users_json NVARCHAR(MAX) NULL,
    is_public BIT NOT NULL CONSTRAINT DF_memories_public DEFAULT 1,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_memories_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_memories_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_event_memories PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_event_memories_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_event_memories_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_event_memories_json CHECK (connected_users_json IS NULL OR ISJSON(connected_users_json) = 1),
    CONSTRAINT UQ_event_memories_user_event UNIQUE (event_id, user_id)
);
GO

CREATE TABLE dbo.audit_logs (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_audit_logs_id DEFAULT NEWSEQUENTIALID(),
    actor_user_id UNIQUEIDENTIFIER NULL,
    action NVARCHAR(100) NOT NULL,
    entity_type NVARCHAR(100) NOT NULL,
    entity_id NVARCHAR(100) NOT NULL,
    metadata_json NVARCHAR(MAX) NULL,
    ip_address NVARCHAR(45) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_audit_logs_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_audit_logs PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_audit_logs_actor FOREIGN KEY (actor_user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_audit_logs_json CHECK (metadata_json IS NULL OR ISJSON(metadata_json) = 1)
);
GO

-- -------------------- COVERING INDEXES CHO TRUY VẤN NÓNG --------------------
-- 1. Tìm kiếm & lọc sự kiện (covering index với INCLUDE)
CREATE NONCLUSTERED INDEX ix_events_search_hot
    ON dbo.events (status, start_time, id)
    INCLUDE (title, category_id, location, is_online, capacity, registered_count, ticket_price, is_featured, cover_url, organizer_id)
    WHERE deleted_at IS NULL;
GO

-- 2. Danh sách người tham dự theo sự kiện (Organizer Attendees + KPI)
CREATE NONCLUSTERED INDEX ix_registrations_event_hot
    ON dbo.registrations (event_id, status, registered_at, id)
    INCLUDE (user_id, ticket_code, created_at)
    WHERE deleted_at IS NULL;
GO

-- 3. Danh sách sự kiện của tôi theo user
CREATE NONCLUSTERED INDEX ix_registrations_user_hot
    ON dbo.registrations (user_id, status, registered_at DESC, id)
    INCLUDE (event_id, ticket_code);
GO

-- 4. Hàng đợi Waitlist theo thứ tự FIFO
CREATE NONCLUSTERED INDEX ix_waitlist_event_fifo
    ON dbo.waitlist_entries (event_id, status, position, id)
    INCLUDE (user_id, joined_at)
    WHERE deleted_at IS NULL;
GO

-- 5. Scheduler quét seat_offers sắp hết hạn
CREATE NONCLUSTERED INDEX ix_seat_offers_pending_exp
    ON dbo.seat_offers (status, expires_at, id)
    INCLUDE (waitlist_entry_id, event_id, user_id);
GO

-- 6. Thông báo chưa đọc theo user
CREATE NONCLUSTERED INDEX ix_notifications_user_unread
    ON dbo.notifications (user_id, is_read, created_at DESC, id)
    INCLUDE (type, title, summary, target_id)
    WHERE deleted_at IS NULL;
GO

-- 7. Scheduler cập nhật trạng thái Time Capsule
CREATE NONCLUSTERED INDEX ix_capsules_scheduler
    ON dbo.capsules (status, unlock_at, id)
    INCLUDE (event_id, creator_id)
    WHERE deleted_at IS NULL;
GO

-- -------------------- VIEW BẢNG XẾP HẠNG (LEADERBOARD) --------------------
CREATE VIEW dbo.v_event_leaderboard
AS
SELECT
    l.event_id,
    l.user_id,
    up.full_name,
    up.job_title,
    up.company,
    SUM(l.points) AS total_exp,
    MIN(l.created_at) AS first_earned_at,
    RANK() OVER (
        PARTITION BY l.event_id
        ORDER BY SUM(l.points) DESC, MIN(l.created_at) ASC
    ) AS rank_position
FROM dbo.exp_ledger l
INNER JOIN dbo.user_profiles up ON up.user_id = l.user_id
GROUP BY l.event_id, l.user_id, up.full_name, up.job_title, up.company;
GO
