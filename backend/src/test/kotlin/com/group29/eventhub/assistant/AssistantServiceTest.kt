package com.group29.eventhub.assistant

import com.group29.eventhub.assistant.dto.AskAssistantRequest
import com.group29.eventhub.assistant.entity.AiQuickSuggestionEntity
import com.group29.eventhub.assistant.repository.AiChatMessageRepository
import com.group29.eventhub.assistant.repository.AiQuickSuggestionRepository
import com.group29.eventhub.assistant.service.AssistantService
import com.group29.eventhub.event.repository.EventSessionRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.map.repository.MapMarkerRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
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
        whenever(chatRepository.save(any())).thenAnswer { it.arguments[0] }

        val hit = assistantService.askAssistant(userId, AskAssistantRequest(question = "cho hoi mat khau wifi la gi"))
        assertTrue(hit.isFromAi)
        assertEquals("Sổ tay mục 1.3", hit.sourceReference)
        assertTrue(hit.message.contains("Danang2026"))

        val miss = assistantService.askAssistant(userId, AskAssistantRequest(question = "gia co phieu hom nay bao nhieu"))
        assertEquals("Thông tin chưa xác thực", miss.sourceReference)
        assertTrue(miss.message.contains("chưa có thông tin chính thức"))
    }
}
