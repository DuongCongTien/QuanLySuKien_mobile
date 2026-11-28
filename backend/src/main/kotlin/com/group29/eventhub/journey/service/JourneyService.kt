package com.group29.eventhub.journey.service

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.entity.EventSessionEntity
import com.group29.eventhub.event.repository.EventSessionRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.journey.dto.*
import com.group29.eventhub.journey.entity.*
import com.group29.eventhub.journey.repository.*
import com.group29.eventhub.notification.service.NotificationService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@Service
class JourneyService(
    private val profileRepository: JourneyProfileRepository,
    private val stepRepository: JourneyStepRepository,
    private val alternativeRepository: JourneyAlternativeRepository,
    private val noticeRepository: ScheduleChangeNoticeRepository,
    private val sessionRepository: EventSessionRepository,
    private val eventService: EventService,
    private val notificationService: NotificationService,
    private val objectMapper: ObjectMapper
) {

    @Transactional(readOnly = true)
    fun getUserJourney(eventIdOrCode: String, userId: UUID): UserJourneyDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val profile = profileRepository.findByEventIdAndUserIdAndDeletedAtIsNullAndStatusNot(event.id, userId, "CANCELLED")
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Bạn chưa thiết lập lộ trình cho sự kiện này.")
        return buildJourneyDto(profile)
    }

    @Transactional
    fun setupJourney(eventIdOrCode: String, userId: UUID, request: SetupJourneyRequest): UserJourneyDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)

        val existing = profileRepository.findByEventIdAndUserIdAndDeletedAtIsNullAndStatusNot(event.id, userId, "CANCELLED")
        if (existing != null) {
            existing.status = "CANCELLED"
            existing.deletedAt = Instant.now()
            profileRepository.saveAndFlush(existing)
        }

        val topicsJson = objectMapper.writeValueAsString(request.topics)
        val profile = profileRepository.save(
            JourneyProfileEntity(
                id = UuidV7Generator.next(),
                eventId = event.id,
                userId = userId,
                goal = request.goal.trim(),
                topicsJson = topicsJson,
                availableTime = request.availableTime.trim(),
                priority = request.priority.trim(),
                status = "ACTIVE",
                progressPercent = 0
            )
        )

        val sessions = sessionRepository.findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(event.id)
        val generatedSteps = buildInitialSteps(profile, event.startTime, event.location, sessions, request.topics, request.goal)
        val savedSteps = stepRepository.saveAll(generatedSteps)

        detectAndGenerateAlternatives(savedSteps, sessions)
        recalculateProgress(profile, savedSteps)

        return buildJourneyDto(profile)
    }

    @Transactional
    fun checkInStep(userId: UUID, stepIdOrCode: String): JourneyStepDto {
        val (profile, step) = resolveOwnedStep(userId, stepIdOrCode)
        step.isCheckedIn = true
        if (step.progressStatus in setOf("LOCKED", "RECOMMENDED", "PLANNED")) {
            step.progressStatus = "IN_PROGRESS"
        }
        stepRepository.save(step)

        val allSteps = stepRepository.findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(profile.id)
        return toStepDto(step, allSteps, alternativeRepository.findAllByStepIdOrderByFitScoreDesc(step.id))
    }

    @Transactional
    fun completeStep(userId: UUID, stepIdOrCode: String): JourneyStepDto {
        val (profile, step) = resolveOwnedStep(userId, stepIdOrCode)
        if (step.requiresCheckIn && !step.isCheckedIn) {
            throw BusinessException(
                ErrorCode.BAD_REQUEST,
                "Bạn cần check-in có mặt tại địa điểm trước khi đánh dấu hoàn thành bước này."
            )
        }
        if (step.prerequisiteStepId != null) {
            val allSteps = stepRepository.findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(profile.id)
            val prereq = allSteps.find { it.id == step.prerequisiteStepId }
            if (prereq != null && prereq.progressStatus != "COMPLETED") {
                throw BusinessException(ErrorCode.BAD_REQUEST, "Vui lòng hoàn thành bước '${prereq.title}' trước.")
            }
        }

        step.progressStatus = "COMPLETED"
        stepRepository.save(step)

        val allSteps = stepRepository.findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(profile.id)
        recalculateProgress(profile, allSteps)

        return toStepDto(step, allSteps, alternativeRepository.findAllByStepIdOrderByFitScoreDesc(step.id))
    }

    @Transactional
    fun skipStep(userId: UUID, stepIdOrCode: String, request: SkipStepRequest): JourneyStepDto {
        val (profile, step) = resolveOwnedStep(userId, stepIdOrCode)
        if (step.isMandatory) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Không thể bỏ qua hoạt động bắt buộc trong sự kiện.")
        }
        step.progressStatus = "SKIPPED"
        step.skipReason = request.reason.trim()
        stepRepository.save(step)

        val allSteps = stepRepository.findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(profile.id)
        recalculateProgress(profile, allSteps)

        return toStepDto(step, allSteps, alternativeRepository.findAllByStepIdOrderByFitScoreDesc(step.id))
    }

    @Transactional
    fun applyAlternative(userId: UUID, stepIdOrCode: String, request: ApplyAlternativeRequest): UserJourneyDto {
        val (profile, step) = resolveOwnedStep(userId, stepIdOrCode)
        val alternatives = alternativeRepository.findAllByStepIdOrderByFitScoreDesc(step.id)
        val chosen = alternatives.find { it.id == request.alternativeId }
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy phương án thay thế.")

        step.sessionId = chosen.alternativeSessionId
        step.title = chosen.alternativeTitle
        step.location = chosen.alternativeLocation
        step.startTime = chosen.startTime
        step.endTime = chosen.endTime
        step.durationMinutes = Duration.between(chosen.startTime, chosen.endTime).toMinutes().toInt().coerceAtLeast(15)
        step.matchScore = chosen.fitScore
        step.recommendationReason = chosen.reason
        step.progressStatus = "PLANNED"
        stepRepository.save(step)

        alternatives.forEach {
            it.isApplied = (it.id == chosen.id)
        }
        alternativeRepository.saveAll(alternatives)

        if (profile.status == "NEEDS_UPDATE") {
            profile.status = "ACTIVE"
            profileRepository.save(profile)
        }
        return buildJourneyDto(profile)
    }

    @Transactional
    fun triggerScheduleChange(
        actorId: UUID,
        eventIdOrCode: String,
        request: ScheduleChangeRequest
    ): Map<String, Any> {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val sessions = sessionRepository.findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(event.id)
        val targetSession = if (!request.sessionId.isNullOrBlank()) {
            val sid = runCatching { UUID.fromString(request.sessionId) }.getOrNull()
            sessions.find { it.id == sid || it.legacyCode == request.sessionId }
        } else {
            sessions.firstOrNull { !it.isMandatory } ?: sessions.firstOrNull()
        } ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Sự kiện chưa có phiên lịch trình để điều chỉnh.")

        val oldStart = targetSession.startTime
        val newStart = oldStart.plus(request.delayMinutes, ChronoUnit.MINUTES)
        val newEnd = targetSession.endTime.plus(request.delayMinutes, ChronoUnit.MINUTES)

        targetSession.startTime = newStart
        targetSession.endTime = newEnd
        sessionRepository.save(targetSession)

        noticeRepository.save(
            ScheduleChangeNoticeEntity(
                id = UuidV7Generator.next(),
                eventId = event.id,
                sessionId = targetSession.id,
                changeSummary = request.changeSummary,
                oldStartTime = oldStart,
                newStartTime = newStart,
                createdBy = actorId
            )
        )

        val profiles = profileRepository.findAllByEventIdAndDeletedAtIsNullAndStatusNot(event.id, "CANCELLED")
        profiles.forEach { profile ->
            profile.status = "NEEDS_UPDATE"
            profileRepository.save(profile)

            val steps = stepRepository.findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(profile.id)
            steps.filter { it.sessionId == targetSession.id }.forEach { step ->
                step.startTime = newStart
                step.endTime = newEnd
                stepRepository.save(step)
            }

            notificationService.createAndPush(
                userId = profile.userId,
                type = "EVENT_UPDATE",
                title = "Lịch trình sự kiện vừa thay đổi",
                summary = "${targetSession.title}: ${request.changeSummary}. Hãy kiểm tra User Journey.",
                targetId = event.legacyCode ?: event.id.toString()
            )
        }

        return mapOf(
            "eventId" to event.id,
            "sessionId" to targetSession.id,
            "affectedJourneys" to profiles.size
        )
    }

    private fun buildInitialSteps(
        profile: JourneyProfileEntity,
        eventStart: Instant,
        eventLocation: String,
        sessions: List<EventSessionEntity>,
        topics: List<String>,
        goal: String
    ): List<JourneyStepEntity> {
        val steps = mutableListOf<JourneyStepEntity>()
        if (sessions.isEmpty()) {
            val s1Start = eventStart
            val s1End = s1Start.plus(30, ChronoUnit.MINUTES)
            steps.add(
                JourneyStepEntity(
                    id = UuidV7Generator.next(),
                    journeyId = profile.id,
                    eventId = profile.eventId,
                    stepOrder = 1,
                    title = "Check-in & Đón khách sự kiện",
                    location = eventLocation,
                    startTime = s1Start,
                    endTime = s1End,
                    durationMinutes = 30,
                    isMandatory = true,
                    progressStatus = "PLANNED",
                    matchScore = 100,
                    recommendationReason = "Bước bắt buộc xác thực tham dự sự kiện",
                    requiresCheckIn = true
                )
            )
            val s2Start = s1End.plus(15, ChronoUnit.MINUTES)
            val s2End = s2Start.plus(60, ChronoUnit.MINUTES)
            steps.add(
                JourneyStepEntity(
                    id = UuidV7Generator.next(),
                    journeyId = profile.id,
                    eventId = profile.eventId,
                    stepOrder = 2,
                    title = "Phiên chính & Kết nối chuyên đề: $goal",
                    location = eventLocation,
                    startTime = s2Start,
                    endTime = s2End,
                    durationMinutes = 60,
                    isMandatory = false,
                    progressStatus = "RECOMMENDED",
                    matchScore = 92,
                    recommendationReason = "Khớp với mục tiêu '$goal'",
                    requiresCheckIn = false
                )
            )
            return steps
        }

        val normalizedKeywords = (topics + goal).map { it.lowercase() }.filter { it.isNotBlank() }
        sessions.forEachIndexed { idx, session ->
            val text = "${session.title} ${session.room}".lowercase()
            val matchedTopic = normalizedKeywords.firstOrNull { text.contains(it) }
            val fit = when {
                session.isMandatory -> 96
                matchedTopic != null -> 94
                else -> 82
            }
            val reason = when {
                session.isMandatory -> "Hoạt động trọng tâm bắt buộc trong sự kiện"
                matchedTopic != null -> "Khớp với chủ đề quan tâm '$matchedTopic'"
                else -> "Đề xuất dựa trên ưu tiên: ${profile.priority}"
            }
            val duration = Duration.between(session.startTime, session.endTime).toMinutes().toInt().coerceAtLeast(15)
            steps.add(
                JourneyStepEntity(
                    id = UuidV7Generator.next(),
                    journeyId = profile.id,
                    eventId = profile.eventId,
                    sessionId = session.id,
                    stepOrder = idx + 1,
                    title = session.title,
                    location = session.room,
                    startTime = session.startTime,
                    endTime = session.endTime,
                    durationMinutes = duration,
                    isMandatory = session.isMandatory,
                    progressStatus = if (session.isMandatory) "PLANNED" else "RECOMMENDED",
                    matchScore = fit,
                    recommendationReason = reason,
                    requiresCheckIn = session.isMandatory
                )
            )
        }
        return steps
    }

    private fun detectAndGenerateAlternatives(
        steps: List<JourneyStepEntity>,
        sessions: List<EventSessionEntity>
    ) {
        val altList = mutableListOf<JourneyAlternativeEntity>()
        for (i in steps.indices) {
            for (j in i + 1 until steps.size) {
                val a = steps[i]
                val b = steps[j]
                if (overlaps(a.startTime, a.endTime, b.startTime, b.endTime)) {
                    val target = if (!b.isMandatory) b else a
                    val candidate = sessions.firstOrNull { s ->
                        steps.none { st -> overlaps(st.startTime, st.endTime, s.startTime, s.endTime) && st.id != target.id }
                    }
                    altList.add(
                        JourneyAlternativeEntity(
                            id = UuidV7Generator.next(),
                            stepId = target.id,
                            alternativeSessionId = candidate?.id,
                            alternativeTitle = candidate?.title ?: "Tham gia khung giờ bổ sung: ${target.title}",
                            alternativeLocation = candidate?.room ?: target.location,
                            startTime = candidate?.startTime ?: target.endTime.plus(15, ChronoUnit.MINUTES),
                            endTime = candidate?.endTime ?: target.endTime.plus(60, ChronoUnit.MINUTES),
                            reason = "Tránh trùng khung giờ trong lịch trình cá nhân",
                            fitScore = 88
                        )
                    )
                }
            }
        }
        if (altList.isNotEmpty()) {
            alternativeRepository.saveAll(altList)
        }
    }

    private fun recalculateProgress(profile: JourneyProfileEntity, steps: List<JourneyStepEntity>) {
        if (steps.isEmpty()) {
            profile.progressPercent = 0
        } else {
            val completedCount = steps.count { it.progressStatus == "COMPLETED" }
            val percent = ((completedCount * 100) / steps.size).coerceIn(0, 100)
            profile.progressPercent = percent
            if (percent == 100) {
                profile.status = "COMPLETED"
            }
        }
        profileRepository.save(profile)
    }

    private fun buildJourneyDto(profile: JourneyProfileEntity): UserJourneyDto {
        val steps = stepRepository.findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(profile.id)
        val altByStep = if (steps.isEmpty()) emptyMap() else {
            alternativeRepository.findAllByStepIdInOrderByFitScoreDesc(steps.map { it.id })
                .groupBy { it.stepId }
        }
        val topics = runCatching {
            objectMapper.readValue(profile.topicsJson, object : TypeReference<List<String>>() {})
        }.getOrDefault(emptyList())

        return UserJourneyDto(
            id = profile.id,
            legacyCode = profile.legacyCode,
            userId = profile.userId,
            eventId = profile.eventId,
            goal = profile.goal,
            topics = topics,
            availableTime = profile.availableTime,
            priority = profile.priority,
            status = profile.status,
            steps = steps.map { toStepDto(it, steps, altByStep[it.id].orEmpty()) },
            progressPercent = profile.progressPercent
        )
    }

    private fun toStepDto(
        step: JourneyStepEntity,
        allSteps: List<JourneyStepEntity>,
        alternatives: List<JourneyAlternativeEntity>
    ): JourneyStepDto {
        val hasConflict = step.progressStatus !in setOf("SKIPPED", "UNAVAILABLE") && allSteps.any { other ->
            other.id != step.id &&
                other.progressStatus !in setOf("SKIPPED", "UNAVAILABLE") &&
                overlaps(step.startTime, step.endTime, other.startTime, other.endTime)
        }
        return JourneyStepDto(
            id = step.id,
            legacyCode = step.legacyCode,
            journeyId = step.journeyId,
            eventId = step.eventId,
            sessionId = step.sessionId,
            stepOrder = step.stepOrder,
            title = step.title,
            location = step.location,
            startTimeMillis = step.startTime.toEpochMilli(),
            endTimeMillis = step.endTime.toEpochMilli(),
            durationMinutes = step.durationMinutes,
            isMandatory = step.isMandatory,
            progress = step.progressStatus,
            fitScore = step.matchScore,
            recommendationReason = step.recommendationReason ?: "",
            requiresCheckIn = step.requiresCheckIn,
            isCheckedIn = step.isCheckedIn,
            prerequisiteStepId = step.prerequisiteStepId,
            skipReason = step.skipReason,
            hasConflict = hasConflict,
            alternatives = alternatives.map { alt ->
                JourneyAlternativeDto(
                    id = alt.id,
                    alternativeSessionId = alt.alternativeSessionId,
                    alternativeTitle = alt.alternativeTitle,
                    alternativeLocation = alt.alternativeLocation,
                    startTimeMillis = alt.startTime.toEpochMilli(),
                    endTimeMillis = alt.endTime.toEpochMilli(),
                    reason = alt.reason,
                    fitScore = alt.fitScore,
                    isApplied = alt.isApplied
                )
            }
        )
    }

    private fun resolveOwnedStep(userId: UUID, stepIdOrCode: String): Pair<JourneyProfileEntity, JourneyStepEntity> {
        val uuid = runCatching { UUID.fromString(stepIdOrCode) }.getOrNull()
        val step = if (uuid != null) {
            stepRepository.findById(uuid).orElse(null)
        } else {
            stepRepository.findByLegacyCode(stepIdOrCode)
        } ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy bước hành trình.")

        val profile = profileRepository.findById(step.journeyId).orElse(null)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy hồ sơ hành trình.")
        if (profile.userId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        return profile to step
    }

    private fun overlaps(startA: Instant, endA: Instant, startB: Instant, endB: Instant): Boolean {
        return startA.isBefore(endB) && startB.isBefore(endA)
    }
}
