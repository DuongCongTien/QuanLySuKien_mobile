package com.group29.eventhub.notification

import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.auth.entity.DeviceTokenEntity
import com.group29.eventhub.auth.dto.RegisterDeviceTokenRequest
import com.group29.eventhub.auth.repository.*
import com.group29.eventhub.auth.service.ProfileService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.notification.entity.NotificationEntity
import com.group29.eventhub.notification.repository.NotificationRepository
import com.group29.eventhub.notification.service.NotificationService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.util.UUID

class NotificationServiceTest {

    private val notificationRepository: NotificationRepository = mock()
    private val objectMapper = ObjectMapper()
    private lateinit var notificationService: NotificationService

    @BeforeEach
    fun setup() {
        notificationService = NotificationService(notificationRepository, objectMapper)
    }

    @Test
    fun `markAsRead enforces user ownership`() {
        val ownerId = UUID.randomUUID()
        val otherUserId = UUID.randomUUID()
        val notifId = UUID.randomUUID()
        val notif = NotificationEntity(id = notifId, userId = ownerId, type = "SYSTEM", title = "T", summary = "S")

        whenever(notificationRepository.findByIdAndDeletedAtIsNull(notifId)).thenReturn(notif)

        val ex = assertThrows(BusinessException::class.java) {
            notificationService.markAsRead(otherUserId, notifId.toString())
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.errorCode)
    }

    @Test
    fun `createAndPush persists notification, emits SSE, and sendSseHeartbeats runs cleanly`() {
        val userId = UUID.randomUUID()
        whenever(notificationRepository.save(any())).thenAnswer { it.arguments[0] }

        val emitter = notificationService.subscribe(userId)
        assertNotNull(emitter)
        assertEquals(1, notificationService.activeEmitterCount(userId))

        assertDoesNotThrow {
            notificationService.sendSseHeartbeats()
        }

        val dto = notificationService.createAndPush(userId, "SEAT_OFFER", "Title", "Summary", "offer_1")
        assertEquals("SEAT_OFFER", dto.type)
        verify(notificationRepository, times(1)).save(any())
    }

    @Test
    fun `ProfileService device token upsert normalizes platform, deduplicates, and supports unregister`() {
        val deviceTokenRepository: DeviceTokenRepository = mock()
        val profileService = ProfileService(
            userRepository = mock(),
            userProfileRepository = mock(),
            userInterestRepository = mock(),
            privacySettingRepository = mock(),
            deviceTokenRepository = deviceTokenRepository
        )
        val userA = UUID.randomUUID()
        val userB = UUID.randomUUID()

        // Invalid platform rejected
        assertThrows(BusinessException::class.java) {
            profileService.registerDeviceToken(userA, RegisterDeviceTokenRequest("tok_1", "WINDOWS_PHONE"))
        }

        // First insert
        whenever(deviceTokenRepository.findByFcmToken("tok_1")).thenReturn(null)
        whenever(deviceTokenRepository.save(any())).thenAnswer { it.arguments[0] }
        profileService.registerDeviceToken(userA, RegisterDeviceTokenRequest("  tok_1  ", "android"))
        verify(deviceTokenRepository, times(1)).save(check {
            assertEquals(userA, it.userId)
            assertEquals("tok_1", it.fcmToken)
            assertEquals("ANDROID", it.platform)
        })

        // Upsert existing token to new user without duplicate insert
        val existing = DeviceTokenEntity(userId = userA, fcmToken = "tok_1", platform = "ANDROID", isActive = false)
        whenever(deviceTokenRepository.findByFcmToken("tok_1")).thenReturn(existing)
        profileService.registerDeviceToken(userB, RegisterDeviceTokenRequest("tok_1", "ios"))
        assertEquals(userB, existing.userId)
        assertEquals("IOS", existing.platform)
        assertTrue(existing.isActive)

        // Unregister single token & all tokens
        profileService.unregisterDeviceToken(userB, "tok_1")
        verify(deviceTokenRepository).deleteByUserIdAndFcmToken(userB, "tok_1")

        profileService.unregisterDeviceToken(userB, null)
        verify(deviceTokenRepository).deleteAllByUserId(userB)
    }
}
