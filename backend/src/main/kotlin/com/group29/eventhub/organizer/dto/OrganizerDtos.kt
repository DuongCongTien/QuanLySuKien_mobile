package com.group29.eventhub.organizer.dto

import com.group29.eventhub.event.dto.EventSummaryDto
import java.math.BigDecimal

data class OrganizerDashboardDto(
    val totalRegistered: Int,
    val totalCheckedIn: Int,
    val totalPending: Int,
    val totalCancelled: Int,
    val remainingCapacity: Int,
    val totalRevenue: BigDecimal,
    val attendanceRate: Float,
    val managedEvents: List<EventSummaryDto>
)
