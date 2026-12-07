package com.group29.eventhub.networking.service

import com.group29.eventhub.auth.entity.PrivacySettingEntity
import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserInterestEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.PrivacySettingRepository
import com.group29.eventhub.auth.repository.UserInterestRepository
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.networking.dto.*
import com.group29.eventhub.networking.entity.ConnectionInvitationEntity
import com.group29.eventhub.networking.entity.MatchScoreEntity
import com.group29.eventhub.networking.repository.ConnectionInvitationRepository
import com.group29.eventhub.networking.repository.MatchScoreRepository
import com.group29.eventhub.notification.service.NotificationService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class NetworkingService(
    private val matchScoreRepository: MatchScoreRepository,
    private val invitationRepository: ConnectionInvitationRepository,
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userInterestRepository: UserInterestRepository,
    private val privacySettingRepository: PrivacySettingRepository,
    private val eventService: EventService,
    private val notificationService: NotificationService
) {

    @Transactional
    fun getSuggestedMatches(eventIdOrCode: String, userId: UUID): List<NetworkingMatchDto> {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val selfPrivacy = privacySettingRepository.findById(userId).orElse(null)
        if (selfPrivacy != null && !selfPrivacy.allowSmartMatch) {
            return emptyList()
        }

        val existingScores = matchScoreRepository.findAllByEventIdAndUserIdOrderByScorePercentDesc(event.id, userId)
        val scoreMap = if (existingScores.isNotEmpty()) {
            existingScores.associateBy { it.targetUserId }
        } else {
            computeAndPersistMatches(event.id, userId).associateBy { it.targetUserId }
        }

        if (scoreMap.isEmpty()) return emptyList()
        val targetIds = scoreMap.keys.toList()
        val usersById = userRepository.findAllById(targetIds).associateBy { it.id }
        val profilesById = userProfileRepository.findAllById(targetIds).associateBy { it.userId }
        val privacyById = privacySettingRepository.findAllById(targetIds).associateBy { it.userId }
        val interestsByUser = userInterestRepository.findAllByUserIdIn(targetIds).groupBy { it.userId }
        val invitations = invitationRepository.findAllInEventForUser(event.id, userId)

        return scoreMap.values
            .sortedByDescending { it.scorePercent }
            .mapNotNull { score ->
                val targetUser = usersById[score.targetUserId] ?: return@mapNotNull null
                val privacy = privacyById[targetUser.id]
                if (privacy != null && (!privacy.allowSmartMatch || !privacy.isProfileSearchable)) {
                    return@mapNotNull null
                }
                val inv = invitations.firstOrNull {
                    (it.senderId == userId && it.receiverId == targetUser.id) ||
                        (it.senderId == targetUser.id && it.receiverId == userId)
                }
                buildMatchDto(
                    eventId = event.id,
                    currentUserId = userId,
                    targetUser = targetUser,
                    profile = profilesById[targetUser.id],
                    interests = interestsByUser[targetUser.id].orEmpty(),
                    privacy = privacy,
                    score = score.scorePercent,
                    reason = score.reason,
                    invitation = inv
                )
            }
    }

    @Transactional(readOnly = true)
    fun getPendingInvitations(userId: UUID, eventIdOrCode: String?): List<NetworkingMatchDto> {
        val eventFilterId = eventIdOrCode?.takeIf { it.isNotBlank() }?.let { eventService.resolveEventEntity(it).id }
        val pending = invitationRepository.findAllByReceiverIdAndStatusOrderByCreatedAtDesc(userId, "PENDING")
            .filter { eventFilterId == null || it.eventId == eventFilterId }
        if (pending.isEmpty()) return emptyList()

        val senderIds = pending.map { it.senderId }.distinct()
        val usersById = userRepository.findAllById(senderIds).associateBy { it.id }
        val profilesById = userProfileRepository.findAllById(senderIds).associateBy { it.userId }
        val privacyById = privacySettingRepository.findAllById(senderIds).associateBy { it.userId }
        val interestsByUser = userInterestRepository.findAllByUserIdIn(senderIds).groupBy { it.userId }

        return pending.mapNotNull { inv ->
            val sender = usersById[inv.senderId] ?: return@mapNotNull null
            val cachedScore = matchScoreRepository.findByEventIdAndUserIdAndTargetUserId(inv.eventId, userId, sender.id)
                ?: matchScoreRepository.findByEventIdAndUserIdAndTargetUserId(inv.eventId, sender.id, userId)

            buildMatchDto(
                eventId = inv.eventId,
                currentUserId = userId,
                targetUser = sender,
                profile = profilesById[sender.id],
                interests = interestsByUser[sender.id].orEmpty(),
                privacy = privacyById[sender.id],
                score = cachedScore?.scorePercent ?: 85,
                reason = cachedScore?.reason ?: "Quan tâm cùng chủ đề sự kiện",
                invitation = inv
            )
        }
    }

    @Transactional
    fun sendInvitation(senderId: UUID, request: SendConnectionInvitationRequest): NetworkingMatchDto {
        val event = eventService.resolveEventEntity(request.eventId)
        val target = resolveUser(request.targetUserId)
        if (target.id == senderId) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể gửi lời mời kết nối cho chính mình.")
        }

        val targetPrivacy = privacySettingRepository.findById(target.id).orElse(null)
        if (targetPrivacy != null && !targetPrivacy.allowSmartMatch) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Người dùng này đã tắt tính năng kết nối Smart Match.")
        }

        val existing = invitationRepository.findBetweenUsersInEvent(event.id, senderId, target.id)
        val saved = if (existing != null) {
            when {
                existing.status == "ACCEPTED" ->
                    throw BusinessException(ErrorCode.BAD_REQUEST, "Hai bạn đã kết nối trong sự kiện này.")
                existing.senderId == target.id && existing.status == "PENDING" -> {
                    existing.status = "ACCEPTED"
                    existing.respondedAt = Instant.now()
                    invitationRepository.save(existing)
                }
                else -> {
                    existing.senderId = senderId
                    existing.receiverId = target.id
                    existing.status = "PENDING"
                    existing.respondedAt = null
                    invitationRepository.save(existing)
                }
            }
        } else {
            invitationRepository.save(
                ConnectionInvitationEntity(
                    id = UuidV7Generator.next(),
                    eventId = event.id,
                    senderId = senderId,
                    receiverId = target.id,
                    status = "PENDING"
                )
            )
        }

        val senderName = userProfileRepository.findById(senderId).map { it.fullName }.orElse("Một thành viên")
        notificationService.createAndPush(
            userId = target.id,
            type = "NETWORKING",
            title = if (saved.status == "ACCEPTED") "Kết nối thành công!" else "Lời mời kết nối mới",
            summary = if (saved.status == "ACCEPTED") {
                "Bạn và $senderName đã kết nối trên Smart Event Match."
            } else {
                "$senderName vừa gửi lời mời kết nối đến bạn."
            },
            targetId = senderId.toString()
        )

        val score = matchScoreRepository.findByEventIdAndUserIdAndTargetUserId(event.id, senderId, target.id)
        return buildMatchDto(
            eventId = event.id,
            currentUserId = senderId,
            targetUser = target,
            profile = userProfileRepository.findById(target.id).orElse(null),
            interests = userInterestRepository.findAllByUserId(target.id),
            privacy = targetPrivacy,
            score = score?.scorePercent ?: 85,
            reason = score?.reason ?: "Gợi ý kết nối Smart Match",
            invitation = saved
        )
    }

    @Transactional
    fun respondToInvitationById(userId: UUID, invitationId: UUID, accepted: Boolean): NetworkingMatchDto {
        val invitation = invitationRepository.findById(invitationId).orElse(null)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lời mời kết nối.")
        if (invitation.receiverId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn không phải người nhận lời mời này.")
        }
        return applyInvitationResponse(userId, invitation, accepted)
    }

    @Transactional
    fun respondToInvitationByUser(
        userId: UUID,
        targetUserIdOrCode: String,
        accepted: Boolean,
        eventIdOrCode: String?
    ): NetworkingMatchDto {
        val target = resolveUser(targetUserIdOrCode)
        val eventId = eventIdOrCode?.takeIf { it.isNotBlank() }?.let { eventService.resolveEventEntity(it).id }
        val candidates = invitationRepository.findAllBySenderIdAndReceiverIdOrderByCreatedAtDesc(target.id, userId)
            .filter { eventId == null || it.eventId == eventId }

        val invitation = candidates.firstOrNull { it.status == "PENDING" } ?: candidates.firstOrNull()
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lời mời kết nối đang chờ.")
        return applyInvitationResponse(userId, invitation, accepted)
    }

    private fun applyInvitationResponse(
        userId: UUID,
        invitation: ConnectionInvitationEntity,
        accepted: Boolean
    ): NetworkingMatchDto {
        invitation.status = if (accepted) "ACCEPTED" else "DECLINED"
        invitation.respondedAt = Instant.now()
        val saved = invitationRepository.save(invitation)

        val responderName = userProfileRepository.findById(userId).map { it.fullName }.orElse("Thành viên")
        notificationService.createAndPush(
            userId = invitation.senderId,
            type = "NETWORKING",
            title = if (accepted) "Lời mời kết nối đã được chấp nhận" else "Phản hồi lời mời kết nối",
            summary = if (accepted) {
                "$responderName đã chấp nhận lời mời kết nối của bạn."
            } else {
                "$responderName đã từ chối lời mời kết nối lúc này."
            },
            targetId = userId.toString()
        )

        val sender = userRepository.findById(invitation.senderId)
            .orElseThrow { BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người gửi.") }
        val score = matchScoreRepository.findByEventIdAndUserIdAndTargetUserId(invitation.eventId, userId, sender.id)

        return buildMatchDto(
            eventId = invitation.eventId,
            currentUserId = userId,
            targetUser = sender,
            profile = userProfileRepository.findById(sender.id).orElse(null),
            interests = userInterestRepository.findAllByUserId(sender.id),
            privacy = privacySettingRepository.findById(sender.id).orElse(null),
            score = score?.scorePercent ?: 85,
            reason = score?.reason ?: "Gợi ý kết nối Smart Match",
            invitation = saved
        )
    }

    private fun computeAndPersistMatches(eventId: UUID, userId: UUID): List<MatchScoreEntity> {
        val candidates = userRepository.findAllByDeletedAtIsNullAndStatus("ACTIVE")
            .filter { it.id != userId && it.role == "ATTENDEE" }
        if (candidates.isEmpty()) return emptyList()

        val allIds = (candidates.map { it.id } + userId).distinct()
        val interestsMap = userInterestRepository.findAllByUserIdIn(allIds).groupBy { it.userId }
        val privacyMap = privacySettingRepository.findAllById(allIds).associateBy { it.userId }
        val selfInterests = interestsMap[userId].orEmpty().map { it.interestName.lowercase() }.toSet()

        val computed = candidates.mapNotNull { candidate ->
            val p = privacyMap[candidate.id]
            if (p != null && (!p.allowSmartMatch || !p.isProfileSearchable)) return@mapNotNull null

            val candidateInterests = interestsMap[candidate.id].orEmpty().map { it.interestName }.distinct()
            val overlap = candidateInterests.filter { selfInterests.contains(it.lowercase()) }
            val score = (62 + overlap.size * 10).coerceIn(55, 98)
            val reason = if (overlap.isNotEmpty()) {
                "Trùng ${overlap.size} chủ đề quan tâm (${overlap.take(3).joinToString(", ")})"
            } else {
                "Cùng tham gia sự kiện và mở rộng mạng lưới chuyên môn"
            }

            MatchScoreEntity(
                id = UuidV7Generator.next(),
                eventId = eventId,
                userId = userId,
                targetUserId = candidate.id,
                scorePercent = score,
                reason = reason
            )
        }
        return if (computed.isEmpty()) emptyList() else matchScoreRepository.saveAll(computed)
    }

    private fun buildMatchDto(
        eventId: UUID,
        currentUserId: UUID,
        targetUser: UserEntity,
        profile: UserProfileEntity?,
        interests: List<UserInterestEntity>,
        privacy: PrivacySettingEntity?,
        score: Int,
        reason: String,
        invitation: ConnectionInvitationEntity?
    ): NetworkingMatchDto {
        val connStatus = ConnectionStatusDto.fromDbStatus(invitation?.status)
        val direction = when {
            invitation == null -> "NONE"
            invitation.senderId == currentUserId -> "SENT"
            else -> "RECEIVED"
        }
        val showEmail = privacy?.showEmailToConnections == true && connStatus == ConnectionStatusDto.ACCEPTED

        return NetworkingMatchDto(
            user = MatchedUserDto(
                id = targetUser.id,
                legacyCode = targetUser.legacyCode,
                name = profile?.fullName ?: targetUser.email,
                email = if (showEmail) targetUser.email else null,
                title = profile?.jobTitle ?: "Thành viên",
                company = profile?.company ?: "",
                bio = profile?.bio ?: "",
                avatarUrl = profile?.avatarUrl,
                interests = interests.filter { it.interestType == "INTEREST" }.map { it.interestName },
                goals = interests.filter { it.interestType == "GOAL" }.map { it.interestName },
                skills = interests.filter { it.interestType == "SKILL" }.map { it.interestName },
                eventId = eventId
            ),
            matchScore = score,
            matchReason = reason,
            connectionStatus = connStatus,
            invitationId = invitation?.id,
            direction = direction
        )
    }

    private fun resolveUser(userIdOrCode: String): UserEntity {
        val uuid = runCatching { UUID.fromString(userIdOrCode) }.getOrNull()
        val user = if (uuid != null) {
            userRepository.findById(uuid).orElse(null)?.takeIf { it.deletedAt == null }
        } else {
            userRepository.findByLegacyCodeAndDeletedAtIsNull(userIdOrCode)
        }
        return user ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người dùng mục tiêu.")
    }
}
