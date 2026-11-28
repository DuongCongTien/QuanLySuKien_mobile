package com.group29.eventhub.assistant.dto

import jakarta.validation.constraints.NotBlank
import java.util.UUID

data class ChatMessageDto(
    val id: UUID,
    val eventId: UUID?,
    val sender: String,
    val message: String,
    val timestampMillis: Long,
    val isFromAi: Boolean,
    val sourceReference: String?
)

data class FaqSuggestionDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID?,
    val category: String,
    val question: String,
    val answer: String,
    val sourceReference: String
)

data class AskAssistantRequest(
    @field:NotBlank val question: String,
    val eventId: String? = null
)
