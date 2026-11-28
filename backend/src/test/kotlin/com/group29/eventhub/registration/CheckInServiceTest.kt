package com.group29.eventhub.registration

import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.security.QrProperties
import com.group29.eventhub.common.security.QrTokenService
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.registration.dto.ScanQrRequest
import com.group29.eventhub.registration.dto.ScanResult
import com.group29.eventhub.registration.entity.CheckInEntity
import com.group29.eventhub.registration.entity.RegistrationEntity
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.group29.eventhub.registration.service.CheckInService
import com.group29.eventhub.registration.service.ScanLogRecorder
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.time.Instant
import java.util.Optional
import java.util.UUID

class CheckInServiceTest {

    private val registrationRepository: RegistrationRepository = mock()
    private val checkInRepository: CheckInRepository = mock()
    private val eventRepository: EventRepository = mock()
    private val eventService: EventService = mock()
    private val userRepository: UserRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val qrTokenService = QrTokenService(QrProperties("test-only-qr-hmac-secret-key-at-least-32-characters-2026"))
    private val scanLogRecorder: ScanLogRecorder = mock()

    private lateinit var checkInService: CheckInService

    @BeforeEach
    fun setup() {
        checkInService = CheckInService(
            registrationRepository, checkInRepository, eventRepository,
            eventService, userRepository, userProfileRepository,
            qrTokenService, scanLogRecorder
        )
    }

    @Test
    fun `scanQr handles all 4 scan results and records scan log`() {
        val orgId = UUID.randomUUID()
        val attendeeId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val regId = UUID.randomUUID()

        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = orgId,
            organizerDisplayName = "Org", title = "AI Event", location = "ĐN",
            startTime = Instant.now().minusSeconds(3600), endTime = Instant.now().plusSeconds(3600),
            capacity = 100, status = "ONGOING"
        )
        val validToken = qrTokenService.generateQrToken(regId, eventId, "SEH-AI-1001")
        val reg = RegistrationEntity(id = regId, eventId = eventId, userId = attendeeId, status = "REGISTERED", ticketCode = "SEH-AI-1001", qrToken = validToken)

        whenever(eventRepository.findByIdAndDeletedAtIsNull(eventId)).thenReturn(event)
        whenever(registrationRepository.findByIdAndDeletedAtIsNull(regId)).thenReturn(reg)
        whenever(userRepository.findById(attendeeId)).thenReturn(Optional.of(UserEntity(id = attendeeId, email = "a@b.vn", passwordHash = "h")))
        whenever(userProfileRepository.findById(attendeeId)).thenReturn(Optional.of(UserProfileEntity(attendeeId, "Nguyễn Văn A")))

        // 1. VALID
        whenever(checkInRepository.findByRegistrationId(regId)).thenReturn(null)
        whenever(checkInRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(registrationRepository.save(any())).thenAnswer { it.arguments[0] }
        val res1 = checkInService.scanQr(orgId, ScanQrRequest(validToken))
        assertEquals(ScanResult.VALID, res1.scanResult)
        assertEquals("ATTENDED", reg.status)

        // 2. ALREADY_CHECKED_IN
        whenever(checkInRepository.findByRegistrationId(regId)).thenReturn(
            CheckInEntity(registrationId = regId, eventId = eventId, performedByUserId = orgId)
        )
        val res2 = checkInService.scanQr(orgId, ScanQrRequest(validToken))
        assertEquals(ScanResult.ALREADY_CHECKED_IN, res2.scanResult)

        // 3. INVALID_TICKET (raw ticketCode or tampered signature)
        val res3 = checkInService.scanQr(orgId, ScanQrRequest("SEH-AI-1001"))
        assertEquals(ScanResult.INVALID_TICKET, res3.scanResult)

        // 4. EVENT_ENDED
        event.status = "ENDED"
        val res4 = checkInService.scanQr(orgId, ScanQrRequest(validToken))
        assertEquals(ScanResult.EVENT_ENDED, res4.scanResult)

        verify(scanLogRecorder, times(4)).record(anyOrNull(), anyOrNull(), any(), any(), any(), any(), eq(orgId))
    }
}
