package com.group29.eventhub.journey.repository

import com.group29.eventhub.journey.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface JourneyProfileRepository : JpaRepository<JourneyProfileEntity, UUID> {
    fun findByEventIdAndUserIdAndDeletedAtIsNullAndStatusNot(eventId: UUID, userId: UUID, status: String = "CANCELLED"): JourneyProfileEntity?
    fun findAllByEventIdAndDeletedAtIsNullAndStatusNot(eventId: UUID, status: String = "CANCELLED"): List<JourneyProfileEntity>
    fun findByLegacyCodeAndDeletedAtIsNull(legacyCode: String): JourneyProfileEntity?
}

interface JourneyStepRepository : JpaRepository<JourneyStepEntity, UUID> {
    fun findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(journeyId: UUID): List<JourneyStepEntity>
    fun findByLegacyCode(legacyCode: String): JourneyStepEntity?
    fun findAllBySessionId(sessionId: UUID): List<JourneyStepEntity>
}

interface JourneyAlternativeRepository : JpaRepository<JourneyAlternativeEntity, UUID> {
    fun findAllByStepIdInOrderByFitScoreDesc(stepIds: List<UUID>): List<JourneyAlternativeEntity>
    fun findAllByStepIdOrderByFitScoreDesc(stepId: UUID): List<JourneyAlternativeEntity>
}

interface ScheduleChangeNoticeRepository : JpaRepository<ScheduleChangeNoticeEntity, UUID> {
    fun findAllByEventIdOrderByCreatedAtDesc(eventId: UUID): List<ScheduleChangeNoticeEntity>
}
