package com.group29.eventhub.assistant.service

import com.group29.eventhub.assistant.dto.*
import com.group29.eventhub.assistant.entity.AiChatMessageEntity
import com.group29.eventhub.assistant.entity.AiQuickSuggestionEntity
import com.group29.eventhub.assistant.repository.AiChatMessageRepository
import com.group29.eventhub.assistant.repository.AiQuickSuggestionRepository
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.common.util.VietnameseTextNormalizer
import com.group29.eventhub.event.repository.EventSessionRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.map.repository.MapMarkerRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@Service
class AssistantService(
    private val chatRepository: AiChatMessageRepository,
    private val suggestionRepository: AiQuickSuggestionRepository,
    private val eventService: EventService,
    private val sessionRepository: EventSessionRepository,
    private val mapMarkerRepository: MapMarkerRepository
) {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"))

    @Transactional(readOnly = true)
    fun getQuickSuggestions(eventIdOrCode: String?): List<FaqSuggestionDto> {
        val eventId = eventIdOrCode?.takeIf { it.isNotBlank() }?.let { eventService.resolveEventEntity(it).id }
        return suggestionRepository.findActiveForEvent(eventId).map {
            FaqSuggestionDto(
                id = it.id,
                legacyCode = it.legacyCode,
                eventId = it.eventId,
                category = it.category,
                question = it.questionText,
                answer = it.answerText,
                sourceReference = it.sourceReference
            )
        }
    }

    @Transactional(readOnly = true)
    fun getChatHistory(userId: UUID, eventIdOrCode: String?): List<ChatMessageDto> {
        val eventId = eventIdOrCode?.takeIf { it.isNotBlank() }?.let { eventService.resolveEventEntity(it).id }
        return chatRepository.findHistoryForUserAndEvent(userId, eventId).map(::toDto)
    }

    @Transactional
    fun askAssistant(userId: UUID, request: AskAssistantRequest): ChatMessageDto {
        val event = request.eventId?.takeIf { it.isNotBlank() }?.let {
            runCatching { eventService.resolveEventEntity(it) }.getOrNull()
        }

        chatRepository.save(
            AiChatMessageEntity(
                id = UuidV7Generator.next(),
                userId = userId,
                eventId = event?.id,
                senderLabel = "Bạn",
                message = request.question.trim(),
                isFromAi = false,
                sourceReference = null
            )
        )

        val (answer, sourceRef) = resolveGroundedAnswer(request.question, event?.id)
        val aiMsg = chatRepository.save(
            AiChatMessageEntity(
                id = UuidV7Generator.next(),
                userId = userId,
                eventId = event?.id,
                senderLabel = "AI Assistant",
                message = answer,
                isFromAi = true,
                sourceReference = sourceRef
            )
        )
        return toDto(aiMsg)
    }

    private fun resolveGroundedAnswer(question: String, eventId: UUID?): Pair<String, String> {
        val normalizedQ = VietnameseTextNormalizer.normalizeForSearch(question)
        val tokens = normalizedQ.split(Regex("[\\s,?.;:!]+")).filter { it.length > 2 }.toSet()

        val faqs = suggestionRepository.findActiveForEvent(eventId)
        val bestFaq = findBestFaqMatch(faqs, normalizedQ, tokens)
        if (bestFaq != null) {
            return bestFaq.answerText to bestFaq.sourceReference
        }

        if (eventId != null) {
            val event = eventService.resolveEventEntity(eventId.toString())
            if (tokens.any { it in setOf("lich", "trinh", "phien", "session", "gio", "dien", "gia") }) {
                val sessions = sessionRepository.findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(event.id)
                if (sessions.isNotEmpty()) {
                    val summary = sessions.take(4).joinToString("\n") { s ->
                        "• ${timeFormatter.format(s.startTime)} - ${s.title} (${s.room})"
                    }
                    return "Lịch trình chính thức của '${event.title}':\n$summary" to "Dữ liệu Event Sessions - Hệ thống"
                }
            }
            if (tokens.any { it in setOf("dia", "diem", "phong", "ban", "do", "map", "san", "khau") }) {
                val markers = mapMarkerRepository.findAllByEventIdOrderByCreatedAtAsc(event.id)
                if (markers.isNotEmpty()) {
                    val summary = markers.take(4).joinToString("; ") { "${it.title}: ${it.currentActivity}" }
                    return "Địa điểm tổ chức: ${event.location}. Các khu vực trên sơ đồ: $summary." to "Sơ đồ trực tuyến Live Map"
                }
                return "Sự kiện '${event.title}' diễn ra tại: ${event.location}." to "Thông tin sự kiện chính thức"
            }
        }

        return "Hiện tại hệ thống chưa có thông tin chính thức về câu hỏi này từ Ban tổ chức. Vui lòng liên hệ Bàn hỗ trợ tại Sảnh chính để được giải đáp trực tiếp." to "Thông tin chưa xác thực"
    }

    private fun findBestFaqMatch(
        faqs: List<AiQuickSuggestionEntity>,
        normalizedQ: String,
        tokens: Set<String>
    ): AiQuickSuggestionEntity? {
        if (faqs.isEmpty() || tokens.isEmpty()) return null
        return faqs.map { faq ->
            val targetText = VietnameseTextNormalizer.normalizeForSearch("${faq.questionText} ${faq.category}")
            val matchCount = tokens.count { targetText.contains(it) }
            val exactBonus = if (targetText.contains(normalizedQ)) 10 else 0
            faq to (matchCount + exactBonus)
        }
            .filter { it.second >= 2 }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun toDto(entity: AiChatMessageEntity): ChatMessageDto {
        return ChatMessageDto(
            id = entity.id,
            eventId = entity.eventId,
            sender = entity.senderLabel,
            message = entity.message,
            timestampMillis = entity.createdAt.toEpochMilli(),
            isFromAi = entity.isFromAi,
            sourceReference = entity.sourceReference
        )
    }
}
