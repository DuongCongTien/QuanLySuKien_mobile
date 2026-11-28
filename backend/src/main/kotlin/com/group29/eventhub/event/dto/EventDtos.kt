package com.group29.eventhub.event.dto

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.math.BigDecimal
import java.util.UUID

enum class CtaStatus {
    CAN_REGISTER,
    REGISTERED,
    WAITLIST,
    ENDED
}

data class CategoryDto(
    val id: UUID,
    val slug: String,
    val name: String,
    val iconName: String?
)

data class EventSessionDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID,
    val title: String,
    val speaker: String,
    val room: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val isMandatory: Boolean
)

data class SpeakerDto(
    val id: UUID,
    val fullName: String,
    val titleOrg: String?,
    val bio: String?,
    val avatarUrl: String?,
    val role: String
)

data class EventUtilitiesDto(
    val enableMap: Boolean = true,
    val enableQuests: Boolean = true,
    val enableAi: Boolean = true,
    val enableCapsule: Boolean = true,
    val enableJourney: Boolean = true,
    val enableSecretMission: Boolean = true,
    val enableWaitlist: Boolean = true
)

data class EventSummaryDto(
    val id: UUID,
    val legacyCode: String?,
    val title: String,
    val description: String,
    val category: String,
    val coverUrl: String?,
    val location: String,
    val isOnline: Boolean,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val capacity: Int,
    val registeredCount: Int,
    val ticketPrice: BigDecimal,
    val status: String,
    val organizerId: UUID,
    val organizerName: String,
    val isFeatured: Boolean,
    val requirements: String
)

data class EventDetailDto(
    val id: UUID,
    val legacyCode: String?,
    val title: String,
    val description: String,
    val category: String,
    val coverUrl: String?,
    val location: String,
    val isOnline: Boolean,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val capacity: Int,
    val registeredCount: Int,
    val ticketPrice: BigDecimal,
    val status: String,
    val organizerId: UUID,
    val organizerName: String,
    val speakerNames: List<String>,
    val speakers: List<SpeakerDto>,
    val requirements: String,
    val isFeatured: Boolean,
    val sessions: List<EventSessionDto>,
    val utilities: EventUtilitiesDto,
    val ctaStatus: CtaStatus,
    val userTicketCode: String? = null
)

data class HomeFeedDto(
    val categories: List<CategoryDto>,
    val featuredEvents: List<EventSummaryDto>,
    val recommendedEvents: List<EventSummaryDto>,
    val upcomingEvents: List<EventSummaryDto>
)

data class CreateSessionInput(
    @field:NotBlank val title: String,
    @field:NotBlank val speaker: String,
    @field:NotBlank val room: String,
    @field:NotNull val startTimeMillis: Long,
    @field:NotNull val endTimeMillis: Long,
    val isMandatory: Boolean = false
)

data class CreateEventRequest(
    @field:NotBlank(message = "Tiêu đề sự kiện không được để trống")
    val title: String,
    val description: String? = null,
    @field:NotBlank(message = "Danh mục không được để trống")
    val category: String,
    val coverUrl: String? = null,
    @field:NotBlank(message = "Địa điểm không được để trống")
    val location: String,
    val isOnline: Boolean = false,
    @field:NotNull val startTimeMillis: Long,
    @field:NotNull val endTimeMillis: Long,
    @field:Min(1) val capacity: Int,
    val ticketPrice: BigDecimal = BigDecimal.ZERO,
    val status: String = "DRAFT",
    val isFeatured: Boolean = false,
    val requirements: String? = null,
    val sessions: List<CreateSessionInput> = emptyList(),
    val utilities: EventUtilitiesDto = EventUtilitiesDto()
)

data class UpdateEventRequest(
    @field:NotBlank val title: String,
    val description: String? = null,
    @field:NotBlank val category: String,
    val coverUrl: String? = null,
    @field:NotBlank val location: String,
    val isOnline: Boolean = false,
    @field:NotNull val startTimeMillis: Long,
    @field:NotNull val endTimeMillis: Long,
    @field:Min(1) val capacity: Int,
    val ticketPrice: BigDecimal = BigDecimal.ZERO,
    val status: String? = null,
    val isFeatured: Boolean = false,
    val requirements: String? = null,
    val utilities: EventUtilitiesDto? = null
)
