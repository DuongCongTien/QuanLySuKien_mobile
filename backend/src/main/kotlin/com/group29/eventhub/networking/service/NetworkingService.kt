package com.group29.eventhub.networking.service

import com.group29.eventhub.auth.entity.PrivacySettingEntity
import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserInterestEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.PrivacySettingRepository
import com.group29.eventhub.auth.repository.UserInterestRepository
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.chat.repository.UserBlockRepository
import com.group29.eventhub.chat.service.ChatService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.common.util.VietnameseTextNormalizer
import com.group29.eventhub.event.repository.EventRepository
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
class NetworkingService @org.springframework.beans.factory.annotation.Autowired constructor(
    private val matchScoreRepository: MatchScoreRepository,
    private val invitationRepository: ConnectionInvitationRepository,
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userInterestRepository: UserInterestRepository,
    private val privacySettingRepository: PrivacySettingRepository,
    private val eventService: EventService,
    private val notificationService: NotificationService,
    private val eventRepository: EventRepository? = null,
    private val chatService: ChatService? = null,
    private val blockRepository: UserBlockRepository? = null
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

    /**
     * Khám phá & tìm kiếm người dùng toàn hệ thống:
     * - Gợi ý theo sở thích trong phần Cài đặt hồ sơ (tính điểm realtime từ dbo.user_interests)
     * - Hỗ trợ tìm kiếm theo Tên (không dấu), Gmail/Email hoặc từ khóa Sở thích
     */
    @Transactional(readOnly = true)
    fun discoverPeople(
        userId: UUID,
        query: String?,
        interestFilter: String?,
        eventIdOrCode: String?
    ): List<NetworkingMatchDto> {
        chatService?.markUserActive(userId)
        val defaultEventId = resolveDefaultEventId(eventIdOrCode)
        val candidates = userRepository.findAllByDeletedAtIsNullAndStatus("ACTIVE")
            .filter { it.id != userId }
        if (candidates.isEmpty()) return emptyList()

        val blockedByMe = blockRepository?.findAllByIdBlockerId(userId)?.map { it.id.blockedId }?.toSet().orEmpty()
        val blockedMe = blockRepository?.findAllByIdBlockedId(userId)?.map { it.id.blockerId }?.toSet().orEmpty()

        val candidateIds = candidates.map { it.id }
        val allIds = (candidateIds + userId).distinct()
        val profilesById = userProfileRepository.findAllById(candidateIds).associateBy { it.userId }
        val privacyById = privacySettingRepository.findAllById(candidateIds).associateBy { it.userId }
        val interestsByUser = userInterestRepository.findAllByUserIdIn(allIds).groupBy { it.userId }
        val allMyInvitations = invitationRepository.findAllForUser(userId)

        val selfInterests = interestsByUser[userId].orEmpty()
            .map { it.interestName.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val cleanQuery = query?.trim().orEmpty()
        val normQuery = if (cleanQuery.isNotBlank()) VietnameseTextNormalizer.normalizeForSearch(cleanQuery) else ""
        val isEmailSearch = cleanQuery.contains("@")
        val cleanInterest = interestFilter?.trim().orEmpty()
        val normInterest = if (cleanInterest.isNotBlank() && !cleanInterest.equals("Tất cả", ignoreCase = true)) {
            VietnameseTextNormalizer.normalizeForSearch(cleanInterest)
        } else ""

        return candidates.mapNotNull { target ->
            if (target.id in blockedMe) return@mapNotNull null

            val privacy = privacyById[target.id]
            val inv = pickBestInvitation(allMyInvitations, userId, target.id)
            val connStatus = ConnectionStatusDto.fromDbStatus(inv?.status)

            // Nếu đã tắt tìm kiếm và chưa kết nối, chỉ ẩn khi không tìm đúng email chính xác
            if (privacy != null && (!privacy.isProfileSearchable || !privacy.allowSmartMatch) && connStatus != ConnectionStatusDto.ACCEPTED) {
                val exactEmailMatch = isEmailSearch && target.email.equals(cleanQuery, ignoreCase = true)
                if (!exactEmailMatch) return@mapNotNull null
            }

            val profile = profilesById[target.id]
            val targetInterests = interestsByUser[target.id].orEmpty()
            val targetInterestNames = targetInterests.map { it.interestName.trim() }.filter { it.isNotBlank() }.distinct()

            // Lọc theo sở thích cụ thể nếu người dùng chọn chip lọc
            if (normInterest.isNotBlank()) {
                val hasInterest = targetInterestNames.any { interestMatches(it, normInterest) }
                if (!hasInterest) return@mapNotNull null
            }

            // Lọc theo từ khóa tìm kiếm (Tên không dấu / Gmail / Sở thích / Chức danh)
            if (normQuery.isNotBlank()) {
                val normName = VietnameseTextNormalizer.normalizeForSearch(profile?.fullName ?: "")
                val normEmail = target.email.lowercase()
                val normTitle = VietnameseTextNormalizer.normalizeForSearch("${profile?.jobTitle ?: ""} ${profile?.company ?: ""}")
                val matchesName = normName.contains(normQuery)
                val matchesEmail = normEmail.contains(cleanQuery.lowercase())
                val matchesInterest = targetInterestNames.any { interestMatches(it, normQuery) }
                val matchesTitle = normTitle.contains(normQuery)
                if (!matchesName && !matchesEmail && !matchesInterest && !matchesTitle) {
                    return@mapNotNull null
                }
            }

            // Tính điểm tương đồng dựa trên sở thích trong hồ sơ
            val overlap = targetInterestNames.filter { candInt ->
                selfInterests.any { selfInt -> interestMatches(candInt, VietnameseTextNormalizer.normalizeForSearch(selfInt)) }
            }
            val score = when {
                isEmailSearch && target.email.equals(cleanQuery, ignoreCase = true) -> 99
                overlap.isNotEmpty() -> (68 + overlap.size * 10).coerceIn(70, 98)
                normQuery.isNotBlank() -> 75
                else -> 62
            }
            val reason = when {
                isEmailSearch && target.email.contains(cleanQuery, ignoreCase = true) ->
                    "Khớp tài khoản Gmail/Email: ${target.email}"
                overlap.isNotEmpty() ->
                    "Cùng ${overlap.size} sở thích: ${overlap.take(3).joinToString(", ")}"
                targetInterestNames.isNotEmpty() ->
                    "Quan tâm: ${targetInterestNames.take(3).joinToString(", ")}"
                else ->
                    "Thành viên đang hoạt động trên Smart Event Hub"
            }

            val effectiveStatus = if (target.id in blockedByMe) ConnectionStatusDto.BLOCKED else connStatus
            val dto = buildMatchDto(
                eventId = inv?.eventId ?: defaultEventId,
                currentUserId = userId,
                targetUser = target,
                profile = profile,
                interests = targetInterests,
                privacy = privacy,
                score = score,
                reason = reason,
                invitation = inv,
                revealEmail = effectiveStatus == ConnectionStatusDto.ACCEPTED || isEmailSearch || privacy?.isProfileSearchable != false
            )
            if (effectiveStatus == ConnectionStatusDto.BLOCKED) dto.copy(connectionStatus = ConnectionStatusDto.BLOCKED) else dto
        }.sortedWith(
            compareByDescending<NetworkingMatchDto> { it.connectionStatus == ConnectionStatusDto.ACCEPTED }
                .thenByDescending { it.matchScore }
                .thenBy { it.user.name }
        )
    }

    @Transactional(readOnly = true)
    fun getAcceptedConnections(userId: UUID): List<NetworkingMatchDto> {
        chatService?.markUserActive(userId)
        val allInv = invitationRepository.findAllForUser(userId).filter { it.status == "ACCEPTED" }
        if (allInv.isEmpty()) return emptyList()

        val peerInvMap = linkedMapOf<UUID, ConnectionInvitationEntity>()
        allInv.forEach { inv ->
            val peerId = if (inv.senderId == userId) inv.receiverId else inv.senderId
            peerInvMap.putIfAbsent(peerId, inv)
        }
        val peerIds = peerInvMap.keys.toList()
        val usersById = userRepository.findAllById(peerIds).associateBy { it.id }
        val profilesById = userProfileRepository.findAllById(peerIds).associateBy { it.userId }
        val privacyById = privacySettingRepository.findAllById(peerIds).associateBy { it.userId }
        val interestsByUser = userInterestRepository.findAllByUserIdIn(peerIds).groupBy { it.userId }
        val blockedByMe = blockRepository?.findAllByIdBlockerId(userId)?.map { it.id.blockedId }?.toSet().orEmpty()

        return peerIds.mapNotNull { peerId ->
            val target = usersById[peerId] ?: return@mapNotNull null
            val inv = peerInvMap[peerId]!!
            val dto = buildMatchDto(
                eventId = inv.eventId,
                currentUserId = userId,
                targetUser = target,
                profile = profilesById[peerId],
                interests = interestsByUser[peerId].orEmpty(),
                privacy = privacyById[peerId],
                score = 95,
                reason = "Đã kết nối • Sẵn sàng nhắn tin",
                invitation = inv,
                revealEmail = true
            )
            if (peerId in blockedByMe) dto.copy(connectionStatus = ConnectionStatusDto.BLOCKED) else dto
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
        val resolvedEventId = resolveDefaultEventId(request.eventId)
        val target = resolveUser(request.targetUserId)
        if (target.id == senderId) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể gửi lời mời kết nối cho chính mình.")
        }

        val targetPrivacy = privacySettingRepository.findById(target.id).orElse(null)
        if (targetPrivacy != null && !targetPrivacy.allowSmartMatch) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Người dùng này đã tắt tính năng kết nối Smart Match.")
        }

        val existing = invitationRepository.findBetweenUsersInEvent(resolvedEventId, senderId, target.id)
            ?: pickBestInvitation(invitationRepository.findAllForUser(senderId), senderId, target.id)
        val saved = if (existing != null) {
            when {
                existing.status == "ACCEPTED" ->
                    throw BusinessException(ErrorCode.BAD_REQUEST, "Hai bạn đã kết nối với nhau.")
                existing.senderId == target.id && existing.status == "PENDING" -> {
                    existing.status = "ACCEPTED"
                    existing.respondedAt = Instant.now()
                    val acceptedInv = invitationRepository.save(existing)
                    chatService?.ensureDirectRoom(senderId, target.id)
                    acceptedInv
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
                    eventId = resolvedEventId,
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
                "Bạn và $senderName đã kết nối. Hãy bắt đầu trò chuyện ngay!"
            } else {
                "$senderName vừa gửi lời mời kết nối đến bạn."
            },
            targetId = senderId.toString()
        )

        val score = matchScoreRepository.findByEventIdAndUserIdAndTargetUserId(saved.eventId, senderId, target.id)
        return buildMatchDto(
            eventId = saved.eventId,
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
        if (accepted) {
            chatService?.ensureDirectRoom(invitation.senderId, invitation.receiverId)
        }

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
        invitation: ConnectionInvitationEntity?,
        revealEmail: Boolean = false
    ): NetworkingMatchDto {
        val connStatus = ConnectionStatusDto.fromDbStatus(invitation?.status)
        val direction = when {
            invitation == null -> "NONE"
            invitation.senderId == currentUserId -> "SENT"
            else -> "RECEIVED"
        }
        val showEmail = revealEmail || (privacy?.showEmailToConnections == true && connStatus == ConnectionStatusDto.ACCEPTED)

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

    private fun resolveDefaultEventId(eventIdOrCode: String?): UUID {
        if (!eventIdOrCode.isNullOrBlank()) {
            runCatching { return eventService.resolveEventEntity(eventIdOrCode).id }
        }
        runCatching { return eventService.resolveEventEntity("event_2").id }
        val first = eventRepository?.findAllByStatusNotAndDeletedAtIsNullOrderByStartTimeAscIdAsc("DRAFT")?.firstOrNull()
        return first?.id ?: UUID.fromString("22222222-2222-7222-8222-000000000002")
    }

    private fun pickBestInvitation(
        allInvitations: List<ConnectionInvitationEntity>,
        userA: UUID,
        userB: UUID
    ): ConnectionInvitationEntity? {
        val pair = allInvitations.filter {
            (it.senderId == userA && it.receiverId == userB) ||
                (it.senderId == userB && it.receiverId == userA)
        }
        return pair.firstOrNull { it.status == "ACCEPTED" }
            ?: pair.firstOrNull { it.status == "PENDING" }
            ?: pair.firstOrNull()
    }

    private fun interestMatches(candidateInterest: String, normFilter: String): Boolean {
        val normCand = VietnameseTextNormalizer.normalizeForSearch(candidateInterest)
        if (normCand == normFilter || normCand.contains(normFilter) || normFilter.contains(normCand)) {
            return true
        }
        // So khớp từ khóa cốt lõi (VD: "Trí tuệ nhân tạo (AI)" <-> "AI/ML")
        val tokensA = normCand.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }.toSet()
        val tokensB = normFilter.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }.toSet()
        return tokensA.intersect(tokensB).isNotEmpty()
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
