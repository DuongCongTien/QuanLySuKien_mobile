package com.group29.eventhub.capsule

import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.capsule.dto.CreateTimeCapsuleRequest
import com.group29.eventhub.capsule.entity.CapsuleEntity
import com.group29.eventhub.capsule.repository.CapsuleRecipientRepository
import com.group29.eventhub.capsule.repository.CapsuleRepository
import com.group29.eventhub.capsule.service.CapsuleService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.notification.service.NotificationService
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

class CapsuleServiceTest {

    private val capsuleRepository: CapsuleRepository = mock()
    private val recipientRepository: CapsuleRecipientRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val userRepository: UserRepository = mock()
    private val eventService: EventService = mock()
    private val expLedgerRepository: ExpLedgerRepository = mock()
    private val badgeRepository: BadgeRepository = mock()
    private val userBadgeRepository: UserBadgeRepository = mock()
    private val notificationService: NotificationService = mock()

    private lateinit var capsuleService: CapsuleService

    @BeforeEach
    fun setup() {
        capsuleService = CapsuleService(
            capsuleRepository, recipientRepository, userProfileRepository, userRepository,
            eventService, expLedgerRepository, badgeRepository, userBadgeRepository, notificationService
        )
    }

    @Test
    fun `createCapsule rejects unlockAt in the past`() {
        val userId = UUID.randomUUID()
        val req = CreateTimeCapsuleRequest(
            eventId = "event_2",
            type = "PERSONAL",
            title = "Gửi tương lai",
            message = "Hello",
            unlockAtMillis = Instant.now().minus(1, ChronoUnit.HOURS).toEpochMilli()
        )

        assertThrows(BusinessException::class.java) {
            capsuleService.createCapsule(userId, req)
        }
    }

    @Test
    fun `capsule hides sealed content before unlockAt and opens when due`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val capsuleId = UUID.randomUUID()

        val lockedCapsule = CapsuleEntity(
            id = capsuleId, eventId = eventId, creatorId = userId,
            type = "PERSONAL", title = "Bí mật", content = "Nội dung bí mật thật",
            unlockAt = Instant.now().plus(2, ChronoUnit.HOURS), status = "LOCKED"
        )

        whenever(capsuleRepository.findByIdAndDeletedAtIsNull(capsuleId)).thenReturn(lockedCapsule)
        whenever(recipientRepository.findAllByCapsuleId(capsuleId)).thenReturn(emptyList())
        whenever(userProfileRepository.findById(userId)).thenReturn(Optional.empty())

        val detail = capsuleService.getCapsuleById(userId, capsuleId.toString())
        assertTrue(detail.isLocked)
        assertFalse(detail.message.contains("Nội dung bí mật thật"))

        assertThrows(BusinessException::class.java) {
            capsuleService.openCapsule(userId, capsuleId.toString())
        }

        // Now set unlockAt in the past -> allow opening and award EXP
        lockedCapsule.unlockAt = Instant.now().minus(1, ChronoUnit.MINUTES)
        whenever(capsuleRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(expLedgerRepository.existsBySourceTypeAndSourceIdAndUserId("CAPSULE", capsuleId, userId)).thenReturn(false)
        whenever(expLedgerRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(badgeRepository.findByName(any())).thenReturn(null)

        val opened = capsuleService.openCapsule(userId, capsuleId.toString())
        assertEquals("OPENED", opened.status)
        assertFalse(opened.isLocked)
        assertEquals("Nội dung bí mật thật", opened.message)
        verify(expLedgerRepository, times(1)).save(any())
    }
}
