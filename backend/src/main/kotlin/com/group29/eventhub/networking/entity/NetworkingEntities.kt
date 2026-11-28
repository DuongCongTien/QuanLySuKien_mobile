package com.group29.eventhub.networking.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "match_scores", schema = "dbo")
class MatchScoreEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "target_user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var targetUserId: UUID,

    @Column(name = "score_percent", nullable = false)
    var scorePercent: Int,

    @Column(name = "reason", nullable = false, length = 500)
    var reason: String,

    @Column(name = "computed_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var computedAt: Instant = Instant.now()
)

@Entity
@Table(name = "connection_invitations", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class ConnectionInvitationEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "sender_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var senderId: UUID,

    @Column(name = "receiver_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var receiverId: UUID,

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "PENDING",

    @Column(name = "responded_at", columnDefinition = "DATETIME2(3)")
    var respondedAt: Instant? = null,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)
