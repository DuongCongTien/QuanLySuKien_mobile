package com.group29.eventhub.capsule.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "capsules", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class CapsuleEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "creator_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var creatorId: UUID,

    @Column(name = "type", nullable = false, length = 20)
    var type: String = "PERSONAL",

    @Column(name = "title", nullable = false, length = 250)
    var title: String,

    @Column(name = "content", nullable = false, columnDefinition = "NVARCHAR(MAX)")
    var content: String,

    @Deprecated("Deprecated since V6: use CapsuleAttachmentEntity (dbo.capsule_attachments) instead")
    @Column(name = "attachments_json", columnDefinition = "NVARCHAR(MAX)")
    var attachmentsJson: String? = null,

    @Column(name = "unlock_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var unlockAt: Instant,

    @Column(name = "opened_at", columnDefinition = "DATETIME2(3)")
    var openedAt: Instant? = null,

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "LOCKED",

    @Column(name = "is_public", nullable = false)
    var isPublic: Boolean = false,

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
@Table(name = "capsule_recipients", schema = "dbo")
class CapsuleRecipientEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "capsule_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var capsuleId: UUID,

    @Column(name = "recipient_user_id", columnDefinition = "UNIQUEIDENTIFIER")
    var recipientUserId: UUID? = null,

    @Column(name = "recipient_name", nullable = false, length = 150)
    var recipientName: String,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "capsule_attachments", schema = "dbo")
class CapsuleAttachmentEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "capsule_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var capsuleId: UUID,

    @Column(name = "owner_user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var ownerUserId: UUID,

    @Column(name = "file_name", nullable = false, length = 255)
    var fileName: String,

    @Column(name = "content_type", nullable = false, length = 120)
    var contentType: String,

    @Column(name = "size_bytes", nullable = false)
    var sizeBytes: Long,

    @Column(name = "storage_key", nullable = false, length = 500)
    var storageKey: String,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "capsule_replies", schema = "dbo")
class CapsuleReplyEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "capsule_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var capsuleId: UUID,

    @Column(name = "author_user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var authorUserId: UUID,

    @Column(name = "content", nullable = false, length = 2000)
    var content: String,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "capsule_shares", schema = "dbo")
class CapsuleShareEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "capsule_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var capsuleId: UUID,

    @Column(name = "token_hash", nullable = false, length = 128)
    var tokenHash: String,

    @Column(name = "created_by", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var createdBy: UUID,

    @Column(name = "expires_at", columnDefinition = "DATETIME2(3)")
    var expiresAt: Instant? = null,

    @Column(name = "revoked_at", columnDefinition = "DATETIME2(3)")
    var revokedAt: Instant? = null,

    @Column(name = "view_count", nullable = false)
    var viewCount: Long = 0,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)
