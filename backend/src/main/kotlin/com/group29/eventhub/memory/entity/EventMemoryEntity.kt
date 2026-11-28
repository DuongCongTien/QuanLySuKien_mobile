package com.group29.eventhub.memory.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "event_memories", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class EventMemoryEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "check_in_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var checkInTime: Instant,

    @Column(name = "completed_quests_count", nullable = false)
    var completedQuestsCount: Int = 0,

    @Column(name = "earned_points", nullable = false)
    var earnedPoints: Int = 0,

    @Column(name = "badge_summary", length = 250)
    var badgeSummary: String? = null,

    @Column(name = "certificate_title", length = 250)
    var certificateTitle: String? = null,

    @Column(name = "connected_users_json", columnDefinition = "NVARCHAR(MAX)")
    var connectedUsersJson: String? = null,

    @Column(name = "is_public", nullable = false)
    var isPublic: Boolean = true,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)
