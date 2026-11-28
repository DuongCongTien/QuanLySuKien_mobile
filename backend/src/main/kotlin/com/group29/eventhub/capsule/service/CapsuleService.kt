package com.group29.eventhub.capsule.service

import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.capsule.dto.*
import com.group29.eventhub.capsule.entity.*
import com.group29.eventhub.capsule.repository.*
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.notification.service.NotificationService
import com.group29.eventhub.quest.entity.ExpLedgerEntity
import com.group29.eventhub.quest.entity.UserBadgeEntity
import com.group29.eventhub.quest.repository.BadgeRepository
import com.group29.eventhub.quest.repository.ExpLedgerRepository
import com.group29.eventhub.quest.repository.UserBadgeRepository
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@Service
class CapsuleService(
    private val capsuleRepository: CapsuleRepository,
    private val recipientRepository: CapsuleRecipientRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userRepository: UserRepository,
    private val eventService: EventService,
    private val expLedgerRepository: ExpLedgerRepository,
    private val badgeRepository: BadgeRepository,
    private val userBadgeRepository: UserBadgeRepository,
    private val notificationService: NotificationService
) {

    @Transactional(readOnly = true)
    fun getCapsulesForUser(userId: UUID, eventIdOrCode: String?): List<TimeCapsuleDto> {
        val eventId = eventIdOrCode?.takeIf { it.isNotBlank() }?.let { eventService.resolveEventEntity(it).id }
        val capsules = capsuleRepository.findAccessibleForUser(userId, eventId)
        if (capsules.isEmpty()) return emptyList()

        val recipientsMap = recipientRepository.findAllByCapsuleIdIn(capsules.map { it.id }).groupBy { it.capsuleId }
        val creatorMap = userProfileRepository.findAllById(capsules.map { it.creatorId }.distinct()).associateBy { it.userId }

        return capsules.map { c ->
            toDto(c, creatorMap[c.creatorId]?.fullName ?: "Thành viên", recipientsMap[c.id].orEmpty())
        }
    }

    @Transactional(readOnly = true)
    fun getCapsuleById(userId: UUID, capsuleIdOrCode: String): TimeCapsuleDto {
        val capsule = resolveCapsule(capsuleIdOrCode)
        val recipients = recipientRepository.findAllByCapsuleId(capsule.id)
        val isAllowed = capsule.creatorId == userId ||
            recipients.any { it.recipientUserId == userId } ||
            (capsule.type == "COMMUNITY" && capsule.isPublic)
        if (!isAllowed) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn không có quyền truy cập hộp thời gian này.")
        }
        val creatorName = userProfileRepository.findById(capsule.creatorId).map { it.fullName }.orElse("Thành viên")
        return toDto(capsule, creatorName, recipients)
    }

    @Transactional
    fun createCapsule(userId: UUID, request: CreateTimeCapsuleRequest): TimeCapsuleDto {
        val now = Instant.now()
        val unlockAt = Instant.ofEpochMilli(request.unlockAtMillis)
        if (!unlockAt.isAfter(now)) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Thời điểm mở khóa bắt buộc phải lớn hơn thời gian hiện tại.")
        }

        val event = eventService.resolveEventEntity(request.eventId)
        val normalizedType = request.type.uppercase()
        if (normalizedType !in setOf("PERSONAL", "FRIEND", "COMMUNITY")) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Loại hộp thời gian không hợp lệ.")
        }

        val initialStatus = if (unlockAt.isBefore(now.plus(24, ChronoUnit.HOURS))) "UPCOMING" else "LOCKED"
        val capsule = capsuleRepository.save(
            CapsuleEntity(
                id = UuidV7Generator.next(),
                eventId = event.id,
                creatorId = userId,
                type = normalizedType,
                title = request.title.trim(),
                content = request.message.trim(),
                unlockAt = unlockAt,
                status = initialStatus,
                isPublic = request.isPublic || normalizedType == "COMMUNITY"
            )
        )

        val creatorProfile = userProfileRepository.findById(userId).orElse(null)
        val recipientUserId = resolveOptionalUser(request.recipientUserId) ?: if (normalizedType == "PERSONAL") userId else null
        val recipientName = request.recipientName?.takeIf { it.isNotBlank() }
            ?: when (normalizedType) {
                "PERSONAL" -> creatorProfile?.fullName ?: "Bản thân tôi"
                "COMMUNITY" -> "Cộng đồng sự kiện"
                else -> "Người bạn kết nối"
            }

        val recipient = recipientRepository.save(
            CapsuleRecipientEntity(
                id = UuidV7Generator.next(),
                capsuleId = capsule.id,
                recipientUserId = recipientUserId,
                recipientName = recipientName
            )
        )

        if (recipientUserId != null && recipientUserId != userId) {
            notificationService.createAndPush(
                userId = recipientUserId,
                type = "TIME_CAPSULE",
                title = "Bạn nhận được Hộp thời gian mới",
                summary = "${creatorProfile?.fullName ?: "Một người bạn"} đã gửi '${capsule.title}' cho bạn.",
                targetId = capsule.legacyCode ?: capsule.id.toString()
            )
        }

        return toDto(capsule, creatorProfile?.fullName ?: "Bạn", listOf(recipient))
    }

    @Transactional
    fun openCapsule(userId: UUID, capsuleIdOrCode: String): TimeCapsuleDto {
        val capsule = resolveCapsule(capsuleIdOrCode)
        val recipients = recipientRepository.findAllByCapsuleId(capsule.id)
        val isAllowed = capsule.creatorId == userId ||
            recipients.any { it.recipientUserId == userId } ||
            (capsule.type == "COMMUNITY" && capsule.isPublic)
        if (!isAllowed) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }

        val now = Instant.now()
        if (now.isBefore(capsule.unlockAt)) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Hộp thời gian vẫn đang bị niêm phong. Chưa đến thời điểm mở khóa.")
        }

        if (capsule.status != "OPENED" && capsule.status != "ARCHIVED") {
            capsule.status = "OPENED"
            capsule.openedAt = now
            capsuleRepository.save(capsule)

            if (!expLedgerRepository.existsBySourceTypeAndSourceIdAndUserId("CAPSULE", capsule.id, userId)) {
                expLedgerRepository.save(
                    ExpLedgerEntity(
                        id = UuidV7Generator.next(),
                        userId = userId,
                        eventId = capsule.eventId,
                        sourceType = "CAPSULE",
                        sourceId = capsule.id,
                        points = 50,
                        description = "Mở khóa Time Capsule: ${capsule.title}"
                    )
                )
            }
            val badge = badgeRepository.findByName("Nhà du hành Thời gian")
            if (badge != null && !userBadgeRepository.existsByUserIdAndBadgeId(userId, badge.id)) {
                userBadgeRepository.save(
                    UserBadgeEntity(
                        id = UuidV7Generator.next(),
                        userId = userId,
                        badgeId = badge.id,
                        eventId = capsule.eventId,
                        earnedAt = now
                    )
                )
            }
        }

        val creatorName = userProfileRepository.findById(capsule.creatorId).map { it.fullName }.orElse("Thành viên")
        return toDto(capsule, creatorName, recipients)
    }

    /**
     * Scheduler kiểm tra các Time Capsule sắp hoặc đã đến thời hạn mở khóa.
     */
    @Scheduled(fixedDelay = 60000)
    @Transactional
    fun processUnlockSchedules(): Int {
        val threshold = Instant.now().plus(1, ChronoUnit.HOURS)
        val candidates = capsuleRepository.findLockedReadyOrUpcoming(threshold)
        if (candidates.isEmpty()) return 0

        val recipientsMap = recipientRepository.findAllByCapsuleIdIn(candidates.map { it.id }).groupBy { it.capsuleId }
        candidates.forEach { capsule ->
            capsule.status = "UPCOMING"
            capsuleRepository.save(capsule)

            val notifyTargets = buildSet {
                add(capsule.creatorId)
                recipientsMap[capsule.id].orEmpty().mapNotNull { it.recipientUserId }.forEach { add(it) }
            }
            val readyNow = !Instant.now().isBefore(capsule.unlockAt)
            notifyTargets.forEach { targetId ->
                notificationService.createAndPush(
                    userId = targetId,
                    type = "TIME_CAPSULE",
                    title = if (readyNow) "Hộp thời gian đã sẵn sàng mở!" else "Hộp thời gian sắp đến giờ mở",
                    summary = "'${capsule.title}' ${if (readyNow) "đã đến hạn mở khóa" else "sắp mở khóa trong vòng 1 giờ tới"}.",
                    targetId = capsule.legacyCode ?: capsule.id.toString()
                )
            }
        }
        return candidates.size
    }

    private fun resolveCapsule(idOrCode: String): CapsuleEntity {
        val uuid = runCatching { UUID.fromString(idOrCode) }.getOrNull()
        val capsule = if (uuid != null) {
            capsuleRepository.findByIdAndDeletedAtIsNull(uuid)
        } else {
            capsuleRepository.findByLegacyCodeAndDeletedAtIsNull(idOrCode)
        }
        return capsule ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy Hộp thời gian.")
    }

    private fun resolveOptionalUser(userIdOrCode: String?): UUID? {
        if (userIdOrCode.isNullOrBlank()) return null
        val uuid = runCatching { UUID.fromString(userIdOrCode) }.getOrNull()
        if (uuid != null) {
            return userRepository.findById(uuid).map { it.id }.orElse(null)
        }
        return userRepository.findByLegacyCodeAndDeletedAtIsNull(userIdOrCode)?.id
    }

    private fun toDto(
        capsule: CapsuleEntity,
        creatorName: String,
        recipients: List<CapsuleRecipientEntity>
    ): TimeCapsuleDto {
        val now = Instant.now()
        val isLocked = now.isBefore(capsule.unlockAt) && capsule.status !in setOf("OPENED", "ARCHIVED")
        val effectiveStatus = when {
            capsule.status in setOf("OPENED", "ARCHIVED") -> capsule.status
            !now.isBefore(capsule.unlockAt) -> "AVAILABLE_TO_OPEN"
            else -> capsule.status
        }
        val recipientName = recipients.joinToString(", ") { it.recipientName }.ifBlank { creatorName }

        return TimeCapsuleDto(
            id = capsule.id,
            legacyCode = capsule.legacyCode,
            eventId = capsule.eventId,
            creatorId = capsule.creatorId,
            creatorName = creatorName,
            recipientName = recipientName,
            title = capsule.title,
            message = if (isLocked) "Hộp thời gian đang được niêm phong đến thời điểm mở khóa." else capsule.content,
            type = capsule.type,
            status = effectiveStatus,
            createdAtMillis = capsule.createdAt.toEpochMilli(),
            unlockAtMillis = capsule.unlockAt.toEpochMilli(),
            openedAtMillis = capsule.openedAt?.toEpochMilli(),
            isPublic = capsule.isPublic,
            isLocked = isLocked
        )
    }
}
