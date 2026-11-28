package com.group29.eventhub.quest.service

import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.quest.dto.*
import com.group29.eventhub.quest.entity.ExpLedgerEntity
import com.group29.eventhub.quest.entity.QuestCompletionEntity
import com.group29.eventhub.quest.entity.QuestEntity
import com.group29.eventhub.quest.repository.ExpLedgerRepository
import com.group29.eventhub.quest.repository.QuestCompletionRepository
import com.group29.eventhub.quest.repository.QuestRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class QuestService(
    private val questRepository: QuestRepository,
    private val questCompletionRepository: QuestCompletionRepository,
    private val expLedgerRepository: ExpLedgerRepository,
    private val eventService: EventService
) {

    @Transactional(readOnly = true)
    fun getQuestsForEvent(eventIdOrCode: String, userId: UUID?): List<QuestDto> {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val quests = questRepository.findAllByEventIdAndDeletedAtIsNullOrderByCreatedAtDesc(event.id)
        if (quests.isEmpty()) return emptyList()

        val completions = if (userId != null) {
            questCompletionRepository.findAllByUserIdAndQuestIdIn(userId, quests.map { it.id })
                .associateBy { it.questId }
        } else emptyMap()

        return quests.map { q ->
            toDto(q, completions[q.id]?.status ?: "IN_PROGRESS")
        }
    }

    /**
     * Hoàn thành nhiệm vụ và ghi điểm thưởng vào exp_ledger trong cùng transaction (chống cộng trùng).
     */
    @Transactional
    fun completeQuest(userId: UUID, questIdOrCode: String): QuestDto {
        val quest = resolveQuest(questIdOrCode)
        if (quest.status != "ACTIVE" && quest.status != "PUBLISHED") {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Nhiệm vụ hiện không khả dụng.")
        }

        val existing = questCompletionRepository.findByQuestIdAndUserId(quest.id, userId)
        if (existing != null && existing.status == "COMPLETED") {
            return toDto(quest, existing.status)
        }

        val completion = existing ?: QuestCompletionEntity(
            id = UuidV7Generator.next(),
            questId = quest.id,
            userId = userId,
            attemptCount = 1,
            status = "COMPLETED",
            completedAt = Instant.now()
        )
        completion.status = "COMPLETED"
        completion.completedAt = Instant.now()
        questCompletionRepository.save(completion)

        if (!expLedgerRepository.existsBySourceTypeAndSourceIdAndUserId("QUEST", quest.id, userId)) {
            expLedgerRepository.save(
                ExpLedgerEntity(
                    id = UuidV7Generator.next(),
                    userId = userId,
                    eventId = quest.eventId,
                    sourceType = "QUEST",
                    sourceId = quest.id,
                    points = quest.points,
                    description = "Hoàn thành Quest: ${quest.title}"
                )
            )
        }

        return toDto(quest, completion.status)
    }

    @Transactional(readOnly = true)
    fun getProgress(eventIdOrCode: String, userId: UUID): QuestProgressDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val quests = questRepository.findAllByEventIdAndDeletedAtIsNullOrderByCreatedAtDesc(event.id)
        val completions = if (quests.isEmpty()) emptyList() else {
            questCompletionRepository.findAllByUserIdAndQuestIdIn(userId, quests.map { it.id })
        }
        val totalExp = expLedgerRepository.sumPointsByUserAndEvent(userId, event.id)
        return QuestProgressDto(
            eventId = event.id,
            totalPoints = totalExp,
            completedCount = completions.count { it.status == "COMPLETED" },
            totalCount = quests.size
        )
    }

    @Transactional(readOnly = true)
    fun getLeaderboard(eventIdOrCode: String): List<LeaderboardEntryDto> {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        return expLedgerRepository.findLeaderboardByEventId(event.id).map { row ->
            val sub = listOfNotNull(row.getJobTitle(), row.getCompany()).joinToString(" @ ")
            LeaderboardEntryDto(
                rank = row.getRankPosition().toInt(),
                userId = row.getUserId(),
                name = row.getFullName(),
                subtitle = sub.ifBlank { "Người tham dự" },
                totalPoints = row.getTotalExp()
            )
        }
    }

    @Transactional
    fun createQuest(organizerId: UUID, eventIdOrCode: String, request: CreateQuestRequest): QuestDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        val saved = questRepository.save(
            QuestEntity(
                id = UuidV7Generator.next(),
                eventId = event.id,
                title = request.title.trim(),
                description = request.description.trim(),
                points = request.points,
                maxAttempts = request.maxAttempts,
                verificationMethod = request.verificationMethod.trim(),
                status = request.status.uppercase()
            )
        )
        return toDto(saved, "IN_PROGRESS")
    }

    @Transactional
    fun updateQuest(organizerId: UUID, questIdOrCode: String, request: CreateQuestRequest): QuestDto {
        val quest = resolveQuest(questIdOrCode)
        val event = eventService.resolveEventEntity(quest.eventId.toString())
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        quest.title = request.title.trim()
        quest.description = request.description.trim()
        quest.points = request.points
        quest.maxAttempts = request.maxAttempts
        quest.verificationMethod = request.verificationMethod.trim()
        quest.status = request.status.uppercase()
        return toDto(questRepository.save(quest), "IN_PROGRESS")
    }

    @Transactional
    fun deleteQuest(organizerId: UUID, questIdOrCode: String) {
        val quest = resolveQuest(questIdOrCode)
        val event = eventService.resolveEventEntity(quest.eventId.toString())
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        quest.deletedAt = Instant.now()
        questRepository.save(quest)
    }

    private fun resolveQuest(idOrCode: String): QuestEntity {
        val uuid = runCatching { UUID.fromString(idOrCode) }.getOrNull()
        val found = if (uuid != null) {
            questRepository.findByIdAndDeletedAtIsNull(uuid)
        } else {
            questRepository.findByLegacyCodeAndDeletedAtIsNull(idOrCode)
        }
        return found ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy nhiệm vụ.")
    }

    private fun toDto(q: QuestEntity, completionStatus: String) = QuestDto(
        id = q.id,
        legacyCode = q.legacyCode,
        eventId = q.eventId,
        title = q.title,
        description = q.description,
        points = q.points,
        maxAttempts = q.maxAttempts,
        verificationMethod = q.verificationMethod,
        status = q.status,
        completionStatus = completionStatus
    )
}
