package com.group29.eventhub.event.repository

import com.group29.eventhub.event.entity.*
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.util.UUID

interface CategoryRepository : JpaRepository<CategoryEntity, UUID> {
    fun findAllByOrderBySortOrderAsc(): List<CategoryEntity>
    fun findBySlug(slug: String): CategoryEntity?
    fun findByNameIgnoreCase(name: String): CategoryEntity?
}

interface EventRepository : JpaRepository<EventEntity, UUID> {

    fun findByIdAndDeletedAtIsNull(id: UUID): EventEntity?
    fun findByLegacyCodeAndDeletedAtIsNull(legacyCode: String): EventEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM EventEntity e WHERE e.id = :id AND e.deletedAt IS NULL")
    fun findByIdForUpdate(@Param("id") id: UUID): EventEntity?

    fun findAllByStatusNotAndDeletedAtIsNullOrderByStartTimeAscIdAsc(status: String): List<EventEntity>

    fun findAllByOrganizerIdAndDeletedAtIsNullOrderByCreatedAtDescIdAsc(organizerId: UUID): List<EventEntity>

    /**
     * Tìm kiếm sự kiện không dấu tiếng Việt trên SQL Server:
     * Dùng COLLATE Latin1_General_100_CI_AI kết hợp REPLACE(N'đ', N'd') để "hoi thao" khớp "Hội thảo",
     * "da nang" khớp "Đà Nẵng". Có ORDER BY ổn định với id làm tie-breaker cho OFFSET/FETCH.
     */
    @Query(
        value = """
            SELECT e.* FROM dbo.events e
            INNER JOIN dbo.categories c ON c.id = e.category_id
            WHERE e.deleted_at IS NULL
              AND e.status <> N'DRAFT'
              AND e.status <> N'ENDED'
              AND e.end_time > SYSUTCDATETIME()
              AND (:normalizedQuery IS NULL OR
                   REPLACE(e.title COLLATE Latin1_General_100_CI_AI, N'đ', N'd') LIKE N'%' + :normalizedQuery + N'%' OR
                   REPLACE(COALESCE(e.description, N'') COLLATE Latin1_General_100_CI_AI, N'đ', N'd') LIKE N'%' + :normalizedQuery + N'%' OR
                   REPLACE(e.location COLLATE Latin1_General_100_CI_AI, N'đ', N'd') LIKE N'%' + :normalizedQuery + N'%')
              AND (:categoryName IS NULL OR c.name = :categoryName OR c.slug = :categoryName)
              AND (:status IS NULL OR (
                   CASE
                       WHEN e.status IN (N'PUBLISHED', N'REGISTRATION_CLOSED') AND e.start_time <= SYSUTCDATETIME() THEN N'ONGOING'
                       WHEN e.status = N'ONGOING' AND e.start_time > SYSUTCDATETIME() THEN N'PUBLISHED'
                       ELSE e.status
                   END
              ) = :status)
              AND (:isOnline IS NULL OR e.is_online = :isOnline)
              AND (:locationFilter IS NULL OR REPLACE(e.location COLLATE Latin1_General_100_CI_AI, N'đ', N'd') LIKE N'%' + :locationFilter + N'%')
              AND (:fromTime IS NULL OR e.start_time >= :fromTime)
              AND (:toTime IS NULL OR e.end_time <= :toTime)
            ORDER BY e.start_time ASC, e.id ASC
        """,
        countQuery = """
            SELECT COUNT(*) FROM dbo.events e
            INNER JOIN dbo.categories c ON c.id = e.category_id
            WHERE e.deleted_at IS NULL
              AND e.status <> N'DRAFT'
              AND e.status <> N'ENDED'
              AND e.end_time > SYSUTCDATETIME()
              AND (:normalizedQuery IS NULL OR
                   REPLACE(e.title COLLATE Latin1_General_100_CI_AI, N'đ', N'd') LIKE N'%' + :normalizedQuery + N'%' OR
                   REPLACE(COALESCE(e.description, N'') COLLATE Latin1_General_100_CI_AI, N'đ', N'd') LIKE N'%' + :normalizedQuery + N'%' OR
                   REPLACE(e.location COLLATE Latin1_General_100_CI_AI, N'đ', N'd') LIKE N'%' + :normalizedQuery + N'%')
              AND (:categoryName IS NULL OR c.name = :categoryName OR c.slug = :categoryName)
              AND (:status IS NULL OR (
                   CASE
                       WHEN e.status IN (N'PUBLISHED', N'REGISTRATION_CLOSED') AND e.start_time <= SYSUTCDATETIME() THEN N'ONGOING'
                       WHEN e.status = N'ONGOING' AND e.start_time > SYSUTCDATETIME() THEN N'PUBLISHED'
                       ELSE e.status
                   END
              ) = :status)
              AND (:isOnline IS NULL OR e.is_online = :isOnline)
              AND (:locationFilter IS NULL OR REPLACE(e.location COLLATE Latin1_General_100_CI_AI, N'đ', N'd') LIKE N'%' + :locationFilter + N'%')
              AND (:fromTime IS NULL OR e.start_time >= :fromTime)
              AND (:toTime IS NULL OR e.end_time <= :toTime)
        """,
        nativeQuery = true
    )
    fun searchEvents(
        @Param("normalizedQuery") normalizedQuery: String?,
        @Param("categoryName") categoryName: String?,
        @Param("status") status: String?,
        @Param("isOnline") isOnline: Boolean?,
        @Param("locationFilter") locationFilter: String?,
        @Param("fromTime") fromTime: Instant?,
        @Param("toTime") toTime: Instant?,
        pageable: Pageable
    ): Page<EventEntity>

    @Modifying
    @Query(
        value = """
            UPDATE dbo.events
            SET registered_count = registered_count + 1,
                updated_at = SYSUTCDATETIME()
            WHERE id = :eventId
              AND registered_count < capacity
              AND status IN (N'PUBLISHED', N'ONGOING')
              AND deleted_at IS NULL
        """,
        nativeQuery = true
    )
    fun incrementRegisteredCountIfAvailable(@Param("eventId") eventId: UUID): Int

    @Modifying
    @Query(
        value = """
            UPDATE dbo.events
            SET registered_count = registered_count + 1,
                updated_at = SYSUTCDATETIME()
            WHERE id = :eventId
              AND registered_count < capacity
              AND status IN (N'PUBLISHED', N'ONGOING', N'REGISTRATION_CLOSED')
              AND deleted_at IS NULL
        """,
        nativeQuery = true
    )
    fun incrementRegisteredCountForWaitlistRecovery(@Param("eventId") eventId: UUID): Int

    @Modifying
    @Query(
        value = """
            UPDATE dbo.events
            SET registered_count = CASE WHEN registered_count > 0 THEN registered_count - 1 ELSE 0 END,
                updated_at = SYSUTCDATETIME()
            WHERE id = :eventId AND deleted_at IS NULL
        """,
        nativeQuery = true
    )
    fun decrementRegisteredCount(@Param("eventId") eventId: UUID): Int

    @Modifying
    @Query(
        value = """
            UPDATE dbo.events
            SET status = N'ONGOING',
                updated_at = SYSUTCDATETIME()
            WHERE deleted_at IS NULL
              AND status IN (N'PUBLISHED', N'REGISTRATION_CLOSED')
              AND start_time <= SYSUTCDATETIME()
              AND end_time > SYSUTCDATETIME()
        """,
        nativeQuery = true
    )
    fun markStartedEventsAsOngoing(): Int

    @Modifying
    @Query(
        value = """
            UPDATE dbo.events
            SET status = N'ENDED',
                updated_at = SYSUTCDATETIME()
            WHERE deleted_at IS NULL
              AND status IN (N'PUBLISHED', N'ONGOING', N'REGISTRATION_CLOSED')
              AND end_time <= SYSUTCDATETIME()
        """,
        nativeQuery = true
    )
    fun markExpiredEventsAsEnded(): Int

    @Modifying
    @Query(
        value = """
            UPDATE dbo.events
            SET status = N'PUBLISHED',
                updated_at = SYSUTCDATETIME()
            WHERE deleted_at IS NULL
              AND status = N'ONGOING'
              AND start_time > SYSUTCDATETIME()
              AND end_time > SYSUTCDATETIME()
        """,
        nativeQuery = true
    )
    fun markFutureOngoingEventsAsPublished(): Int
}

interface EventSessionRepository : JpaRepository<EventSessionEntity, UUID> {
    fun findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(eventId: UUID): List<EventSessionEntity>
    fun findByIdAndDeletedAtIsNull(id: UUID): EventSessionEntity?
}

interface SpeakerRepository : JpaRepository<SpeakerEntity, UUID>

interface EventSpeakerRepository : JpaRepository<EventSpeakerEntity, EventSpeakerId> {
    fun findAllByIdEventIdOrderBySortOrderAsc(eventId: UUID): List<EventSpeakerEntity>
}

interface EventUtilityRepository : JpaRepository<EventUtilityEntity, UUID>
