package com.group29.eventhub.journey.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "journey_profiles", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class JourneyProfileEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "goal", nullable = false, length = 300)
    var goal: String,

    @Column(name = "topics_json", nullable = false, columnDefinition = "NVARCHAR(MAX)")
    var topicsJson: String,

    @Column(name = "available_time", nullable = false, length = 150)
    var availableTime: String,

    @Column(name = "priority", nullable = false, length = 150)
    var priority: String,

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "ACTIVE",

    @Column(name = "progress_percent", nullable = false)
    var progressPercent: Int = 0,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now(),

    @Column(name = "deleted_at", columnDefinition = "DATETIME2(3)")
    var deletedAt: Instant? = null
)

@Entity
@Table(name = "journey_steps", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class JourneyStepEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "journey_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var journeyId: UUID,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "session_id", columnDefinition = "UNIQUEIDENTIFIER")
    var sessionId: UUID? = null,

    @Column(name = "step_order", nullable = false)
    var stepOrder: Int,

    @Column(name = "title", nullable = false, length = 250)
    var title: String,

    @Column(name = "location", nullable = false, length = 200)
    var location: String,

    @Column(name = "start_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var startTime: Instant,

    @Column(name = "end_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var endTime: Instant,

    @Column(name = "duration_minutes", nullable = false)
    var durationMinutes: Int,

    @Column(name = "is_mandatory", nullable = false)
    var isMandatory: Boolean = false,

    @Column(name = "progress_status", nullable = false, length = 20)
    var progressStatus: String = "PLANNED",

    @Column(name = "match_score", nullable = false)
    var matchScore: Int = 80,

    @Column(name = "recommendation_reason", length = 500)
    var recommendationReason: String? = null,

    @Column(name = "requires_check_in", nullable = false)
    var requiresCheckIn: Boolean = true,

    @Column(name = "is_checked_in", nullable = false)
    var isCheckedIn: Boolean = false,

    @Column(name = "prerequisite_step_id", columnDefinition = "UNIQUEIDENTIFIER")
    var prerequisiteStepId: UUID? = null,

    @Column(name = "skip_reason", length = 500)
    var skipReason: String? = null,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)

@Entity
@Table(name = "journey_alternatives", schema = "dbo")
class JourneyAlternativeEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "step_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var stepId: UUID,

    @Column(name = "alternative_session_id", columnDefinition = "UNIQUEIDENTIFIER")
    var alternativeSessionId: UUID? = null,

    @Column(name = "alternative_title", nullable = false, length = 250)
    var alternativeTitle: String,

    @Column(name = "alternative_location", nullable = false, length = 200)
    var alternativeLocation: String,

    @Column(name = "start_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var startTime: Instant,

    @Column(name = "end_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var endTime: Instant,

    @Column(name = "reason", nullable = false, length = 500)
    var reason: String,

    @Column(name = "fit_score", nullable = false)
    var fitScore: Int = 85,

    @Column(name = "is_applied", nullable = false)
    var isApplied: Boolean = false,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "schedule_change_notices", schema = "dbo")
class ScheduleChangeNoticeEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "session_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var sessionId: UUID,

    @Column(name = "change_summary", nullable = false, length = 500)
    var changeSummary: String,

    @Column(name = "old_start_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var oldStartTime: Instant,

    @Column(name = "new_start_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var newStartTime: Instant,

    @Column(name = "created_by", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var createdBy: UUID,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)
