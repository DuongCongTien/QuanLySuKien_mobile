package com.group29.eventhub.waitlist

import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.security.QrProperties
import com.group29.eventhub.common.security.QrTokenService
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.notification.dto.NotificationDto
import com.group29.eventhub.notification.service.NotificationService
import com.group29.eventhub.registration.dto.CheckInStatusDto
import com.group29.eventhub.registration.dto.RegistrationDto
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.group29.eventhub.registration.service.RegistrationService
import com.group29.eventhub.waitlist.entity.SeatOfferEntity
import com.group29.eventhub.waitlist.entity.WaitlistEntryEntity
import com.group29.eventhub.waitlist.repository.SeatOfferRepository
import com.group29.eventhub.waitlist.repository.WaitlistEntryRepository
import com.group29.eventhub.waitlist.service.WaitlistService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.time.Instant
import java.util.Optional
import java.util.UUID

class WaitlistServiceTest {

    private val waitlistEntryRepository: WaitlistEntryRepository = mock()
    private val seatOfferRepository: SeatOfferRepository = mock()
    private val eventRepository: EventRepository = mock()
    private val registrationRepository: RegistrationRepository = mock()
    private val userRepository: UserRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val eventService: EventService = mock()
    private val registrationService: RegistrationService = mock()
    private val notificationService: NotificationService = mock()
    private val qrTokenService = QrTokenService(QrProperties("test-only-qr-hmac-secret-key-at-least-32-characters-2026"))

    private lateinit var waitlistService: WaitlistService

    @BeforeEach
    fun setup() {
        waitlistService = WaitlistService(
            waitlistEntryRepository, seatOfferRepository, eventRepository,
            registrationRepository, userRepository, userProfileRepository,
            eventService, registrationService, notificationService, qrTokenService, 15L
        )
    }

    @Test
    fun `offerSeatToNextInQueue picks FIFO first waiting entry and pushes notification`() {
        val eventId = UUID.randomUUID()
        val userId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = UUID.randomUUID(),
            organizerDisplayName = "Org", title = "Workshop Mobile", location = "ĐN",
            startTime = Instant.now().plusSeconds(3600), endTime = Instant.now().plusSeconds(7200),
            capacity = 50, status = "REGISTRATION_CLOSED"
        )
        val entry = WaitlistEntryEntity(id = entryId, eventId = eventId, userId = userId, position = 1, status = "WAITING")

        whenever(eventRepository.findByIdAndDeletedAtIsNull(eventId)).thenReturn(event)
        whenever(waitlistEntryRepository.findNextWaitingLocked(eventId)).thenReturn(entry)
        whenever(waitlistEntryRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(seatOfferRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(notificationService.createAndPush(any(), any(), any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(NotificationDto(UUID.randomUUID(), null, "SEAT_OFFER", "T", "S", null, null, false, 0L))

        val offer = waitlistService.offerSeatToNextInQueue(eventId)
        assertNotNull(offer)
        assertEquals("OFFERED", entry.status)
        assertEquals(userId, offer!!.userId)
        verify(notificationService).createAndPush(eq(userId), eq("SEAT_OFFER"), any(), any(), any(), any())
    }

    @Test
    fun `respondToSeatOffer accepts valid offer and creates registration`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val offerId = UUID.randomUUID()

        val offer = SeatOfferEntity(
            id = offerId, waitlistEntryId = entryId, eventId = eventId,
            userId = userId, expiresAt = Instant.now().plusSeconds(600), status = "PENDING"
        )
        val entry = WaitlistEntryEntity(id = entryId, eventId = eventId, userId = userId, position = 1, status = "OFFERED")

        whenever(seatOfferRepository.findById(offerId)).thenReturn(Optional.of(offer))
        whenever(waitlistEntryRepository.findByIdAndDeletedAtIsNull(entryId)).thenReturn(entry)
        whenever(eventRepository.incrementRegisteredCountForWaitlistRecovery(eventId)).thenReturn(1)
        whenever(seatOfferRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(waitlistEntryRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(registrationRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(registrationService.toDto(any())).thenAnswer { inv ->
            val r = inv.arguments[0] as com.group29.eventhub.registration.entity.RegistrationEntity
            RegistrationDto(r.id, null, r.eventId, r.userId, "User", "u@b.vn", r.status, CheckInStatusDto.NOT_CHECKED_IN, r.ticketCode, r.qrToken, 0L, null)
        }

        val res = waitlistService.respondToSeatOffer(userId, offerId.toString(), true)
        assertTrue(res.accepted)
        assertEquals("ACCEPTED", offer.status)
        assertEquals("ACCEPTED", entry.status)
        assertNotNull(res.registration)
    }

    @Test
    fun `expireOverdueOffers marks expired and passes seat to next in queue`() {
        val eventId = UUID.randomUUID()
        val user1 = UUID.randomUUID()
        val user2 = UUID.randomUUID()
        val entry1Id = UUID.randomUUID()
        val entry2Id = UUID.randomUUID()
        val offer1Id = UUID.randomUUID()

        val expiredOffer = SeatOfferEntity(
            id = offer1Id, waitlistEntryId = entry1Id, eventId = eventId,
            userId = user1, expiresAt = Instant.now().minusSeconds(60), status = "PENDING"
        )
        val entry1 = WaitlistEntryEntity(id = entry1Id, eventId = eventId, userId = user1, position = 1, status = "OFFERED")
        val entry2 = WaitlistEntryEntity(id = entry2Id, eventId = eventId, userId = user2, position = 2, status = "WAITING")
        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = UUID.randomUUID(),
            organizerDisplayName = "Org", title = "Workshop", location = "ĐN",
            startTime = Instant.now().plusSeconds(3600), endTime = Instant.now().plusSeconds(7200),
            capacity = 50, status = "REGISTRATION_CLOSED"
        )

        whenever(seatOfferRepository.findExpiredPendingOffersLocked(any())).thenReturn(listOf(expiredOffer))
        whenever(waitlistEntryRepository.findByIdAndDeletedAtIsNull(entry1Id)).thenReturn(entry1)
        whenever(eventRepository.findByIdAndDeletedAtIsNull(eventId)).thenReturn(event)
        whenever(waitlistEntryRepository.findNextWaitingLocked(eventId)).thenReturn(entry2)
        whenever(waitlistEntryRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(seatOfferRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(notificationService.createAndPush(any(), any(), any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(NotificationDto(UUID.randomUUID(), null, "SEAT_OFFER", "T", "S", null, null, false, 0L))

        waitlistService.expireOverdueOffers()

        assertEquals("EXPIRED", expiredOffer.status)
        assertEquals("EXPIRED", entry1.status)
        assertEquals("OFFERED", entry2.status)
        verify(notificationService).createAndPush(eq(user2), eq("SEAT_OFFER"), any(), any(), any(), any())
    }
}
