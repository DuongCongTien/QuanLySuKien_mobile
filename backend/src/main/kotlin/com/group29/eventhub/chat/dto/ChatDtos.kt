package com.group29.eventhub.chat.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import java.util.UUID

data class ChatMemberDto(
    val userId: UUID,
    val fullName: String,
    val email: String,
    val role: String,
    val isOnline: Boolean
)

data class ChatReactionSummaryDto(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean
)

data class SharedContactDto(
    val userId: UUID,
    val fullName: String,
    val email: String,
    val jobTitle: String
)

data class ChatMessageDto(
    val id: UUID,
    val roomId: UUID,
    val senderId: UUID,
    val senderName: String,
    val isMine: Boolean,
    val messageType: String, // TEXT | STICKER | IMAGE | VIDEO | VOICE | FILE | CONTACT_CARD | SYSTEM
    val content: String,
    val mediaUrl: String? = null,
    val fileName: String? = null,
    val fileSizeBytes: Long? = null,
    val fileSha256: String? = null,
    val durationSeconds: Int? = null,
    val replyToMessageId: UUID? = null,
    val replyToPreview: String? = null,
    val forwardedFromName: String? = null,
    val ttlSeconds: Int? = null,
    val expiresAtMillis: Long? = null,
    val isExpired: Boolean = false,
    val sharedContact: SharedContactDto? = null,
    val isRecalled: Boolean = false,
    val isPinned: Boolean = false,
    val deliveryStatus: String = "SENT", // SENT | DELIVERED | SEEN
    val isSeenByOthers: Boolean = false,
    val reactions: List<ChatReactionSummaryDto> = emptyList(),
    val createdAtMillis: Long
)

data class ChatRoomSummaryDto(
    val id: UUID,
    val roomType: String, // DIRECT | GROUP
    val roomCode: String? = null,
    val title: String,
    val subtitle: String,
    val avatarUrl: String? = null,
    val otherUserId: UUID? = null,
    val otherUserEmail: String? = null,
    val isOnline: Boolean = false,
    val isBlockedByMe: Boolean = false,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val nickname: String? = null,
    val memberCount: Int = 2,
    val unreadCount: Int = 0,
    val lastMessagePreview: String = "",
    val lastMessageAtMillis: Long,
    val pinnedMessage: ChatMessageDto? = null,
    val members: List<ChatMemberDto> = emptyList()
)

data class RoomMediaResponseDto(
    val media: List<ChatMessageDto> = emptyList(),
    val files: List<ChatMessageDto> = emptyList()
)

data class OpenDirectChatRequest(
    @field:NotBlank val targetUserId: String
)

data class CreateGroupChatRequest(
    @field:NotBlank(message = "Tên nhóm không được để trống") val name: String,
    @field:NotEmpty(message = "Cần chọn ít nhất 1 thành viên để tạo nhóm") val memberIds: List<String>
)

data class InviteGroupMembersRequest(
    @field:NotEmpty val memberIds: List<String>
)

data class SendChatMessageRequest(
    val messageType: String = "TEXT",
    val content: String = "",
    val mediaUrl: String? = null,
    val fileName: String? = null,
    val fileSizeBytes: Long? = null,
    val fileSha256: String? = null,
    val durationSeconds: Int? = null,
    val replyToMessageId: UUID? = null,
    val ttlSeconds: Int? = null,
    val sharedUserId: String? = null
)

data class ForwardMessageRequest(
    val targetRoomId: UUID
)

data class UpdateRoomPreferencesRequest(
    val isPinned: Boolean? = null,
    val isMuted: Boolean? = null,
    val nickname: String? = null
)

data class ReactMessageRequest(
    @field:NotBlank val emoji: String
)
