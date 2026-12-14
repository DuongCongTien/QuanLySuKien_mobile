package com.group29.eventhub.organizer.service

import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.event.repository.CategoryRepository
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.event.service.EventTimeStatusResolver
import com.group29.eventhub.organizer.dto.OrganizerDashboardDto
import com.group29.eventhub.registration.dto.CheckInStatusDto
import com.group29.eventhub.registration.dto.RegistrationDto
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.group29.eventhub.registration.service.RegistrationService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Service
class OrganizerService(
    private val eventRepository: EventRepository,
    private val categoryRepository: CategoryRepository,
    private val registrationRepository: RegistrationRepository,
    private val checkInRepository: CheckInRepository,
    private val eventService: EventService,
    private val registrationService: RegistrationService
) {

    @Transactional(readOnly = true)
    fun getDashboard(organizerId: UUID): OrganizerDashboardDto {
        val now = Instant.now()
        val events = eventRepository.findAllByOrganizerIdAndDeletedAtIsNullOrderByCreatedAtDescIdAsc(organizerId)
            .filter { !EventTimeStatusResolver.isHiddenEnded(it.status, it.startTime, it.endTime, now) }
        val categoryMap = categoryRepository.findAll().associateBy { it.id }

        var totalRegistered = 0
        var totalCheckedIn = 0
        var totalCancelled = 0
        var remainingCapacity = 0
        var totalRevenue = BigDecimal.ZERO
        val managedSummaries = mutableListOf<com.group29.eventhub.event.dto.EventSummaryDto>()

        events.forEach { ev ->
            val allRegs = registrationRepository.findAllByEventIdAndDeletedAtIsNullOrderByRegisteredAtDesc(ev.id)
            val activeRegs = allRegs.filter { it.status != "CANCELLED" }
            val realRegisteredCount = activeRegs.size
            val checkedInRegIds = checkInRepository.findAllByEventId(ev.id).map { it.registrationId }.toSet()
            val checkedInForEvent = activeRegs.count { it.status == "ATTENDED" || it.id in checkedInRegIds }
            val cancelledForEvent = allRegs.count { it.status == "CANCELLED" }

            totalRegistered += realRegisteredCount
            totalCheckedIn += checkedInForEvent
            totalCancelled += cancelledForEvent
            remainingCapacity += maxOf(0, ev.capacity - realRegisteredCount)
            totalRevenue = totalRevenue.add(ev.ticketPrice.multiply(BigDecimal.valueOf(realRegisteredCount.toLong())))

            managedSummaries.add(
                eventService.toSummary(ev, categoryMap[ev.categoryId]?.name ?: "Khác")
                    .copy(registeredCount = realRegisteredCount)
            )
        }

        val totalPending = maxOf(0, totalRegistered - totalCheckedIn)
        val attendanceRate = if (totalRegistered > 0) (totalCheckedIn * 100f) / totalRegistered else 0f

        return OrganizerDashboardDto(
            totalRegistered = totalRegistered,
            totalCheckedIn = totalCheckedIn,
            totalPending = totalPending,
            totalCancelled = totalCancelled,
            remainingCapacity = remainingCapacity,
            totalRevenue = totalRevenue,
            attendanceRate = attendanceRate,
            managedEvents = managedSummaries
        )
    }

    @Transactional(readOnly = true)
    fun getEventAttendees(
        organizerId: UUID,
        eventIdOrCode: String,
        query: String?,
        filter: String?
    ): List<RegistrationDto> {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Chỉ Ban tổ chức sở hữu sự kiện mới được xem danh sách người tham dự.")
        }

        val all = registrationRepository.findAllByEventIdAndDeletedAtIsNullOrderByRegisteredAtDesc(event.id)
            .map { registrationService.toDto(it) }

        val byFilter = when (filter?.uppercase()) {
            "CHECKED_IN" -> all.filter { it.checkInStatus == CheckInStatusDto.CHECKED_IN && it.status != "CANCELLED" }
            "NOT_CHECKED_IN" -> all.filter { it.checkInStatus == CheckInStatusDto.NOT_CHECKED_IN && it.status != "CANCELLED" }
            "CANCELLED" -> all.filter { it.status == "CANCELLED" }
            else -> all
        }

        val q = query?.trim().orEmpty()
        return if (q.isEmpty()) {
            byFilter
        } else {
            byFilter.filter {
                it.userName.contains(q, ignoreCase = true) ||
                    it.userEmail.contains(q, ignoreCase = true) ||
                    it.ticketCode.contains(q, ignoreCase = true)
            }
        }
    }
}
