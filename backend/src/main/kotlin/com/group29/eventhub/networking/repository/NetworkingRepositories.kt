package com.group29.eventhub.networking.repository

import com.group29.eventhub.networking.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface MatchScoreRepository : JpaRepository<MatchScoreEntity, UUID> {
    fun findAllByEventIdAndUserIdOrderByScorePercentDesc(eventId: UUID, userId: UUID): List<MatchScoreEntity>
    fun findByEventIdAndUserIdAndTargetUserId(eventId: UUID, userId: UUID, targetUserId: UUID): MatchScoreEntity?
}

interface ConnectionInvitationRepository : JpaRepository<ConnectionInvitationEntity, UUID> {

    @Query(
        """
        SELECT c FROM ConnectionInvitationEntity c
        WHERE c.eventId = :eventId
          AND (c.senderId = :userId OR c.receiverId = :userId)
        """
    )
    fun findAllInEventForUser(@Param("eventId") eventId: UUID, @Param("userId") userId: UUID): List<ConnectionInvitationEntity>

    @Query(
        """
        SELECT c FROM ConnectionInvitationEntity c
        WHERE c.eventId = :eventId
          AND ((c.senderId = :userA AND c.receiverId = :userB)
            OR (c.senderId = :userB AND c.receiverId = :userA))
        """
    )
    fun findBetweenUsersInEvent(
        @Param("eventId") eventId: UUID,
        @Param("userA") userA: UUID,
        @Param("userB") userB: UUID
    ): ConnectionInvitationEntity?

    fun findAllByReceiverIdAndStatusOrderByCreatedAtDesc(receiverId: UUID, status: String): List<ConnectionInvitationEntity>

    fun findAllBySenderIdAndReceiverIdOrderByCreatedAtDesc(senderId: UUID, receiverId: UUID): List<ConnectionInvitationEntity>

    fun findAllByEventIdAndStatusAndSenderIdOrEventIdAndStatusAndReceiverId(
        eventId1: UUID,
        status1: String,
        senderId: UUID,
        eventId2: UUID,
        status2: String,
        receiverId: UUID
    ): List<ConnectionInvitationEntity>

    @Query(
        """
        SELECT c FROM ConnectionInvitationEntity c
        WHERE c.senderId = :userId OR c.receiverId = :userId
        ORDER BY c.createdAt DESC
        """
    )
    fun findAllForUser(@Param("userId") userId: UUID): List<ConnectionInvitationEntity>

    @Query(
        """
        SELECT COUNT(c) > 0 FROM ConnectionInvitationEntity c
        WHERE c.status = 'ACCEPTED'
          AND ((c.senderId = :userA AND c.receiverId = :userB)
            OR (c.senderId = :userB AND c.receiverId = :userA))
        """
    )
    fun areUsersConnected(@Param("userA") userA: UUID, @Param("userB") userB: UUID): Boolean
}
