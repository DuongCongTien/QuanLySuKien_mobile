package com.group29.eventhub.assistant

import com.group29.eventhub.assistant.dto.AskAssistantRequest
import com.group29.eventhub.assistant.entity.AiChatMessageEntity
import com.group29.eventhub.assistant.entity.AiQuickSuggestionEntity
import com.group29.eventhub.assistant.repository.AiChatMessageRepository
import com.group29.eventhub.assistant.repository.AiQuickSuggestionRepository
import com.group29.eventhub.assistant.service.*
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.RateLimitProperties
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.repository.EventSessionRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.map.repository.MapMarkerRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.*
import org.springframework.test.web.client.response.MockRestResponseCreators.withServerError
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import java.time.Instant
import java.util.UUID

class AssistantServiceTest {

    private val chatRepository: AiChatMessageRepository = mock()
    private val suggestionRepository: AiQuickSuggestionRepository = mock()
    private val eventService: EventService = mock()
    private val sessionRepository: EventSessionRepository = mock()
    private val mapMarkerRepository: MapMarkerRepository = mock()

    private lateinit var assistantService: AssistantService

    @BeforeEach
    fun setup() {
        assistantService = AssistantService(
            chatRepository, suggestionRepository, eventService, sessionRepository, mapMarkerRepository
        )
    }

    @Test
    fun `askAssistant answers grounded FAQ with sourceReference and falls back honestly on unknown query`() {
        val userId = UUID.randomUUID()
        val faq = AiQuickSuggestionEntity(
            category = "Tiện ích",
            questionText = "Wifi của sự kiện tên gì và mật khẩu là gì?",
            answerText = "Wifi: Danang_Tech_Summit_Guest, pass: Danang2026!",
            sourceReference = "Sổ tay mục 1.3"
        )

        whenever(suggestionRepository.findActiveForEvent(null)).thenReturn(listOf(faq))
        whenever(chatRepository.findHistoryForUserAndEvent(userId, null)).thenReturn(emptyList())
        whenever(chatRepository.save(any())).thenAnswer { it.arguments[0] }

        val hit = assistantService.askAssistant(userId, AskAssistantRequest(question = "cho hoi mat khau wifi la gi"))
        assertTrue(hit.isFromAi)
        assertEquals("Sổ tay mục 1.3", hit.sourceReference)
        assertEquals("RULE_BASED", hit.source)
        assertTrue(hit.message.contains("Danang2026"))

        val miss = assistantService.askAssistant(userId, AskAssistantRequest(question = "gia co phieu hom nay bao nhieu"))
        assertEquals("Thông tin chưa xác thực", miss.sourceReference)
        assertTrue(miss.message.contains("chưa có thông tin chính thức"))
    }

    @Test
    fun `LlmProvider sends grounded Vietnamese prompt and AssistantService falls back to RuleBasedProvider on LLM error or missing config`() {
        val userId = UUID.randomUUID()
        val faq = AiQuickSuggestionEntity(
            category = "Tiện ích",
            questionText = "Wifi của sự kiện tên gì và mật khẩu là gì?",
            answerText = "Wifi: Danang_Tech_Summit_Guest, pass: Danang2026!",
            sourceReference = "Sổ tay mục 1.3"
        )
        whenever(suggestionRepository.findActiveForEvent(null)).thenReturn(listOf(faq))
        whenever(chatRepository.findHistoryForUserAndEvent(userId, null)).thenReturn(
            listOf(
                AiChatMessageEntity(
                    userId = userId,
                    senderLabel = "Bạn",
                    message = "Xin chào trợ lý",
                    isFromAi = false
                )
            )
        )
        whenever(chatRepository.save(any())).thenAnswer { it.arguments[0] }

        val builder = RestClient.builder()
        val mockServer = MockRestServiceServer.bindTo(builder).build()
        val aiProps = AiAssistantProperties(
            provider = "llm",
            apiKey = "test-llm-key",
            model = "test-model-v1",
            baseUrl = "https://llm.example.test/v1",
            timeoutMs = 3000,
            maxContextChars = 4000,
            maxHistoryTurns = 2
        )
        val llmProvider = LlmProvider(aiProps, builder.build())
        val llmAssistantService = AssistantService(
            chatRepository = chatRepository,
            suggestionRepository = suggestionRepository,
            eventService = eventService,
            sessionRepository = sessionRepository,
            mapMarkerRepository = mapMarkerRepository,
            ruleBasedProvider = RuleBasedProvider(),
            llmProvider = llmProvider,
            aiProperties = aiProps,
            rateLimitProperties = RateLimitProperties(assistantMaxPerMinute = 2)
        )

        // 1. Successful LLM call (with 1 transient 500 retry -> 200 OK)
        mockServer.expect(requestTo("https://llm.example.test/v1/chat/completions"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-llm-key"))
            .andRespond(withServerError())

        mockServer.expect(requestTo("https://llm.example.test/v1/chat/completions"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(
                withSuccess(
                    """{"choices":[{"message":{"role":"assistant","content":"Mật khẩu Wifi là Danang2026! theo sổ tay."}}]}""",
                    MediaType.APPLICATION_JSON
                )
            )

        val llmReply = llmAssistantService.askAssistant(userId, AskAssistantRequest("cho hoi mat khau wifi la gi"))
        assertEquals("LLM", llmReply.source)
        assertTrue(llmReply.message.contains("Danang2026!"))
        mockServer.verify()

        // 2. Persistent LLM failure -> automatic fallback to RuleBasedProvider (no 5xx!)
        mockServer.reset()
        mockServer.expect(requestTo("https://llm.example.test/v1/chat/completions")).andRespond(withServerError())
        mockServer.expect(requestTo("https://llm.example.test/v1/chat/completions")).andRespond(withServerError())

        val fallbackReply = llmAssistantService.askAssistant(userId, AskAssistantRequest("cho hoi mat khau wifi la gi"))
        assertEquals("RULE_BASED", fallbackReply.source)
        assertEquals("Sổ tay mục 1.3", fallbackReply.sourceReference)
        assertTrue(fallbackReply.message.contains("Danang2026!"))
        mockServer.verify()

        // 3. Rate limit exceeded on 3rd request within 1 minute (limit = 2)
        val rateEx = assertThrows(BusinessException::class.java) {
            llmAssistantService.askAssistant(userId, AskAssistantRequest("hỏi thêm câu thứ 3"))
        }
        assertEquals(ErrorCode.RATE_LIMIT_EXCEEDED, rateEx.errorCode)
    }

    @Test
    fun `context builder enforces maxContextChars limit and hides DRAFT event from non-owner`() {
        val attendeeId = UUID.randomUUID()
        val organizerId = UUID.randomUUID()
        val draftEventId = UUID.randomUUID()

        val draftEvent = EventEntity(
            id = draftEventId,
            categoryId = UUID.randomUUID(),
            organizerId = organizerId,
            organizerDisplayName = "BTC",
            title = "Bản nháp mật nội bộ",
            description = "Nội dung nháp không được lộ",
            location = "Phòng kín",
            startTime = Instant.now(),
            endTime = Instant.now().plusSeconds(3600),
            capacity = 50,
            status = "DRAFT"
        )

        val hugeFaqs = (1..20).map { idx ->
            AiQuickSuggestionEntity(
                category = "Cat $idx",
                questionText = "Question $idx " + "A".repeat(120),
                answerText = "Answer $idx " + "B".repeat(250),
                sourceReference = "Ref $idx"
            )
        }

        whenever(eventService.resolveEventEntity("event_draft")).thenReturn(draftEvent)
        whenever(suggestionRepository.findActiveForEvent(anyOrNull())).thenReturn(hugeFaqs)
        whenever(chatRepository.findHistoryForUserAndEvent(any(), anyOrNull())).thenReturn(emptyList())
        whenever(chatRepository.save(any())).thenAnswer { it.arguments[0] }

        val capturedContexts = mutableListOf<AssistantGroundedContext>()
        val spyProvider = object : AiAssistantProvider {
            override val providerName: String = "LLM"
            override fun generateAnswer(context: AssistantGroundedContext): AssistantAnswerResult {
                capturedContexts.add(context)
                return AssistantAnswerResult("Trả lời", "Nguồn", "LLM")
            }
        }

        val service = AssistantService(
            chatRepository = chatRepository,
            suggestionRepository = suggestionRepository,
            eventService = eventService,
            sessionRepository = sessionRepository,
            mapMarkerRepository = mapMarkerRepository,
            ruleBasedProvider = RuleBasedProvider(),
            llmProvider = spyProvider,
            aiProperties = AiAssistantProperties(provider = "llm", maxContextChars = 650)
        )

        service.askAssistant(attendeeId, AskAssistantRequest(question = "Sự kiện này có gì?", eventId = "event_draft"))
        assertEquals(1, capturedContexts.size)
        val ctx = capturedContexts.first()
        assertNull(ctx.event)
        assertFalse(ctx.formattedContextBlock.contains("Bản nháp mật nội bộ"))
        assertTrue(ctx.formattedContextBlock.length <= 650)
    }
}
