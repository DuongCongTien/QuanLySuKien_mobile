package com.group29.eventhub.networking.dto

import jakarta.validation.constraints.NotBlank
import java.util.UUID

enum class ConnectionStatusDto {
    NONE,
    PENDING,
    ACCEPTED,
    DECLINED,
    BLOCKED;

    companion object {
        fun fromDbStatus(status: String?): ConnectionStatusDto = when (status?.uppercase()) {
            null, "", "NONE" -> NONE
            "PENDING" -> PENDING
            "ACCEPTED" -> ACCEPTED
            "DECLINED" -> DECLINED
            "BLOCKED" -> BLOCKED
            else -> NONE
        }
    }
}

data class MatchedUserDto(
    val id: UUID,
    val legacyCode: String?,
    val name: String,
    val email: String?,
    val title: String,
    val company: String,
    val bio: String,
    val avatarUrl: String?,
    val interests: List<String>,
    val goals: List<String>,
    val skills: List<String>,
    val eventId: UUID
)

data class NetworkingMatchDto(
    val user: MatchedUserDto,
    val matchScore: Int,
    val matchReason: String,
    val connectionStatus: ConnectionStatusDto,
    val invitationId: UUID?,
    val direction: String
)

data class SendConnectionInvitationRequest(
    @field:NotBlank val eventId: String,
    @field:NotBlank val targetUserId: String
)

data class RespondConnectionInvitationRequest(
    val accepted: Boolean,
    val eventId: String? = null
)
