package com.group29.eventhub.mission

import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.common.audit.AuditLogService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.storage.StorageService
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.mission.dto.ReviewMissionRequest
import com.group29.eventhub.mission.entity.MissionSubmissionEntity
import com.group29.eventhub.mission.entity.SecretMissionEntity
import com.group29.eventhub.mission.entity.SecretMissionHintEntity
import com.group29.eventhub.mission.repository.MissionSubmissionRepository
import com.group29.eventhub.mission.repository.SecretMissionHintRepository
import com.group29.eventhub.mission.repository.SecretMissionRepository
import com.group29.eventhub.mission.service.MissionService
import com.group29.eventhub.notification.service.NotificationService
import com.group29.eventhub.quest.entity.BadgeEntity
import com.group29.eventhub.quest.repository.BadgeRepository
import com.group29.eventhub.quest.repository.ExpLedgerRepository
import com.group29.eventhub.quest.repository.UserBadgeRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional
import java.util.UUID

class MissionServiceTest {

    private val missionRepository: SecretMissionRepository = mock()
    private val hintRepository: SecretMissionHintRepository = mock()
    private val submissionRepository: MissionSubmissionRepository = mock()
    private val eventService: EventService = mock()
    private val expLedgerRepository: ExpLedgerRepository = mock()
    private val badgeRepository: BadgeRepository = mock()
    private val userBadgeRepository: UserBadgeRepository = mock()
    private val userRepository: UserRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val notificationService: NotificationService = mock()
    private val storageService: StorageService = mock()
    private val auditLogService: AuditLogService = mock()

    private lateinit var missionService: MissionService

    @BeforeEach
    fun setup() {
        missionService = MissionService(
            missionRepository, hintRepository, submissionRepository,
            eventService, expLedgerRepository, badgeRepository, userBadgeRepository,
            userRepository, userProfileRepository, notificationService,
            storageService, auditLogService
        )
    }

    @Test
    fun `unlockHint reveals only unlocked hints and updates status to IN_PROGRESS`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val missionId = UUID.randomUUID()
        val mission = SecretMissionEntity(
            id = missionId, eventId = eventId, title = "Mật vụ QR",
            description = "Desc", targetAction = "Quét mã", rewardPoints = 200,
            badgeName = "Thám tử AI", deadlineAt = Instant.now().plus(2, ChronoUnit.HOURS)
        )
        val hints = listOf(
            SecretMissionHintEntity(missionId = missionId, hintLevel = 1, hintText = "Gợi ý 1"),
            SecretMissionHintEntity(missionId = missionId, hintLevel = 2, hintText = "Gợi ý 2")
        )
        val submission = MissionSubmissionEntity(
            missionId = missionId, userId = userId, unlockedHintsCount = 0, status = "AVAILABLE"
        )

        whenever(missionRepository.findByIdAndDeletedAtIsNull(missionId)).thenReturn(mission)
        whenever(hintRepository.findAllByMissionIdOrderByHintLevelAsc(missionId)).thenReturn(hints)
        whenever(submissionRepository.findByMissionIdAndUserIdAndDeletedAtIsNull(missionId, userId)).thenReturn(submission)
        whenever(submissionRepository.save(any())).thenAnswer { it.arguments[0] }

        val result = missionService.unlockHint(userId, missionId.toString())

        assertEquals(1, result.unlockedHintsCount)
        assertEquals(2, result.totalHintsCount)
        assertEquals(listOf("Gợi ý 1"), result.hints)
        assertEquals("IN_PROGRESS", result.assignmentStatus)
    }

    @Test
    fun `claimReward awards EXP and badge once then rejects second claim`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val missionId = UUID.randomUUID()
        val badgeId = UUID.randomUUID()
        val mission = SecretMissionEntity(
            id = missionId, eventId = eventId, title = "Mật vụ",
            description = "Desc", targetAction = "Action", rewardPoints = 250,
            badgeName = "Thám tử AI", deadlineAt = Instant.now().plus(2, ChronoUnit.HOURS)
        )
        val submission = MissionSubmissionEntity(
            missionId = missionId, userId = userId, status = "APPROVED", rewardClaimed = false
        )

        whenever(missionRepository.findByIdAndDeletedAtIsNull(missionId)).thenReturn(mission)
        whenever(submissionRepository.findByMissionIdAndUserIdAndDeletedAtIsNull(missionId, userId)).thenReturn(submission)
        whenever(expLedgerRepository.existsBySourceTypeAndSourceIdAndUserId("SECRET_MISSION", missionId, userId)).thenReturn(false)
        whenever(expLedgerRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(badgeRepository.findByName("Thám tử AI")).thenReturn(
            BadgeEntity(id = badgeId, name = "Thám tử AI", description = "Desc", iconName = "ic")
        )
        whenever(userBadgeRepository.existsByUserIdAndBadgeId(userId, badgeId)).thenReturn(false)
        whenever(userBadgeRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(submissionRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(hintRepository.findAllByMissionIdOrderByHintLevelAsc(missionId)).thenReturn(emptyList())

        val claimed = missionService.claimReward(userId, missionId.toString())
        assertTrue(claimed.isClaimed)
        verify(expLedgerRepository, times(1)).save(any())
        verify(userBadgeRepository, times(1)).save(any())

        assertThrows(BusinessException::class.java) {
            missionService.claimReward(userId, missionId.toString())
        }
    }

    @Test
    fun `reviewSubmission requires rejection reason and notifies attendee when approved`() {
        val organizerId = UUID.randomUUID()
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val missionId = UUID.randomUUID()
        val submissionId = UUID.randomUUID()

        val mission = SecretMissionEntity(
            id = missionId, eventId = eventId, title = "Mật vụ",
            description = "Desc", targetAction = "Action", rewardPoints = 150,
            badgeName = "B", deadlineAt = Instant.now().plus(2, ChronoUnit.HOURS)
        )
        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = organizerId,
            organizerDisplayName = "BTC", title = "Ev", location = "DN",
            startTime = Instant.now(), endTime = Instant.now().plus(3, ChronoUnit.HOURS), capacity = 100
        )
        val submission = MissionSubmissionEntity(
            id = submissionId, missionId = missionId, userId = userId,
            status = "PENDING", evidenceText = "Ảnh check-in"
        )

        whenever(submissionRepository.findByIdAndDeletedAtIsNull(submissionId)).thenReturn(submission)
        whenever(missionRepository.findByIdAndDeletedAtIsNull(missionId)).thenReturn(mission)
        whenever(eventService.resolveEventEntity(eventId.toString())).thenReturn(event)
        whenever(submissionRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(userRepository.findById(userId)).thenReturn(Optional.of(UserEntity(id = userId, email = "a@test.vn", passwordHash = "h")))
        whenever(userProfileRepository.findById(userId)).thenReturn(Optional.of(UserProfileEntity(userId = userId, fullName = "Nguyễn Văn A")))

        assertThrows(BusinessException::class.java) {
            missionService.reviewSubmission(organizerId, submissionId, ReviewMissionRequest(approved = false, rejectionReason = ""))
        }

        val approved = missionService.reviewSubmission(
            organizerId, submissionId, ReviewMissionRequest(approved = true)
        )
        assertEquals("COMPLETED", approved.assignmentStatus)
        verify(notificationService, times(1)).createAndPush(
            eq(userId), eq("MISSION"), any(), any(), anyOrNull(), anyOrNull()
        )
    }
}
