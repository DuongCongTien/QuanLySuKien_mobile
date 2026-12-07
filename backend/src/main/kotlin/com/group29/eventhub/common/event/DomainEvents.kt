package com.group29.eventhub.common.event

import com.group29.eventhub.notification.dto.NotificationDto
import java.util.UUID

/**
 * Sự kiện nội bộ phát ra khi có người hủy vé hoặc nhường ghế để Waitlist FIFO mời người tiếp theo.
 */
data class SeatFreedEvent(
    val eventId: UUID
)

/**
 * Sự kiện nội bộ phát ra khi Notification đã được lưu vào DB, dùng để đẩy SSE và FCM sau khi transaction commit.
 */
data class NotificationCreatedEvent(
    val userId: UUID,
    val notification: NotificationDto,
    val dataPayload: Map<String, String>
)

