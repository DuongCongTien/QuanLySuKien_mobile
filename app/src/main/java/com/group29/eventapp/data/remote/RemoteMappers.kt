package com.group29.eventapp.data.remote

import com.group29.eventapp.data.model.*

object RemoteMappers {

    fun toEventStatus(raw: String?): EventStatus = when (raw?.uppercase()) {
        "DRAFT" -> EventStatus.Draft
        "PUBLISHED" -> EventStatus.Published
        "REGISTRATION_CLOSED" -> EventStatus.RegistrationClosed
        "ONGOING" -> EventStatus.Ongoing
        "COMPLETED", "ENDED" -> EventStatus.Completed
        "CANCELLED" -> EventStatus.Cancelled
        else -> EventStatus.Published
    }

    fun resolveEffectiveEventStatus(
        raw: String?,
        startTimeMillis: Long,
        endTimeMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): EventStatus {
        val base = toEventStatus(raw)
        if (base == EventStatus.Draft || base == EventStatus.Cancelled || base == EventStatus.Completed) {
            return base
        }
        if (endTimeMillis <= nowMillis) {
            return EventStatus.Completed
        }
        if (startTimeMillis <= nowMillis) {
            return EventStatus.Ongoing
        }
        if (base == EventStatus.Ongoing) {
            return EventStatus.Published
        }
        return base
    }

    fun fromEventStatus(status: EventStatus): String = when (status) {
        EventStatus.Draft -> "DRAFT"
        EventStatus.Published -> "PUBLISHED"
        EventStatus.RegistrationClosed -> "REGISTRATION_CLOSED"
        EventStatus.Ongoing -> "ONGOING"
        EventStatus.Completed -> "ENDED"
        EventStatus.Cancelled -> "CANCELLED"
    }

    fun EventSummaryDto.toModel(): EventModel = EventModel(
        id = id,
        title = title,
        description = description,
        category = category,
        location = location,
        isOnline = isOnline,
        startTime = startTimeMillis,
        endTime = endTimeMillis,
        capacity = capacity,
        registeredCount = registeredCount,
        status = resolveEffectiveEventStatus(status, startTimeMillis, endTimeMillis),
        organizerName = organizerName,
        speakerNames = emptyList(),
        requirements = requirements,
        sessions = emptyList(),
        isFeatured = isFeatured,
        coverUrl = coverUrl
    )

    fun EventDetailDto.toModel(): EventModel = EventModel(
        id = id,
        title = title,
        description = description,
        category = category,
        location = location,
        isOnline = isOnline,
        startTime = startTimeMillis,
        endTime = endTimeMillis,
        capacity = capacity,
        registeredCount = registeredCount,
        status = resolveEffectiveEventStatus(status, startTimeMillis, endTimeMillis),
        organizerName = organizerName,
        speakerNames = speakerNames,
        requirements = requirements,
        sessions = sessions.map {
            EventSessionModel(
                id = it.id,
                eventId = it.eventId,
                title = it.title,
                speaker = it.speaker,
                room = it.room,
                startTime = it.startTimeMillis,
                endTime = it.endTimeMillis,
                isMandatory = it.isMandatory
            )
        },
        isFeatured = isFeatured,
        coverUrl = coverUrl
    )

    fun RegistrationDto.toModel(): RegistrationModel = RegistrationModel(
        id = id,
        eventId = eventId,
        userId = userId,
        userName = userName,
        userEmail = userEmail,
        status = when (status.uppercase()) {
            "CANCELLED" -> RegistrationStatus.Cancelled
            "WAITLISTED" -> RegistrationStatus.Waitlisted
            else -> RegistrationStatus.Registered
        },
        checkInStatus = if (checkInStatus.uppercase() == "CHECKED_IN") {
            CheckInStatus.CheckedIn
        } else {
            CheckInStatus.NotCheckedIn
        },
        ticketCode = ticketCode,
        registeredAt = registeredAtMillis,
        checkInAt = checkInAtMillis
    )

    fun QuestDto.toModel(): QuestModel = QuestModel(
        id = id,
        eventId = eventId,
        title = title,
        description = description,
        points = points,
        maxAttempts = maxAttempts,
        verificationMethod = verificationMethod,
        status = when (status.uppercase()) {
            "DRAFT" -> QuestStatus.Draft
            "PUBLISHED" -> QuestStatus.Published
            "ACTIVE" -> QuestStatus.Active
            "EXPIRED" -> QuestStatus.Expired
            "DISABLED" -> QuestStatus.Disabled
            else -> QuestStatus.Active
        },
        completionStatus = when (completionStatus.uppercase()) {
            "PENDING_VERIFICATION" -> QuestCompletionStatus.PendingVerification
            "COMPLETED" -> QuestCompletionStatus.Completed
            "REJECTED" -> QuestCompletionStatus.Rejected
            else -> QuestCompletionStatus.InProgress
        }
    )

    fun SecretMissionDto.toModel(): SecretMissionModel = SecretMissionModel(
        id = id,
        eventId = eventId,
        title = title,
        description = description,
        hints = hints,
        unlockedHintsCount = unlockedHintsCount,
        targetAction = targetAction,
        rewardPoints = rewardPoints,
        badgeName = badgeName,
        assignmentStatus = when (assignmentStatus.uppercase()) {
            "LOCKED" -> MissionAssignmentStatus.Locked
            "AVAILABLE" -> MissionAssignmentStatus.Available
            "IN_PROGRESS" -> MissionAssignmentStatus.InProgress
            "PENDING_VERIFICATION", "PENDING" -> MissionAssignmentStatus.PendingVerification
            "COMPLETED", "APPROVED" -> MissionAssignmentStatus.Completed
            "REJECTED" -> MissionAssignmentStatus.Rejected
            "EXPIRED" -> MissionAssignmentStatus.Expired
            else -> MissionAssignmentStatus.Available
        },
        expiresAt = expiresAtMillis,
        evidenceSubmitted = evidenceSubmitted,
        evidenceFileUrl = evidenceFileUrl,
        rejectionReason = rejectionReason,
        isClaimed = isClaimed
    )

    fun OrganizerMissionSubmissionDto.toMissionModel(): SecretMissionModel = SecretMissionModel(
        id = missionId,
        eventId = eventId,
        title = "$missionTitle ($userName)",
        description = "Người gửi: $userName ($userEmail)",
        hints = emptyList(),
        unlockedHintsCount = 0,
        targetAction = targetAction,
        rewardPoints = rewardPoints,
        badgeName = badgeName,
        assignmentStatus = when (assignmentStatus.uppercase()) {
            "PENDING_VERIFICATION", "PENDING" -> MissionAssignmentStatus.PendingVerification
            "COMPLETED", "APPROVED" -> MissionAssignmentStatus.Completed
            "REJECTED" -> MissionAssignmentStatus.Rejected
            else -> MissionAssignmentStatus.InProgress
        },
        expiresAt = System.currentTimeMillis() + 3_600_000L,
        evidenceSubmitted = evidenceSubmitted,
        evidenceFileUrl = evidenceFileUrl,
        rejectionReason = rejectionReason,
        isClaimed = isClaimed
    )

    fun NetworkingMatchDto.toModel(): NetworkingMatchModel = NetworkingMatchModel(
        user = UserModel(
            id = user.id,
            name = user.name,
            email = user.email ?: "",
            title = user.title,
            company = user.company,
            bio = user.bio,
            interests = user.interests,
            goals = user.goals,
            skills = user.skills,
            eventId = user.eventId,
            matchScore = matchScore,
            matchReason = matchReason
        ),
        matchScore = matchScore,
        matchReason = matchReason,
        connectionStatus = when (connectionStatus.uppercase()) {
            "PENDING" -> ConnectionStatus.Pending
            "ACCEPTED" -> ConnectionStatus.Accepted
            "DECLINED" -> ConnectionStatus.Declined
            "BLOCKED" -> ConnectionStatus.Blocked
            else -> ConnectionStatus.None
        }
    )

    fun ChatMessageDto.toModel(): ChatMessageModel = ChatMessageModel(
        id = id,
        sender = sender,
        message = message,
        timestamp = timestampMillis,
        isFromAi = isFromAi,
        sourceReference = sourceReference
    )

    fun JourneyAlternativeDto.toModel(): JourneyAlternativeModel = JourneyAlternativeModel(
        id = id,
        alternativeSessionId = alternativeSessionId,
        alternativeTitle = alternativeTitle,
        alternativeLocation = alternativeLocation,
        startTime = startTimeMillis,
        endTime = endTimeMillis,
        reason = reason,
        fitScore = fitScore,
        isApplied = isApplied
    )

    fun JourneyStepDto.toModel(): JourneyStepModel = JourneyStepModel(
        id = id,
        journeyId = journeyId,
        eventId = eventId,
        title = title,
        location = location,
        startTime = startTimeMillis,
        endTime = endTimeMillis,
        durationMinutes = durationMinutes,
        isMandatory = isMandatory,
        progress = when (progress.uppercase()) {
            "LOCKED" -> JourneyStepProgress.Locked
            "RECOMMENDED" -> JourneyStepProgress.Recommended
            "PLANNED" -> JourneyStepProgress.Planned
            "IN_PROGRESS" -> JourneyStepProgress.InProgress
            "COMPLETED" -> JourneyStepProgress.Completed
            "SKIPPED" -> JourneyStepProgress.Skipped
            "UNAVAILABLE" -> JourneyStepProgress.Unavailable
            else -> JourneyStepProgress.Planned
        },
        fitScore = fitScore,
        recommendationReason = recommendationReason,
        requiresCheckIn = requiresCheckIn,
        isCheckedIn = isCheckedIn,
        prerequisiteStepId = prerequisiteStepId,
        skipReason = skipReason,
        hasConflict = hasConflict,
        alternatives = alternatives.map { it.toModel() }
    )

    fun UserJourneyDto.toModel(): UserJourneyModel = UserJourneyModel(
        id = id,
        userId = userId,
        eventId = eventId,
        goal = goal,
        topics = topics,
        availableTime = availableTime,
        priority = priority,
        status = when (status.uppercase()) {
            "DRAFT" -> UserJourneyStatus.Draft
            "ACTIVE" -> UserJourneyStatus.Active
            "PAUSED" -> UserJourneyStatus.Paused
            "NEEDS_UPDATE" -> UserJourneyStatus.NeedsUpdate
            "COMPLETED" -> UserJourneyStatus.Completed
            "CANCELLED" -> UserJourneyStatus.Cancelled
            else -> UserJourneyStatus.Active
        },
        steps = steps.map { it.toModel() },
        progressPercent = progressPercent
    )

    fun CapsuleAttachmentDto.toModel(): CapsuleAttachmentModel = CapsuleAttachmentModel(
        id = id,
        fileName = fileName,
        contentType = contentType,
        size = size,
        downloadUrl = downloadUrl,
        createdAt = createdAtMillis
    )

    fun CapsuleReplyDto.toModel(): CapsuleReplyModel = CapsuleReplyModel(
        id = id,
        capsuleId = capsuleId,
        authorUserId = authorUserId,
        authorName = authorName,
        content = content,
        createdAt = createdAtMillis
    )

    fun TimeCapsuleDto.toModel(): TimeCapsuleModel = TimeCapsuleModel(
        id = id,
        eventId = eventId,
        creatorId = creatorId,
        creatorName = creatorName,
        recipientName = recipientName,
        title = title,
        message = message,
        type = when (type.uppercase()) {
            "FRIEND" -> TimeCapsuleType.Friend
            "COMMUNITY" -> TimeCapsuleType.Community
            else -> TimeCapsuleType.Personal
        },
        status = when (status.uppercase()) {
            "DRAFT" -> TimeCapsuleStatus.Draft
            "UPCOMING", "SEALED" -> TimeCapsuleStatus.Sealed
            "LOCKED" -> TimeCapsuleStatus.Locked
            "AVAILABLE_TO_OPEN" -> TimeCapsuleStatus.AvailableToOpen
            "OPENED" -> TimeCapsuleStatus.Opened
            "ARCHIVED" -> TimeCapsuleStatus.Archived
            else -> TimeCapsuleStatus.Locked
        },
        createdAt = createdAtMillis,
        unlockAt = unlockAtMillis,
        openedAt = openedAtMillis,
        isPublic = isPublic,
        attachmentCount = attachmentCount,
        attachments = attachments.map { it.toModel() }
    )

    fun WaitlistEntryDto.toModel(): WaitlistEntryModel = WaitlistEntryModel(
        id = id,
        eventId = eventId,
        userId = userId,
        userName = userName,
        userEmail = userEmail,
        queuePosition = queuePosition,
        joinedAt = joinedAtMillis,
        status = when (status.uppercase()) {
            "WAITING" -> WaitlistEntryStatus.Waiting
            "OFFERED" -> WaitlistEntryStatus.Offered
            "REGISTERED" -> WaitlistEntryStatus.Registered
            "LEFT" -> WaitlistEntryStatus.Left
            "SKIPPED" -> WaitlistEntryStatus.Skipped
            "EXPIRED" -> WaitlistEntryStatus.Expired
            "CANCELLED" -> WaitlistEntryStatus.Cancelled
            else -> WaitlistEntryStatus.Waiting
        }
    )

    fun SeatOfferDto.toModel(): SeatOfferModel = SeatOfferModel(
        id = id,
        waitlistEntryId = waitlistEntryId,
        eventId = eventId,
        eventTitle = eventTitle,
        userId = userId,
        createdAt = createdAtMillis,
        expiresAt = expiresAtMillis,
        status = when (status.uppercase()) {
            "PENDING" -> SeatOfferStatus.Pending
            "ACCEPTED" -> SeatOfferStatus.Accepted
            "DECLINED" -> SeatOfferStatus.Declined
            "EXPIRED" -> SeatOfferStatus.Expired
            "REVOKED" -> SeatOfferStatus.Revoked
            else -> SeatOfferStatus.Pending
        }
    )

    fun NotificationDto.toModel(): NotificationModel = NotificationModel(
        id = id,
        title = title,
        summary = summary,
        type = when (type.uppercase()) {
            "EVENT_UPDATE" -> NotificationType.EventUpdate
            "MISSION" -> NotificationType.Mission
            "TIME_CAPSULE" -> NotificationType.TimeCapsule
            "SEAT_OFFER" -> NotificationType.SeatOffer
            "NETWORKING" -> NotificationType.Networking
            else -> NotificationType.System
        },
        timestamp = timestampMillis,
        isRead = isRead,
        targetId = targetId
    )

    fun MapMarkerDto.toModel(): MapMarkerModel = MapMarkerModel(
        id = id,
        title = title,
        category = category,
        xPercent = xPercent,
        yPercent = yPercent,
        currentActivity = currentActivity
    )

    fun EventMemoryDto.toModel(): EventMemoryModel = EventMemoryModel(
        id = id,
        eventId = eventId,
        eventTitle = eventTitle,
        checkInTime = checkInTimeMillis,
        completedQuestsCount = completedQuestsCount,
        earnedPoints = earnedPoints,
        badgeName = badgeName,
        certificateTitle = certificateTitle,
        connectedUsers = connectedUsers,
        isPublic = isPublic
    )
}
