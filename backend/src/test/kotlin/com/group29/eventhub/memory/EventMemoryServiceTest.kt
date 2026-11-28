package com.group29.eventhub.memory

import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.memory.entity.EventMemoryEntity
import com.group29.eventhub.memory.repository.EventMemoryRepository
import com.group29.eventhub.memory.service.EventMemoryService
import com.group29.eventhub.networking.repository.ConnectionInvitationRepository
import com.group29.eventhub.quest.repository.*
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

class EventMemoryServiceTest {

    private val memoryRepository: EventMemoryRepository = mock()
    private val eventService: EventService = mock()
    private val registrationRepository: RegistrationRepository = mock()
    private val checkInRepository: CheckInRepository = mock()
    private val questRepository: QuestRepository = mock()
    private val questCompletionRepository: QuestCompletionRepository = mock()
    private val expLedgerRepository: ExpLedgerRepository = mock()
    private val userBadgeRepository: UserBadgeRepository = mock()
    private val badgeRepository: BadgeRepository = mock()
    private val connectionInvitationRepository: ConnectionInvitationRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()

    private lateinit var memoryService: EventMemoryService

    @BeforeEach
    fun setup() {
        memoryService = EventMemoryService(
            memoryRepository, eventService, registrationRepository, checkInRepository,
            questRepository, questCompletionRepository, expLedgerRepository,
            userBadgeRepository, badgeRepository, connectionInvitationRepository,
            userProfileRepository, ObjectMapper()
        )
    }

    @Test
    fun `updateVisibility toggles isPublic and returns connected companions`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = UUID.randomUUID(),
            organizerDisplayName = "BTC", title = "Tech Summit 2025", location = "DN",
            startTime = Instant.now(), endTime = Instant.now().plus(2, ChronoUnit.HOURS), capacity = 50
        )
        val memory = EventMemoryEntity(
            eventId = eventId, userId = userId, checkInTime = Instant.now().minus(1, ChronoUnit.DAYS),
            completedQuestsCount = 5, earnedPoints = 420, badgeSummary = "Người tiên phong",
            certificateTitle = "Chứng nhận", connectedUsersJson = "[\"Lê Bảo Ngọc\",\"Trần Đình Khang\"]",
            isPublic = true
        )

        whenever(eventService.resolveEventEntity("event_5")).thenReturn(event)
        whenever(memoryRepository.findByEventIdAndUserId(eventId, userId)).thenReturn(memory)
        whenever(memoryRepository.save(any())).thenAnswer { it.arguments[0] }

        val updated = memoryService.updateVisibility(userId, "event_5", false)

        assertFalse(updated.isPublic)
        assertEquals(2, updated.connectedUsers.size)
        assertEquals(420, updated.earnedPoints)
    }
}
