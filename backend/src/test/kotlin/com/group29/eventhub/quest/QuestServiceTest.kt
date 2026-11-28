package com.group29.eventhub.quest

import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.quest.entity.QuestCompletionEntity
import com.group29.eventhub.quest.entity.QuestEntity
import com.group29.eventhub.quest.repository.ExpLedgerRepository
import com.group29.eventhub.quest.repository.QuestCompletionRepository
import com.group29.eventhub.quest.repository.QuestRepository
import com.group29.eventhub.quest.service.QuestService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.util.UUID

class QuestServiceTest {

    private val questRepository: QuestRepository = mock()
    private val questCompletionRepository: QuestCompletionRepository = mock()
    private val expLedgerRepository: ExpLedgerRepository = mock()
    private val eventService: EventService = mock()

    private lateinit var questService: QuestService

    @BeforeEach
    fun setup() {
        questService = QuestService(questRepository, questCompletionRepository, expLedgerRepository, eventService)
    }

    @Test
    fun `completeQuest awards EXP once and is idempotent on repeat calls`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val questId = UUID.randomUUID()
        val quest = QuestEntity(
            id = questId, eventId = eventId, title = "Check-in sớm",
            description = "Desc", points = 50, verificationMethod = "QR", status = "ACTIVE"
        )

        whenever(questRepository.findByIdAndDeletedAtIsNull(questId)).thenReturn(quest)
        whenever(questCompletionRepository.findByQuestIdAndUserId(questId, userId)).thenReturn(null)
        whenever(questCompletionRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(expLedgerRepository.existsBySourceTypeAndSourceIdAndUserId("QUEST", questId, userId)).thenReturn(false)
        whenever(expLedgerRepository.save(any())).thenAnswer { it.arguments[0] }

        val first = questService.completeQuest(userId, questId.toString())
        assertEquals("COMPLETED", first.completionStatus)
        verify(expLedgerRepository, times(1)).save(any())

        // Repeat call when already completed -> must not insert duplicate EXP
        whenever(questCompletionRepository.findByQuestIdAndUserId(questId, userId)).thenReturn(
            QuestCompletionEntity(questId = questId, userId = userId, status = "COMPLETED")
        )
        val second = questService.completeQuest(userId, questId.toString())
        assertEquals("COMPLETED", second.completionStatus)
        verify(expLedgerRepository, times(1)).save(any())
    }
}
