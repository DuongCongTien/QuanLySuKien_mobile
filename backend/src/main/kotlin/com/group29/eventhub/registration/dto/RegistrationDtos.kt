package com.group29.eventhub.registration.dto

import com.group29.eventhub.event.dto.EventSummaryDto
import jakarta.validation.constraints.NotBlank
import java.util.UUID

enum class ScanResult {
    VALID,
    ALREADY_CHECKED_IN,
    INVALID_TICKET,
    EVENT_ENDED
}

enum class CheckInStatusDto {
    CHECKED_IN,
    NOT_CHECKED_IN
}

data class RegisterEventRequest(
    @field:NotBlank(message = "eventId không được để trống")
    val eventId: String
)

data class RegistrationDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID,
    val userId: UUID,
    val userName: String,
    val userEmail: String,
    val status: String,
    val checkInStatus: CheckInStatusDto,
    val ticketCode: String,
    val qrToken: String,
    val registeredAtMillis: Long,
    val checkInAtMillis: Long?
)

data class MyEventItemDto(
    val registration: RegistrationDto,
    val event: EventSummaryDto
)

data class MyEventsResponse(
    val upcoming: List<MyEventItemDto>,
    val attended: List<MyEventItemDto>,
    val cancelled: List<MyEventItemDto>
)

data class ScanQrRequest(
    @field:NotBlank(message = "qrToken hoặc ticketCode không được để trống")
    val qrToken: String,
    val eventId: String? = null
)

data class ManualCheckInRequest(
    val registrationId: UUID? = null,
    val ticketCode: String? = null,
    val eventId: String? = null,
    val notes: String? = null
)

data class ScanQrResponse(
    val scanResult: ScanResult,
    val detailCode: String,
    val message: String,
    val attendeeName: String?,
    val attendeeEmail: String?,
    val ticketCode: String?,
    val checkedInAtMillis: Long?
)
