package com.group29.eventhub.waitlist.repository

import com.group29.eventhub.waitlist.entity.SeatOfferEntity
import com.group29.eventhub.waitlist.entity.WaitlistEntryEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.util.UUID

interface WaitlistEntryRepository : JpaRepository<WaitlistEntryEntity, UUID> {

    fun findByIdAndDeletedAtIsNull(id: UUID): WaitlistEntryEntity?
    fun findByLegacyCodeAndDeletedAtIsNull(legacyCode: String): WaitlistEntryEntity?

    fun findAllByEventIdAndDeletedAtIsNullOrderByPositionAscJoinedAtAsc(eventId: UUID): List<WaitlistEntryEntity>

    @Query(
        """
        SELECT w FROM WaitlistEntryEntity w
        WHERE w.eventId = :eventId AND w.userId = :userId
          AND w.status IN ('WAITING', 'OFFERED') AND w.deletedAt IS NULL
        """
    )
    fun findActiveByEventIdAndUserId(@Param("eventId") eventId: UUID, @Param("userId") userId: UUID): WaitlistEntryEntity?

    @Query("SELECT COALESCE(MAX(w.position), 0) FROM WaitlistEntryEntity w WHERE w.eventId = :eventId AND w.deletedAt IS NULL")
    fun findMaxPositionByEventId(@Param("eventId") eventId: UUID): Int

    /**
     * Lấy người đầu hàng đợi FIFO với UPDLOCK + ROWLOCK + READPAST để nhiều instance/thread không cấp trùng.
     */
    @Query(
        value = """
            SELECT TOP 1 * FROM dbo.waitlist_entries WITH (UPDLOCK, ROWLOCK, READPAST)
            WHERE event_id = :eventId AND status = N'WAITING' AND deleted_at IS NULL
            ORDER BY position ASC, joined_at ASC
        """,
        nativeQuery = true
    )
    fun findNextWaitingLocked(@Param("eventId") eventId: UUID): WaitlistEntryEntity?
}

interface SeatOfferRepository : JpaRepository<SeatOfferEntity, UUID> {

    fun findByLegacyCode(legacyCode: String): SeatOfferEntity?

    fun findFirstByUserIdAndStatusOrderByOfferedAtDesc(userId: UUID, status: String): SeatOfferEntity?

    /**
     * Scheduler quét offer hết hạn với UPDLOCK + ROWLOCK + READPAST để tránh xử lý trùng giữa các worker.
     */
    @Query(
        value = """
            SELECT * FROM dbo.seat_offers WITH (UPDLOCK, ROWLOCK, READPAST)
            WHERE status = N'PENDING' AND expires_at <= :now
        """,
        nativeQuery = true
    )
    fun findExpiredPendingOffersLocked(@Param("now") now: Instant): List<SeatOfferEntity>
}
