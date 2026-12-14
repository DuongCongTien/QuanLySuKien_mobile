package com.group29.eventhub.registration.service

import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.QrTokenService
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.event.service.EventTimeStatusResolver
import com.group29.eventhub.registration.dto.ManualCheckInRequest
import com.group29.eventhub.registration.dto.ScanQrRequest
import com.group29.eventhub.registration.dto.ScanQrResponse
import com.group29.eventhub.registration.dto.ScanResult
import com.group29.eventhub.registration.entity.CheckInEntity
import com.group29.eventhub.registration.entity.RegistrationEntity
import com.group29.eventhub.registration.entity.ScanLogEntity
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.group29.eventhub.registration.repository.ScanLogRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class ScanLogRecorder(
    private val scanLogRepository: ScanLogRepository
) {
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun record(
        eventId: UUID?,
        registrationId: UUID?,
        token: String,
        result: ScanResult,
        detailCode: String,
        detailMessage: String,
        scannerUserId: UUID
    ) {
        scanLogRepository.save(
            ScanLogEntity(
                id = UuidV7Generator.next(),
                eventId = eventId,
                registrationId = registrationId,
                scannedToken = token.take(512),
                scanResult = result.name,
                detailCode = detailCode,
                detailMessage = detailMessage.take(500),
                scannerUserId = scannerUserId,
                scannedAt = Instant.now()
            )
        )
    }
}

@Service
class CheckInService(
    private val registrationRepository: RegistrationRepository,
    private val checkInRepository: CheckInRepository,
    private val eventRepository: EventRepository,
    private val eventService: EventService,
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val qrTokenService: QrTokenService,
    private val scanLogRecorder: ScanLogRecorder
) {

    @Transactional
    fun scanQr(scannerUserId: UUID, request: ScanQrRequest): ScanQrResponse {
        val targetEvent = request.eventId?.takeIf { it.isNotBlank() }?.let {
            val ev = eventService.resolveEventEntity(it)
            if (ev.organizerId != scannerUserId) {
                throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn không có quyền soát vé sự kiện này.")
            }
            ev
        }

        // 1. Xác thực chữ ký QR (không chấp nhận chỉ là ticket_code thô)
        val parsed = qrTokenService.verifySignature(request.qrToken)
        val reg: RegistrationEntity? = if (parsed != null) {
            registrationRepository.findByIdAndDeletedAtIsNull(parsed.registrationId)
        } else {
            // Hỗ trợ token demo được seed sẵn trong DB (prefix qr_sig_demo_), vẫn từ chối ticket_code thuần
            if (request.qrToken.startsWith("qr_sig_demo_")) {
                registrationRepository.findByQrTokenAndDeletedAtIsNull(request.qrToken)
            } else {
                null
            }
        }

        if (reg == null) {
            val trimmedToken = request.qrToken.trim()
            val isRawTicketCode = trimmedToken.startsWith("SEH-", ignoreCase = true) ||
                registrationRepository.findByTicketCodeAndDeletedAtIsNull(trimmedToken) != null
            val detailCode = if (isRawTicketCode) "RAW_TICKET_CODE_NOT_ALLOWED" else "INVALID_SIGNATURE_OR_NOT_FOUND"
            val msg = if (isRawTicketCode) {
                "Endpoint /api/v1/checkin/scan chỉ chấp nhận mã QR đã ký. Để check-in thủ công bằng ticketCode, vui lòng dùng POST /api/v1/checkin/manual."
            } else {
                "Mã QR không hợp lệ hoặc không tồn tại trong hệ thống."
            }
            scanLogRecorder.record(
                eventId = targetEvent?.id,
                registrationId = null,
                token = request.qrToken,
                result = ScanResult.INVALID_TICKET,
                detailCode = detailCode,
                detailMessage = msg,
                scannerUserId = scannerUserId
            )
            return ScanQrResponse(ScanResult.INVALID_TICKET, detailCode, msg, null, null, null, null)
        }

        val event = targetEvent ?: eventRepository.findByIdAndDeletedAtIsNull(reg.eventId)
            ?: throw BusinessException(ErrorCode.EVENT_NOT_FOUND)

        if (event.organizerId != scannerUserId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn không có quyền soát vé sự kiện này.")
        }

        val attendeeUser = userRepository.findById(reg.userId).orElse(null)
        val attendeeProfile = userProfileRepository.findById(reg.userId).orElse(null)
        val attendeeName = attendeeProfile?.fullName ?: attendeeUser?.email
        val attendeeEmail = attendeeUser?.email

        // Kiểm tra vé thuộc đúng sự kiện đang quét
        if (reg.eventId != event.id) {
            val msg = "Vé không thuộc sự kiện đang chọn."
            scanLogRecorder.record(event.id, reg.id, request.qrToken, ScanResult.INVALID_TICKET, "WRONG_EVENT", msg, scannerUserId)
            return ScanQrResponse(ScanResult.INVALID_TICKET, "WRONG_EVENT", msg, attendeeName, attendeeEmail, reg.ticketCode, null)
        }

        // Kiểm tra vé đã hủy
        if (reg.status == "CANCELLED") {
            val msg = "Vé này đã bị hủy trước đó."
            scanLogRecorder.record(event.id, reg.id, request.qrToken, ScanResult.INVALID_TICKET, "CANCELLED_TICKET", msg, scannerUserId)
            return ScanQrResponse(ScanResult.INVALID_TICKET, "CANCELLED_TICKET", msg, attendeeName, attendeeEmail, reg.ticketCode, null)
        }

        // Kiểm tra sự kiện đã kết thúc/hủy (đồng bộ theo thời gian thực)
        if (EventTimeStatusResolver.resolveEffectiveStatus(event.status, event.startTime, event.endTime) in setOf("ENDED", "CANCELLED")) {
            val msg = "Sự kiện đã kết thúc hoặc đã bị hủy."
            scanLogRecorder.record(event.id, reg.id, request.qrToken, ScanResult.EVENT_ENDED, "EVENT_ENDED", msg, scannerUserId)
            return ScanQrResponse(ScanResult.EVENT_ENDED, "EVENT_ENDED", msg, attendeeName, attendeeEmail, reg.ticketCode, null)
        }

        // Kiểm tra check-in trùng (idempotent)
        val existingCheckIn = checkInRepository.findByRegistrationId(reg.id)
        if (reg.status == "ATTENDED" || existingCheckIn != null) {
            val msg = "Vé đã được check-in trước đó. Không thể check-in lại."
            scanLogRecorder.record(event.id, reg.id, request.qrToken, ScanResult.ALREADY_CHECKED_IN, "ALREADY_CHECKED_IN", msg, scannerUserId)
            return ScanQrResponse(
                ScanResult.ALREADY_CHECKED_IN,
                "ALREADY_CHECKED_IN",
                msg,
                attendeeName,
                attendeeEmail,
                reg.ticketCode,
                existingCheckIn?.checkedInAt?.toEpochMilli()
            )
        }

        // Check-in hợp lệ
        val now = Instant.now()
        checkInRepository.save(
            CheckInEntity(
                id = UuidV7Generator.next(),
                registrationId = reg.id,
                eventId = event.id,
                checkedInAt = now,
                method = "QR",
                performedByUserId = scannerUserId,
                notes = "Check-in qua quét QR"
            )
        )
        reg.status = "ATTENDED"
        registrationRepository.save(reg)

        val okMsg = "Check-in thành công!"
        scanLogRecorder.record(event.id, reg.id, request.qrToken, ScanResult.VALID, "OK", okMsg, scannerUserId)
        return ScanQrResponse(ScanResult.VALID, "OK", okMsg, attendeeName, attendeeEmail, reg.ticketCode, now.toEpochMilli())
    }

    @Transactional
    fun manualCheckIn(organizerId: UUID, request: ManualCheckInRequest): ScanQrResponse {
        val cleanTicketCode = request.ticketCode?.trim()?.takeIf { it.isNotEmpty() }
        if (request.registrationId == null && cleanTicketCode == null) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Cần cung cấp registrationId hoặc ticketCode.")
        }

        val targetEvent = request.eventId?.trim()?.takeIf { it.isNotEmpty() }?.let {
            val ev = eventService.resolveEventEntity(it)
            if (ev.organizerId != organizerId) {
                throw BusinessException(ErrorCode.PERMISSION_DENIED, "Chỉ Ban tổ chức sở hữu sự kiện mới được check-in.")
            }
            ev
        }

        val tokenLabel = cleanTicketCode ?: request.registrationId.toString()
        val reg = when {
            request.registrationId != null -> registrationRepository.findByIdAndDeletedAtIsNull(request.registrationId)
            cleanTicketCode != null -> registrationRepository.findByTicketCodeAndDeletedAtIsNull(cleanTicketCode)
            else -> null
        }

        if (reg == null) {
            val msg = "Không tìm thấy vé với mã đã cung cấp."
            scanLogRecorder.record(targetEvent?.id, null, tokenLabel, ScanResult.INVALID_TICKET, "TICKET_NOT_FOUND", msg, organizerId)
            return ScanQrResponse(ScanResult.INVALID_TICKET, "TICKET_NOT_FOUND", msg, null, null, cleanTicketCode, null)
        }

        val regEvent = eventRepository.findByIdAndDeletedAtIsNull(reg.eventId)
            ?: throw BusinessException(ErrorCode.EVENT_NOT_FOUND)

        if (targetEvent != null && reg.eventId != targetEvent.id) {
            val sameOwner = regEvent.organizerId == organizerId
            val attendeeUser = if (sameOwner) userRepository.findById(reg.userId).orElse(null) else null
            val attendeeProfile = if (sameOwner) userProfileRepository.findById(reg.userId).orElse(null) else null
            val attendeeName = attendeeProfile?.fullName ?: attendeeUser?.email
            val attendeeEmail = attendeeUser?.email
            val msg = "Vé không thuộc sự kiện đang chọn."
            scanLogRecorder.record(targetEvent.id, reg.id, tokenLabel, ScanResult.INVALID_TICKET, "WRONG_EVENT", msg, organizerId)
            return ScanQrResponse(ScanResult.INVALID_TICKET, "WRONG_EVENT", msg, attendeeName, attendeeEmail, reg.ticketCode, null)
        }

        if (regEvent.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Chỉ Ban tổ chức sở hữu sự kiện mới được check-in.")
        }

        val attendeeUser = userRepository.findById(reg.userId).orElse(null)
        val attendeeProfile = userProfileRepository.findById(reg.userId).orElse(null)
        val attendeeName = attendeeProfile?.fullName ?: attendeeUser?.email
        val attendeeEmail = attendeeUser?.email

        if (reg.status == "CANCELLED") {
            val msg = "Vé này đã bị hủy trước đó."
            scanLogRecorder.record(regEvent.id, reg.id, tokenLabel, ScanResult.INVALID_TICKET, "CANCELLED_TICKET", msg, organizerId)
            return ScanQrResponse(ScanResult.INVALID_TICKET, "CANCELLED_TICKET", msg, attendeeName, attendeeEmail, reg.ticketCode, null)
        }
        if (EventTimeStatusResolver.resolveEffectiveStatus(regEvent.status, regEvent.startTime, regEvent.endTime) in setOf("ENDED", "CANCELLED")) {
            val msg = "Sự kiện đã kết thúc hoặc đã bị hủy."
            scanLogRecorder.record(regEvent.id, reg.id, tokenLabel, ScanResult.EVENT_ENDED, "EVENT_ENDED", msg, organizerId)
            return ScanQrResponse(ScanResult.EVENT_ENDED, "EVENT_ENDED", msg, attendeeName, attendeeEmail, reg.ticketCode, null)
        }

        val existing = checkInRepository.findByRegistrationId(reg.id)
        if (reg.status == "ATTENDED" || existing != null) {
            val msg = "Người tham dự đã check-in trước đó."
            scanLogRecorder.record(regEvent.id, reg.id, tokenLabel, ScanResult.ALREADY_CHECKED_IN, "ALREADY_CHECKED_IN", msg, organizerId)
            return ScanQrResponse(
                ScanResult.ALREADY_CHECKED_IN,
                "ALREADY_CHECKED_IN",
                msg,
                attendeeName,
                attendeeEmail,
                reg.ticketCode,
                existing?.checkedInAt?.toEpochMilli()
            )
        }

        val now = Instant.now()
        checkInRepository.save(
            CheckInEntity(
                id = UuidV7Generator.next(),
                registrationId = reg.id,
                eventId = regEvent.id,
                checkedInAt = now,
                method = "MANUAL",
                performedByUserId = organizerId,
                notes = request.notes ?: "Check-in thủ công bởi BTC"
            )
        )
        reg.status = "ATTENDED"
        registrationRepository.save(reg)

        val okMsg = "Check-in thủ công thành công!"
        scanLogRecorder.record(regEvent.id, reg.id, tokenLabel, ScanResult.VALID, "OK", okMsg, organizerId)
        return ScanQrResponse(ScanResult.VALID, "OK", okMsg, attendeeName, attendeeEmail, reg.ticketCode, now.toEpochMilli())
    }
}
