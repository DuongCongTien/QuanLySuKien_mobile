package com.group29.eventhub.chat.entity

import jakarta.persistence.*
import java.io.Serializable
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "chat_rooms", schema = "dbo")
class ChatRoomEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UUID.randomUUID(),

    @Column(name = "room_type", nullable = false, length = 20)
    var roomType: String = "DIRECT", // DIRECT | GROUP

    @Column(name = "room_code", length = 16)
    var roomCode: String? = null, // #XXXXXX for GROUP

    @Column(name = "name", length = 200)
    var name: String? = null,

    @Column(name = "avatar_url", length = 500)
    var avatarUrl: String? = null,

    @Column(name = "direct_pair_key", length = 100)
    var directPairKey: String? = null,

    @Column(name = "created_by", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var createdBy: UUID = UUID.randomUUID(),

    @Column(name = "pinned_message_id", columnDefinition = "UNIQUEIDENTIFIER")
    var pinnedMessageId: UUID? = null,

    @Column(name = "last_message_preview", length = 300)
    var lastMessagePreview: String? = null,

    @Column(name = "last_message_at", columnDefinition = "DATETIME2(3)")
    var lastMessageAt: Instant? = null,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)

@Embeddable
data class ChatRoomMemberId(
    @Column(name = "room_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var roomId: UUID = UUID.randomUUID(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID = UUID.randomUUID()
) : Serializable

@Entity
@Table(name = "chat_room_members", schema = "dbo")
class ChatRoomMemberEntity(
    @EmbeddedId
    var id: ChatRoomMemberId = ChatRoomMemberId(),

    @Column(name = "role", nullable = false, length = 20)
    var role: String = "MEMBER", // OWNER | ADMIN | MEMBER

    @Column(name = "last_read_at", columnDefinition = "DATETIME2(3)")
    var lastReadAt: Instant? = null,

    @Column(name = "is_pinned", nullable = false)
    var isPinned: Boolean = false,

    @Column(name = "is_muted", nullable = false)
    var isMuted: Boolean = false,

    @Column(name = "nickname", length = 100)
    var nickname: String? = null,

    @Column(name = "cleared_before_at", columnDefinition = "DATETIME2(3)")
    var clearedBeforeAt: Instant? = null,

    @Column(name = "joined_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var joinedAt: Instant = Instant.now()
)

@Entity
@Table(name = "chat_messages", schema = "dbo")
class ChatMessageEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UUID.randomUUID(),

    @Column(name = "room_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var roomId: UUID = UUID.randomUUID(),

    @Column(name = "sender_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var senderId: UUID = UUID.randomUUID(),

    @Column(name = "message_type", nullable = false, length = 20)
    var messageType: String = "TEXT", // TEXT | STICKER | IMAGE | VIDEO | VOICE | FILE | CONTACT_CARD | SYSTEM

    @Column(name = "content", nullable = false, columnDefinition = "NVARCHAR(MAX)")
    var content: String = "",

    @Column(name = "media_url", length = 500)
    var mediaUrl: String? = null,

    @Column(name = "file_name", length = 255)
    var fileName: String? = null,

    @Column(name = "file_size_bytes")
    var fileSizeBytes: Long? = null,

    @Column(name = "file_sha256", length = 64)
    var fileSha256: String? = null,

    @Column(name = "duration_seconds")
    var durationSeconds: Int? = null,

    @Column(name = "reply_to_message_id", columnDefinition = "UNIQUEIDENTIFIER")
    var replyToMessageId: UUID? = null,

    @Column(name = "forwarded_from_name", length = 120)
    var forwardedFromName: String? = null,

    @Column(name = "ttl_seconds")
    var ttlSeconds: Int? = null,

    @Column(name = "expires_at", columnDefinition = "DATETIME2(3)")
    var expiresAt: Instant? = null,

    @Column(name = "shared_user_id", columnDefinition = "UNIQUEIDENTIFIER")
    var sharedUserId: UUID? = null,

    @Column(name = "is_recalled", nullable = false)
    var isRecalled: Boolean = false,

    @Column(name = "is_pinned", nullable = false)
    var isPinned: Boolean = false,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Embeddable
data class ChatMessageReactionId(
    @Column(name = "message_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var messageId: UUID = UUID.randomUUID(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID = UUID.randomUUID()
) : Serializable

@Entity
@Table(name = "chat_message_reactions", schema = "dbo")
class ChatMessageReactionEntity(
    @EmbeddedId
    var id: ChatMessageReactionId = ChatMessageReactionId(),

    @Column(name = "emoji", nullable = false, length = 16)
    var emoji: String = "❤️",

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Embeddable
data class UserBlockId(
    @Column(name = "blocker_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var blockerId: UUID = UUID.randomUUID(),

    @Column(name = "blocked_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var blockedId: UUID = UUID.randomUUID()
) : Serializable

@Entity
@Table(name = "user_blocks", schema = "dbo")
class UserBlockEntity(
    @EmbeddedId
    var id: UserBlockId = UserBlockId(),

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)
