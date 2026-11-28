package com.group29.eventhub.journey.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.util.UUID

data class JourneyAlternativeDto(
    val id: UUID,
    val alternativeSessionId: UUID?,
    val alternativeTitle: String,
    val alternativeLocation: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val reason: String,
    val fitScore: Int,
    val isApplied: Boolean
)

data class JourneyStepDto(
    val id: UUID,
    val legacyCode: String?,
    val journeyId: UUID,
    val eventId: UUID,
    val sessionId: UUID?,
    val stepOrder: Int,
    val title: String,
    val location: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMinutes: Int,
    val isMandatory: Boolean,
    val progress: String,
    val fitScore: Int,
    val recommendationReason: String,
    val requiresCheckIn: Boolean,
    val isCheckedIn: Boolean,
    val prerequisiteStepId: UUID?,
    val skipReason: String?,
    val hasConflict: Boolean,
    val alternatives: List<JourneyAlternativeDto> = emptyList()
)

data class UserJourneyDto(
    val id: UUID,
    val legacyCode: String?,
    val userId: UUID,
    val eventId: UUID,
    val goal: String,
    val topics: List<String>,
    val availableTime: String,
    val priority: String,
    val status: String,
    val steps: List<JourneyStepDto>,
    val progressPercent: Int
)

data class SetupJourneyRequest(
    @field:NotBlank val goal: String,
    val topics: List<String> = emptyList(),
    @field:NotBlank val availableTime: String,
    @field:NotBlank val priority: String
)

data class SkipStepRequest(
    @field:NotBlank val reason: String
)

data class ApplyAlternativeRequest(
    @field:NotNull val alternativeId: UUID
)

data class ScheduleChangeRequest(
    val sessionId: String? = null,
    val changeSummary: String = "Ban tổ chức điều chỉnh khung giờ phiên chuyên đề",
    val delayMinutes: Long = 30
)
