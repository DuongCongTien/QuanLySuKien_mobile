package com.group29.eventhub.assistant.service

import com.group29.eventhub.assistant.dto.*
import com.group29.eventhub.assistant.entity.AiChatMessageEntity
import com.group29.eventhub.assistant.entity.AiQuickSuggestionEntity
import com.group29.eventhub.assistant.repository.AiChatMessageRepository
import com.group29.eventhub.assistant.repository.AiQuickSuggestionRepository
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.RateLimitProperties
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.entity.EventSessionEntity
import com.group29.eventhub.event.repository.EventSessionRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.map.entity.MapMarkerEntity
import com.group29.eventhub.map.repository.MapMarkerRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Service
class AssistantService @Autowired constructor(
    private val chatRepository: AiChatMessageRepository,
    private val suggestionRepository: AiQuickSuggestionRepository,
    private val eventService: EventService,
    private val sessionRepository: EventSessionRepository,
    private val mapMarkerRepository: MapMarkerRepository,
    private val ruleBasedProvider: RuleBasedProvider = RuleBasedProvider(),
    private val llmProvider: AiAssistantProvider? = null,
    private val aiProperties: AiAssistantProperties = AiAssistantProperties(),
    private val rateLimitProperties: RateLimitProperties = RateLimitProperties()
) {

    private val log = LoggerFactory.getLogger(AssistantService::class.java)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"))

    private data class UserWindowCounter(
        @Volatile var windowEpochMinute: Long,
        val count: AtomicInteger = AtomicInteger(0)
    )

    private val userRateBuckets = ConcurrentHashMap<UUID, UserWindowCounter>()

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
        return chatRepository.findHistoryForUserAndEvent(userId, eventId).map { toDto(it, null) }
    }

    @Transactional
    fun askAssistant(userId: UUID, request: AskAssistantRequest): ChatMessageDto {
        enforceUserRateLimit(userId)

        val cleanQuestion = request.question.trim()
        if (cleanQuestion.isEmpty()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Câu hỏi không được để trống.")
        }

        val resolvedEvent = request.eventId?.takeIf { it.isNotBlank() }?.let {
            runCatching { eventService.resolveEventEntity(it) }.getOrNull()
        }
        // Không lộ thông tin sự kiện DRAFT cho người dùng không phải Ban tổ chức sở hữu
        val event = if (resolvedEvent != null && resolvedEvent.status == "DRAFT" && resolvedEvent.organizerId != userId) {
            null
        } else {
            resolvedEvent
        }

        val context = buildGroundedContext(userId, cleanQuestion, event)

        chatRepository.save(
            AiChatMessageEntity(
                id = UuidV7Generator.next(),
                userId = userId,
                eventId = event?.id,
                senderLabel = "Bạn",
                message = cleanQuestion,
                isFromAi = false,
                sourceReference = null
            )
        )

        val result = resolveWithProviderAndFallback(context)
        val aiMsg = chatRepository.save(
            AiChatMessageEntity(
                id = UuidV7Generator.next(),
                userId = userId,
                eventId = event?.id,
                senderLabel = "AI Assistant",
                message = result.answer,
                isFromAi = true,
                sourceReference = result.sourceReference
            )
        )
        return toDto(aiMsg, result.providerSource)
    }

    internal fun buildGroundedContext(
        userId: UUID,
        cleanQuestion: String,
        event: EventEntity?
    ): AssistantGroundedContext {
        val faqs = suggestionRepository.findActiveForEvent(event?.id)
        val sessions = if (event != null) {
            sessionRepository.findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(event.id)
        } else emptyList()
        val markers = if (event != null) {
            mapMarkerRepository.findAllByEventIdOrderByCreatedAtAsc(event.id)
        } else emptyList()

        val historyLimit = (aiProperties.maxHistoryTurns.coerceIn(0, 10)) * 2
        val recentTurns = if (historyLimit > 0) {
            chatRepository.findHistoryForUserAndEvent(userId, event?.id)
                .takeLast(historyLimit)
                .map { msg ->
                    ConversationTurn(
                        role = if (msg.isFromAi) "assistant" else "user",
                        content = msg.message.take(400)
                    )
                }
        } else emptyList()

        val formattedBlock = formatBoundedContextBlock(
            event = event,
            faqs = faqs,
            sessions = sessions,
            markers = markers,
            maxChars = aiProperties.maxContextChars.coerceIn(300, 30000)
        )

        return AssistantGroundedContext(
            question = cleanQuestion,
            event = event,
            faqs = faqs,
            sessions = sessions,
            markers = markers,
            recentTurns = recentTurns,
            formattedContextBlock = formattedBlock
        )
    }

    private fun resolveWithProviderAndFallback(context: AssistantGroundedContext): AssistantAnswerResult {
        val useLlm = aiProperties.provider.trim().equals("llm", ignoreCase = true)
        if (useLlm && llmProvider != null) {
            return try {
                llmProvider.generateAnswer(context)
            } catch (ex: Exception) {
                log.warn(
                    "LLM provider không khả dụng ({}), tự động fallback sang RuleBasedProvider.",
                    ex.javaClass.simpleName
                )
                ruleBasedProvider.generateAnswer(context)
            }
        }
        return ruleBasedProvider.generateAnswer(context)
    }

    private fun formatBoundedContextBlock(
        event: EventEntity?,
        faqs: List<AiQuickSuggestionEntity>,
        sessions: List<EventSessionEntity>,
        markers: List<MapMarkerEntity>,
        maxChars: Int
    ): String {
        val sb = StringBuilder()
        if (event != null) {
            sb.appendLine("[THÔNG TIN SỰ KIỆN]")
            sb.appendLine("- Tên sự kiện: ${event.title}")
            sb.appendLine("- Ban tổ chức: ${event.organizerDisplayName}")
            sb.appendLine("- Trạng thái: ${event.status}")
            sb.appendLine("- Hình thức: ${if (event.isOnline) "Trực tuyến" else "Trực tiếp"}")
            sb.appendLine("- Địa điểm: ${event.location}")
            sb.appendLine("- Thời gian: ${timeFormatter.format(event.startTime)} đến ${timeFormatter.format(event.endTime)}")
            if (!event.description.isNullOrBlank()) {
                sb.appendLine("- Mô tả: ${event.description!!.take(600)}")
            }
            if (!event.requirements.isNullOrBlank()) {
                sb.appendLine("- Lưu ý tham dự: ${event.requirements!!.take(400)}")
            }
            sb.appendLine()
        }

        if (sessions.isNotEmpty() && sb.length < maxChars) {
            sb.appendLine("[LỊCH TRÌNH CÁC PHIÊN (SESSIONS)]")
            sessions.take(12).forEach { s ->
                sb.appendLine("- ${timeFormatter.format(s.startTime)} - ${timeFormatter.format(s.endTime)}: ${s.title} | Diễn giả: ${s.speakerName} | Phòng: ${s.room}")
            }
            sb.appendLine()
        }

        if (markers.isNotEmpty() && sb.length < maxChars) {
            sb.appendLine("[SƠ ĐỒ KHU VỰC (LIVE MAP)]")
            markers.take(12).forEach { m ->
                sb.appendLine("- ${m.title} (${m.markerType}): ${m.currentActivity}")
            }
            sb.appendLine()
        }

        if (faqs.isNotEmpty() && sb.length < maxChars) {
            sb.appendLine("[HỎI ĐÁP CHÍNH THỨC (FAQ)]")
            faqs.take(15).forEach { f ->
                sb.appendLine("- Hỏi: ${f.questionText}")
                sb.appendLine("  Đáp: ${f.answerText.take(400)} (Nguồn: ${f.sourceReference})")
            }
        }

        val raw = sb.toString().trim()
        return if (raw.length <= maxChars) raw else raw.take(maxChars)
    }

    private fun enforceUserRateLimit(userId: UUID) {
        val maxPerMinute = rateLimitProperties.assistantMaxPerMinute
        if (maxPerMinute <= 0) return
        val currentMinute = Instant.now().epochSecond / 60
        val counter = userRateBuckets.compute(userId) { _, existing ->
            if (existing == null || existing.windowEpochMinute != currentMinute) {
                UserWindowCounter(currentMinute, AtomicInteger(1))
            } else {
                existing.count.incrementAndGet()
                existing
            }
        }!!
        if (counter.count.get() > maxPerMinute) {
            throw BusinessException(
                ErrorCode.RATE_LIMIT_EXCEEDED,
                "Bạn đang gửi câu hỏi cho Trợ lý AI quá nhanh. Vui lòng thử lại sau ít giây."
            )
        }
    }

    private fun toDto(entity: AiChatMessageEntity, source: String?): ChatMessageDto {
        return ChatMessageDto(
            id = entity.id,
            eventId = entity.eventId,
            sender = entity.senderLabel,
            message = entity.message,
            timestampMillis = entity.createdAt.toEpochMilli(),
            isFromAi = entity.isFromAi,
            sourceReference = entity.sourceReference,
            source = source
        )
    }
}
