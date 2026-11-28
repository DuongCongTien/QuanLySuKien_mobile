package com.group29.eventhub.quest.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "quests", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class QuestEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "title", nullable = false, length = 200)
    var title: String,

    @Column(name = "description", nullable = false, length = 1000)
    var description: String,

    @Column(name = "points", nullable = false)
    var points: Int,

    @Column(name = "max_attempts", nullable = false)
    var maxAttempts: Int = 1,

    @Column(name = "verification_method", nullable = false, length = 200)
    var verificationMethod: String,

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "ACTIVE",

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
@Table(name = "quest_completions", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class QuestCompletionEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "quest_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var questId: UUID,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "attempt_count", nullable = false)
    var attemptCount: Int = 1,

    @Column(name = "status", nullable = false, length = 30)
    var status: String = "IN_PROGRESS",

    @Column(name = "completed_at", columnDefinition = "DATETIME2(3)")
    var completedAt: Instant? = null,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)

@Entity
@Table(name = "exp_ledger", schema = "dbo")
class ExpLedgerEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "source_type", nullable = false, length = 30)
    var sourceType: String,

    @Column(name = "source_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var sourceId: UUID,

    @Column(name = "points", nullable = false)
    var points: Int,

    @Column(name = "description", length = 300)
    var description: String? = null,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "badges", schema = "dbo")
class BadgeEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "name", nullable = false, length = 120)
    var name: String,

    @Column(name = "description", nullable = false, length = 300)
    var description: String,

    @Column(name = "icon_name", nullable = false, length = 80)
    var iconName: String,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "user_badges", schema = "dbo")
class UserBadgeEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "badge_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var badgeId: UUID,

    @Column(name = "event_id", columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID? = null,

    @Column(name = "earned_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var earnedAt: Instant = Instant.now()
)
