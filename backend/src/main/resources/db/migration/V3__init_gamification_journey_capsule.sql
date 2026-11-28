-- ============================================================================
-- V3: Quest, Secret Mission, EXP Ledger, Event Journey & Time Capsule (Nhóm E, F, G, H)
-- ============================================================================
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- -------------------- NHÓM E: NHIỆM VỤ & GAMIFICATION --------------------
CREATE TABLE dbo.quests (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_quests_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    title NVARCHAR(200) NOT NULL,
    description NVARCHAR(1000) NOT NULL,
    points INT NOT NULL,
    max_attempts INT NOT NULL CONSTRAINT DF_quests_max_attempts DEFAULT 1,
    verification_method NVARCHAR(200) NOT NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_quests_status DEFAULT N'ACTIVE',
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_quests_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_quests_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_quests PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_quests_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT CK_quests_points CHECK (points >= 0),
    CONSTRAINT CK_quests_attempts CHECK (max_attempts > 0),
    CONSTRAINT CK_quests_status CHECK (status IN (N'DRAFT', N'PUBLISHED', N'ACTIVE', N'EXPIRED', N'DISABLED'))
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_quests_legacy_code
    ON dbo.quests (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.quest_completions (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_quest_completions_id DEFAULT NEWSEQUENTIALID(),
    quest_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    attempt_count INT NOT NULL CONSTRAINT DF_quest_completions_attempts DEFAULT 1,
    status NVARCHAR(30) NOT NULL CONSTRAINT DF_quest_completions_status DEFAULT N'IN_PROGRESS',
    completed_at DATETIME2(3) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_quest_completions_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_quest_completions_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_quest_completions PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_quest_completions_quest FOREIGN KEY (quest_id) REFERENCES dbo.quests(id) ON DELETE NO ACTION,
    CONSTRAINT FK_quest_completions_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_quest_completions_status CHECK (status IN (N'IN_PROGRESS', N'PENDING_VERIFICATION', N'COMPLETED', N'REJECTED')),
    CONSTRAINT UQ_quest_completions_user_quest UNIQUE (quest_id, user_id)
);
GO

CREATE TABLE dbo.exp_ledger (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_exp_ledger_id DEFAULT NEWSEQUENTIALID(),
    user_id UNIQUEIDENTIFIER NOT NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    source_type NVARCHAR(30) NOT NULL,
    source_id UNIQUEIDENTIFIER NOT NULL,
    points INT NOT NULL,
    description NVARCHAR(300) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_exp_ledger_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_exp_ledger PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_exp_ledger_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT FK_exp_ledger_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT CK_exp_ledger_source CHECK (source_type IN (N'QUEST', N'SECRET_MISSION', N'CHECK_IN', N'CAPSULE', N'BONUS')),
    CONSTRAINT CK_exp_ledger_points CHECK (points > 0),
    CONSTRAINT UQ_exp_ledger_idempotent UNIQUE (source_type, source_id, user_id)
);
GO

CREATE TABLE dbo.badges (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_badges_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    name NVARCHAR(120) NOT NULL,
    description NVARCHAR(300) NOT NULL,
    icon_name NVARCHAR(80) NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_badges_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_badges PRIMARY KEY CLUSTERED (id),
    CONSTRAINT UQ_badges_name UNIQUE (name)
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_badges_legacy_code
    ON dbo.badges (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.user_badges (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_user_badges_id DEFAULT NEWSEQUENTIALID(),
    user_id UNIQUEIDENTIFIER NOT NULL,
    badge_id UNIQUEIDENTIFIER NOT NULL,
    event_id UNIQUEIDENTIFIER NULL,
    earned_at DATETIME2(3) NOT NULL CONSTRAINT DF_user_badges_earned_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_user_badges PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_user_badges_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT FK_user_badges_badge FOREIGN KEY (badge_id) REFERENCES dbo.badges(id) ON DELETE NO ACTION,
    CONSTRAINT FK_user_badges_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT UQ_user_badges_item UNIQUE (user_id, badge_id)
);
GO

-- -------------------- NHÓM F: SECRET MISSION --------------------
CREATE TABLE dbo.secret_missions (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_secret_missions_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    title NVARCHAR(200) NOT NULL,
    description NVARCHAR(MAX) NOT NULL,
    target_action NVARCHAR(250) NOT NULL,
    difficulty NVARCHAR(20) NOT NULL CONSTRAINT DF_secret_missions_difficulty DEFAULT N'MEDIUM',
    reward_points INT NOT NULL,
    badge_name NVARCHAR(120) NOT NULL,
    badge_icon NVARCHAR(80) NOT NULL CONSTRAINT DF_secret_missions_badge_icon DEFAULT N'ic_badge_detective',
    deadline_at DATETIME2(3) NOT NULL,
    is_active BIT NOT NULL CONSTRAINT DF_secret_missions_active DEFAULT 1,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_secret_missions_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_secret_missions_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_secret_missions PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_secret_missions_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT CK_secret_missions_difficulty CHECK (difficulty IN (N'EASY', N'MEDIUM', N'HARD', N'LEGENDARY')),
    CONSTRAINT CK_secret_missions_points CHECK (reward_points > 0)
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_secret_missions_legacy_code
    ON dbo.secret_missions (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.secret_mission_hints (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_secret_mission_hints_id DEFAULT NEWSEQUENTIALID(),
    mission_id UNIQUEIDENTIFIER NOT NULL,
    hint_level INT NOT NULL,
    hint_text NVARCHAR(500) NOT NULL,
    CONSTRAINT PK_secret_mission_hints PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_mission_hints_mission FOREIGN KEY (mission_id) REFERENCES dbo.secret_missions(id) ON DELETE NO ACTION,
    CONSTRAINT CK_mission_hints_level CHECK (hint_level BETWEEN 1 AND 3),
    CONSTRAINT UQ_mission_hints_level UNIQUE (mission_id, hint_level)
);
GO

CREATE TABLE dbo.mission_submissions (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_mission_submissions_id DEFAULT NEWSEQUENTIALID(),
    mission_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    unlocked_hints_count INT NOT NULL CONSTRAINT DF_mission_submissions_hints DEFAULT 0,
    evidence_text NVARCHAR(1000) NULL,
    evidence_file_url NVARCHAR(500) NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_mission_submissions_status DEFAULT N'AVAILABLE',
    reject_reason NVARCHAR(500) NULL,
    reviewer_id UNIQUEIDENTIFIER NULL,
    reviewed_at DATETIME2(3) NULL,
    reward_claimed BIT NOT NULL CONSTRAINT DF_mission_submissions_claimed DEFAULT 0,
    claimed_at DATETIME2(3) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_mission_submissions_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_mission_submissions_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_mission_submissions PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_mission_submissions_mission FOREIGN KEY (mission_id) REFERENCES dbo.secret_missions(id) ON DELETE NO ACTION,
    CONSTRAINT FK_mission_submissions_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT FK_mission_submissions_reviewer FOREIGN KEY (reviewer_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_mission_submissions_hints CHECK (unlocked_hints_count BETWEEN 0 AND 3),
    CONSTRAINT CK_mission_submissions_status CHECK (status IN (N'LOCKED', N'AVAILABLE', N'IN_PROGRESS', N'PENDING', N'APPROVED', N'REJECTED', N'EXPIRED'))
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_mission_submissions_user_mission
    ON dbo.mission_submissions (mission_id, user_id)
    WHERE deleted_at IS NULL;
GO

-- -------------------- NHÓM G: EVENT JOURNEY --------------------
CREATE TABLE dbo.journey_profiles (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_journey_profiles_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    goal NVARCHAR(300) NOT NULL,
    topics_json NVARCHAR(MAX) NOT NULL,
    available_time NVARCHAR(150) NOT NULL,
    priority NVARCHAR(150) NOT NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_journey_profiles_status DEFAULT N'ACTIVE',
    progress_percent INT NOT NULL CONSTRAINT DF_journey_profiles_progress DEFAULT 0,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_journey_profiles_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_journey_profiles_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_journey_profiles PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_journey_profiles_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_journey_profiles_user FOREIGN KEY (user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_journey_topics_json CHECK (ISJSON(topics_json) = 1),
    CONSTRAINT CK_journey_progress CHECK (progress_percent BETWEEN 0 AND 100),
    CONSTRAINT CK_journey_status CHECK (status IN (N'DRAFT', N'ACTIVE', N'PAUSED', N'NEEDS_UPDATE', N'COMPLETED', N'CANCELLED'))
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_journey_profiles_active
    ON dbo.journey_profiles (event_id, user_id)
    WHERE deleted_at IS NULL AND status <> N'CANCELLED';
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_journey_profiles_legacy_code
    ON dbo.journey_profiles (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.journey_steps (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_journey_steps_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    journey_id UNIQUEIDENTIFIER NOT NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    session_id UNIQUEIDENTIFIER NULL,
    step_order INT NOT NULL,
    title NVARCHAR(250) NOT NULL,
    location NVARCHAR(200) NOT NULL,
    start_time DATETIME2(3) NOT NULL,
    end_time DATETIME2(3) NOT NULL,
    duration_minutes INT NOT NULL,
    is_mandatory BIT NOT NULL CONSTRAINT DF_journey_steps_mandatory DEFAULT 0,
    progress_status NVARCHAR(20) NOT NULL CONSTRAINT DF_journey_steps_status DEFAULT N'PLANNED',
    match_score INT NOT NULL CONSTRAINT DF_journey_steps_score DEFAULT 80,
    recommendation_reason NVARCHAR(500) NULL,
    requires_check_in BIT NOT NULL CONSTRAINT DF_journey_steps_req_checkin DEFAULT 1,
    is_checked_in BIT NOT NULL CONSTRAINT DF_journey_steps_checked_in DEFAULT 0,
    prerequisite_step_id UNIQUEIDENTIFIER NULL,
    skip_reason NVARCHAR(500) NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_journey_steps_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_journey_steps_updated_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_journey_steps PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_journey_steps_journey FOREIGN KEY (journey_id) REFERENCES dbo.journey_profiles(id) ON DELETE NO ACTION,
    CONSTRAINT FK_journey_steps_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_journey_steps_session FOREIGN KEY (session_id) REFERENCES dbo.event_sessions(id) ON DELETE NO ACTION,
    CONSTRAINT CK_journey_steps_status CHECK (progress_status IN (N'LOCKED', N'RECOMMENDED', N'PLANNED', N'IN_PROGRESS', N'COMPLETED', N'SKIPPED', N'UNAVAILABLE'))
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_journey_steps_legacy_code
    ON dbo.journey_steps (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.journey_alternatives (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_journey_alternatives_id DEFAULT NEWSEQUENTIALID(),
    step_id UNIQUEIDENTIFIER NOT NULL,
    alternative_session_id UNIQUEIDENTIFIER NULL,
    alternative_title NVARCHAR(250) NOT NULL,
    alternative_location NVARCHAR(200) NOT NULL,
    start_time DATETIME2(3) NOT NULL,
    end_time DATETIME2(3) NOT NULL,
    reason NVARCHAR(500) NOT NULL,
    fit_score INT NOT NULL CONSTRAINT DF_journey_alt_score DEFAULT 85,
    is_applied BIT NOT NULL CONSTRAINT DF_journey_alt_applied DEFAULT 0,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_journey_alt_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_journey_alternatives PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_journey_alt_step FOREIGN KEY (step_id) REFERENCES dbo.journey_steps(id) ON DELETE NO ACTION,
    CONSTRAINT FK_journey_alt_session FOREIGN KEY (alternative_session_id) REFERENCES dbo.event_sessions(id) ON DELETE NO ACTION
);
GO

CREATE TABLE dbo.schedule_change_notices (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_schedule_notices_id DEFAULT NEWSEQUENTIALID(),
    event_id UNIQUEIDENTIFIER NOT NULL,
    session_id UNIQUEIDENTIFIER NOT NULL,
    change_summary NVARCHAR(500) NOT NULL,
    old_start_time DATETIME2(3) NOT NULL,
    new_start_time DATETIME2(3) NOT NULL,
    created_by UNIQUEIDENTIFIER NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_schedule_notices_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_schedule_change_notices PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_schedule_notices_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_schedule_notices_session FOREIGN KEY (session_id) REFERENCES dbo.event_sessions(id) ON DELETE NO ACTION,
    CONSTRAINT FK_schedule_notices_user FOREIGN KEY (created_by) REFERENCES dbo.users(id) ON DELETE NO ACTION
);
GO

-- -------------------- NHÓM H: TIME CAPSULE --------------------
CREATE TABLE dbo.capsules (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_capsules_id DEFAULT NEWSEQUENTIALID(),
    legacy_code NVARCHAR(64) NULL,
    event_id UNIQUEIDENTIFIER NOT NULL,
    creator_id UNIQUEIDENTIFIER NOT NULL,
    type NVARCHAR(20) NOT NULL CONSTRAINT DF_capsules_type DEFAULT N'PERSONAL',
    title NVARCHAR(250) NOT NULL,
    content NVARCHAR(MAX) NOT NULL,
    attachments_json NVARCHAR(MAX) NULL,
    unlock_at DATETIME2(3) NOT NULL,
    opened_at DATETIME2(3) NULL,
    status NVARCHAR(20) NOT NULL CONSTRAINT DF_capsules_status DEFAULT N'LOCKED',
    is_public BIT NOT NULL CONSTRAINT DF_capsules_public DEFAULT 0,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_capsules_created_at DEFAULT SYSUTCDATETIME(),
    updated_at DATETIME2(3) NOT NULL CONSTRAINT DF_capsules_updated_at DEFAULT SYSUTCDATETIME(),
    deleted_at DATETIME2(3) NULL,
    CONSTRAINT PK_capsules PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_capsules_event FOREIGN KEY (event_id) REFERENCES dbo.events(id) ON DELETE NO ACTION,
    CONSTRAINT FK_capsules_creator FOREIGN KEY (creator_id) REFERENCES dbo.users(id) ON DELETE NO ACTION,
    CONSTRAINT CK_capsules_type CHECK (type IN (N'PERSONAL', N'FRIEND', N'COMMUNITY')),
    CONSTRAINT CK_capsules_status CHECK (status IN (N'LOCKED', N'UPCOMING', N'OPENED', N'ARCHIVED')),
    CONSTRAINT CK_capsules_attachments_json CHECK (attachments_json IS NULL OR ISJSON(attachments_json) = 1)
);
GO

CREATE UNIQUE NONCLUSTERED INDEX uq_capsules_legacy_code
    ON dbo.capsules (legacy_code)
    WHERE legacy_code IS NOT NULL;
GO

CREATE TABLE dbo.capsule_recipients (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT DF_capsule_recipients_id DEFAULT NEWSEQUENTIALID(),
    capsule_id UNIQUEIDENTIFIER NOT NULL,
    recipient_user_id UNIQUEIDENTIFIER NULL,
    recipient_name NVARCHAR(150) NOT NULL,
    created_at DATETIME2(3) NOT NULL CONSTRAINT DF_capsule_recipients_created_at DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_capsule_recipients PRIMARY KEY CLUSTERED (id),
    CONSTRAINT FK_capsule_recipients_capsule FOREIGN KEY (capsule_id) REFERENCES dbo.capsules(id) ON DELETE NO ACTION,
    CONSTRAINT FK_capsule_recipients_user FOREIGN KEY (recipient_user_id) REFERENCES dbo.users(id) ON DELETE NO ACTION
);
GO
