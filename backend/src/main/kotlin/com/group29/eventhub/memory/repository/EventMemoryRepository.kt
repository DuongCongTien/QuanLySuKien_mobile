package com.group29.eventhub.memory.repository

import com.group29.eventhub.memory.entity.EventMemoryEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface EventMemoryRepository : JpaRepository<EventMemoryEntity, UUID> {
    fun findAllByUserIdOrderByCheckInTimeDesc(userId: UUID): List<EventMemoryEntity>
    fun findByEventIdAndUserId(eventId: UUID, userId: UUID): EventMemoryEntity?
    fun findByLegacyCode(legacyCode: String): EventMemoryEntity?
}
