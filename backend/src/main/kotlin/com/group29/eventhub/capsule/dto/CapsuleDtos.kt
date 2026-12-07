package com.group29.eventhub.capsule.dto

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.util.UUID

data class CapsuleAttachmentDto(
    val id: UUID,
    val fileName: String,
    val contentType: String,
    val size: Long,
    val downloadUrl: String,
    val createdAtMillis: Long
)

data class TimeCapsuleDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID,
    val creatorId: UUID,
    val creatorName: String,
    val recipientName: String,
    val title: String,
    val message: String,
    val type: String,
    val status: String,
    val createdAtMillis: Long,
    val unlockAtMillis: Long,
    val openedAtMillis: Long?,
    val isPublic: Boolean,
    val isLocked: Boolean,
    val attachmentCount: Int = 0,
    val attachments: List<CapsuleAttachmentDto> = emptyList()
)

data class CreateTimeCapsuleRequest(
    @field:NotBlank val eventId: String,
    val type: String = "PERSONAL",
    @field:NotBlank val title: String,
    @field:NotBlank val message: String,
    val recipientName: String? = null,
    val recipientUserId: String? = null,
    @field:NotNull val unlockAtMillis: Long,
    val isPublic: Boolean = false
)

data class CreateCapsuleReplyRequest(
    @field:NotBlank(message = "Nội dung phản hồi không được để trống")
    @field:Size(max = 2000, message = "Nội dung phản hồi tối đa 2000 ký tự")
    val content: String
)

data class CapsuleReplyDto(
    val id: UUID,
    val capsuleId: UUID,
    val authorUserId: UUID,
    val authorName: String,
    val content: String,
    val createdAtMillis: Long
)

data class CreateCapsuleShareRequest(
    @field:Min(value = 1, message = "Thời hạn chia sẻ tối thiểu 1 giờ")
    @field:Max(value = 8760, message = "Thời hạn chia sẻ tối đa 8760 giờ (1 năm)")
    val expiresInHours: Long? = null
)

data class CapsuleShareCreatedDto(
    val id: UUID,
    val capsuleId: UUID,
    val shareUrl: String,
    val expiresAtMillis: Long?,
    val createdAtMillis: Long
)

data class CapsuleShareDto(
    val id: UUID,
    val capsuleId: UUID,
    val expiresAtMillis: Long?,
    val revokedAtMillis: Long?,
    val viewCount: Long,
    val isActive: Boolean,
    val createdAtMillis: Long
)

data class PublicCapsuleDto(
    val title: String,
    val message: String,
    val type: String,
    val creatorDisplayName: String,
    val eventTitle: String,
    val createdAtMillis: Long,
    val unlockAtMillis: Long,
    val openedAtMillis: Long?,
    val attachments: List<CapsuleAttachmentDto>
)
