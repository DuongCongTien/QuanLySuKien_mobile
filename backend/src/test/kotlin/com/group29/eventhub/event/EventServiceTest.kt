package com.group29.eventhub.event

import com.group29.eventhub.assistant.repository.AiQuickSuggestionRepository
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.event.dto.CtaStatus
import com.group29.eventhub.event.dto.UpdateEventRequest
import com.group29.eventhub.event.entity.CategoryEntity
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.repository.*
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.map.repository.MapMarkerRepository
import com.group29.eventhub.registration.entity.RegistrationEntity
import com.group29.eventhub.registration.repository.RegistrationRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.time.Instant
import java.util.Optional
import java.util.UUID

class EventServiceTest {

    private val categoryRepository: CategoryRepository = mock()
    private val eventRepository: EventRepository = mock()
    private val sessionRepository: EventSessionRepository = mock()
    private val speakerRepository: SpeakerRepository = mock()
    private val eventSpeakerRepository: EventSpeakerRepository = mock()
    private val eventUtilityRepository: EventUtilityRepository = mock()
    private val registrationRepository: RegistrationRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val aiQuickSuggestionRepository: AiQuickSuggestionRepository = mock()
    private val mapMarkerRepository: MapMarkerRepository = mock()

    private lateinit var eventService: EventService

    @BeforeEach
    fun setup() {
        whenever(aiQuickSuggestionRepository.findAllByEventIdOrderBySortOrderAsc(any())).thenReturn(emptyList())
        eventService = EventService(
            categoryRepository, eventRepository, sessionRepository,
            speakerRepository, eventSpeakerRepository, eventUtilityRepository,
            registrationRepository, userProfileRepository,
            aiQuickSuggestionRepository, mapMarkerRepository
        )
    }

    @Test
    fun `getEventDetail returns correct CTA statuses`() {
        val catId = UUID.randomUUID()
        val orgId = UUID.randomUUID()
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()

        val event = EventEntity(
            id = eventId,
            categoryId = catId,
            organizerId = orgId,
            organizerDisplayName = "DSA",
            title = "Tech Summit",
            location = "Đà Nẵng",
            startTime = Instant.now().plusSeconds(3600),
            endTime = Instant.now().plusSeconds(7200),
            capacity = 100,
            registeredCount = 50,
            status = "PUBLISHED"
        )

        whenever(eventRepository.findByIdAndDeletedAtIsNull(eventId)).thenReturn(event)
        whenever(categoryRepository.findById(catId)).thenReturn(Optional.of(CategoryEntity(catId, "tech", "Công nghệ")))
        whenever(sessionRepository.findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(eventId)).thenReturn(emptyList())
        whenever(eventSpeakerRepository.findAllByIdEventIdOrderBySortOrderAsc(eventId)).thenReturn(emptyList())
        whenever(eventUtilityRepository.findById(eventId)).thenReturn(Optional.empty())

        // 1. Not registered & seats available -> CAN_REGISTER
        whenever(registrationRepository.findActiveByUserIdAndEventId(userId, eventId)).thenReturn(null)
        assertEquals(CtaStatus.CAN_REGISTER, eventService.getEventDetail(eventId.toString(), userId).ctaStatus)

        // 2. Registered -> REGISTERED
        whenever(registrationRepository.findActiveByUserIdAndEventId(userId, eventId)).thenReturn(
            RegistrationEntity(eventId = eventId, userId = userId, ticketCode = "SEH-1", qrToken = "tok")
        )
        assertEquals(CtaStatus.REGISTERED, eventService.getEventDetail(eventId.toString(), userId).ctaStatus)

        // 3. Full capacity -> WAITLIST
        whenever(registrationRepository.findActiveByUserIdAndEventId(userId, eventId)).thenReturn(null)
        event.registeredCount = 100
        assertEquals(CtaStatus.WAITLIST, eventService.getEventDetail(eventId.toString(), userId).ctaStatus)

        // 4. Ended -> ENDED
        event.status = "ENDED"
        assertEquals(CtaStatus.ENDED, eventService.getEventDetail(eventId.toString(), userId).ctaStatus)
    }

    @Test
    fun `updateEvent rejects non-owner organizer`() {
        val ownerId = UUID.randomUUID()
        val otherOrganizerId = UUID.randomUUID()
        val eventId = UUID.randomUUID()

        val event = EventEntity(
            id = eventId,
            categoryId = UUID.randomUUID(),
            organizerId = ownerId,
            organizerDisplayName = "DSA",
            title = "Tech Summit",
            location = "Đà Nẵng",
            startTime = Instant.now(),
            endTime = Instant.now().plusSeconds(3600),
            capacity = 100,
            status = "PUBLISHED"
        )
        whenever(eventRepository.findByIdAndDeletedAtIsNull(eventId)).thenReturn(event)

        val ex = assertThrows(BusinessException::class.java) {
            eventService.updateEvent(
                otherOrganizerId,
                eventId.toString(),
                UpdateEventRequest("Updated", null, "Công nghệ", null, "Đà Nẵng", false, 1000L, 2000L, 100)
            )
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.errorCode)
    }

    @Test
    fun `getHomeFeed hides ended and past events while keeping active upcoming events`() {
        val catId = UUID.randomUUID()
        val orgId = UUID.randomUUID()
        val now = Instant.now()

        val activeEvent = EventEntity(
            id = UUID.randomUUID(), categoryId = catId, organizerId = orgId,
            organizerDisplayName = "DSA", title = "Upcoming Event", location = "Đà Nẵng",
            startTime = now.plusSeconds(3600), endTime = now.plusSeconds(7200),
            capacity = 100, status = "PUBLISHED", isFeatured = true
        )
        val statusEndedEvent = EventEntity(
            id = UUID.randomUUID(), categoryId = catId, organizerId = orgId,
            organizerDisplayName = "DSA", title = "Ended Status Event", location = "Đà Nẵng",
            startTime = now.plusSeconds(3600), endTime = now.plusSeconds(7200),
            capacity = 100, status = "ENDED"
        )
        val pastEndTimeEvent = EventEntity(
            id = UUID.randomUUID(), categoryId = catId, organizerId = orgId,
            organizerDisplayName = "DSA", title = "Past EndTime Event", location = "Đà Nẵng",
            startTime = now.minusSeconds(7200), endTime = now.minusSeconds(60),
            capacity = 100, status = "PUBLISHED"
        )

        whenever(categoryRepository.findAllByOrderBySortOrderAsc()).thenReturn(listOf(CategoryEntity(catId, "tech", "Công nghệ")))
        whenever(eventRepository.findAllByStatusNotAndDeletedAtIsNullOrderByStartTimeAscIdAsc("DRAFT"))
            .thenReturn(listOf(activeEvent, statusEndedEvent, pastEndTimeEvent))

        val feed = eventService.getHomeFeed(null)
        assertEquals(listOf("Upcoming Event"), feed.upcomingEvents.map { it.title })
        assertEquals(listOf("Upcoming Event"), feed.featuredEvents.map { it.title })
        assertEquals(listOf("Upcoming Event"), feed.recommendedEvents.map { it.title })
    }
}
