package com.group29.eventhub.notification

import com.fasterxml.jackson.databind.ObjectMapper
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
    fun `createAndPush persists notification and emits to SSE subscriber`() {
        val userId = UUID.randomUUID()
        whenever(notificationRepository.save(any())).thenAnswer { it.arguments[0] }

        val emitter = notificationService.subscribe(userId)
        assertNotNull(emitter)

        val dto = notificationService.createAndPush(userId, "SEAT_OFFER", "Title", "Summary", "offer_1")
        assertEquals("SEAT_OFFER", dto.type)
        verify(notificationRepository, times(1)).save(any())
    }
}
