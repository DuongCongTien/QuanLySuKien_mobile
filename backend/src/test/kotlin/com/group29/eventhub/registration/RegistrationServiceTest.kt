package com.group29.eventhub.registration

import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.event.SeatFreedEvent
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.QrProperties
import com.group29.eventhub.common.security.QrTokenService
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.repository.CategoryRepository
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.registration.dto.CheckInStatusDto
import com.group29.eventhub.registration.entity.CheckInEntity
import com.group29.eventhub.registration.entity.RegistrationEntity
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.group29.eventhub.registration.service.RegistrationService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.CannotAcquireLockException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.SimpleTransactionStatus
import java.time.Instant
import java.util.Optional
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

class RegistrationServiceTest {

    private val eventRepository: EventRepository = mock()
    private val categoryRepository: CategoryRepository = mock()
    private val registrationRepository: RegistrationRepository = mock()
    private val checkInRepository: CheckInRepository = mock()
    private val userRepository: UserRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val eventService: EventService = mock()
    private val qrTokenService = QrTokenService(QrProperties("test-only-qr-hmac-secret-key-at-least-32-characters-2026"))
    private val eventPublisher: ApplicationEventPublisher = mock()

    private val txManager = object : PlatformTransactionManager {
        override fun getTransaction(definition: TransactionDefinition?): TransactionStatus = SimpleTransactionStatus()
        override fun commit(status: TransactionStatus) {}
        override fun rollback(status: TransactionStatus) {}
    }

    private lateinit var registrationService: RegistrationService

    @BeforeEach
    fun setup() {
        registrationService = RegistrationService(
            eventRepository, categoryRepository, registrationRepository,
            checkInRepository, userRepository, userProfileRepository,
            eventService, qrTokenService, eventPublisher, txManager
        )
    }

    @Test
    fun `registerEvent fails with CAPACITY_FULL when conditional update returns 0`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val event = EventEntity(
            id = eventId, legacyCode = "event_4", categoryId = UUID.randomUUID(),
            organizerId = UUID.randomUUID(), organizerDisplayName = "Org",
            title = "Full Workshop", location = "Đà Nẵng",
            startTime = Instant.now(), endTime = Instant.now().plusSeconds(3600),
            capacity = 50, registeredCount = 50, status = "PUBLISHED"
        )

        whenever(eventService.resolveEventEntity("event_4")).thenReturn(event)
        whenever(registrationRepository.findActiveByUserIdAndEventId(userId, eventId)).thenReturn(null)
        whenever(eventRepository.incrementRegisteredCountIfAvailable(eventId)).thenReturn(0)
        whenever(eventRepository.findByIdAndDeletedAtIsNull(eventId)).thenReturn(event)

        val ex = assertThrows(BusinessException::class.java) {
            registrationService.registerEvent(userId, "event_4")
        }
        assertEquals(ErrorCode.CAPACITY_FULL, ex.errorCode)
        verify(registrationRepository, never()).save(any())
    }

    @Test
    fun `registerEvent retries on SQL Server deadlock 1205 and succeeds with signed QR token`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val event = EventEntity(
            id = eventId, legacyCode = "event_1", categoryId = UUID.randomUUID(),
            organizerId = UUID.randomUUID(), organizerDisplayName = "Org",
            title = "Tech Summit", location = "Đà Nẵng",
            startTime = Instant.now(), endTime = Instant.now().plusSeconds(3600),
            capacity = 100, registeredCount = 10, status = "PUBLISHED"
        )

        whenever(eventService.resolveEventEntity("event_1")).thenReturn(event)
        whenever(registrationRepository.findActiveByUserIdAndEventId(userId, eventId)).thenReturn(null)

        val calls = AtomicInteger(0)
        whenever(eventRepository.incrementRegisteredCountIfAvailable(eventId)).thenAnswer {
            if (calls.incrementAndGet() == 1) throw CannotAcquireLockException("Deadlock 1205")
            1
        }
        whenever(registrationRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(userRepository.findById(userId)).thenReturn(Optional.of(UserEntity(id = userId, email = "a@b.vn", passwordHash = "h")))
        whenever(userProfileRepository.findById(userId)).thenReturn(Optional.of(UserProfileEntity(userId, "Nguyễn Văn A")))
        whenever(checkInRepository.findByRegistrationId(any())).thenReturn(null)

        val reg = registrationService.registerEvent(userId, "event_1")
        assertEquals(2, calls.get())
        assertEquals("REGISTERED", reg.status)
        assertEquals(CheckInStatusDto.NOT_CHECKED_IN, reg.checkInStatus)
        assertNotNull(qrTokenService.verifySignature(reg.qrToken))
        assertNotEquals(reg.ticketCode, reg.qrToken)
    }

    @Test
    fun `toDto returns CHECKED_IN when checkIn record exists or status is ATTENDED`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val regId = UUID.randomUUID()
        val reg = RegistrationEntity(id = regId, eventId = eventId, userId = userId, status = "ATTENDED", ticketCode = "SEH-9", qrToken = "tok")
        whenever(userRepository.findById(userId)).thenReturn(Optional.of(UserEntity(id = userId, email = "a@b.vn", passwordHash = "h")))
        whenever(userProfileRepository.findById(userId)).thenReturn(Optional.of(UserProfileEntity(userId, "Nguyễn Văn A")))
        whenever(checkInRepository.findByRegistrationId(regId)).thenReturn(CheckInEntity(registrationId = regId, eventId = eventId, performedByUserId = UUID.randomUUID()))

        val dto = registrationService.toDto(reg)
        assertEquals(CheckInStatusDto.CHECKED_IN, dto.checkInStatus)
    }

    @Test
    fun `cancelRegistration decrements count and publishes SeatFreedEvent`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val regId = UUID.randomUUID()
        val reg = RegistrationEntity(id = regId, eventId = eventId, userId = userId, status = "REGISTERED", ticketCode = "SEH-1", qrToken = "tok")

        whenever(registrationRepository.findByIdAndDeletedAtIsNull(regId)).thenReturn(reg)
        whenever(registrationRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(userRepository.findById(userId)).thenReturn(Optional.of(UserEntity(id = userId, email = "a@b.vn", passwordHash = "h")))
        whenever(userProfileRepository.findById(userId)).thenReturn(Optional.of(UserProfileEntity(userId, "Nguyễn Văn A")))
        whenever(checkInRepository.findByRegistrationId(regId)).thenReturn(null)

        val result = registrationService.cancelRegistration(userId, regId.toString())
        assertEquals("CANCELLED", result.status)
        verify(eventRepository).decrementRegisteredCount(eventId)
        verify(eventPublisher).publishEvent(SeatFreedEvent(eventId))
    }
}
