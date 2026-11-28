package com.group29.eventhub.memory.dto

import java.util.UUID

data class EventMemoryDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID,
    val eventTitle: String,
    val checkInTimeMillis: Long,
    val completedQuestsCount: Int,
    val earnedPoints: Int,
    val badgeName: String,
    val certificateTitle: String,
    val connectedUsers: List<String>,
    val isPublic: Boolean
)

data class UpdateMemoryVisibilityRequest(
    val isPublic: Boolean
)
