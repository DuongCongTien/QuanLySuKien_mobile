package com.group29.eventhub.mission.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "secret_missions", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class SecretMissionEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "title", nullable = false, length = 200)
    var title: String,

    @Column(name = "description", nullable = false, columnDefinition = "NVARCHAR(MAX)")
    var description: String,

    @Column(name = "target_action", nullable = false, length = 250)
    var targetAction: String,

    @Column(name = "difficulty", nullable = false, length = 20)
    var difficulty: String = "MEDIUM",

    @Column(name = "reward_points", nullable = false)
    var rewardPoints: Int,

    @Column(name = "badge_name", nullable = false, length = 120)
    var badgeName: String,

    @Column(name = "badge_icon", nullable = false, length = 80)
    var badgeIcon: String = "ic_badge_detective",

    @Column(name = "deadline_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var deadlineAt: Instant,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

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
@Table(name = "secret_mission_hints", schema = "dbo")
class SecretMissionHintEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "mission_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var missionId: UUID,

    @Column(name = "hint_level", nullable = false)
    var hintLevel: Int,

    @Column(name = "hint_text", nullable = false, length = 500)
    var hintText: String
)

@Entity
@Table(name = "mission_submissions", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class MissionSubmissionEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "mission_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var missionId: UUID,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "unlocked_hints_count", nullable = false)
    var unlockedHintsCount: Int = 0,

    @Column(name = "evidence_text", length = 1000)
    var evidenceText: String? = null,

    @Column(name = "evidence_file_url", length = 500)
    var evidenceFileUrl: String? = null,

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "AVAILABLE",

    @Column(name = "reject_reason", length = 500)
    var rejectReason: String? = null,

    @Column(name = "reviewer_id", columnDefinition = "UNIQUEIDENTIFIER")
    var reviewerId: UUID? = null,

    @Column(name = "reviewed_at", columnDefinition = "DATETIME2(3)")
    var reviewedAt: Instant? = null,

    @Column(name = "reward_claimed", nullable = false)
    var rewardClaimed: Boolean = false,

    @Column(name = "claimed_at", columnDefinition = "DATETIME2(3)")
    var claimedAt: Instant? = null,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now(),

    @Column(name = "deleted_at", columnDefinition = "DATETIME2(3)")
    var deletedAt: Instant? = null
)
