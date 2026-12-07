package com.group29.eventhub.mission.service

import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.audit.AuditLogService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.storage.StorageService
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.mission.dto.*
import com.group29.eventhub.mission.entity.*
import com.group29.eventhub.mission.repository.*
import com.group29.eventhub.notification.service.NotificationService
import com.group29.eventhub.quest.entity.ExpLedgerEntity
import com.group29.eventhub.quest.entity.UserBadgeEntity
import com.group29.eventhub.quest.repository.BadgeRepository
import com.group29.eventhub.quest.repository.ExpLedgerRepository
import com.group29.eventhub.quest.repository.UserBadgeRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import java.time.Instant
import java.util.UUID

@Service
class MissionService(
    private val missionRepository: SecretMissionRepository,
    private val hintRepository: SecretMissionHintRepository,
    private val submissionRepository: MissionSubmissionRepository,
    private val eventService: EventService,
    private val expLedgerRepository: ExpLedgerRepository,
    private val badgeRepository: BadgeRepository,
    private val userBadgeRepository: UserBadgeRepository,
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val notificationService: NotificationService,
    private val storageService: StorageService,
    private val auditLogService: AuditLogService
) {

    @Transactional(readOnly = true)
    fun getMissionsForEvent(eventIdOrCode: String, userId: UUID): List<SecretMissionDto> {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val missions = missionRepository.findAllByEventIdAndDeletedAtIsNullAndIsActiveTrueOrderByCreatedAtAsc(event.id)
        if (missions.isEmpty()) return emptyList()

        val missionIds = missions.map { it.id }
        val hintsByMission = hintRepository.findAllByMissionIdInOrderByHintLevelAsc(missionIds)
            .groupBy { it.missionId }
        val submissionsByMission = submissionRepository.findAllByUserIdAndMissionIdInAndDeletedAtIsNull(userId, missionIds)
            .associateBy { it.missionId }

        return missions.map { mission ->
            toMissionDto(
                mission = mission,
                allHints = hintsByMission[mission.id].orEmpty(),
                submission = submissionsByMission[mission.id]
            )
        }
    }

    @Transactional
    fun unlockHint(userId: UUID, missionIdOrCode: String): SecretMissionDto {
        val mission = resolveMission(missionIdOrCode)
        val allHints = hintRepository.findAllByMissionIdOrderByHintLevelAsc(mission.id)
        if (allHints.isEmpty()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Nhiệm vụ này hiện chưa có gợi ý.")
        }

        val submission = getOrCreateSubmission(mission, userId)
        ensureNotExpiredOrTerminal(mission, submission)

        if (submission.unlockedHintsCount >= allHints.size) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Bạn đã mở toàn bộ gợi ý của nhiệm vụ này.")
        }

        submission.unlockedHintsCount += 1
        if (submission.status == "AVAILABLE" || submission.status == "LOCKED") {
            submission.status = "IN_PROGRESS"
        }
        submissionRepository.save(submission)

        return toMissionDto(mission, allHints, submission)
    }

    @Transactional
    fun uploadEvidenceFile(userId: UUID, missionIdOrCode: String, file: MultipartFile): EvidenceUploadResponse {
        val mission = resolveMission(missionIdOrCode)
        val submission = getOrCreateSubmission(mission, userId)
        ensureNotExpiredOrTerminal(mission, submission)

        if (file.isEmpty || file.size <= 0L) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Tệp bằng chứng không được để trống.")
        }
        if (file.size > 10 * 1024 * 1024L) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Dung lượng tệp bằng chứng tối đa 10MB.")
        }
        val ext = file.originalFilename?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val mime = file.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val allowedExts = setOf("jpg", "jpeg", "png", "webp", "gif", "pdf")
        val allowedMimes = setOf("image/jpeg", "image/png", "image/webp", "image/gif", "application/pdf")
        if (ext !in allowedExts || mime !in allowedMimes) {
            throw BusinessException(
                ErrorCode.BAD_REQUEST,
                "Tệp bằng chứng chỉ chấp nhận định dạng ảnh (JPG, PNG, WEBP, GIF) hoặc PDF."
            )
        }
        val url = storageService.store(file, "mission-evidence")
        return EvidenceUploadResponse(fileUrl = url)
    }

    @Transactional
    fun submitEvidence(userId: UUID, missionIdOrCode: String, request: SubmitMissionEvidenceRequest): SecretMissionDto {
        val mission = resolveMission(missionIdOrCode)
        val submission = getOrCreateSubmission(mission, userId)
        ensureNotExpiredOrTerminal(mission, submission)

        if (submission.status == "APPROVED") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Nhiệm vụ đã được phê duyệt trước đó.")
        }

        submission.evidenceText = request.evidenceText.trim()
        if (!request.evidenceFileUrl.isNullOrBlank()) {
            submission.evidenceFileUrl = request.evidenceFileUrl.trim()
        }
        submission.status = "PENDING"
        submission.rejectReason = null
        submissionRepository.save(submission)

        val allHints = hintRepository.findAllByMissionIdOrderByHintLevelAsc(mission.id)
        return toMissionDto(mission, allHints, submission)
    }

    /**
     * Nhận thưởng EXP và huy hiệu (idempotent 1 lần duy nhất nhờ constraint UQ_exp_ledger_idempotent).
     */
    @Transactional
    fun claimReward(userId: UUID, missionIdOrCode: String): SecretMissionDto {
        val mission = resolveMission(missionIdOrCode)
        val submission = submissionRepository.findByMissionIdAndUserIdAndDeletedAtIsNull(mission.id, userId)
            ?: throw BusinessException(ErrorCode.BAD_REQUEST, "Bạn chưa gửi bằng chứng hoặc chưa được duyệt nhiệm vụ.")

        if (submission.status != "APPROVED") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Nhiệm vụ cần được Ban tổ chức phê duyệt trước khi nhận thưởng.")
        }
        if (submission.rewardClaimed) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Bạn đã nhận phần thưởng nhiệm vụ này rồi.")
        }

        val alreadyAwarded = expLedgerRepository.existsBySourceTypeAndSourceIdAndUserId("SECRET_MISSION", mission.id, userId)
        if (!alreadyAwarded) {
            expLedgerRepository.save(
                ExpLedgerEntity(
                    id = UuidV7Generator.next(),
                    userId = userId,
                    eventId = mission.eventId,
                    sourceType = "SECRET_MISSION",
                    sourceId = mission.id,
                    points = mission.rewardPoints,
                    description = "Hoàn thành Mật vụ: ${mission.title}"
                )
            )
        }

        val badge = badgeRepository.findByName(mission.badgeName)
        if (badge != null && !userBadgeRepository.existsByUserIdAndBadgeId(userId, badge.id)) {
            userBadgeRepository.save(
                UserBadgeEntity(
                    id = UuidV7Generator.next(),
                    userId = userId,
                    badgeId = badge.id,
                    eventId = mission.eventId,
                    earnedAt = Instant.now()
                )
            )
        }

        submission.rewardClaimed = true
        submission.claimedAt = Instant.now()
        submissionRepository.save(submission)

        notificationService.createAndPush(
            userId = userId,
            type = "MISSION",
            title = "Nhận thưởng Secret Mission thành công",
            summary = "Bạn nhận +${mission.rewardPoints} EXP và huy hiệu '${mission.badgeName}'.",
            targetId = mission.legacyCode ?: mission.id.toString()
        )

        val allHints = hintRepository.findAllByMissionIdOrderByHintLevelAsc(mission.id)
        return toMissionDto(mission, allHints, submission)
    }

    @Transactional(readOnly = true)
    fun getSubmissionsForOrganizer(
        organizerId: UUID,
        eventIdOrCode: String,
        statusFilter: String?
    ): List<OrganizerMissionSubmissionDto> {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }

        val missions = missionRepository.findAllByEventIdAndDeletedAtIsNullOrderByCreatedAtAsc(event.id)
        if (missions.isEmpty()) return emptyList()

        val missionMap = missions.associateBy { it.id }
        val submissions = submissionRepository.findAllByMissionIdInAndDeletedAtIsNullOrderByUpdatedAtDesc(missionMap.keys.toList())
            .filter { statusFilter.isNullOrBlank() || it.status.equals(statusFilter.trim(), ignoreCase = true) }

        if (submissions.isEmpty()) return emptyList()
        val userIds = submissions.map { it.userId }.distinct()
        val userMap = userRepository.findAllById(userIds).associateBy { it.id }
        val profileMap = userProfileRepository.findAllById(userIds).associateBy { it.userId }

        return submissions.mapNotNull { sub ->
            val mission = missionMap[sub.missionId] ?: return@mapNotNull null
            val user = userMap[sub.userId]
            val profile = profileMap[sub.userId]
            OrganizerMissionSubmissionDto(
                submissionId = sub.id,
                missionId = mission.id,
                missionLegacyCode = mission.legacyCode,
                eventId = mission.eventId,
                userId = sub.userId,
                userName = profile?.fullName ?: user?.email ?: "Người tham dự",
                userEmail = user?.email ?: "",
                missionTitle = mission.title,
                targetAction = mission.targetAction,
                rewardPoints = mission.rewardPoints,
                badgeName = mission.badgeName,
                assignmentStatus = mapDbStatusToDto(sub.status),
                evidenceSubmitted = sub.evidenceText,
                evidenceFileUrl = sub.evidenceFileUrl,
                rejectionReason = sub.rejectReason,
                isClaimed = sub.rewardClaimed,
                submittedAtMillis = sub.updatedAt.toEpochMilli(),
                reviewedAtMillis = sub.reviewedAt?.toEpochMilli()
            )
        }
    }

    @Transactional
    fun reviewSubmission(
        organizerId: UUID,
        submissionId: UUID,
        request: ReviewMissionRequest
    ): OrganizerMissionSubmissionDto {
        val submission = submissionRepository.findByIdAndDeletedAtIsNull(submissionId)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy bài nộp nhiệm vụ.")
        val mission = missionRepository.findByIdAndDeletedAtIsNull(submission.missionId)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy nhiệm vụ bí mật.")
        return applyReview(organizerId, mission, submission, request)
    }

    @Transactional
    fun reviewMissionByMissionId(
        organizerId: UUID,
        missionIdOrCode: String,
        request: ReviewMissionRequest
    ): OrganizerMissionSubmissionDto {
        val mission = resolveMission(missionIdOrCode)
        val submission = if (request.userId != null) {
            submissionRepository.findByMissionIdAndUserIdAndDeletedAtIsNull(mission.id, request.userId)
        } else {
            submissionRepository.findAllByMissionIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(mission.id, "PENDING")
                .firstOrNull()
                ?: submissionRepository.findAllByMissionIdInAndDeletedAtIsNullOrderByUpdatedAtDesc(listOf(mission.id))
                    .firstOrNull()
        } ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Chưa có bằng chứng nào cần duyệt cho nhiệm vụ này.")

        return applyReview(organizerId, mission, submission, request)
    }

    private fun applyReview(
        organizerId: UUID,
        mission: SecretMissionEntity,
        submission: MissionSubmissionEntity,
        request: ReviewMissionRequest
    ): OrganizerMissionSubmissionDto {
        val event = eventService.resolveEventEntity(mission.eventId.toString())
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        if (!request.approved && request.rejectionReason.isNullOrBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Vui lòng nhập lý do từ chối bằng chứng.")
        }

        submission.status = if (request.approved) "APPROVED" else "REJECTED"
        submission.rejectReason = if (request.approved) null else request.rejectionReason?.trim()
        submission.reviewerId = organizerId
        submission.reviewedAt = Instant.now()
        submissionRepository.save(submission)

        auditLogService.record(
            actorUserId = organizerId,
            action = if (request.approved) "APPROVE_SECRET_MISSION" else "REJECT_SECRET_MISSION",
            entityType = "MISSION_SUBMISSION",
            entityId = submission.id.toString(),
            metadata = mapOf(
                "missionId" to mission.id.toString(),
                "targetUserId" to submission.userId.toString(),
                "rejectionReason" to submission.rejectReason
            )
        )

        val notifyTitle = if (request.approved) "Mật vụ đã được duyệt!" else "Bằng chứng mật vụ bị từ chối"
        val notifySummary = if (request.approved) {
            "Ban tổ chức đã duyệt '${mission.title}'. Bạn có thể bấm Nhận thưởng ngay."
        } else {
            "Nhiệm vụ '${mission.title}' chưa đạt: ${submission.rejectReason}"
        }
        notificationService.createAndPush(
            userId = submission.userId,
            type = "MISSION",
            title = notifyTitle,
            summary = notifySummary,
            targetId = mission.legacyCode ?: mission.id.toString()
        )

        val user = userRepository.findById(submission.userId).orElse(null)
        val profile = userProfileRepository.findById(submission.userId).orElse(null)
        return OrganizerMissionSubmissionDto(
            submissionId = submission.id,
            missionId = mission.id,
            missionLegacyCode = mission.legacyCode,
            eventId = mission.eventId,
            userId = submission.userId,
            userName = profile?.fullName ?: user?.email ?: "Người tham dự",
            userEmail = user?.email ?: "",
            missionTitle = mission.title,
            targetAction = mission.targetAction,
            rewardPoints = mission.rewardPoints,
            badgeName = mission.badgeName,
            assignmentStatus = mapDbStatusToDto(submission.status),
            evidenceSubmitted = submission.evidenceText,
            evidenceFileUrl = submission.evidenceFileUrl,
            rejectionReason = submission.rejectReason,
            isClaimed = submission.rewardClaimed,
            submittedAtMillis = submission.updatedAt.toEpochMilli(),
            reviewedAtMillis = submission.reviewedAt?.toEpochMilli()
        )
    }

    private fun resolveMission(idOrCode: String): SecretMissionEntity {
        val uuid = runCatching { UUID.fromString(idOrCode) }.getOrNull()
        val mission = if (uuid != null) {
            missionRepository.findByIdAndDeletedAtIsNull(uuid)
        } else {
            missionRepository.findByLegacyCodeAndDeletedAtIsNull(idOrCode)
        }
        return mission ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy nhiệm vụ bí mật.")
    }

    private fun getOrCreateSubmission(mission: SecretMissionEntity, userId: UUID): MissionSubmissionEntity {
        return submissionRepository.findByMissionIdAndUserIdAndDeletedAtIsNull(mission.id, userId)
            ?: submissionRepository.save(
                MissionSubmissionEntity(
                    id = UuidV7Generator.next(),
                    missionId = mission.id,
                    userId = userId,
                    unlockedHintsCount = 0,
                    status = "AVAILABLE"
                )
            )
    }

    private fun ensureNotExpiredOrTerminal(mission: SecretMissionEntity, submission: MissionSubmissionEntity) {
        if (mission.deadlineAt.isBefore(Instant.now()) && submission.status != "APPROVED") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Nhiệm vụ bí mật đã hết hạn thực hiện.")
        }
        if (submission.status == "EXPIRED") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Nhiệm vụ bí mật đã hết hạn thực hiện.")
        }
    }

    private fun toMissionDto(
        mission: SecretMissionEntity,
        allHints: List<SecretMissionHintEntity>,
        submission: MissionSubmissionEntity?
    ): SecretMissionDto {
        val unlockedCount = (submission?.unlockedHintsCount ?: 0).coerceIn(0, allHints.size)
        val rawStatus = submission?.status ?: "AVAILABLE"
        val effectiveDbStatus = if (
            mission.deadlineAt.isBefore(Instant.now()) &&
            rawStatus !in setOf("APPROVED", "PENDING")
        ) "EXPIRED" else rawStatus

        return SecretMissionDto(
            id = mission.id,
            legacyCode = mission.legacyCode,
            eventId = mission.eventId,
            title = mission.title,
            description = mission.description,
            hints = allHints.take(unlockedCount).map { it.hintText },
            unlockedHintsCount = unlockedCount,
            totalHintsCount = allHints.size,
            targetAction = mission.targetAction,
            difficulty = mission.difficulty,
            rewardPoints = mission.rewardPoints,
            badgeName = mission.badgeName,
            badgeIcon = mission.badgeIcon,
            assignmentStatus = mapDbStatusToDto(effectiveDbStatus),
            expiresAtMillis = mission.deadlineAt.toEpochMilli(),
            evidenceSubmitted = submission?.evidenceText,
            evidenceFileUrl = submission?.evidenceFileUrl,
            rejectionReason = submission?.rejectReason,
            isClaimed = submission?.rewardClaimed ?: false
        )
    }

    private fun mapDbStatusToDto(dbStatus: String): String = when (dbStatus) {
        "PENDING" -> "PENDING_VERIFICATION"
        "APPROVED" -> "COMPLETED"
        else -> dbStatus
    }
}
