package com.group29.eventhub.assistant.repository

import com.group29.eventhub.assistant.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface AiChatMessageRepository : JpaRepository<AiChatMessageEntity, UUID> {
    fun findAllByUserIdOrderByCreatedAtAsc(userId: UUID): List<AiChatMessageEntity>

    @Query(
        """
        SELECT m FROM AiChatMessageEntity m
        WHERE m.userId = :userId
          AND (:eventId IS NULL OR m.eventId = :eventId OR m.eventId IS NULL)
        ORDER BY m.createdAt ASC
        """
    )
    fun findHistoryForUserAndEvent(
        @Param("userId") userId: UUID,
        @Param("eventId") eventId: UUID?
    ): List<AiChatMessageEntity>
}

interface AiQuickSuggestionRepository : JpaRepository<AiQuickSuggestionEntity, UUID> {
    @Query(
        """
        SELECT s FROM AiQuickSuggestionEntity s
        WHERE s.isActive = true
          AND (:eventId IS NULL OR s.eventId IS NULL OR s.eventId = :eventId)
        ORDER BY s.sortOrder ASC
        """
    )
    fun findActiveForEvent(@Param("eventId") eventId: UUID?): List<AiQuickSuggestionEntity>

    fun findAllByEventIdOrderBySortOrderAsc(eventId: UUID): List<AiQuickSuggestionEntity>
}
