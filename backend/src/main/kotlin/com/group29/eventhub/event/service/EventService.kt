package com.group29.eventhub.event.service

import com.group29.eventhub.assistant.entity.AiQuickSuggestionEntity
import com.group29.eventhub.assistant.repository.AiQuickSuggestionRepository
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.common.dto.PagedResponse
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.common.util.VietnameseTextNormalizer
import com.group29.eventhub.event.dto.*
import com.group29.eventhub.event.entity.*
import com.group29.eventhub.event.repository.*
import com.group29.eventhub.map.entity.MapMarkerEntity
import com.group29.eventhub.map.repository.MapMarkerRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Service
class EventService(
    private val categoryRepository: CategoryRepository,
    private val eventRepository: EventRepository,
    private val sessionRepository: EventSessionRepository,
    private val speakerRepository: SpeakerRepository,
    private val eventSpeakerRepository: EventSpeakerRepository,
    private val eventUtilityRepository: EventUtilityRepository,
    private val registrationRepository: RegistrationRepository,
    private val userProfileRepository: UserProfileRepository,
    private val aiQuickSuggestionRepository: AiQuickSuggestionRepository,
    private val mapMarkerRepository: MapMarkerRepository
) {

    @Transactional(readOnly = true)
    fun getCategories(): List<CategoryDto> {
        return categoryRepository.findAllByOrderBySortOrderAsc().map {
            CategoryDto(id = it.id, slug = it.slug, name = it.name, iconName = it.iconName)
        }
    }

    @Transactional(readOnly = true)
    fun getHomeFeed(category: String?): HomeFeedDto {
        val categories = getCategories()
        val categoryMap = categories.associateBy { it.id }

        val now = Instant.now()
        val visibleEvents = eventRepository.findAllByStatusNotAndDeletedAtIsNullOrderByStartTimeAscIdAsc("DRAFT")
            .filter { !EventTimeStatusResolver.isHiddenEnded(it.status, it.startTime, it.endTime, now) }
            .filter { category.isNullOrBlank() || category == "Tất cả" || categoryMap[it.categoryId]?.name == category }

        val summaries = visibleEvents.map { toSummary(it, categoryMap[it.categoryId]?.name ?: "Khác", now) }
        val featured = summaries.filter { it.isFeatured }.ifEmpty { summaries.take(2) }
        val recommended = summaries
            .filter { it.status == "ONGOING" || it.status == "PUBLISHED" }
            .sortedBy { if (it.status == "ONGOING") 0 else 1 }
            .ifEmpty { summaries }
        val upcoming = summaries
            .filter { it.status == "ONGOING" || it.status == "PUBLISHED" || it.status == "REGISTRATION_CLOSED" }
            .sortedBy { if (it.status == "ONGOING") 0 else 1 }
            .ifEmpty { summaries }

        return HomeFeedDto(
            categories = categories,
            featuredEvents = featured,
            recommendedEvents = recommended,
            upcomingEvents = upcoming
        )
    }

    @Transactional(readOnly = true)
    fun searchEvents(
        query: String?,
        category: String?,
        status: String?,
        isOnline: Boolean?,
        location: String?,
        fromMillis: Long?,
        toMillis: Long?,
        page: Int,
        size: Int
    ): PagedResponse<EventSummaryDto> {
        val categoryMap = categoryRepository.findAll().associateBy { it.id }
        val normalizedQuery = query?.takeIf { it.isNotBlank() }?.let { VietnameseTextNormalizer.normalizeForSearch(it) }
        val normalizedLocation = location?.takeIf { it.isNotBlank() }?.let { VietnameseTextNormalizer.normalizeForSearch(it) }
        val cleanCategory = category?.takeIf { it.isNotBlank() && it != "Tất cả" }
        val cleanStatus = status?.takeIf { it.isNotBlank() }?.uppercase()
        val fromInstant = fromMillis?.let { Instant.ofEpochMilli(it) }
        val toInstant = toMillis?.let { Instant.ofEpochMilli(it) }

        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 50))
        val pageResult = eventRepository.searchEvents(
            normalizedQuery = normalizedQuery,
            categoryName = cleanCategory,
            status = cleanStatus,
            isOnline = isOnline,
            locationFilter = normalizedLocation,
            fromTime = fromInstant,
            toTime = toInstant,
            pageable = pageable
        )

        val mapped = pageResult.map { toSummary(it, categoryMap[it.categoryId]?.name ?: "Khác") }
        return PagedResponse.from(mapped)
    }

    @Transactional(readOnly = true)
    fun getEventDetail(idOrCode: String, currentUserId: UUID?): EventDetailDto {
        val event = resolveEventEntity(idOrCode)
        val categoryName = categoryRepository.findById(event.categoryId).map { it.name }.orElse("Khác")
        val sessions = sessionRepository.findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(event.id)
            .map {
                EventSessionDto(
                    id = it.id,
                    legacyCode = it.legacyCode,
                    eventId = it.eventId,
                    title = it.title,
                    speaker = it.speakerName,
                    room = it.room,
                    startTimeMillis = it.startTime.toEpochMilli(),
                    endTimeMillis = it.endTime.toEpochMilli(),
                    isMandatory = it.isMandatory
                )
            }

        val eventSpeakers = eventSpeakerRepository.findAllByIdEventIdOrderBySortOrderAsc(event.id)
        val speakerIds = eventSpeakers.map { it.id.speakerId }
        val speakerMap = if (speakerIds.isEmpty()) emptyMap() else speakerRepository.findAllById(speakerIds).associateBy { it.id }
        val speakers = eventSpeakers.mapNotNull { es ->
            speakerMap[es.id.speakerId]?.let { sp ->
                SpeakerDto(
                    id = sp.id,
                    fullName = sp.fullName,
                    titleOrg = sp.titleOrg,
                    bio = sp.bio,
                    avatarUrl = sp.avatarUrl,
                    role = es.speakerRole
                )
            }
        }

        val utilities = eventUtilityRepository.findById(event.id).map {
            EventUtilitiesDto(
                enableMap = it.enableMap,
                enableQuests = it.enableQuests,
                enableAi = it.enableAi,
                enableCapsule = it.enableCapsule,
                enableJourney = it.enableJourney,
                enableSecretMission = it.enableSecretMission,
                enableWaitlist = it.enableWaitlist
            )
        }.orElse(EventUtilitiesDto())

        val userReg = if (currentUserId != null) {
            registrationRepository.findActiveByUserIdAndEventId(currentUserId, event.id)
        } else null

        val now = Instant.now()
        val effectiveStatus = EventTimeStatusResolver.resolveEffectiveStatus(event.status, event.startTime, event.endTime, now)

        val ctaStatus = when {
            effectiveStatus in setOf("ENDED", "CANCELLED") -> CtaStatus.ENDED
            userReg != null -> CtaStatus.REGISTERED
            effectiveStatus == "REGISTRATION_CLOSED" || event.registeredCount >= event.capacity -> CtaStatus.WAITLIST
            else -> CtaStatus.CAN_REGISTER
        }

        val speakerNames = if (speakers.isNotEmpty()) {
            speakers.map { if (it.titleOrg.isNullOrBlank()) it.fullName else "${it.fullName} (${it.titleOrg})" }
        } else {
            sessions.map { it.speaker }.distinct()
        }

        val eventFaqs = aiQuickSuggestionRepository.findAllByEventIdOrderBySortOrderAsc(event.id)
            .filter { it.isActive }
            .map {
                EventFaqDto(
                    id = it.id,
                    category = it.category,
                    question = it.questionText,
                    answer = it.answerText
                )
            }

        return EventDetailDto(
            id = event.id,
            legacyCode = event.legacyCode,
            title = event.title,
            description = event.description.orEmpty(),
            category = categoryName,
            coverUrl = event.coverUrl,
            location = event.location,
            isOnline = event.isOnline,
            startTimeMillis = event.startTime.toEpochMilli(),
            endTimeMillis = event.endTime.toEpochMilli(),
            capacity = event.capacity,
            registeredCount = event.registeredCount,
            ticketPrice = event.ticketPrice,
            status = effectiveStatus,
            organizerId = event.organizerId,
            organizerName = event.organizerDisplayName,
            speakerNames = speakerNames,
            speakers = speakers,
            requirements = event.requirements.orEmpty(),
            isFeatured = event.isFeatured,
            sessions = sessions,
            utilities = utilities,
            ctaStatus = ctaStatus,
            userTicketCode = userReg?.ticketCode,
            faqs = eventFaqs
        )
    }

    @Transactional
    fun createEvent(organizerId: UUID, request: CreateEventRequest): EventDetailDto {
        if (request.endTimeMillis < request.startTimeMillis) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Thời gian kết thúc phải lớn hơn thời gian bắt đầu.")
        }

        val category = categoryRepository.findByNameIgnoreCase(request.category.trim())
            ?: categoryRepository.findBySlug(request.category.trim())
            ?: categoryRepository.findAllByOrderBySortOrderAsc().firstOrNull()
            ?: throw BusinessException(ErrorCode.BAD_REQUEST, "Không tìm thấy danh mục sự kiện.")

        val orgName = userProfileRepository.findById(organizerId).map { it.fullName }.orElse("Ban tổ chức")
        val startInstant = Instant.ofEpochMilli(request.startTimeMillis)
        val endInstant = Instant.ofEpochMilli(request.endTimeMillis)
        val requestedStatus = request.status.uppercase().takeIf {
            it in setOf("DRAFT", "PUBLISHED", "REGISTRATION_CLOSED", "ONGOING", "ENDED", "CANCELLED")
        } ?: "DRAFT"
        val normalizedStatus = EventTimeStatusResolver.resolveEffectiveStatus(requestedStatus, startInstant, endInstant)

        val event = eventRepository.save(
            EventEntity(
                id = UuidV7Generator.next(),
                categoryId = category.id,
                organizerId = organizerId,
                organizerDisplayName = orgName,
                title = request.title.trim(),
                description = request.description?.trim(),
                coverUrl = request.coverUrl,
                location = request.location.trim(),
                isOnline = request.isOnline,
                startTime = startInstant,
                endTime = endInstant,
                capacity = request.capacity,
                ticketPrice = request.ticketPrice,
                status = normalizedStatus,
                isFeatured = request.isFeatured,
                requirements = request.requirements?.trim()
            )
        )

        eventUtilityRepository.save(
            EventUtilityEntity(
                eventId = event.id,
                enableMap = request.utilities.enableMap,
                enableQuests = request.utilities.enableQuests,
                enableAi = request.utilities.enableAi,
                enableCapsule = request.utilities.enableCapsule,
                enableJourney = request.utilities.enableJourney,
                enableSecretMission = request.utilities.enableSecretMission,
                enableWaitlist = request.utilities.enableWaitlist
            )
        )

        saveSpeakers(event.id, request.speakers)
        saveSessions(event.id, request.sessions)
        saveFaqs(event.id, event.title, request.faqs)
        saveMapMarkers(event.id, request.mapMarkers)

        return getEventDetail(event.id.toString(), organizerId)
    }

    @Transactional
    fun updateEvent(organizerId: UUID, idOrCode: String, request: UpdateEventRequest): EventDetailDto {
        val event = resolveEventEntity(idOrCode)
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Chỉ Ban tổ chức sở hữu sự kiện mới có quyền chỉnh sửa.")
        }
        if (request.endTimeMillis < request.startTimeMillis) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Thời gian kết thúc phải lớn hơn thời gian bắt đầu.")
        }
        if (request.capacity < event.registeredCount) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Sức chứa không thể nhỏ hơn số người đã đăng ký (${event.registeredCount}).")
        }

        val category = categoryRepository.findByNameIgnoreCase(request.category.trim())
            ?: categoryRepository.findBySlug(request.category.trim())
            ?: categoryRepository.findById(event.categoryId).orElseThrow()

        event.categoryId = category.id
        event.title = request.title.trim()
        event.description = request.description?.trim()
        event.coverUrl = request.coverUrl ?: event.coverUrl
        event.location = request.location.trim()
        event.isOnline = request.isOnline
        event.startTime = Instant.ofEpochMilli(request.startTimeMillis)
        event.endTime = Instant.ofEpochMilli(request.endTimeMillis)
        event.capacity = request.capacity
        event.ticketPrice = request.ticketPrice
        event.isFeatured = request.isFeatured
        event.requirements = request.requirements?.trim()
        val rawStatus = request.status?.takeIf { it.isNotBlank() }?.uppercase() ?: event.status
        event.status = EventTimeStatusResolver.resolveEffectiveStatus(rawStatus, event.startTime, event.endTime)
        eventRepository.save(event)

        request.utilities?.let { u ->
            val util = eventUtilityRepository.findById(event.id).orElse(EventUtilityEntity(eventId = event.id))
            util.enableMap = u.enableMap
            util.enableQuests = u.enableQuests
            util.enableAi = u.enableAi
            util.enableCapsule = u.enableCapsule
            util.enableJourney = u.enableJourney
            util.enableSecretMission = u.enableSecretMission
            util.enableWaitlist = u.enableWaitlist
            eventUtilityRepository.save(util)
        }

        request.speakers?.let { newSpeakers ->
            val oldLinks = eventSpeakerRepository.findAllByIdEventIdOrderBySortOrderAsc(event.id)
            if (oldLinks.isNotEmpty()) {
                eventSpeakerRepository.deleteAll(oldLinks)
            }
            saveSpeakers(event.id, newSpeakers)
        }

        request.sessions?.let { newSessions ->
            val oldSessions = sessionRepository.findAllByEventIdAndDeletedAtIsNullOrderBySortOrderAscStartTimeAsc(event.id)
            val now = Instant.now()
            oldSessions.forEach { it.deletedAt = now }
            sessionRepository.saveAll(oldSessions)
            saveSessions(event.id, newSessions)
        }

        request.faqs?.let { newFaqs ->
            val oldFaqs = aiQuickSuggestionRepository.findAllByEventIdOrderBySortOrderAsc(event.id)
            if (oldFaqs.isNotEmpty()) {
                aiQuickSuggestionRepository.deleteAll(oldFaqs)
            }
            saveFaqs(event.id, event.title, newFaqs)
        }

        request.mapMarkers?.let { newMarkers ->
            val oldMarkers = mapMarkerRepository.findAllByEventIdOrderByCreatedAtAsc(event.id)
            if (oldMarkers.isNotEmpty()) {
                mapMarkerRepository.deleteAll(oldMarkers)
            }
            saveMapMarkers(event.id, newMarkers)
        }

        return getEventDetail(event.id.toString(), organizerId)
    }

    @Transactional
    fun changeEventStatus(organizerId: UUID, idOrCode: String, newStatus: String): EventDetailDto {
        val event = resolveEventEntity(idOrCode)
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Chỉ Ban tổ chức sở hữu sự kiện mới có quyền cập nhật trạng thái.")
        }
        event.status = EventTimeStatusResolver.resolveEffectiveStatus(newStatus, event.startTime, event.endTime)
        eventRepository.save(event)
        return getEventDetail(event.id.toString(), organizerId)
    }

    private fun saveSpeakers(eventId: UUID, speakers: List<CreateSpeakerInput>) {
        speakers.forEachIndexed { idx, sp ->
            val name = sp.fullName.trim()
            if (name.isNotBlank()) {
                val savedSpeaker = speakerRepository.save(
                    SpeakerEntity(
                        id = UuidV7Generator.next(),
                        fullName = name.take(150),
                        titleOrg = sp.titleOrg?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                        bio = sp.bio?.trim()?.takeIf { it.isNotBlank() }?.take(1000)
                    )
                )
                eventSpeakerRepository.save(
                    EventSpeakerEntity(
                        id = EventSpeakerId(eventId = eventId, speakerId = savedSpeaker.id),
                        speakerRole = sp.role.trim().ifBlank { "Diễn giả" }.take(80),
                        sortOrder = idx + 1
                    )
                )
            }
        }
    }

    private fun saveSessions(eventId: UUID, sessions: List<CreateSessionInput>) {
        sessions.forEachIndexed { idx, s ->
            if (s.title.isNotBlank()) {
                val safeEnd = maxOf(s.endTimeMillis, s.startTimeMillis)
                sessionRepository.save(
                    EventSessionEntity(
                        id = UuidV7Generator.next(),
                        eventId = eventId,
                        title = s.title.trim(),
                        speakerName = s.speaker.trim().ifBlank { "Ban tổ chức" },
                        room = s.room.trim().ifBlank { "Hội trường chính" },
                        startTime = Instant.ofEpochMilli(s.startTimeMillis),
                        endTime = Instant.ofEpochMilli(safeEnd),
                        isMandatory = s.isMandatory,
                        sortOrder = idx + 1
                    )
                )
            }
        }
    }

    private fun saveFaqs(eventId: UUID, eventTitle: String, faqs: List<CreateFaqInput>) {
        faqs.forEachIndexed { idx, f ->
            if (f.question.isNotBlank() && f.answer.isNotBlank()) {
                aiQuickSuggestionRepository.save(
                    AiQuickSuggestionEntity(
                        id = UuidV7Generator.next(),
                        eventId = eventId,
                        category = f.category.trim().ifBlank { "Thông tin sự kiện" },
                        questionText = f.question.trim().take(300),
                        answerText = f.answer.trim(),
                        sourceReference = "FAQ - ${eventTitle.take(180)}",
                        sortOrder = idx + 1,
                        isActive = true
                    )
                )
            }
        }
    }

    private fun saveMapMarkers(eventId: UUID, markers: List<CreateMapMarkerInput>) {
        val validTypes = setOf("STAGE", "ROOM", "BOOTH", "FOOD", "WC", "SUPPORT", "EXIT")
        markers.forEach { m ->
            if (m.title.isNotBlank()) {
                val type = m.markerType.trim().uppercase().takeIf { it in validTypes } ?: "ROOM"
                val x = m.xPercent.coerceIn(0.05, 0.95)
                val y = m.yPercent.coerceIn(0.08, 0.92)
                mapMarkerRepository.save(
                    MapMarkerEntity(
                        id = UuidV7Generator.next(),
                        eventId = eventId,
                        title = m.title.trim().take(200),
                        markerType = type,
                        xPercent = BigDecimal.valueOf(x),
                        yPercent = BigDecimal.valueOf(y),
                        currentActivity = m.currentActivity.trim().ifBlank { "Đang mở cửa" }.take(300)
                    )
                )
            }
        }
    }

    fun resolveEventEntity(idOrCode: String): EventEntity {
        val uuid = runCatching { UUID.fromString(idOrCode) }.getOrNull()
        val found = if (uuid != null) {
            eventRepository.findByIdAndDeletedAtIsNull(uuid)
        } else {
            eventRepository.findByLegacyCodeAndDeletedAtIsNull(idOrCode)
        }
        return found ?: throw BusinessException(ErrorCode.EVENT_NOT_FOUND)
    }

    fun toSummary(entity: EventEntity, categoryName: String): EventSummaryDto =
        toSummary(entity, categoryName, Instant.now())

    fun toSummary(entity: EventEntity, categoryName: String, now: Instant): EventSummaryDto {
        val effectiveStatus = EventTimeStatusResolver.resolveEffectiveStatus(
            rawStatus = entity.status,
            startTime = entity.startTime,
            endTime = entity.endTime,
            now = now
        )
        return EventSummaryDto(
            id = entity.id,
            legacyCode = entity.legacyCode,
            title = entity.title,
            description = entity.description.orEmpty(),
            category = categoryName,
            coverUrl = entity.coverUrl,
            location = entity.location,
            isOnline = entity.isOnline,
            startTimeMillis = entity.startTime.toEpochMilli(),
            endTimeMillis = entity.endTime.toEpochMilli(),
            capacity = entity.capacity,
            registeredCount = entity.registeredCount,
            ticketPrice = entity.ticketPrice,
            status = effectiveStatus,
            organizerId = entity.organizerId,
            organizerName = entity.organizerDisplayName,
            isFeatured = entity.isFeatured,
            requirements = entity.requirements.orEmpty()
        )
    }
}
