package com.group29.eventhub.journey

import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.entity.EventSessionEntity
import com.group29.eventhub.event.repository.EventSessionRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.journey.dto.ScheduleChangeRequest
import com.group29.eventhub.journey.dto.SkipStepRequest
import com.group29.eventhub.journey.entity.JourneyProfileEntity
import com.group29.eventhub.journey.entity.JourneyStepEntity
import com.group29.eventhub.journey.repository.*
import com.group29.eventhub.journey.service.JourneyService
import com.group29.eventhub.notification.service.NotificationService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional
import java.util.UUID

class JourneyServiceTest {

    private val profileRepository: JourneyProfileRepository = mock()
    private val stepRepository: JourneyStepRepository = mock()
    private val alternativeRepository: JourneyAlternativeRepository = mock()
    private val noticeRepository: ScheduleChangeNoticeRepository = mock()
    private val sessionRepository: EventSessionRepository = mock()
    private val eventService: EventService = mock()
    private val notificationService: NotificationService = mock()

    private lateinit var journeyService: JourneyService

    @BeforeEach
    fun setup() {
        journeyService = JourneyService(
            profileRepository, stepRepository, alternativeRepository, noticeRepository,
            sessionRepository, eventService, notificationService, ObjectMapper()
        )
    }

    @Test
    fun `completeStep rejects when requiresCheckIn is true and step is not checked in`() {
        val userId = UUID.randomUUID()
        val journeyId = UUID.randomUUID()
        val stepId = UUID.randomUUID()
        val profile = JourneyProfileEntity(
            id = journeyId, eventId = UUID.randomUUID(), userId = userId,
            goal = "AI", topicsJson = "[]", availableTime = "All", priority = "Tech"
        )
        val step = JourneyStepEntity(
            id = stepId, journeyId = journeyId, eventId = profile.eventId,
            stepOrder = 1, title = "Keynote", location = "Hall",
            startTime = Instant.now(), endTime = Instant.now().plus(1, ChronoUnit.HOURS),
            durationMinutes = 60, requiresCheckIn = true, isCheckedIn = false
        )

        whenever(stepRepository.findById(stepId)).thenReturn(Optional.of(step))
        whenever(profileRepository.findById(journeyId)).thenReturn(Optional.of(profile))

        assertThrows(BusinessException::class.java) {
            journeyService.completeStep(userId, stepId.toString())
        }
    }

    @Test
    fun `skipStep rejects mandatory step`() {
        val userId = UUID.randomUUID()
        val journeyId = UUID.randomUUID()
        val stepId = UUID.randomUUID()
        val profile = JourneyProfileEntity(
            id = journeyId, eventId = UUID.randomUUID(), userId = userId,
            goal = "AI", topicsJson = "[]", availableTime = "All", priority = "Tech"
        )
        val step = JourneyStepEntity(
            id = stepId, journeyId = journeyId, eventId = profile.eventId,
            stepOrder = 1, title = "Check-in bắt buộc", location = "Lobby",
            startTime = Instant.now(), endTime = Instant.now().plus(30, ChronoUnit.MINUTES),
            durationMinutes = 30, isMandatory = true
        )

        whenever(stepRepository.findById(stepId)).thenReturn(Optional.of(step))
        whenever(profileRepository.findById(journeyId)).thenReturn(Optional.of(profile))

        assertThrows(BusinessException::class.java) {
            journeyService.skipStep(userId, stepId.toString(), SkipStepRequest("Bận việc"))
        }
    }

    @Test
    fun `triggerScheduleChange updates journeys to NEEDS_UPDATE and notifies users`() {
        val organizerId = UUID.randomUUID()
        val attendeeId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val sessionId = UUID.randomUUID()
        val now = Instant.now()

        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = organizerId,
            organizerDisplayName = "BTC", title = "Hackathon", location = "DN",
            startTime = now, endTime = now.plus(5, ChronoUnit.HOURS), capacity = 100
        )
        val session = EventSessionEntity(
            id = sessionId, eventId = eventId, title = "Edge AI",
            speakerName = "Dr. An", room = "Hall A", startTime = now.plus(1, ChronoUnit.HOURS),
            endTime = now.plus(2, ChronoUnit.HOURS), isMandatory = false
        )
        val profile = JourneyProfileEntity(
            eventId = eventId, userId = attendeeId,
            goal = "AI", topicsJson = "[]", availableTime = "All", priority = "Tech", status = "ACTIVE"
        )

        whenever(eventService.resolveEventEntity("event_2")).thenReturn(event)
        whenever(sessionRepository.findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(eventId)).thenReturn(listOf(session))
        whenever(sessionRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(noticeRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(profileRepository.findAllByEventIdAndDeletedAtIsNullAndStatusNot(eventId, "CANCELLED")).thenReturn(listOf(profile))
        whenever(profileRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(stepRepository.findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(profile.id)).thenReturn(emptyList())

        val result = journeyService.triggerScheduleChange(organizerId, "event_2", ScheduleChangeRequest())
        assertEquals(1, result["affectedJourneys"])
        assertEquals("NEEDS_UPDATE", profile.status)
        verify(notificationService, times(1)).createAndPush(
            eq(attendeeId), eq("EVENT_UPDATE"), any(), any(), anyOrNull(), anyOrNull()
        )
    }
}
