package com.group29.eventhub.waitlist.service

import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.event.SeatFreedEvent
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.QrTokenService
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.notification.service.NotificationService
import com.group29.eventhub.registration.dto.RegistrationDto
import com.group29.eventhub.registration.entity.RegistrationEntity
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.group29.eventhub.registration.service.RegistrationService
import com.group29.eventhub.waitlist.dto.*
import com.group29.eventhub.waitlist.entity.SeatOfferEntity
import com.group29.eventhub.waitlist.entity.WaitlistEntryEntity
import com.group29.eventhub.waitlist.repository.SeatOfferRepository
import com.group29.eventhub.waitlist.repository.WaitlistEntryRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@Service
class WaitlistService(
    private val waitlistEntryRepository: WaitlistEntryRepository,
    private val seatOfferRepository: SeatOfferRepository,
    private val eventRepository: EventRepository,
    private val registrationRepository: RegistrationRepository,
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val eventService: EventService,
    private val registrationService: RegistrationService,
    private val notificationService: NotificationService,
    private val qrTokenService: QrTokenService,
    @Value("\${app.waitlist.offer-ttl-minutes:15}") private val offerTtlMinutes: Long = 15
) {

    @Transactional
    fun joinWaitlist(userId: UUID, eventIdOrCode: String): WaitlistEntryDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        if (event.status in setOf("ENDED", "CANCELLED")) {
            throw BusinessException(ErrorCode.EVENT_CLOSED)
        }
        val activeReg = registrationRepository.findActiveByUserIdAndEventId(userId, event.id)
        if (activeReg != null) {
            throw BusinessException(ErrorCode.ALREADY_REGISTERED)
        }
        val existingEntry = waitlistEntryRepository.findActiveByEventIdAndUserId(event.id, userId)
        if (existingEntry != null) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Bạn đã có mặt trong danh sách chờ của sự kiện này.")
        }

        val nextPos = waitlistEntryRepository.findMaxPositionByEventId(event.id) + 1
        val saved = waitlistEntryRepository.save(
            WaitlistEntryEntity(
                id = UuidV7Generator.next(),
                eventId = event.id,
                userId = userId,
                position = nextPos,
                status = "WAITING",
                joinedAt = Instant.now()
            )
        )
        return toEntryDto(saved)
    }

    @Transactional(readOnly = true)
    fun getStatus(userId: UUID, eventIdOrCode: String): WaitlistStatusResponse {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val entry = waitlistEntryRepository.findActiveByEventIdAndUserId(event.id, userId)?.let { toEntryDto(it) }
        val offer = getActiveOffer(userId)
        return WaitlistStatusResponse(entry = entry, activeOffer = offer)
    }

    @Transactional
    fun leaveWaitlist(userId: UUID, entryIdOrCode: String) {
        val entry = resolveEntry(entryIdOrCode)
        if (entry.userId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        entry.status = "LEFT"
        waitlistEntryRepository.save(entry)
    }

    @Transactional(readOnly = true)
    fun getActiveOffer(userId: UUID): SeatOfferDto? {
        val offer = seatOfferRepository.findFirstByUserIdAndStatusOrderByOfferedAtDesc(userId, "PENDING")
            ?: return null
        val eventTitle = eventRepository.findByIdAndDeletedAtIsNull(offer.eventId)?.title ?: "Sự kiện"
        return toOfferDto(offer, eventTitle)
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onSeatFreed(event: SeatFreedEvent) {
        offerSeatToNextInQueue(event.eventId)
    }

    @Transactional
    fun offerSeatToNextInQueue(eventId: UUID): SeatOfferDto? {
        val event = eventRepository.findByIdAndDeletedAtIsNull(eventId) ?: return null
        if (event.status in setOf("ENDED", "CANCELLED")) return null

        val nextEntry = waitlistEntryRepository.findNextWaitingLocked(eventId) ?: return null
        val now = Instant.now()
        val expiresAt = now.plus(offerTtlMinutes, ChronoUnit.MINUTES)

        nextEntry.status = "OFFERED"
        waitlistEntryRepository.save(nextEntry)

        val offer = seatOfferRepository.save(
            SeatOfferEntity(
                id = UuidV7Generator.next(),
                waitlistEntryId = nextEntry.id,
                eventId = eventId,
                userId = nextEntry.userId,
                offeredAt = now,
                expiresAt = expiresAt,
                status = "PENDING"
            )
        )

        val offerDto = toOfferDto(offer, event.title)
        notificationService.createAndPush(
            userId = nextEntry.userId,
            type = "SEAT_OFFER",
            title = "Lời mời nhận chỗ từ Danh sách chờ",
            summary = "Có chỗ trống cho sự kiện '${event.title}'. Vui lòng xác nhận trong $offerTtlMinutes phút.",
            targetId = offer.id.toString(),
            payload = mapOf(
                "offerId" to offer.id.toString(),
                "eventId" to eventId.toString(),
                "expiresAtMillis" to expiresAt.toEpochMilli()
            )
        )
        return offerDto
    }

    @Transactional
    fun respondToSeatOffer(userId: UUID, offerIdOrCode: String, isAccepted: Boolean): RespondOfferResponse {
        val offer = resolveOffer(offerIdOrCode)
        if (offer.userId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        if (offer.status != "PENDING") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Lời mời này đã được xử lý hoặc không còn hiệu lực.")
        }

        val now = Instant.now()
        val entry = waitlistEntryRepository.findByIdAndDeletedAtIsNull(offer.waitlistEntryId)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)

        if (now.isAfter(offer.expiresAt)) {
            offer.status = "EXPIRED"
            offer.respondedAt = now
            seatOfferRepository.save(offer)

            entry.status = "EXPIRED"
            waitlistEntryRepository.save(entry)

            offerSeatToNextInQueue(offer.eventId)
            throw BusinessException(ErrorCode.BAD_REQUEST, "Rất tiếc! Lời mời nhận chỗ đã hết hạn. Ghế đã chuyển cho người tiếp theo.")
        }

        if (isAccepted) {
            val updatedRows = eventRepository.incrementRegisteredCountForWaitlistRecovery(offer.eventId)
            if (updatedRows == 0) {
                throw BusinessException(ErrorCode.CAPACITY_FULL, "Chỗ trống vừa được người khác nhận hoặc sự kiện đã đóng.")
            }

            offer.status = "ACCEPTED"
            offer.respondedAt = now
            seatOfferRepository.save(offer)

            entry.status = "ACCEPTED"
            waitlistEntryRepository.save(entry)

            val regId = UuidV7Generator.next()
            val ticketCode = "SEH-WAITLIST-${(1000..9999).random()}"
            val qrToken = qrTokenService.generateQrToken(regId, offer.eventId, ticketCode)
            val savedReg = registrationRepository.save(
                RegistrationEntity(
                    id = regId,
                    eventId = offer.eventId,
                    userId = userId,
                    status = "REGISTERED",
                    ticketCode = ticketCode,
                    qrToken = qrToken,
                    registeredAt = now
                )
            )
            val regDto: RegistrationDto = registrationService.toDto(savedReg)
            return RespondOfferResponse(
                accepted = true,
                message = "Đã nhận vé thành công từ danh sách chờ!",
                registration = regDto
            )
        } else {
            offer.status = "DECLINED"
            offer.respondedAt = now
            seatOfferRepository.save(offer)

            entry.status = "DECLINED"
            waitlistEntryRepository.save(entry)

            offerSeatToNextInQueue(offer.eventId)
            return RespondOfferResponse(
                accepted = false,
                message = "Đã nhường chỗ cho người tiếp theo trong danh sách chờ."
            )
        }
    }

    @Transactional
    fun passSeat(userId: UUID, registrationIdOrCode: String): String {
        registrationService.cancelRegistration(userId, registrationIdOrCode)
        return "Đã nhường ghế thành công. Hệ thống đang gửi lời mời tới người đứng đầu hàng đợi."
    }

    /**
     * Scheduler chạy định kỳ 30s quét các seat_offers quá hạn với WITH (UPDLOCK, ROWLOCK, READPAST),
     * thu hồi và chuyển chỗ cho người kế tiếp trong hàng đợi FIFO.
     */
    @Scheduled(fixedDelay = 30000)
    @Transactional
    fun expireOverdueOffers() {
        val now = Instant.now()
        val expiredOffers = seatOfferRepository.findExpiredPendingOffersLocked(now)
        for (offer in expiredOffers) {
            offer.status = "EXPIRED"
            offer.respondedAt = now
            seatOfferRepository.save(offer)

            waitlistEntryRepository.findByIdAndDeletedAtIsNull(offer.waitlistEntryId)?.let { entry ->
                entry.status = "EXPIRED"
                waitlistEntryRepository.save(entry)
            }

            offerSeatToNextInQueue(offer.eventId)
        }
    }

    @Transactional(readOnly = true)
    fun getOrganizerWaitlist(organizerId: UUID, eventIdOrCode: String): OrganizerWaitlistResponse {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        val entries = waitlistEntryRepository.findAllByEventIdAndDeletedAtIsNullOrderByPositionAscJoinedAtAsc(event.id)
            .map { toEntryDto(it) }

        return OrganizerWaitlistResponse(
            confirmedCount = entries.count { it.status == "ACCEPTED" },
            heldCount = entries.count { it.status == "OFFERED" },
            waitingCount = entries.count { it.status == "WAITING" },
            entries = entries
        )
    }

    private fun resolveEntry(idOrCode: String): WaitlistEntryEntity {
        val uuid = runCatching { UUID.fromString(idOrCode) }.getOrNull()
        val found = if (uuid != null) {
            waitlistEntryRepository.findByIdAndDeletedAtIsNull(uuid)
        } else {
            waitlistEntryRepository.findByLegacyCodeAndDeletedAtIsNull(idOrCode)
        }
        return found ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy mục danh sách chờ.")
    }

    private fun resolveOffer(idOrCode: String): SeatOfferEntity {
        val uuid = runCatching { UUID.fromString(idOrCode) }.getOrNull()
        val found = if (uuid != null) {
            seatOfferRepository.findById(uuid).orElse(null)
        } else {
            seatOfferRepository.findByLegacyCode(idOrCode)
        }
        return found ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lời mời nhận chỗ.")
    }

    private fun toEntryDto(entity: WaitlistEntryEntity): WaitlistEntryDto {
        val user = userRepository.findById(entity.userId).orElse(null)
        val profile = userProfileRepository.findById(entity.userId).orElse(null)
        return WaitlistEntryDto(
            id = entity.id,
            legacyCode = entity.legacyCode,
            eventId = entity.eventId,
            userId = entity.userId,
            userName = profile?.fullName ?: user?.email ?: "",
            userEmail = user?.email ?: "",
            queuePosition = entity.position,
            joinedAtMillis = entity.joinedAt.toEpochMilli(),
            status = entity.status
        )
    }

    private fun toOfferDto(entity: SeatOfferEntity, eventTitle: String) = SeatOfferDto(
        id = entity.id,
        legacyCode = entity.legacyCode,
        waitlistEntryId = entity.waitlistEntryId,
        eventId = entity.eventId,
        eventTitle = eventTitle,
        userId = entity.userId,
        createdAtMillis = entity.offeredAt.toEpochMilli(),
        expiresAtMillis = entity.expiresAt.toEpochMilli(),
        status = entity.status
    )
}
