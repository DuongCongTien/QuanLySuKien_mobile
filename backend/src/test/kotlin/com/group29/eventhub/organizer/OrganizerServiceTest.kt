package com.group29.eventhub.organizer

import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.event.entity.CategoryEntity
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.repository.CategoryRepository
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.organizer.service.OrganizerService
import com.group29.eventhub.registration.dto.CheckInStatusDto
import com.group29.eventhub.registration.dto.RegistrationDto
import com.group29.eventhub.registration.entity.RegistrationEntity
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.group29.eventhub.registration.service.RegistrationService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

class OrganizerServiceTest {

    private val eventRepository: EventRepository = mock()
    private val categoryRepository: CategoryRepository = mock()
    private val registrationRepository: RegistrationRepository = mock()
    private val checkInRepository: CheckInRepository = mock()
    private val eventService: EventService = mock()
    private val registrationService: RegistrationService = mock()

    private lateinit var organizerService: OrganizerService

    @BeforeEach
    fun setup() {
        organizerService = OrganizerService(
            eventRepository, categoryRepository, registrationRepository,
            checkInRepository, eventService, registrationService
        )
    }

    @Test
    fun `getDashboard calculates KPIs accurately`() {
        val orgId = UUID.randomUUID()
        val catId = UUID.randomUUID()
        val evId = UUID.randomUUID()
        val reg1Id = UUID.randomUUID()
        val reg2Id = UUID.randomUUID()
        val event = EventEntity(
            id = evId, categoryId = catId, organizerId = orgId,
            organizerDisplayName = "DSA", title = "Workshop", location = "ĐN",
            startTime = Instant.now(), endTime = Instant.now().plusSeconds(3600),
            capacity = 50, registeredCount = 99, ticketPrice = BigDecimal("100000.00"), status = "PUBLISHED"
        )

        whenever(eventRepository.findAllByOrganizerIdAndDeletedAtIsNullOrderByCreatedAtDescIdAsc(orgId)).thenReturn(listOf(event))
        whenever(categoryRepository.findAll()).thenReturn(listOf(CategoryEntity(catId, "tech", "Công nghệ")))
        whenever(checkInRepository.findAllByEventId(evId)).thenReturn(
            listOf(
                com.group29.eventhub.registration.entity.CheckInEntity(
                    registrationId = reg1Id,
                    eventId = evId,
                    performedByUserId = orgId
                )
            )
        )
        whenever(registrationRepository.findAllByEventIdAndDeletedAtIsNullOrderByRegisteredAtDesc(evId)).thenReturn(
            listOf(
                RegistrationEntity(id = reg1Id, eventId = evId, userId = UUID.randomUUID(), status = "ATTENDED", ticketCode = "T1", qrToken = "qt1"),
                RegistrationEntity(id = reg2Id, eventId = evId, userId = UUID.randomUUID(), status = "REGISTERED", ticketCode = "T2", qrToken = "qt2"),
                RegistrationEntity(eventId = evId, userId = UUID.randomUUID(), status = "CANCELLED", ticketCode = "C1", qrToken = "q1")
            )
        )
        whenever(eventService.toSummary(any(), any())).thenReturn(
            com.group29.eventhub.event.dto.EventSummaryDto(
                evId, null, "Workshop", "", "Công nghệ", null, "ĐN", false,
                0L, 1000L, 50, 99, BigDecimal("100000.00"), "PUBLISHED", orgId, "DSA", false, ""
            )
        )

        val kpi = organizerService.getDashboard(orgId)
        assertEquals(2, kpi.totalRegistered)
        assertEquals(1, kpi.totalCheckedIn)
        assertEquals(1, kpi.totalPending)
        assertEquals(1, kpi.totalCancelled)
        assertEquals(48, kpi.remainingCapacity)
        assertEquals(0, BigDecimal("200000.00").compareTo(kpi.totalRevenue))
        assertEquals(50.0f, kpi.attendanceRate)
        assertEquals(2, kpi.managedEvents.first().registeredCount)
    }

    @Test
    fun `getEventAttendees rejects non-owner organizer`() {
        val ownerId = UUID.randomUUID()
        val strangerOrgId = UUID.randomUUID()
        val evId = UUID.randomUUID()
        val event = EventEntity(
            id = evId, categoryId = UUID.randomUUID(), organizerId = ownerId,
            organizerDisplayName = "DSA", title = "Workshop", location = "ĐN",
            startTime = Instant.now(), endTime = Instant.now().plusSeconds(3600),
            capacity = 50, status = "PUBLISHED"
        )
        whenever(eventService.resolveEventEntity(evId.toString())).thenReturn(event)

        val ex = assertThrows(BusinessException::class.java) {
            organizerService.getEventAttendees(strangerOrgId, evId.toString(), null, null)
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.errorCode)
    }

    @Test
    fun `getEventAttendees filters CHECKED_IN and NOT_CHECKED_IN accurately`() {
        val ownerId = UUID.randomUUID()
        val evId = UUID.randomUUID()
        val event = EventEntity(
            id = evId, categoryId = UUID.randomUUID(), organizerId = ownerId,
            organizerDisplayName = "DSA", title = "Workshop", location = "ĐN",
            startTime = Instant.now(), endTime = Instant.now().plusSeconds(3600),
            capacity = 50, status = "PUBLISHED"
        )
        val r1 = RegistrationEntity(id = UUID.randomUUID(), eventId = evId, userId = UUID.randomUUID(), status = "ATTENDED", ticketCode = "T1", qrToken = "Q1")
        val r2 = RegistrationEntity(id = UUID.randomUUID(), eventId = evId, userId = UUID.randomUUID(), status = "REGISTERED", ticketCode = "T2", qrToken = "Q2")

        whenever(eventService.resolveEventEntity(evId.toString())).thenReturn(event)
        whenever(registrationRepository.findAllByEventIdAndDeletedAtIsNullOrderByRegisteredAtDesc(evId)).thenReturn(listOf(r1, r2))
        whenever(registrationService.toDto(r1)).thenReturn(
            RegistrationDto(r1.id, null, evId, r1.userId, "A", "a@v.vn", "ATTENDED", CheckInStatusDto.CHECKED_IN, "T1", "Q1", 1L, 2L)
        )
        whenever(registrationService.toDto(r2)).thenReturn(
            RegistrationDto(r2.id, null, evId, r2.userId, "B", "b@v.vn", "REGISTERED", CheckInStatusDto.NOT_CHECKED_IN, "T2", "Q2", 1L, null)
        )

        val checkedIn = organizerService.getEventAttendees(ownerId, evId.toString(), null, "CHECKED_IN")
        val notCheckedIn = organizerService.getEventAttendees(ownerId, evId.toString(), null, "NOT_CHECKED_IN")
        assertEquals(listOf("T1"), checkedIn.map { it.ticketCode })
        assertEquals(listOf("T2"), notCheckedIn.map { it.ticketCode })
    }

    @Test
    fun `getDashboard excludes ended events from UI list`() {
        val orgId = UUID.randomUUID()
        val catId = UUID.randomUUID()
        val now = Instant.now()
        val activeEv = EventEntity(
            id = UUID.randomUUID(), categoryId = catId, organizerId = orgId,
            organizerDisplayName = "DSA", title = "Active Event", location = "ĐN",
            startTime = now.plusSeconds(3600), endTime = now.plusSeconds(7200),
            capacity = 50, status = "PUBLISHED"
        )
        val endedEv = EventEntity(
            id = UUID.randomUUID(), categoryId = catId, organizerId = orgId,
            organizerDisplayName = "DSA", title = "Ended Event", location = "ĐN",
            startTime = now.minusSeconds(7200), endTime = now.minusSeconds(60),
            capacity = 50, status = "ENDED"
        )

        whenever(eventRepository.findAllByOrganizerIdAndDeletedAtIsNullOrderByCreatedAtDescIdAsc(orgId))
            .thenReturn(listOf(activeEv, endedEv))
        whenever(categoryRepository.findAll()).thenReturn(listOf(CategoryEntity(catId, "tech", "Công nghệ")))
        whenever(registrationRepository.findAllByEventIdAndDeletedAtIsNullOrderByRegisteredAtDesc(activeEv.id))
            .thenReturn(emptyList())
        whenever(checkInRepository.findAllByEventId(activeEv.id)).thenReturn(emptyList())
        whenever(eventService.toSummary(eq(activeEv), any())).thenReturn(
            com.group29.eventhub.event.dto.EventSummaryDto(
                activeEv.id, null, "Active Event", "", "Công nghệ", null, "ĐN", false,
                0L, 1000L, 50, 0, BigDecimal.ZERO, "PUBLISHED", orgId, "DSA", false, ""
            )
        )

        val dashboard = organizerService.getDashboard(orgId)
        assertEquals(listOf("Active Event"), dashboard.managedEvents.map { it.title })
    }
}
