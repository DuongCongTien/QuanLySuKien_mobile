package com.group29.eventhub.quest.dto

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import java.util.UUID

data class QuestDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID,
    val title: String,
    val description: String,
    val points: Int,
    val maxAttempts: Int,
    val verificationMethod: String,
    val status: String,
    val completionStatus: String
)

data class LeaderboardEntryDto(
    val rank: Int,
    val userId: UUID,
    val name: String,
    val subtitle: String,
    val totalPoints: Int
)

data class QuestProgressDto(
    val eventId: UUID,
    val totalPoints: Int,
    val completedCount: Int,
    val totalCount: Int
)

data class CreateQuestRequest(
    @field:NotBlank val title: String,
    @field:NotBlank val description: String,
    @field:Min(1) val points: Int,
    @field:Min(1) val maxAttempts: Int = 1,
    @field:NotBlank val verificationMethod: String,
    val status: String = "ACTIVE"
)
