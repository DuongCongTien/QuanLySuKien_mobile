package com.group29.eventhub.chat.service

import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.chat.dto.*
import com.group29.eventhub.chat.entity.*
import com.group29.eventhub.chat.repository.*
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.common.util.VietnameseTextNormalizer
import com.group29.eventhub.networking.repository.ConnectionInvitationRepository
import com.group29.eventhub.notification.service.NotificationService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@Service
class ChatService(
    private val roomRepository: ChatRoomRepository,
    private val memberRepository: ChatRoomMemberRepository,
    private val messageRepository: ChatMessageRepository,
    private val reactionRepository: ChatMessageReactionRepository,
    private val blockRepository: UserBlockRepository,
    private val invitationRepository: ConnectionInvitationRepository,
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val notificationService: NotificationService
) {
    // Theo dõi trạng thái Online (Presence tương tự MultiChat Heartbeat)
    private val lastActiveAt = ConcurrentHashMap<UUID, Instant>()

    fun markUserActive(userId: UUID) {
        lastActiveAt[userId] = Instant.now()
    }

    fun isUserOnline(userId: UUID): Boolean {
        val seen = lastActiveAt[userId] ?: return false
        return seen.isAfter(Instant.now().minusSeconds(300))
    }

    fun buildDirectPairKey(userA: UUID, userB: UUID): String {
        val a = userA.toString().lowercase()
        val b = userB.toString().lowercase()
        return if (a <= b) "${a}_${b}" else "${b}_${a}"
    }

    private fun generateHexRoomCode(roomId: UUID): String {
        return "#" + roomId.toString().replace("-", "").takeLast(6).uppercase()
    }

    @Transactional
    fun ensureDirectRoom(userA: UUID, userB: UUID): ChatRoomEntity {
        val pairKey = buildDirectPairKey(userA, userB)
        val existing = roomRepository.findByDirectPairKey(pairKey)
        if (existing != null) return existing

        val now = Instant.now()
        val room = roomRepository.save(
            ChatRoomEntity(
                id = UuidV7Generator.next(),
                roomType = "DIRECT",
                name = null,
                directPairKey = pairKey,
                createdBy = userA,
                lastMessagePreview = "Hai bạn đã kết nối. Hãy gửi lời chào!",
                lastMessageAt = now,
                createdAt = now,
                updatedAt = now
            )
        )
        memberRepository.saveAll(
            listOf(
                ChatRoomMemberEntity(ChatRoomMemberId(room.id, userA), role = "OWNER", lastReadAt = now, joinedAt = now),
                ChatRoomMemberEntity(ChatRoomMemberId(room.id, userB), role = "MEMBER", lastReadAt = now, joinedAt = now)
            )
        )
        return room
    }

    @Transactional(readOnly = true)
    fun listRooms(userId: UUID): List<ChatRoomSummaryDto> {
        markUserActive(userId)
        val rooms = roomRepository.findAllForUserOrderByRecent(userId)
        if (rooms.isEmpty()) return emptyList()

        val roomIds = rooms.map { it.id }
        val allMembers = memberRepository.findAllByIdRoomIdIn(roomIds).groupBy { it.id.roomId }
        val allUserIds = allMembers.values.flatten().map { it.id.userId }.distinct()
        val usersMap = userRepository.findAllById(allUserIds).associateBy { it.id }
        val profilesMap = userProfileRepository.findAllById(allUserIds).associateBy { it.userId }
        val myBlockedIds = blockRepository.findAllByIdBlockerId(userId).map { it.id.blockedId }.toSet()

        return rooms.map { room ->
            val members = allMembers[room.id].orEmpty()
            val myMember = members.firstOrNull { it.id.userId == userId }
            val effectiveSince = listOfNotNull(myMember?.lastReadAt, myMember?.clearedBeforeAt).maxOrNull()
            val unread = messageRepository.countUnread(room.id, userId, effectiveSince).toInt()
            buildRoomSummary(room, userId, members, usersMap, profilesMap, myBlockedIds, unread, includePinned = false)
        }.sortedWith(
            compareByDescending<ChatRoomSummaryDto> { it.isPinned }
                .thenByDescending { it.lastMessageAtMillis }
        )
    }

    @Transactional
    fun openDirectChat(userId: UUID, targetUserIdOrCode: String): ChatRoomSummaryDto {
        markUserActive(userId)
        val target = resolveUser(targetUserIdOrCode)
        if (target.id == userId) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể tự nhắn tin cho chính mình.")
        }
        if (!invitationRepository.areUsersConnected(userId, target.id)) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Hai bạn cần kết nối (chấp nhận lời mời) trước khi nhắn tin.")
        }
        if (blockRepository.existsByIdBlockerIdAndIdBlockedId(target.id, userId)) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn hiện không thể nhắn tin cho người dùng này.")
        }
        val room = ensureDirectRoom(userId, target.id)
        return getRoomDetail(userId, room.id)
    }

    @Transactional
    fun createGroupChat(creatorId: UUID, request: CreateGroupChatRequest): ChatRoomSummaryDto {
        markUserActive(creatorId)
        val groupName = request.name.trim()
        if (groupName.length < 2) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Tên nhóm cần tối thiểu 2 ký tự.")
        }

        val targetIds = request.memberIds.map { resolveUser(it).id }
            .filter { it != creatorId }
            .distinct()
        if (targetIds.isEmpty()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Vui lòng chọn ít nhất 1 người đã kết nối để tạo nhóm.")
        }

        val notConnected = targetIds.filterNot { invitationRepository.areUsersConnected(creatorId, it) }
        if (notConnected.isNotEmpty()) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Chỉ có thể thêm những người đã kết nối với bạn vào nhóm chat.")
        }

        val now = Instant.now()
        val roomId = UuidV7Generator.next()
        val roomCode = generateHexRoomCode(roomId)
        val creatorName = userProfileRepository.findById(creatorId).map { it.fullName }.orElse("Thành viên")
        val room = roomRepository.save(
            ChatRoomEntity(
                id = roomId,
                roomType = "GROUP",
                roomCode = roomCode,
                name = groupName.take(200),
                directPairKey = null,
                createdBy = creatorId,
                lastMessagePreview = "$creatorName đã tạo nhóm \"$groupName\" ($roomCode)",
                lastMessageAt = now,
                createdAt = now,
                updatedAt = now
            )
        )

        val memberEntities = mutableListOf(
            ChatRoomMemberEntity(ChatRoomMemberId(room.id, creatorId), role = "OWNER", lastReadAt = now, joinedAt = now)
        )
        targetIds.forEach { uid ->
            memberEntities.add(ChatRoomMemberEntity(ChatRoomMemberId(room.id, uid), role = "MEMBER", lastReadAt = null, joinedAt = now))
        }
        memberRepository.saveAll(memberEntities)

        messageRepository.save(
            ChatMessageEntity(
                id = UuidV7Generator.next(),
                roomId = room.id,
                senderId = creatorId,
                messageType = "SYSTEM",
                content = "$creatorName đã tạo nhóm \"$groupName\" ($roomCode) với ${memberEntities.size} thành viên.",
                createdAt = now
            )
        )

        targetIds.forEach { uid ->
            notificationService.createAndPush(
                userId = uid,
                type = "NETWORKING",
                title = "Bạn được thêm vào nhóm $groupName",
                summary = "$creatorName vừa tạo nhóm trò chuyện và mời bạn tham gia.",
                targetId = room.id.toString()
            )
        }

        return getRoomDetail(creatorId, room.id)
    }

    @Transactional
    fun inviteMembers(userId: UUID, roomId: UUID, request: InviteGroupMembersRequest): ChatRoomSummaryDto {
        markUserActive(userId)
        val room = requireMemberRoom(userId, roomId)
        if (room.roomType != "GROUP") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Chỉ có thể mời thêm thành viên vào nhóm chat.")
        }

        val inviterName = userProfileRepository.findById(userId).map { it.fullName }.orElse("Thành viên")
        val existingMemberIds = memberRepository.findAllByIdRoomIdOrderByJoinedAtAsc(roomId).map { it.id.userId }.toSet()
        val toAdd = request.memberIds.map { resolveUser(it).id }
            .distinct()
            .filter { it !in existingMemberIds }

        if (toAdd.isEmpty()) return getRoomDetail(userId, roomId)

        val now = Instant.now()
        val addedNames = mutableListOf<String>()
        toAdd.forEach { uid ->
            if (!invitationRepository.areUsersConnected(userId, uid)) {
                throw BusinessException(ErrorCode.PERMISSION_DENIED, "Chỉ có thể mời những người bạn đã kết nối vào nhóm.")
            }
            memberRepository.save(ChatRoomMemberEntity(ChatRoomMemberId(roomId, uid), role = "MEMBER", lastReadAt = null, joinedAt = now))
            val name = userProfileRepository.findById(uid).map { it.fullName }.orElse("Thành viên")
            addedNames.add(name)
            notificationService.createAndPush(
                userId = uid,
                type = "NETWORKING",
                title = "Lời mời vào nhóm ${room.name ?: "Nhóm chat"}",
                summary = "$inviterName đã thêm bạn vào nhóm trò chuyện.",
                targetId = roomId.toString()
            )
        }

        val sysText = "$inviterName đã thêm ${addedNames.joinToString(", ")} vào nhóm."
        messageRepository.save(
            ChatMessageEntity(
                id = UuidV7Generator.next(),
                roomId = roomId,
                senderId = userId,
                messageType = "SYSTEM",
                content = sysText,
                createdAt = now
            )
        )
        room.lastMessagePreview = sysText.take(280)
        room.lastMessageAt = now
        room.updatedAt = now
        roomRepository.save(room)

        return getRoomDetail(userId, roomId)
    }

    @Transactional
    fun leaveGroup(userId: UUID, roomId: UUID): Map<String, String> {
        markUserActive(userId)
        val room = requireMemberRoom(userId, roomId)
        if (room.roomType != "GROUP") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể rời khỏi đoạn chat 1-1.")
        }
        val userName = userProfileRepository.findById(userId).map { it.fullName }.orElse("Thành viên")
        memberRepository.deleteByIdRoomIdAndIdUserId(roomId, userId)
        val remaining = memberRepository.findAllByIdRoomIdOrderByJoinedAtAsc(roomId)
        if (remaining.isEmpty()) {
            roomRepository.delete(room)
        } else {
            val now = Instant.now()
            val sysText = "$userName đã rời khỏi nhóm."
            messageRepository.save(
                ChatMessageEntity(
                    id = UuidV7Generator.next(),
                    roomId = roomId,
                    senderId = userId,
                    messageType = "SYSTEM",
                    content = sysText,
                    createdAt = now
                )
            )
            room.lastMessagePreview = sysText
            room.lastMessageAt = now
            room.updatedAt = now
            roomRepository.save(room)
        }
        return mapOf("status" to "LEFT")
    }

    @Transactional
    fun updateRoomPreferences(userId: UUID, roomId: UUID, request: UpdateRoomPreferencesRequest): ChatRoomSummaryDto {
        markUserActive(userId)
        requireMemberRoom(userId, roomId)
        val member = memberRepository.findByIdRoomIdAndIdUserId(roomId, userId)
            ?: throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn không phải thành viên phòng này.")

        request.isPinned?.let { member.isPinned = it }
        request.isMuted?.let { member.isMuted = it }
        if (request.nickname != null) {
            member.nickname = request.nickname.trim().take(100).takeIf { it.isNotBlank() }
        }
        memberRepository.save(member)
        return getRoomDetail(userId, roomId)
    }

    @Transactional
    fun clearChatHistory(userId: UUID, roomId: UUID): Map<String, String> {
        markUserActive(userId)
        requireMemberRoom(userId, roomId)
        val member = memberRepository.findByIdRoomIdAndIdUserId(roomId, userId)
            ?: throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn không phải thành viên phòng này.")
        val now = Instant.now()
        member.clearedBeforeAt = now
        member.lastReadAt = now
        memberRepository.save(member)
        return mapOf("status" to "CLEARED")
    }

    @Transactional(readOnly = true)
    fun getRoomDetail(userId: UUID, roomId: UUID): ChatRoomSummaryDto {
        markUserActive(userId)
        val room = requireMemberRoom(userId, roomId)
        val members = memberRepository.findAllByIdRoomIdOrderByJoinedAtAsc(roomId)
        val userIds = members.map { it.id.userId }.distinct()
        val usersMap = userRepository.findAllById(userIds).associateBy { it.id }
        val profilesMap = userProfileRepository.findAllById(userIds).associateBy { it.userId }
        val myBlockedIds = blockRepository.findAllByIdBlockerId(userId).map { it.id.blockedId }.toSet()
        val myMember = members.firstOrNull { it.id.userId == userId }
        val effectiveSince = listOfNotNull(myMember?.lastReadAt, myMember?.clearedBeforeAt).maxOrNull()
        val unread = messageRepository.countUnread(roomId, userId, effectiveSince).toInt()
        return buildRoomSummary(room, userId, members, usersMap, profilesMap, myBlockedIds, unread, includePinned = true)
    }

    @Transactional(readOnly = true)
    fun getRoomMedia(userId: UUID, roomId: UUID): RoomMediaResponseDto {
        markUserActive(userId)
        requireMemberRoom(userId, roomId)
        val myMember = memberRepository.findByIdRoomIdAndIdUserId(roomId, userId)
        val clearedBefore = myMember?.clearedBeforeAt
        val now = Instant.now()

        val all = messageRepository.findAllByRoomIdOrderByCreatedAtAsc(roomId)
            .filter { clearedBefore == null || it.createdAt.isAfter(clearedBefore) }
            .filter { !it.isRecalled && (it.expiresAt == null || !now.isAfter(it.expiresAt)) }

        val senderIds = all.map { it.senderId }.distinct()
        val profilesMap = if (senderIds.isEmpty()) emptyMap() else userProfileRepository.findAllById(senderIds).associateBy { it.userId }

        val mediaList = all.filter { it.messageType in setOf("IMAGE", "VIDEO") && !it.mediaUrl.isNullOrBlank() }
            .reversed()
            .map { toMessageDto(it, userId, profilesMap, emptyMap(), emptyList(), emptyMap(), null, false) }

        val fileList = all.filter { it.messageType in setOf("FILE", "VOICE") && !it.mediaUrl.isNullOrBlank() }
            .reversed()
            .map { toMessageDto(it, userId, profilesMap, emptyMap(), emptyList(), emptyMap(), null, false) }

        return RoomMediaResponseDto(media = mediaList, files = fileList)
    }

    @Transactional
    fun getMessages(userId: UUID, roomId: UUID, query: String?): List<ChatMessageDto> {
        markUserActive(userId)
        requireMemberRoom(userId, roomId)
        val myMember = memberRepository.findByIdRoomIdAndIdUserId(roomId, userId)
        val clearedBefore = myMember?.clearedBeforeAt
        markRoomReadInternal(userId, roomId)

        val all = messageRepository.findAllByRoomIdOrderByCreatedAtAsc(roomId)
            .filter { clearedBefore == null || it.createdAt.isAfter(clearedBefore) }
        if (all.isEmpty()) return emptyList()

        val members = memberRepository.findAllByIdRoomIdOrderByJoinedAtAsc(roomId)
        val otherMembers = members.filter { it.id.userId != userId }
        val maxOtherRead = otherMembers.mapNotNull { it.lastReadAt }.maxOrNull()
        val anyOtherOnline = otherMembers.any { isUserOnline(it.id.userId) }

        val now = Instant.now()
        val normQuery = query?.takeIf { it.isNotBlank() }?.let { VietnameseTextNormalizer.normalizeForSearch(it) }
        val filtered = if (normQuery.isNullOrBlank()) {
            all
        } else {
            all.filter { msg ->
                val expired = msg.expiresAt != null && now.isAfter(msg.expiresAt)
                if (msg.isRecalled || expired) false
                else {
                    val normContent = VietnameseTextNormalizer.normalizeForSearch(msg.content)
                    val normFile = VietnameseTextNormalizer.normalizeForSearch(msg.fileName.orEmpty())
                    normContent.contains(normQuery) || normFile.contains(normQuery)
                }
            }
        }

        val msgById = all.associateBy { it.id }
        val sharedUserIds = filtered.mapNotNull { it.sharedUserId }.distinct()
        val allLookupUserIds = (filtered.map { it.senderId } + all.map { it.senderId } + sharedUserIds).distinct()
        val profilesMap = userProfileRepository.findAllById(allLookupUserIds).associateBy { it.userId }
        val usersMap = if (sharedUserIds.isEmpty()) emptyMap() else userRepository.findAllById(sharedUserIds).associateBy { it.id }
        val reactionsByMsg = reactionRepository.findAllByIdMessageIdIn(filtered.map { it.id }).groupBy { it.id.messageId }

        return filtered.map { msg ->
            toMessageDto(msg, userId, profilesMap, usersMap, reactionsByMsg[msg.id].orEmpty(), msgById, maxOtherRead, anyOtherOnline)
        }
    }

    @Transactional
    fun sendMessage(userId: UUID, roomId: UUID, request: SendChatMessageRequest): ChatMessageDto {
        markUserActive(userId)
        val room = requireMemberRoom(userId, roomId)
        val members = memberRepository.findAllByIdRoomIdOrderByJoinedAtAsc(roomId)

        if (room.roomType == "DIRECT") {
            val otherId = members.firstOrNull { it.id.userId != userId }?.id?.userId
            if (otherId != null) {
                if (blockRepository.existsByIdBlockerIdAndIdBlockedId(userId, otherId)) {
                    throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn đã chặn người dùng này. Hãy bỏ chặn để tiếp tục nhắn tin.")
                }
                if (blockRepository.existsByIdBlockerIdAndIdBlockedId(otherId, userId)) {
                    throw BusinessException(ErrorCode.PERMISSION_DENIED, "Không thể gửi tin nhắn cho người dùng này.")
                }
            }
        }

        val type = request.messageType.trim().uppercase().takeIf {
            it in setOf("TEXT", "STICKER", "IMAGE", "VIDEO", "VOICE", "FILE", "CONTACT_CARD")
        } ?: "TEXT"

        val cleanContent = request.content.trim()
        if (type == "TEXT" && cleanContent.isBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Nội dung tin nhắn không được để trống.")
        }
        if (type in setOf("IMAGE", "VIDEO", "VOICE", "FILE") && request.mediaUrl.isNullOrBlank()) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Thiếu đường dẫn tệp đính kèm.")
        }

        var sharedUserUuid: UUID? = null
        var sharedContactLabel = ""
        if (type == "CONTACT_CARD") {
            val targetIdStr = request.sharedUserId?.takeIf { it.isNotBlank() }
                ?: throw BusinessException(ErrorCode.BAD_REQUEST, "Thiếu thông tin người dùng để chia sẻ danh thiếp.")
            val targetUser = resolveUser(targetIdStr)
            sharedUserUuid = targetUser.id
            sharedContactLabel = userProfileRepository.findById(targetUser.id).map { it.fullName }.orElse(targetUser.email)
        }

        val now = Instant.now()
        val validTtl = request.ttlSeconds?.takeIf { it in setOf(10, 30, 60) }
        val expiresAt = validTtl?.let { now.plusSeconds(it.toLong()) }

        val saved = messageRepository.save(
            ChatMessageEntity(
                id = UuidV7Generator.next(),
                roomId = roomId,
                senderId = userId,
                messageType = type,
                content = when {
                    cleanContent.isNotBlank() -> cleanContent
                    type == "IMAGE" -> "[Hình ảnh]"
                    type == "VIDEO" -> "[Video] ${request.fileName ?: "Video"}"
                    type == "VOICE" -> "[Tin nhắn thoại ${request.durationSeconds ?: 0}s]"
                    type == "FILE" -> "[Tệp] ${request.fileName ?: "Tệp đính kèm"}"
                    type == "CONTACT_CARD" -> "[Danh thiếp] $sharedContactLabel"
                    else -> "👍"
                },
                mediaUrl = request.mediaUrl?.trim(),
                fileName = request.fileName?.trim()?.take(255),
                fileSizeBytes = request.fileSizeBytes,
                fileSha256 = request.fileSha256?.trim()?.take(64),
                durationSeconds = request.durationSeconds,
                replyToMessageId = request.replyToMessageId,
                ttlSeconds = validTtl,
                expiresAt = expiresAt,
                sharedUserId = sharedUserUuid,
                createdAt = now
            )
        )

        val senderName = userProfileRepository.findById(userId).map { it.fullName }.orElse("Thành viên")
        val preview = buildMessagePreview(room.roomType, senderName, saved, sharedContactLabel)
        room.lastMessagePreview = preview
        room.lastMessageAt = now
        room.updatedAt = now
        roomRepository.save(room)

        markRoomReadInternal(userId, roomId)

        // Thông báo realtime cho các thành viên khác (tôn trọng cài đặt tắt chuông Mute)
        members.filter { it.id.userId != userId && !it.isMuted }.forEach { member ->
            notificationService.createAndPush(
                userId = member.id.userId,
                type = "NETWORKING",
                title = if (room.roomType == "GROUP") (room.name ?: "Nhóm chat") else senderName,
                summary = preview,
                targetId = roomId.toString()
            )
        }

        val replyMap = request.replyToMessageId?.let { rid ->
            messageRepository.findById(rid).orElse(null)?.let { mapOf(it.id to it) }
        }.orEmpty()
        val lookupIds = listOfNotNull(userId, sharedUserUuid).distinct()
        val profilesMap = userProfileRepository.findAllById(lookupIds).associateBy { it.userId }
        val usersMap = if (sharedUserUuid == null) emptyMap() else userRepository.findAllById(listOf(sharedUserUuid)).associateBy { it.id }
        val anyOtherOnline = members.any { it.id.userId != userId && isUserOnline(it.id.userId) }
        return toMessageDto(saved, userId, profilesMap, usersMap, emptyList(), replyMap, null, anyOtherOnline)
    }

    @Transactional
    fun forwardMessage(userId: UUID, messageId: UUID, targetRoomId: UUID): ChatMessageDto {
        markUserActive(userId)
        val original = messageRepository.findById(messageId)
            .orElseThrow { BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tin nhắn gốc.") }
        requireMemberRoom(userId, original.roomId)
        val targetRoom = requireMemberRoom(userId, targetRoomId)

        if (original.isRecalled || (original.expiresAt != null && Instant.now().isAfter(original.expiresAt))) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể chuyển tiếp tin nhắn đã thu hồi hoặc hết hạn.")
        }

        val origSenderName = userProfileRepository.findById(original.senderId).map { it.fullName }.orElse("Thành viên")
        val now = Instant.now()
        val forwarded = messageRepository.save(
            ChatMessageEntity(
                id = UuidV7Generator.next(),
                roomId = targetRoomId,
                senderId = userId,
                messageType = original.messageType,
                content = original.content,
                mediaUrl = original.mediaUrl,
                fileName = original.fileName,
                fileSizeBytes = original.fileSizeBytes,
                fileSha256 = original.fileSha256,
                durationSeconds = original.durationSeconds,
                forwardedFromName = origSenderName,
                sharedUserId = original.sharedUserId,
                createdAt = now
            )
        )

        val senderName = userProfileRepository.findById(userId).map { it.fullName }.orElse("Thành viên")
        targetRoom.lastMessagePreview = buildMessagePreview(targetRoom.roomType, senderName, forwarded, "")
        targetRoom.lastMessageAt = now
        targetRoom.updatedAt = now
        roomRepository.save(targetRoom)
        markRoomReadInternal(userId, targetRoomId)

        val profilesMap = userProfileRepository.findAllById(listOfNotNull(userId, forwarded.sharedUserId)).associateBy { it.userId }
        val usersMap = forwarded.sharedUserId?.let { userRepository.findAllById(listOf(it)).associateBy { u -> u.id } }.orEmpty()
        return toMessageDto(forwarded, userId, profilesMap, usersMap, emptyList(), emptyMap(), null, false)
    }

    @Transactional
    fun reactMessage(userId: UUID, messageId: UUID, emoji: String): ChatMessageDto {
        markUserActive(userId)
        val msg = messageRepository.findById(messageId)
            .orElseThrow { BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tin nhắn.") }
        requireMemberRoom(userId, msg.roomId)

        val cleanEmoji = emoji.trim().take(16)
        val existing = reactionRepository.findByIdMessageIdAndIdUserId(messageId, userId)
        if (existing != null && existing.emoji == cleanEmoji) {
            reactionRepository.delete(existing)
        } else if (existing != null) {
            existing.emoji = cleanEmoji
            reactionRepository.save(existing)
        } else {
            reactionRepository.save(ChatMessageReactionEntity(ChatMessageReactionId(messageId, userId), emoji = cleanEmoji))
        }

        val reactions = reactionRepository.findAllByIdMessageId(messageId)
        val profilesMap = userProfileRepository.findAllById(listOf(msg.senderId)).associateBy { it.userId }
        return toMessageDto(msg, userId, profilesMap, emptyMap(), reactions, emptyMap(), null, false)
    }

    @Transactional
    fun recallMessage(userId: UUID, messageId: UUID): ChatMessageDto {
        markUserActive(userId)
        val msg = messageRepository.findById(messageId)
            .orElseThrow { BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tin nhắn.") }
        val room = requireMemberRoom(userId, msg.roomId)
        if (msg.senderId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn chỉ có thể thu hồi tin nhắn do mình gửi.")
        }
        msg.isRecalled = true
        msg.content = "Tin nhắn đã được thu hồi"
        msg.mediaUrl = null
        msg.fileName = null
        msg.isPinned = false
        val saved = messageRepository.save(msg)

        if (room.pinnedMessageId == messageId) {
            room.pinnedMessageId = null
        }
        room.lastMessagePreview = "Tin nhắn đã được thu hồi"
        roomRepository.save(room)

        val profilesMap = userProfileRepository.findAllById(listOf(msg.senderId)).associateBy { it.userId }
        return toMessageDto(saved, userId, profilesMap, emptyMap(), emptyList(), emptyMap(), null, false)
    }

    @Transactional
    fun togglePinMessage(userId: UUID, messageId: UUID): ChatMessageDto {
        markUserActive(userId)
        val msg = messageRepository.findById(messageId)
            .orElseThrow { BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tin nhắn.") }
        val room = requireMemberRoom(userId, msg.roomId)
        if (msg.isRecalled) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể ghim tin nhắn đã thu hồi.")
        }

        val nowPinned = !msg.isPinned
        if (nowPinned && room.pinnedMessageId != null && room.pinnedMessageId != msg.id) {
            messageRepository.findById(room.pinnedMessageId!!).ifPresent { old ->
                old.isPinned = false
                messageRepository.save(old)
            }
        }
        msg.isPinned = nowPinned
        val saved = messageRepository.save(msg)
        room.pinnedMessageId = if (nowPinned) saved.id else null
        roomRepository.save(room)

        val reactions = reactionRepository.findAllByIdMessageId(messageId)
        val profilesMap = userProfileRepository.findAllById(listOf(msg.senderId)).associateBy { it.userId }
        return toMessageDto(saved, userId, profilesMap, emptyMap(), reactions, emptyMap(), null, false)
    }

    @Transactional
    fun markRoomRead(userId: UUID, roomId: UUID): Map<String, String> {
        markUserActive(userId)
        requireMemberRoom(userId, roomId)
        markRoomReadInternal(userId, roomId)
        return mapOf("status" to "READ")
    }

    @Transactional
    fun blockUser(blockerId: UUID, targetUserIdOrCode: String): Map<String, String> {
        val target = resolveUser(targetUserIdOrCode)
        if (target.id == blockerId) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể tự chặn chính mình.")
        }
        if (!blockRepository.existsByIdBlockerIdAndIdBlockedId(blockerId, target.id)) {
            blockRepository.save(UserBlockEntity(UserBlockId(blockerId, target.id)))
        }
        return mapOf("status" to "BLOCKED", "targetUserId" to target.id.toString())
    }

    @Transactional
    fun unblockUser(blockerId: UUID, targetUserIdOrCode: String): Map<String, String> {
        val target = resolveUser(targetUserIdOrCode)
        blockRepository.deleteByIdBlockerIdAndIdBlockedId(blockerId, target.id)
        return mapOf("status" to "UNBLOCKED", "targetUserId" to target.id.toString())
    }

    private fun buildMessagePreview(
        roomType: String,
        senderName: String,
        msg: ChatMessageEntity,
        sharedContactLabel: String
    ): String {
        val raw = when (msg.messageType) {
            "IMAGE" -> "$senderName đã gửi một hình ảnh"
            "VIDEO" -> "$senderName đã gửi một video"
            "VOICE" -> "$senderName đã gửi tin nhắn thoại (${msg.durationSeconds ?: 0}s)"
            "FILE" -> "$senderName đã gửi tệp: ${msg.fileName ?: "tệp đính kèm"}"
            "STICKER" -> "$senderName đã gửi sticker ${msg.content}"
            "CONTACT_CARD" -> "$senderName đã chia sẻ danh thiếp $sharedContactLabel"
            else -> if (roomType == "GROUP") "$senderName: ${msg.content}" else msg.content
        }
        return (if (msg.ttlSeconds != null) "⏱ $raw" else raw).take(280)
    }

    private fun markRoomReadInternal(userId: UUID, roomId: UUID) {
        val member = memberRepository.findByIdRoomIdAndIdUserId(roomId, userId) ?: return
        member.lastReadAt = Instant.now()
        memberRepository.save(member)
    }

    private fun requireMemberRoom(userId: UUID, roomId: UUID): ChatRoomEntity {
        val room = roomRepository.findById(roomId)
            .orElseThrow { BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy cuộc trò chuyện.") }
        if (!memberRepository.existsByIdRoomIdAndIdUserId(roomId, userId)) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Bạn không phải thành viên của cuộc trò chuyện này.")
        }
        return room
    }

    private fun buildRoomSummary(
        room: ChatRoomEntity,
        currentUserId: UUID,
        members: List<ChatRoomMemberEntity>,
        usersMap: Map<UUID, com.group29.eventhub.auth.entity.UserEntity>,
        profilesMap: Map<UUID, com.group29.eventhub.auth.entity.UserProfileEntity>,
        myBlockedIds: Set<UUID>,
        unreadCount: Int,
        includePinned: Boolean
    ): ChatRoomSummaryDto {
        val myMember = members.firstOrNull { it.id.userId == currentUserId }
        val memberDtos = members.map { m ->
            val u = usersMap[m.id.userId]
            val p = profilesMap[m.id.userId]
            ChatMemberDto(
                userId = m.id.userId,
                fullName = p?.fullName ?: u?.email ?: "Thành viên",
                email = u?.email.orEmpty(),
                role = m.role,
                isOnline = isUserOnline(m.id.userId)
            )
        }

        val other = if (room.roomType == "DIRECT") memberDtos.firstOrNull { it.userId != currentUserId } else null
        val defaultTitle = if (room.roomType == "GROUP") {
            room.name ?: "Nhóm chat"
        } else {
            other?.fullName ?: "Người dùng"
        }
        val title = myMember?.nickname?.takeIf { it.isNotBlank() } ?: defaultTitle
        val codeText = if (room.roomType == "GROUP") (room.roomCode ?: generateHexRoomCode(room.id)) else null
        val subtitle = if (room.roomType == "GROUP") {
            "${memberDtos.size} thành viên • $codeText"
        } else {
            if (other?.isOnline == true) "Đang hoạt động" else (other?.email ?: "Đã kết nối")
        }

        val pinnedDto = if (includePinned && room.pinnedMessageId != null) {
            messageRepository.findById(room.pinnedMessageId!!).orElse(null)?.takeIf { !it.isRecalled }?.let { pm ->
                toMessageDto(pm, currentUserId, profilesMap, usersMap, emptyList(), emptyMap(), null, false)
            }
        } else null

        val clearedBefore = myMember?.clearedBeforeAt
        val lastAt = room.lastMessageAt ?: room.createdAt
        val preview = if (clearedBefore != null && !lastAt.isAfter(clearedBefore)) {
            "Lịch sử trò chuyện đã được làm mới"
        } else {
            room.lastMessagePreview.orEmpty()
        }

        return ChatRoomSummaryDto(
            id = room.id,
            roomType = room.roomType,
            roomCode = codeText,
            title = title,
            subtitle = subtitle,
            avatarUrl = room.avatarUrl,
            otherUserId = other?.userId,
            otherUserEmail = other?.email,
            isOnline = if (room.roomType == "DIRECT") (other?.isOnline == true) else memberDtos.any { it.userId != currentUserId && it.isOnline },
            isBlockedByMe = other != null && other.userId in myBlockedIds,
            isPinned = myMember?.isPinned == true,
            isMuted = myMember?.isMuted == true,
            nickname = myMember?.nickname,
            memberCount = memberDtos.size,
            unreadCount = unreadCount,
            lastMessagePreview = preview,
            lastMessageAtMillis = lastAt.toEpochMilli(),
            pinnedMessage = pinnedDto,
            members = memberDtos
        )
    }

    private fun toMessageDto(
        msg: ChatMessageEntity,
        currentUserId: UUID,
        profilesMap: Map<UUID, com.group29.eventhub.auth.entity.UserProfileEntity>,
        usersMap: Map<UUID, com.group29.eventhub.auth.entity.UserEntity>,
        reactions: List<ChatMessageReactionEntity>,
        msgById: Map<UUID, ChatMessageEntity>,
        maxOtherRead: Instant?,
        anyOtherOnline: Boolean
    ): ChatMessageDto {
        val now = Instant.now()
        val isExpired = msg.expiresAt != null && now.isAfter(msg.expiresAt)
        val hidden = msg.isRecalled || isExpired

        val groupedReactions = if (hidden) emptyList() else reactions.groupBy { it.emoji }.map { (emoji, list) ->
            ChatReactionSummaryDto(
                emoji = emoji,
                count = list.size,
                reactedByMe = list.any { it.id.userId == currentUserId }
            )
        }
        val replyMsg = msg.replyToMessageId?.let { msgById[it] }
        val replyPreview = replyMsg?.let { r ->
            val rSender = profilesMap[r.senderId]?.fullName ?: "Thành viên"
            val rText = if (r.isRecalled || (r.expiresAt != null && now.isAfter(r.expiresAt))) {
                "Tin nhắn đã thu hồi"
            } else {
                r.content.take(60)
            }
            "$rSender: $rText"
        }

        val isMine = msg.senderId == currentUserId
        val isSeen = isMine && maxOtherRead != null && !maxOtherRead.isBefore(msg.createdAt)
        val deliveryStatus = when {
            !isMine -> "DELIVERED"
            isSeen -> "SEEN"
            anyOtherOnline -> "DELIVERED"
            else -> "SENT"
        }

        val sharedContact = if (!hidden && msg.messageType == "CONTACT_CARD" && msg.sharedUserId != null) {
            val sp = profilesMap[msg.sharedUserId]
            val su = usersMap[msg.sharedUserId]
            SharedContactDto(
                userId = msg.sharedUserId!!,
                fullName = sp?.fullName ?: su?.email ?: "Thành viên",
                email = su?.email.orEmpty(),
                jobTitle = sp?.jobTitle ?: "Thành viên Smart Event Hub"
            )
        } else null

        val displayContent = when {
            msg.isRecalled -> "Tin nhắn đã được thu hồi"
            isExpired -> "Tin nhắn tự hủy đã hết hạn"
            else -> msg.content
        }

        return ChatMessageDto(
            id = msg.id,
            roomId = msg.roomId,
            senderId = msg.senderId,
            senderName = profilesMap[msg.senderId]?.fullName ?: "Thành viên",
            isMine = isMine,
            messageType = msg.messageType,
            content = displayContent,
            mediaUrl = if (hidden) null else msg.mediaUrl,
            fileName = if (hidden) null else msg.fileName,
            fileSizeBytes = if (hidden) null else msg.fileSizeBytes,
            fileSha256 = if (hidden) null else msg.fileSha256,
            durationSeconds = if (hidden) null else msg.durationSeconds,
            replyToMessageId = msg.replyToMessageId,
            replyToPreview = replyPreview,
            forwardedFromName = if (hidden) null else msg.forwardedFromName,
            ttlSeconds = msg.ttlSeconds,
            expiresAtMillis = msg.expiresAt?.toEpochMilli(),
            isExpired = isExpired,
            sharedContact = sharedContact,
            isRecalled = msg.isRecalled,
            isPinned = msg.isPinned && !hidden,
            deliveryStatus = deliveryStatus,
            isSeenByOthers = isSeen,
            reactions = groupedReactions,
            createdAtMillis = msg.createdAt.toEpochMilli()
        )
    }

    private fun resolveUser(userIdOrCode: String) =
        (runCatching { UUID.fromString(userIdOrCode.trim()) }.getOrNull()
            ?.let { userRepository.findById(it).orElse(null)?.takeIf { u -> u.deletedAt == null } }
            ?: userRepository.findByLegacyCodeAndDeletedAtIsNull(userIdOrCode.trim()))
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người dùng.")
}
