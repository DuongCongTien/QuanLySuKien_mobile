package com.group29.eventhub.quest.repository

import com.group29.eventhub.quest.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface LeaderboardRowProjection {
    fun getEventId(): UUID
    fun getUserId(): UUID
    fun getFullName(): String
    fun getJobTitle(): String?
    fun getCompany(): String?
    fun getTotalExp(): Int
    fun getRankPosition(): Long
}

interface QuestRepository : JpaRepository<QuestEntity, UUID> {
    fun findAllByEventIdAndDeletedAtIsNullOrderByCreatedAtDesc(eventId: UUID): List<QuestEntity>
    fun findByIdAndDeletedAtIsNull(id: UUID): QuestEntity?
    fun findByLegacyCodeAndDeletedAtIsNull(legacyCode: String): QuestEntity?
}

interface QuestCompletionRepository : JpaRepository<QuestCompletionEntity, UUID> {
    fun findAllByUserIdAndQuestIdIn(userId: UUID, questIds: List<UUID>): List<QuestCompletionEntity>
    fun findByQuestIdAndUserId(questId: UUID, userId: UUID): QuestCompletionEntity?
}

interface ExpLedgerRepository : JpaRepository<ExpLedgerEntity, UUID> {

    fun existsBySourceTypeAndSourceIdAndUserId(sourceType: String, sourceId: UUID, userId: UUID): Boolean

    @Query("SELECT COALESCE(SUM(l.points), 0) FROM ExpLedgerEntity l WHERE l.userId = :userId AND l.eventId = :eventId")
    fun sumPointsByUserAndEvent(@Param("userId") userId: UUID, @Param("eventId") eventId: UUID): Int

    @Query(
        value = """
            SELECT event_id AS eventId, user_id AS userId, full_name AS fullName,
                   job_title AS jobTitle, company AS company,
                   total_exp AS totalExp, rank_position AS rankPosition
            FROM dbo.v_event_leaderboard
            WHERE event_id = :eventId
            ORDER BY rank_position ASC
        """,
        nativeQuery = true
    )
    fun findLeaderboardByEventId(@Param("eventId") eventId: UUID): List<LeaderboardRowProjection>
}

interface BadgeRepository : JpaRepository<BadgeEntity, UUID> {
    fun findByName(name: String): BadgeEntity?
}

interface UserBadgeRepository : JpaRepository<UserBadgeEntity, UUID> {
    fun findAllByUserId(userId: UUID): List<UserBadgeEntity>
    fun existsByUserIdAndBadgeId(userId: UUID, badgeId: UUID): Boolean
}
