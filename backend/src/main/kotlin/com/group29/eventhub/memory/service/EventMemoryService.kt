package com.group29.eventhub.memory.service

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.memory.dto.EventMemoryDto
import com.group29.eventhub.memory.entity.EventMemoryEntity
import com.group29.eventhub.memory.repository.EventMemoryRepository
import com.group29.eventhub.networking.repository.ConnectionInvitationRepository
import com.group29.eventhub.quest.repository.BadgeRepository
import com.group29.eventhub.quest.repository.ExpLedgerRepository
import com.group29.eventhub.quest.repository.QuestCompletionRepository
import com.group29.eventhub.quest.repository.QuestRepository
import com.group29.eventhub.quest.repository.UserBadgeRepository
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class EventMemoryService(
    private val memoryRepository: EventMemoryRepository,
    private val eventService: EventService,
    private val registrationRepository: RegistrationRepository,
    private val checkInRepository: CheckInRepository,
    private val questRepository: QuestRepository,
    private val questCompletionRepository: QuestCompletionRepository,
    private val expLedgerRepository: ExpLedgerRepository,
    private val userBadgeRepository: UserBadgeRepository,
    private val badgeRepository: BadgeRepository,
    private val connectionInvitationRepository: ConnectionInvitationRepository,
    private val userProfileRepository: UserProfileRepository,
    private val objectMapper: ObjectMapper
) {

    @Transactional(readOnly = true)
    fun getUserMemories(userId: UUID): List<EventMemoryDto> {
        val list = memoryRepository.findAllByUserIdOrderByCheckInTimeDesc(userId)
        return list.map { entity ->
            val event = eventService.resolveEventEntity(entity.eventId.toString())
            toDto(entity, event.title)
        }
    }

    @Transactional
    fun getOrGenerateMemoryForEvent(userId: UUID, eventIdOrCode: String): EventMemoryDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val existing = memoryRepository.findByEventIdAndUserId(event.id, userId)
        if (existing != null) {
            return toDto(existing, event.title)
        }

        val reg = registrationRepository.findActiveByUserIdAndEventId(userId, event.id)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Bạn chưa tham dự sự kiện này nên chưa có Kỷ niệm sự kiện.")
        val checkIn = checkInRepository.findByRegistrationId(reg.id)
        val checkInAt = checkIn?.checkedInAt ?: reg.registeredAt

        val quests = questRepository.findAllByEventIdAndDeletedAtIsNullOrderByCreatedAtDesc(event.id)
        val completedQuests = if (quests.isEmpty()) 0 else {
            questCompletionRepository.findAllByUserIdAndQuestIdIn(userId, quests.map { it.id })
                .count { it.status == "COMPLETED" }
        }
        val earnedPoints = expLedgerRepository.sumPointsByUserAndEvent(userId, event.id)

        val userBadges = userBadgeRepository.findAllByUserId(userId)
            .filter { it.eventId == null || it.eventId == event.id }
        val badgeNames = if (userBadges.isEmpty()) emptyList() else {
            badgeRepository.findAllById(userBadges.map { it.badgeId }).map { it.name }
        }
        val badgeSummary = badgeNames.joinToString(" & ").ifBlank { "Thành viên Tham dự" }

        val acceptedConnections = connectionInvitationRepository
            .findAllByEventIdAndStatusAndSenderIdOrEventIdAndStatusAndReceiverId(
                event.id, "ACCEPTED", userId,
                event.id, "ACCEPTED", userId
            )
        val companionIds = acceptedConnections.map {
            if (it.senderId == userId) it.receiverId else it.senderId
        }.distinct()
        val companionNames = if (companionIds.isEmpty()) emptyList() else {
            userProfileRepository.findAllById(companionIds).map { it.fullName }
        }

        val generated = memoryRepository.save(
            EventMemoryEntity(
                id = UuidV7Generator.next(),
                eventId = event.id,
                userId = userId,
                checkInTime = checkInAt,
                completedQuestsCount = completedQuests,
                earnedPoints = earnedPoints,
                badgeSummary = badgeSummary,
                certificateTitle = if (checkIn != null) "Chứng nhận Tham dự - ${event.title}" else "Thẻ Kỷ niệm - ${event.title}",
                connectedUsersJson = objectMapper.writeValueAsString(companionNames),
                isPublic = true
            )
        )
        return toDto(generated, event.title)
    }

    @Transactional
    fun updateVisibility(userId: UUID, eventIdOrCode: String, isPublic: Boolean): EventMemoryDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val memory = memoryRepository.findByEventIdAndUserId(event.id, userId)
            ?: run {
                val created = getOrGenerateMemoryForEvent(userId, eventIdOrCode)
                memoryRepository.findById(created.id).orElseThrow()
            }

        memory.isPublic = isPublic
        memory.updatedAt = Instant.now()
        val saved = memoryRepository.save(memory)
        return toDto(saved, event.title)
    }

    private fun toDto(entity: EventMemoryEntity, eventTitle: String): EventMemoryDto {
        val connectedUsers = entity.connectedUsersJson?.let { json ->
            runCatching {
                objectMapper.readValue(json, object : TypeReference<List<String>>() {})
            }.getOrDefault(emptyList())
        } ?: emptyList()

        return EventMemoryDto(
            id = entity.id,
            legacyCode = entity.legacyCode,
            eventId = entity.eventId,
            eventTitle = eventTitle,
            checkInTimeMillis = entity.checkInTime.toEpochMilli(),
            completedQuestsCount = entity.completedQuestsCount,
            earnedPoints = entity.earnedPoints,
            badgeName = entity.badgeSummary ?: "Người tham dự",
            certificateTitle = entity.certificateTitle ?: "Chứng nhận Tham dự Sự kiện",
            connectedUsers = connectedUsers,
            isPublic = entity.isPublic
        )
    }
}
