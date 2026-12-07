package com.group29.eventhub.registration

import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.QrProperties
import com.group29.eventhub.common.security.QrTokenService
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.registration.dto.ManualCheckInRequest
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

        // 3. INVALID_TICKET (raw ticketCode -> advises /api/v1/checkin/manual)
        val res3 = checkInService.scanQr(orgId, ScanQrRequest("SEH-AI-1001"))
        assertEquals(ScanResult.INVALID_TICKET, res3.scanResult)
        assertEquals("RAW_TICKET_CODE_NOT_ALLOWED", res3.detailCode)
        assertTrue(res3.message.contains("/api/v1/checkin/manual"))

        // 4. EVENT_ENDED
        event.status = "ENDED"
        val res4 = checkInService.scanQr(orgId, ScanQrRequest(validToken))
        assertEquals(ScanResult.EVENT_ENDED, res4.scanResult)

        verify(scanLogRecorder, times(4)).record(anyOrNull(), anyOrNull(), any(), any(), any(), any(), eq(orgId))
    }

    @Test
    fun `manualCheckIn handles not found, wrong event, cancelled, non-owner, valid and idempotent repeat`() {
        val orgId = UUID.randomUUID()
        val otherOrgId = UUID.randomUUID()
        val attendeeId = UUID.randomUUID()
        val eventAId = UUID.randomUUID()
        val eventBId = UUID.randomUUID()
        val regId = UUID.randomUUID()

        val eventA = EventEntity(
            id = eventAId, categoryId = UUID.randomUUID(), organizerId = orgId,
            organizerDisplayName = "Org", title = "Event A", location = "ĐN",
            startTime = Instant.now().minusSeconds(3600), endTime = Instant.now().plusSeconds(3600),
            capacity = 100, status = "ONGOING"
        )
        val eventB = EventEntity(
            id = eventBId, categoryId = UUID.randomUUID(), organizerId = orgId,
            organizerDisplayName = "Org", title = "Event B", location = "ĐN",
            startTime = Instant.now().minusSeconds(3600), endTime = Instant.now().plusSeconds(3600),
            capacity = 100, status = "ONGOING"
        )
        val reg = RegistrationEntity(
            id = regId, eventId = eventAId, userId = attendeeId,
            status = "REGISTERED", ticketCode = "SEH-EVENTA-2026", qrToken = "sig"
        )

        whenever(eventService.resolveEventEntity(eventAId.toString())).thenReturn(eventA)
        whenever(eventService.resolveEventEntity(eventBId.toString())).thenReturn(eventB)
        whenever(eventRepository.findByIdAndDeletedAtIsNull(eventAId)).thenReturn(eventA)
        whenever(userRepository.findById(attendeeId)).thenReturn(Optional.of(UserEntity(id = attendeeId, email = "u@b.vn", passwordHash = "h")))
        whenever(userProfileRepository.findById(attendeeId)).thenReturn(Optional.of(UserProfileEntity(attendeeId, "Lê Thị B")))
        whenever(checkInRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(registrationRepository.save(any())).thenAnswer { it.arguments[0] }

        // 1. Not found
        whenever(registrationRepository.findByTicketCodeAndDeletedAtIsNull("SEH-MISSING")).thenReturn(null)
        val notFound = checkInService.manualCheckIn(orgId, ManualCheckInRequest(ticketCode = "SEH-MISSING", eventId = eventAId.toString()))
        assertEquals(ScanResult.INVALID_TICKET, notFound.scanResult)
        assertEquals("TICKET_NOT_FOUND", notFound.detailCode)

        // 2. Non-owner rejected with PERMISSION_DENIED
        whenever(registrationRepository.findByTicketCodeAndDeletedAtIsNull("SEH-EVENTA-2026")).thenReturn(reg)
        val permEx = assertThrows(BusinessException::class.java) {
            checkInService.manualCheckIn(otherOrgId, ManualCheckInRequest(ticketCode = "SEH-EVENTA-2026"))
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, permEx.errorCode)

        // 3. Wrong event
        val wrongEv = checkInService.manualCheckIn(orgId, ManualCheckInRequest(ticketCode = "SEH-EVENTA-2026", eventId = eventBId.toString()))
        assertEquals(ScanResult.INVALID_TICKET, wrongEv.scanResult)
        assertEquals("WRONG_EVENT", wrongEv.detailCode)

        // 4. Cancelled ticket
        reg.status = "CANCELLED"
        val cancelled = checkInService.manualCheckIn(orgId, ManualCheckInRequest(ticketCode = "SEH-EVENTA-2026", eventId = eventAId.toString()))
        assertEquals(ScanResult.INVALID_TICKET, cancelled.scanResult)
        assertEquals("CANCELLED_TICKET", cancelled.detailCode)

        // 5. Valid check-in
        reg.status = "REGISTERED"
        whenever(checkInRepository.findByRegistrationId(regId)).thenReturn(null)
        val valid = checkInService.manualCheckIn(orgId, ManualCheckInRequest(ticketCode = "SEH-EVENTA-2026", eventId = eventAId.toString()))
        assertEquals(ScanResult.VALID, valid.scanResult)
        assertEquals("OK", valid.detailCode)
        assertEquals("ATTENDED", reg.status)

        // 6. Idempotent repeat check-in
        val checkInTime = Instant.now()
        whenever(checkInRepository.findByRegistrationId(regId)).thenReturn(
            CheckInEntity(registrationId = regId, eventId = eventAId, checkedInAt = checkInTime, performedByUserId = orgId)
        )
        val repeat = checkInService.manualCheckIn(orgId, ManualCheckInRequest(ticketCode = "SEH-EVENTA-2026", eventId = eventAId.toString()))
        assertEquals(ScanResult.ALREADY_CHECKED_IN, repeat.scanResult)
        assertEquals("ALREADY_CHECKED_IN", repeat.detailCode)
        assertEquals(checkInTime.toEpochMilli(), repeat.checkedInAtMillis)
    }
}
