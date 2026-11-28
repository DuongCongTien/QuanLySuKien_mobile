package com.group29.eventhub.capsule.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.util.UUID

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
    val isLocked: Boolean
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
