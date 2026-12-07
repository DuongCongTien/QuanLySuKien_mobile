package com.group29.eventhub.capsule.service

import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.capsule.dto.*
import com.group29.eventhub.capsule.entity.*
import com.group29.eventhub.capsule.repository.*
import com.group29.eventhub.common.dto.PagedResponse
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.storage.StorageService
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.notification.service.NotificationService
import com.group29.eventhub.quest.entity.ExpLedgerEntity
import com.group29.eventhub.quest.entity.UserBadgeEntity
import com.group29.eventhub.quest.repository.BadgeRepository
import com.group29.eventhub.quest.repository.ExpLedgerRepository
import com.group29.eventhub.quest.repository.UserBadgeRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.core.io.Resource
import org.springframework.data.domain.PageRequest
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID

@ConfigurationProperties(prefix = "app.capsule")
data class CapsuleProperties(
    val maxAttachmentsPerCapsule: Int = 5,
    val maxFileSizeBytes: Long = 10 * 1024 * 1024L,
    val defaultShareExpiryHours: Long = 168,
    val allowedMimeTypes: List<String> = listOf(
        "image/jpeg",
        "image/png",
        "image/webp",
        "image/gif",
        "application/pdf",
        "video/mp4",
        "audio/mpeg",
        "text/plain"
    ),
    val allowedExtensions: List<String> = listOf(
        "jpg",
        "jpeg",
        "png",
        "webp",
        "gif",
        "pdf",
        "mp4",
        "mp3",
        "txt"
    )
)

data class DownloadedAttachment(
    val entity: CapsuleAttachmentEntity,
    val resource: Resource
)

@Service
class CapsuleService(
    private val capsuleRepository: CapsuleRepository,
    private val recipientRepository: CapsuleRecipientRepository,
    private val attachmentRepository: CapsuleAttachmentRepository,
    private val replyRepository: CapsuleReplyRepository,
    private val shareRepository: CapsuleShareRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userRepository: UserRepository,
    private val eventService: EventService,
    private val expLedgerRepository: ExpLedgerRepository,
    private val badgeRepository: BadgeRepository,
    private val userBadgeRepository: UserBadgeRepository,
    private val notificationService: NotificationService,
    private val storageService: StorageService,
    private val capsuleProperties: CapsuleProperties = CapsuleProperties(),
    @Value("\${app.public-base-url:http://localhost:8080}")
    private val publicBaseUrl: String = "http://localhost:8080"
) {

    private val secureRandom = SecureRandom()

    private val strictExtensionMimeMap = mapOf(
        "jpg" to setOf("image/jpeg"),
        "jpeg" to setOf("image/jpeg"),
        "png" to setOf("image/png"),
        "webp" to setOf("image/webp"),
        "gif" to setOf("image/gif"),
        "pdf" to setOf("application/pdf"),
        "mp4" to setOf("video/mp4"),
        "mp3" to setOf("audio/mpeg"),
        "txt" to setOf("text/plain")
    )

    @Transactional(readOnly = true)
    fun getCapsulesForUser(userId: UUID, eventIdOrCode: String?): List<TimeCapsuleDto> {
        val eventId = eventIdOrCode?.takeIf { it.isNotBlank() }?.let { eventService.resolveEventEntity(it).id }
        val capsules = capsuleRepository.findAccessibleForUser(userId, eventId)
        if (capsules.isEmpty()) return emptyList()

        val capsuleIds = capsules.map { it.id }
        val recipientsMap = recipientRepository.findAllByCapsuleIdIn(capsuleIds).groupBy { it.capsuleId }
        val attachmentsMap = attachmentRepository.findAllByCapsuleIdInOrderByCreatedAtAsc(capsuleIds).groupBy { it.capsuleId }
        val creatorMap = userProfileRepository.findAllById(capsules.map { it.creatorId }.distinct()).associateBy { it.userId }

        return capsules.map { c ->
            toDto(
                capsule = c,
                creatorName = creatorMap[c.creatorId]?.fullName ?: "Thành viên",
                recipients = recipientsMap[c.id].orEmpty(),
                attachments = attachmentsMap[c.id].orEmpty()
            )
        }
    }

    @Transactional(readOnly = true)
    fun getCapsuleById(userId: UUID, capsuleIdOrCode: String): TimeCapsuleDto {
        val capsule = resolveCapsule(capsuleIdOrCode)
        val recipients = recipientRepository.findAllByCapsuleId(capsule.id)
        ensureReadableAccess(capsule, userId, recipients)
        val attachments = attachmentRepository.findAllByCapsuleIdOrderByCreatedAtAsc(capsule.id)
        val creatorName = userProfileRepository.findById(capsule.creatorId).map { it.fullName }.orElse("Thành viên")
        return toDto(capsule, creatorName, recipients, attachments)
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

        return toDto(capsule, creatorProfile?.fullName ?: "Bạn", listOf(recipient), emptyList())
    }

    @Transactional
    fun openCapsule(userId: UUID, capsuleIdOrCode: String): TimeCapsuleDto {
        val capsule = resolveCapsule(capsuleIdOrCode)
        val recipients = recipientRepository.findAllByCapsuleId(capsule.id)
        ensureReadableAccess(capsule, userId, recipients)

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

        val attachments = attachmentRepository.findAllByCapsuleIdOrderByCreatedAtAsc(capsule.id)
        val creatorName = userProfileRepository.findById(capsule.creatorId).map { it.fullName }.orElse("Thành viên")
        return toDto(capsule, creatorName, recipients, attachments)
    }

    // ==================== 2.1 ATTACHMENTS ====================

    @Transactional
    fun uploadAttachments(
        userId: UUID,
        capsuleIdOrCode: String,
        files: List<MultipartFile>
    ): List<CapsuleAttachmentDto> {
        val capsule = resolveCapsule(capsuleIdOrCode)
        ensureOwner(capsule, userId)

        if (files.isEmpty()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Vui lòng chọn ít nhất một tệp đính kèm.")
        }

        val currentCount = attachmentRepository.countByCapsuleId(capsule.id)
        if (currentCount + files.size > capsuleProperties.maxAttachmentsPerCapsule) {
            throw BusinessException(
                ErrorCode.BAD_REQUEST,
                "Mỗi Hộp thời gian chỉ được đính kèm tối đa ${capsuleProperties.maxAttachmentsPerCapsule} tệp."
            )
        }

        val allowedMimes = capsuleProperties.allowedMimeTypes.map { it.lowercase().trim() }.toSet()
        val allowedExts = capsuleProperties.allowedExtensions.map { it.lowercase().trim() }.toSet()

        val validatedFiles = files.map { file ->
            if (file.isEmpty || file.size <= 0L) {
                throw BusinessException(ErrorCode.BAD_REQUEST, "Tệp tải lên không được rỗng.")
            }
            if (file.size > capsuleProperties.maxFileSizeBytes) {
                throw BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "Dung lượng tệp vượt quá giới hạn cho phép (${capsuleProperties.maxFileSizeBytes / (1024 * 1024)}MB)."
                )
            }

            val cleanDisplayName = sanitizeDisplayFileName(file.originalFilename)
            val ext = cleanDisplayName.substringAfterLast('.', "").lowercase()
            val mime = file.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()

            if (ext.isEmpty() || ext !in allowedExts || mime.isEmpty() || mime !in allowedMimes) {
                throw BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "Định dạng tệp không được hỗ trợ ($cleanDisplayName / $mime)."
                )
            }

            val expectedMimesForExt = strictExtensionMimeMap[ext]
            if (expectedMimesForExt != null && mime !in expectedMimesForExt) {
                throw BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "Phần mở rộng tệp '.$ext' không khớp với Content-Type '$mime'."
                )
            }

            Triple(file, cleanDisplayName, ext to mime)
        }

        val storedKeys = mutableListOf<String>()
        try {
            val entities = validatedFiles.map { (file, displayName, extAndMime) ->
                val (ext, mime) = extAndMime
                val key = storageService.storeWithRandomKey(file, "capsule-attachments", ext)
                storedKeys.add(key)
                CapsuleAttachmentEntity(
                    id = UuidV7Generator.next(),
                    capsuleId = capsule.id,
                    ownerUserId = userId,
                    fileName = displayName,
                    contentType = mime,
                    sizeBytes = file.size,
                    storageKey = key,
                    createdAt = Instant.now()
                )
            }
            return attachmentRepository.saveAll(entities).map { toAttachmentDto(capsule.id, it) }
        } catch (ex: Exception) {
            storedKeys.forEach { runCatching { storageService.deleteByKey(it) } }
            throw ex
        }
    }

    @Transactional(readOnly = true)
    fun listAttachments(userId: UUID, capsuleIdOrCode: String): List<CapsuleAttachmentDto> {
        val capsule = resolveCapsule(capsuleIdOrCode)
        val recipients = recipientRepository.findAllByCapsuleId(capsule.id)
        ensureReadableAccess(capsule, userId, recipients)
        ensureUnlocked(capsule)

        return attachmentRepository.findAllByCapsuleIdOrderByCreatedAtAsc(capsule.id)
            .map { toAttachmentDto(capsule.id, it) }
    }

    @Transactional(readOnly = true)
    fun downloadAttachment(userId: UUID, capsuleIdOrCode: String, attachmentId: UUID): DownloadedAttachment {
        val capsule = resolveCapsule(capsuleIdOrCode)
        val recipients = recipientRepository.findAllByCapsuleId(capsule.id)
        ensureReadableAccess(capsule, userId, recipients)
        ensureUnlocked(capsule)

        val attachment = attachmentRepository.findByIdAndCapsuleId(attachmentId, capsule.id)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tệp đính kèm.")
        val resource = storageService.loadAsResource(attachment.storageKey)
        return DownloadedAttachment(attachment, resource)
    }

    @Transactional
    fun deleteAttachment(userId: UUID, capsuleIdOrCode: String, attachmentId: UUID) {
        val capsule = resolveCapsule(capsuleIdOrCode)
        ensureOwner(capsule, userId)

        val attachment = attachmentRepository.findByIdAndCapsuleId(attachmentId, capsule.id)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tệp đính kèm.")
        attachmentRepository.delete(attachment)
        storageService.deleteByKey(attachment.storageKey)
    }

    // ==================== 2.2 REPLIES ====================

    @Transactional
    fun createReply(userId: UUID, capsuleIdOrCode: String, request: CreateCapsuleReplyRequest): CapsuleReplyDto {
        val capsule = resolveCapsule(capsuleIdOrCode)
        val recipients = recipientRepository.findAllByCapsuleId(capsule.id)
        ensureReadableAccess(capsule, userId, recipients)
        ensureUnlocked(capsule)

        val cleanContent = request.content.trim()
        if (cleanContent.isEmpty()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Nội dung phản hồi không được để trống.")
        }

        val saved = replyRepository.save(
            CapsuleReplyEntity(
                id = UuidV7Generator.next(),
                capsuleId = capsule.id,
                authorUserId = userId,
                content = cleanContent,
                createdAt = Instant.now()
            )
        )

        val authorName = userProfileRepository.findById(userId).map { it.fullName }.orElse("Thành viên")
        if (userId != capsule.creatorId) {
            notificationService.createAndPush(
                userId = capsule.creatorId,
                type = "TIME_CAPSULE",
                title = "Phản hồi mới cho Hộp thời gian",
                summary = "$authorName đã phản hồi hộp thời gian '${capsule.title}'.",
                targetId = capsule.legacyCode ?: capsule.id.toString()
            )
        }

        return CapsuleReplyDto(
            id = saved.id,
            capsuleId = saved.capsuleId,
            authorUserId = saved.authorUserId,
            authorName = authorName,
            content = saved.content,
            createdAtMillis = saved.createdAt.toEpochMilli()
        )
    }

    @Transactional(readOnly = true)
    fun getReplies(userId: UUID, capsuleIdOrCode: String, page: Int, size: Int): PagedResponse<CapsuleReplyDto> {
        val capsule = resolveCapsule(capsuleIdOrCode)
        val recipients = recipientRepository.findAllByCapsuleId(capsule.id)
        ensureReadableAccess(capsule, userId, recipients)
        ensureUnlocked(capsule)

        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 50))
        val pageData = replyRepository.findAllByCapsuleIdOrderByCreatedAtAsc(capsule.id, pageable)
        val authorIds = pageData.content.map { it.authorUserId }.distinct()
        val profileMap = if (authorIds.isEmpty()) emptyMap() else {
            userProfileRepository.findAllById(authorIds).associateBy { it.userId }
        }

        return PagedResponse.from(
            pageData.map { reply ->
                CapsuleReplyDto(
                    id = reply.id,
                    capsuleId = reply.capsuleId,
                    authorUserId = reply.authorUserId,
                    authorName = profileMap[reply.authorUserId]?.fullName ?: "Thành viên",
                    content = reply.content,
                    createdAtMillis = reply.createdAt.toEpochMilli()
                )
            }
        )
    }

    // ==================== 2.3 PUBLIC SHARE LINKS ====================

    @Transactional
    fun createShareLink(
        userId: UUID,
        capsuleIdOrCode: String,
        request: CreateCapsuleShareRequest?
    ): CapsuleShareCreatedDto {
        val capsule = resolveCapsule(capsuleIdOrCode)
        ensureOwner(capsule, userId)

        val expiryHours = request?.expiresInHours ?: capsuleProperties.defaultShareExpiryHours
        if (expiryHours < 1 || expiryHours > 8760) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Thời hạn liên kết chia sẻ phải nằm trong khoảng 1 đến 8760 giờ.")
        }

        val now = Instant.now()
        val expiresAt = now.plus(expiryHours, ChronoUnit.HOURS)
        val rawToken = generateShareToken()
        val tokenHash = sha256Hex(rawToken)

        val saved = shareRepository.save(
            CapsuleShareEntity(
                id = UuidV7Generator.next(),
                capsuleId = capsule.id,
                tokenHash = tokenHash,
                createdBy = userId,
                expiresAt = expiresAt,
                createdAt = now
            )
        )

        val base = publicBaseUrl.trimEnd('/')
        val shareUrl = "$base/api/v1/public/capsules/$rawToken"
        return CapsuleShareCreatedDto(
            id = saved.id,
            capsuleId = capsule.id,
            shareUrl = shareUrl,
            expiresAtMillis = expiresAt.toEpochMilli(),
            createdAtMillis = saved.createdAt.toEpochMilli()
        )
    }

    @Transactional(readOnly = true)
    fun listShareLinks(userId: UUID, capsuleIdOrCode: String): List<CapsuleShareDto> {
        val capsule = resolveCapsule(capsuleIdOrCode)
        ensureOwner(capsule, userId)
        val now = Instant.now()
        return shareRepository.findAllByCapsuleIdOrderByCreatedAtDesc(capsule.id).map { s ->
            val isActive = s.revokedAt == null && (s.expiresAt == null || now.isBefore(s.expiresAt))
            CapsuleShareDto(
                id = s.id,
                capsuleId = s.capsuleId,
                expiresAtMillis = s.expiresAt?.toEpochMilli(),
                revokedAtMillis = s.revokedAt?.toEpochMilli(),
                viewCount = s.viewCount,
                isActive = isActive,
                createdAtMillis = s.createdAt.toEpochMilli()
            )
        }
    }

    @Transactional
    fun revokeShareLink(userId: UUID, capsuleIdOrCode: String, shareId: UUID) {
        val capsule = resolveCapsule(capsuleIdOrCode)
        ensureOwner(capsule, userId)
        val share = shareRepository.findByIdAndCapsuleId(shareId, capsule.id)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy liên kết chia sẻ.")
        if (share.revokedAt == null) {
            share.revokedAt = Instant.now()
            shareRepository.save(share)
        }
    }

    @Transactional
    fun getPublicSharedCapsule(rawToken: String): PublicCapsuleDto {
        val (share, capsule) = resolveValidUnlockedShare(rawToken)
        share.viewCount += 1
        shareRepository.save(share)

        val creatorName = userProfileRepository.findById(capsule.creatorId).map { it.fullName }.orElse("Thành viên")
        val eventTitle = runCatching { eventService.resolveEventEntity(capsule.eventId.toString()).title }.getOrDefault("Sự kiện")
        val attachments = attachmentRepository.findAllByCapsuleIdOrderByCreatedAtAsc(capsule.id).map { att ->
            CapsuleAttachmentDto(
                id = att.id,
                fileName = att.fileName,
                contentType = att.contentType,
                size = att.sizeBytes,
                downloadUrl = "/api/v1/public/capsules/$rawToken/attachments/${att.id}/download",
                createdAtMillis = att.createdAt.toEpochMilli()
            )
        }

        return PublicCapsuleDto(
            title = capsule.title,
            message = capsule.content,
            type = capsule.type,
            creatorDisplayName = creatorName,
            eventTitle = eventTitle,
            createdAtMillis = capsule.createdAt.toEpochMilli(),
            unlockAtMillis = capsule.unlockAt.toEpochMilli(),
            openedAtMillis = capsule.openedAt?.toEpochMilli(),
            attachments = attachments
        )
    }

    @Transactional(readOnly = true)
    fun downloadPublicSharedAttachment(rawToken: String, attachmentId: UUID): DownloadedAttachment {
        val (_, capsule) = resolveValidUnlockedShare(rawToken)
        val attachment = attachmentRepository.findByIdAndCapsuleId(attachmentId, capsule.id)
            ?: throw genericShareNotFound()
        val resource = storageService.loadAsResource(attachment.storageKey)
        return DownloadedAttachment(attachment, resource)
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

    private fun resolveValidUnlockedShare(rawToken: String): Pair<CapsuleShareEntity, CapsuleEntity> {
        val trimmed = rawToken.trim()
        if (trimmed.length < 16) {
            throw genericShareNotFound()
        }
        val now = Instant.now()
        val hash = sha256Hex(trimmed)
        val share = shareRepository.findByTokenHash(hash) ?: throw genericShareNotFound()
        if (share.revokedAt != null) {
            throw genericShareNotFound()
        }
        if (share.expiresAt != null && now.isAfter(share.expiresAt)) {
            throw genericShareNotFound()
        }
        val capsule = capsuleRepository.findByIdAndDeletedAtIsNull(share.capsuleId) ?: throw genericShareNotFound()
        if (isCapsuleLocked(capsule, now)) {
            throw genericShareNotFound()
        }
        return share to capsule
    }

    private fun genericShareNotFound(): BusinessException =
        BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Liên kết chia sẻ không tồn tại hoặc không khả dụng.")

    private fun ensureOwner(capsule: CapsuleEntity, userId: UUID) {
        if (capsule.creatorId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Chỉ chủ sở hữu Hộp thời gian mới được thực hiện thao tác này.")
        }
    }

    private fun ensureReadableAccess(
        capsule: CapsuleEntity,
        userId: UUID,
        recipients: List<CapsuleRecipientEntity>
    ) {
        val isAllowed = capsule.creatorId == userId ||
            recipients.any { it.recipientUserId == userId } ||
            (capsule.type == "COMMUNITY" && capsule.isPublic)
        if (!isAllowed) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn không có quyền truy cập hộp thời gian này.")
        }
    }

    private fun ensureUnlocked(capsule: CapsuleEntity) {
        if (isCapsuleLocked(capsule, Instant.now())) {
            throw BusinessException(
                ErrorCode.BAD_REQUEST,
                "Hộp thời gian vẫn đang bị niêm phong. Chưa đến thời điểm mở khóa."
            )
        }
    }

    private fun isCapsuleLocked(capsule: CapsuleEntity, now: Instant): Boolean {
        return now.isBefore(capsule.unlockAt) && capsule.status !in setOf("OPENED", "ARCHIVED")
    }

    private fun sanitizeDisplayFileName(originalName: String?): String {
        val base = originalName.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\r\\n\\t\\u0000]"), "")
            .trim()
        if (base.isEmpty() || base == "." || base == "..") {
            return "attachment.bin"
        }
        return base.take(250)
    }

    private fun generateShareToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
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

    private fun toAttachmentDto(capsuleId: UUID, att: CapsuleAttachmentEntity): CapsuleAttachmentDto {
        return CapsuleAttachmentDto(
            id = att.id,
            fileName = att.fileName,
            contentType = att.contentType,
            size = att.sizeBytes,
            downloadUrl = "/api/v1/capsules/$capsuleId/attachments/${att.id}/download",
            createdAtMillis = att.createdAt.toEpochMilli()
        )
    }

    private fun toDto(
        capsule: CapsuleEntity,
        creatorName: String,
        recipients: List<CapsuleRecipientEntity>,
        attachments: List<CapsuleAttachmentEntity>
    ): TimeCapsuleDto {
        val now = Instant.now()
        val isLocked = isCapsuleLocked(capsule, now)
        val effectiveStatus = when {
            capsule.status in setOf("OPENED", "ARCHIVED") -> capsule.status
            !now.isBefore(capsule.unlockAt) -> "AVAILABLE_TO_OPEN"
            else -> capsule.status
        }
        val recipientName = recipients.joinToString(", ") { it.recipientName }.ifBlank { creatorName }
        val visibleAttachments = if (isLocked) emptyList() else attachments.map { toAttachmentDto(capsule.id, it) }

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
            isLocked = isLocked,
            attachmentCount = attachments.size,
            attachments = visibleAttachments
        )
    }
}
