package com.group29.eventhub.notification.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "notifications", schema = "dbo")
class NotificationEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "type", nullable = false, length = 30)
    var type: String,

    @Column(name = "title", nullable = false, length = 200)
    var title: String,

    @Column(name = "summary", nullable = false, length = 500)
    var summary: String,

    @Column(name = "target_id", length = 100)
    var targetId: String? = null,

    @Column(name = "payload_json", columnDefinition = "NVARCHAR(MAX)")
    var payloadJson: String? = null,

    @Column(name = "is_read", nullable = false)
    var isRead: Boolean = false,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @Column(name = "deleted_at", columnDefinition = "DATETIME2(3)")
    var deletedAt: Instant? = null
)
