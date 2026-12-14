package com.group29.eventhub.registration.service

import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.event.SeatFreedEvent
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.QrTokenService
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.repository.CategoryRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.event.service.EventTimeStatusResolver
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.registration.dto.CheckInStatusDto
import com.group29.eventhub.registration.dto.MyEventItemDto
import com.group29.eventhub.registration.dto.MyEventsResponse
import com.group29.eventhub.registration.dto.RegistrationDto
import com.group29.eventhub.registration.entity.RegistrationEntity
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.client.j2se.MatrixToImageWriter
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.CannotAcquireLockException
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.sql.SQLException
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.util.UUID
import kotlin.random.Random

@Service
class RegistrationService(
    private val eventRepository: EventRepository,
    private val categoryRepository: CategoryRepository,
    private val registrationRepository: RegistrationRepository,
    private val checkInRepository: CheckInRepository,
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val eventService: EventService,
    private val qrTokenService: QrTokenService,
    private val eventPublisher: ApplicationEventPublisher,
    transactionManager: PlatformTransactionManager
) {
    private val txTemplate = TransactionTemplate(transactionManager)

    /**
     * Đăng ký sự kiện an toàn đồng thời:
     * - Dùng UPDATE có điều kiện (registered_count < capacity) để chống overselling.
     * - Tự động retry tối đa 3 lần nếu SQL Server báo lỗi deadlock (mã 1205).
     */
    fun registerEvent(userId: UUID, eventIdOrCode: String): RegistrationDto {
        var attempt = 0
        while (true) {
            attempt++
            try {
                return txTemplate.execute {
                    doRegisterInTx(userId, eventIdOrCode)
                }!!
            } catch (ex: Exception) {
                if (isSqlServerDeadlock(ex) && attempt < 3) {
                    Thread.sleep(Random.nextLong(20, 80))
                    continue
                }
                throw ex
            }
        }
    }

    private fun doRegisterInTx(userId: UUID, eventIdOrCode: String): RegistrationDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val effectiveStatus = EventTimeStatusResolver.resolveEffectiveStatus(event.status, event.startTime, event.endTime)
        if (effectiveStatus !in setOf("PUBLISHED", "ONGOING")) {
            throw BusinessException(ErrorCode.EVENT_CLOSED)
        }

        val existing = registrationRepository.findActiveByUserIdAndEventId(userId, event.id)
        if (existing != null) {
            throw BusinessException(ErrorCode.ALREADY_REGISTERED)
        }

        val updatedRows = eventRepository.incrementRegisteredCountIfAvailable(event.id)
        if (updatedRows == 0) {
            val latest = eventRepository.findByIdAndDeletedAtIsNull(event.id)
            if (latest == null || latest.status !in setOf("PUBLISHED", "ONGOING")) {
                throw BusinessException(ErrorCode.EVENT_CLOSED)
            }
            throw BusinessException(ErrorCode.CAPACITY_FULL)
        }

        val regId = UuidV7Generator.next()
        val codeSuffix = (1000..9999).random()
        val shortTag = (event.legacyCode ?: event.id.toString().take(6)).uppercase()
        val ticketCode = "SEH-$shortTag-$codeSuffix"
        val qrToken = qrTokenService.generateQrToken(regId, event.id, ticketCode)

        val saved = registrationRepository.save(
            RegistrationEntity(
                id = regId,
                eventId = event.id,
                userId = userId,
                status = "REGISTERED",
                ticketCode = ticketCode,
                qrToken = qrToken,
                registeredAt = Instant.now()
            )
        )

        return toDto(saved)
    }

    @Transactional
    fun cancelRegistration(userId: UUID, registrationIdOrCode: String): RegistrationDto {
        val reg = resolveRegistration(registrationIdOrCode)
        if (reg.userId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn chỉ có thể hủy vé của chính mình.")
        }
        if (reg.status == "CANCELLED") {
            return toDto(reg)
        }
        if (reg.status == "ATTENDED") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể hủy vé đã check-in tham dự.")
        }

        reg.status = "CANCELLED"
        reg.cancelledAt = Instant.now()
        registrationRepository.save(reg)

        eventRepository.decrementRegisteredCount(reg.eventId)
        eventPublisher.publishEvent(SeatFreedEvent(reg.eventId))

        return toDto(reg)
    }

    @Transactional(readOnly = true)
    fun getMyEvents(userId: UUID): MyEventsResponse {
        val regs = registrationRepository.findAllByUserIdAndDeletedAtIsNullOrderByRegisteredAtDesc(userId)
        val eventMap = eventRepository.findAllById(regs.map { it.eventId }.distinct()).associateBy { it.id }
        val categoryMap = categoryRepository.findAll().associateBy { it.id }
        val checkInMap = regs.mapNotNull { r -> checkInRepository.findByRegistrationId(r.id)?.let { r.id to it } }.toMap()

        val user = userRepository.findById(userId).orElse(null)
        val profile = userProfileRepository.findById(userId).orElse(null)

        val items = regs.mapNotNull { reg ->
            val ev = eventMap[reg.eventId] ?: return@mapNotNull null
            val catName = categoryMap[ev.categoryId]?.name ?: "Khác"
            val dto = RegistrationDto(
                id = reg.id,
                legacyCode = reg.legacyCode,
                eventId = reg.eventId,
                userId = reg.userId,
                userName = profile?.fullName ?: user?.email ?: "",
                userEmail = user?.email ?: "",
                status = reg.status,
                checkInStatus = if (reg.status == "ATTENDED" || checkInMap.containsKey(reg.id)) {
                    CheckInStatusDto.CHECKED_IN
                } else {
                    CheckInStatusDto.NOT_CHECKED_IN
                },
                ticketCode = reg.ticketCode,
                qrToken = reg.qrToken,
                registeredAtMillis = reg.registeredAt.toEpochMilli(),
                checkInAtMillis = checkInMap[reg.id]?.checkedInAt?.toEpochMilli()
            )
            MyEventItemDto(dto, eventService.toSummary(ev, catName))
        }

        val nowMillis = Instant.now().toEpochMilli()
        val activeItems = items.filter {
            it.event.status != "ENDED" && it.event.endTimeMillis > nowMillis
        }

        val upcoming = activeItems.filter {
            it.registration.status == "REGISTERED" &&
                it.event.status in setOf("PUBLISHED", "ONGOING", "REGISTRATION_CLOSED")
        }
        val attended = activeItems.filter {
            it.registration.status == "ATTENDED"
        }
        val cancelled = activeItems.filter {
            it.registration.status == "CANCELLED" || it.event.status == "CANCELLED"
        }

        return MyEventsResponse(upcoming = upcoming, attended = attended, cancelled = cancelled)
    }

    @Transactional(readOnly = true)
    fun getTicket(userId: UUID, registrationIdOrEventCode: String): RegistrationDto {
        val reg = runCatching { resolveRegistration(registrationIdOrEventCode) }.getOrNull()
            ?: run {
                val event = eventService.resolveEventEntity(registrationIdOrEventCode)
                registrationRepository.findActiveByUserIdAndEventId(userId, event.id)
                    ?: throw BusinessException(ErrorCode.REGISTRATION_NOT_FOUND)
            }

        if (reg.userId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        return toDto(reg)
    }

    @Transactional(readOnly = true)
    fun getTicketQrPng(userId: UUID, registrationIdOrEventCode: String, size: Int = 512): ByteArray {
        val ticket = getTicket(userId, registrationIdOrEventCode)
        if (ticket.status.uppercase() == "CANCELLED") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Vé đã bị hủy nên không thể tạo mã QR check-in.")
        }
        val clampedSize = size.coerceIn(128, 1024)
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to StandardCharsets.UTF_8.name(),
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2
        )
        val bitMatrix = QRCodeWriter().encode(ticket.qrToken, BarcodeFormat.QR_CODE, clampedSize, clampedSize, hints)
        return ByteArrayOutputStream().use { out ->
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", out)
            out.toByteArray()
        }
    }

    fun toDto(reg: RegistrationEntity): RegistrationDto {
        val user = userRepository.findById(reg.userId).orElse(null)
        val profile = userProfileRepository.findById(reg.userId).orElse(null)
        val checkIn = checkInRepository.findByRegistrationId(reg.id)
        return RegistrationDto(
            id = reg.id,
            legacyCode = reg.legacyCode,
            eventId = reg.eventId,
            userId = reg.userId,
            userName = profile?.fullName ?: user?.email ?: "",
            userEmail = user?.email ?: "",
            status = reg.status,
            checkInStatus = if (reg.status == "ATTENDED" || checkIn != null) {
                CheckInStatusDto.CHECKED_IN
            } else {
                CheckInStatusDto.NOT_CHECKED_IN
            },
            ticketCode = reg.ticketCode,
            qrToken = reg.qrToken,
            registeredAtMillis = reg.registeredAt.toEpochMilli(),
            checkInAtMillis = checkIn?.checkedInAt?.toEpochMilli()
        )
    }

    private fun resolveRegistration(idOrCode: String): RegistrationEntity {
        val uuid = runCatching { UUID.fromString(idOrCode) }.getOrNull()
        val found = if (uuid != null) {
            registrationRepository.findByIdAndDeletedAtIsNull(uuid)
        } else {
            registrationRepository.findByTicketCodeAndDeletedAtIsNull(idOrCode)
        }
        return found ?: throw BusinessException(ErrorCode.REGISTRATION_NOT_FOUND)
    }

    private fun isSqlServerDeadlock(ex: Throwable): Boolean {
        if (ex is CannotAcquireLockException) return true
        var cause: Throwable? = ex
        while (cause != null) {
            if (cause is SQLException && cause.errorCode == 1205) return true
            cause = cause.cause
        }
        return false
    }
}
