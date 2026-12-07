package com.group29.eventhub.capsule.repository

import com.group29.eventhub.capsule.entity.*
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.util.UUID

interface CapsuleRepository : JpaRepository<CapsuleEntity, UUID> {
    fun findByIdAndDeletedAtIsNull(id: UUID): CapsuleEntity?
    fun findByLegacyCodeAndDeletedAtIsNull(legacyCode: String): CapsuleEntity?

    @Query(
        """
        SELECT DISTINCT c FROM CapsuleEntity c
        LEFT JOIN CapsuleRecipientEntity r ON r.capsuleId = c.id
        WHERE c.deletedAt IS NULL
          AND (:eventId IS NULL OR c.eventId = :eventId)
          AND (
              c.creatorId = :userId
              OR r.recipientUserId = :userId
              OR (c.type = 'COMMUNITY' AND c.isPublic = true)
          )
        ORDER BY c.createdAt DESC
        """
    )
    fun findAccessibleForUser(
        @Param("userId") userId: UUID,
        @Param("eventId") eventId: UUID?
    ): List<CapsuleEntity>

    @Query(
        """
        SELECT c FROM CapsuleEntity c
        WHERE c.deletedAt IS NULL
          AND c.status = 'LOCKED'
          AND c.unlockAt <= :threshold
        """
    )
    fun findLockedReadyOrUpcoming(@Param("threshold") threshold: Instant): List<CapsuleEntity>
}

interface CapsuleRecipientRepository : JpaRepository<CapsuleRecipientEntity, UUID> {
    fun findAllByCapsuleIdIn(capsuleIds: List<UUID>): List<CapsuleRecipientEntity>
    fun findAllByCapsuleId(capsuleId: UUID): List<CapsuleRecipientEntity>
}

interface CapsuleAttachmentRepository : JpaRepository<CapsuleAttachmentEntity, UUID> {
    fun findAllByCapsuleIdOrderByCreatedAtAsc(capsuleId: UUID): List<CapsuleAttachmentEntity>
    fun findAllByCapsuleIdInOrderByCreatedAtAsc(capsuleIds: Collection<UUID>): List<CapsuleAttachmentEntity>
    fun countByCapsuleId(capsuleId: UUID): Long
    fun findByIdAndCapsuleId(id: UUID, capsuleId: UUID): CapsuleAttachmentEntity?
}

interface CapsuleReplyRepository : JpaRepository<CapsuleReplyEntity, UUID> {
    fun findAllByCapsuleIdOrderByCreatedAtAsc(capsuleId: UUID, pageable: Pageable): Page<CapsuleReplyEntity>
}

interface CapsuleShareRepository : JpaRepository<CapsuleShareEntity, UUID> {
    fun findByTokenHash(tokenHash: String): CapsuleShareEntity?
    fun findAllByCapsuleIdOrderByCreatedAtDesc(capsuleId: UUID): List<CapsuleShareEntity>
    fun findByIdAndCapsuleId(id: UUID, capsuleId: UUID): CapsuleShareEntity?
}
