package com.group29.eventhub.common.event

import java.util.UUID

/**
 * Sự kiện nội bộ phát ra khi có người hủy vé hoặc nhường ghế để Waitlist FIFO mời người tiếp theo.
 */
data class SeatFreedEvent(
    val eventId: UUID
)
