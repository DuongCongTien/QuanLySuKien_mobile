package com.group29.eventhub.assistant.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

data class ChatMessageDto(
    val id: UUID,
    val eventId: UUID?,
    val sender: String,
    val message: String,
    val timestampMillis: Long,
    val isFromAi: Boolean,
    val sourceReference: String?,
    val source: String? = null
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
    @field:NotBlank(message = "Câu hỏi không được để trống")
    @field:Size(max = 1000, message = "Câu hỏi tối đa 1000 ký tự")
    val question: String,
    val eventId: String? = null
)
