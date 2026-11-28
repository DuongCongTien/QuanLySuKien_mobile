package com.group29.eventhub.waitlist.dto

import com.group29.eventhub.registration.dto.RegistrationDto
import jakarta.validation.constraints.NotBlank
import java.util.UUID

data class JoinWaitlistRequest(
    @field:NotBlank val eventId: String
)

data class RespondOfferRequest(
    val accepted: Boolean
)

data class WaitlistEntryDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID,
    val userId: UUID,
    val userName: String,
    val userEmail: String,
    val queuePosition: Int,
    val joinedAtMillis: Long,
    val status: String
)

data class SeatOfferDto(
    val id: UUID,
    val legacyCode: String?,
    val waitlistEntryId: UUID,
    val eventId: UUID,
    val eventTitle: String,
    val userId: UUID,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val status: String
)

data class WaitlistStatusResponse(
    val entry: WaitlistEntryDto?,
    val activeOffer: SeatOfferDto?
)

data class RespondOfferResponse(
    val accepted: Boolean,
    val message: String,
    val registration: RegistrationDto? = null
)

data class OrganizerWaitlistResponse(
    val confirmedCount: Int,
    val heldCount: Int,
    val waitingCount: Int,
    val entries: List<WaitlistEntryDto>
)
