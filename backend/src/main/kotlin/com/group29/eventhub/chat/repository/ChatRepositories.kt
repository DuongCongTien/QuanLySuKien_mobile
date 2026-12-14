package com.group29.eventhub.chat.repository

import com.group29.eventhub.chat.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.util.UUID

interface ChatRoomRepository : JpaRepository<ChatRoomEntity, UUID> {
    fun findByDirectPairKey(directPairKey: String): ChatRoomEntity?

    @Query(
        """
        SELECT r FROM ChatRoomEntity r
        WHERE r.id IN (SELECT m.id.roomId FROM ChatRoomMemberEntity m WHERE m.id.userId = :userId)
        ORDER BY COALESCE(r.lastMessageAt, r.createdAt) DESC
        """
    )
    fun findAllForUserOrderByRecent(@Param("userId") userId: UUID): List<ChatRoomEntity>
}

interface ChatRoomMemberRepository : JpaRepository<ChatRoomMemberEntity, ChatRoomMemberId> {
    fun findAllByIdRoomIdOrderByJoinedAtAsc(roomId: UUID): List<ChatRoomMemberEntity>
    fun findAllByIdRoomIdIn(roomIds: List<UUID>): List<ChatRoomMemberEntity>
    fun existsByIdRoomIdAndIdUserId(roomId: UUID, userId: UUID): Boolean
    fun findByIdRoomIdAndIdUserId(roomId: UUID, userId: UUID): ChatRoomMemberEntity?
    fun deleteByIdRoomIdAndIdUserId(roomId: UUID, userId: UUID)
}

interface ChatMessageRepository : JpaRepository<ChatMessageEntity, UUID> {
    fun findAllByRoomIdOrderByCreatedAtAsc(roomId: UUID): List<ChatMessageEntity>

    @Query(
        """
        SELECT COUNT(m) FROM ChatMessageEntity m
        WHERE m.roomId = :roomId
          AND m.senderId <> :userId
          AND (:since IS NULL OR m.createdAt > :since)
        """
    )
    fun countUnread(
        @Param("roomId") roomId: UUID,
        @Param("userId") userId: UUID,
        @Param("since") since: Instant?
    ): Long
}

interface ChatMessageReactionRepository : JpaRepository<ChatMessageReactionEntity, ChatMessageReactionId> {
    fun findAllByIdMessageIdIn(messageIds: List<UUID>): List<ChatMessageReactionEntity>
    fun findAllByIdMessageId(messageId: UUID): List<ChatMessageReactionEntity>
    fun findByIdMessageIdAndIdUserId(messageId: UUID, userId: UUID): ChatMessageReactionEntity?
}

interface UserBlockRepository : JpaRepository<UserBlockEntity, UserBlockId> {
    fun existsByIdBlockerIdAndIdBlockedId(blockerId: UUID, blockedId: UUID): Boolean
    fun findAllByIdBlockerId(blockerId: UUID): List<UserBlockEntity>
    fun findAllByIdBlockedId(blockedId: UUID): List<UserBlockEntity>
    fun deleteByIdBlockerIdAndIdBlockedId(blockerId: UUID, blockedId: UUID)
}
