package com.group29.eventhub.event.service

import com.group29.eventhub.event.repository.EventRepository
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/**
 * Chuẩn hóa trạng thái sự kiện theo mốc thời gian thực tế:
 * - DRAFT / CANCELLED / ENDED: giữ nguyên (không tự động mở lại).
 * - endTime <= now: tự động chuyển sang ENDED (ẩn khỏi giao diện, giữ lại trong DB).
 * - startTime <= now < endTime: tự động chuyển sang ONGOING (Đang diễn ra).
 * - startTime > now và đang ONGOING (do BTC dời lịch sang tương lai): trả về PUBLISHED (Sắp diễn ra).
 */
object EventTimeStatusResolver {

    fun resolveEffectiveStatus(
        rawStatus: String,
        startTime: Instant,
        endTime: Instant,
        now: Instant = Instant.now()
    ): String {
        val upper = rawStatus.trim().uppercase()
        if (upper in setOf("DRAFT", "CANCELLED", "ENDED")) {
            return upper
        }
        if (!endTime.isAfter(now)) {
            return "ENDED"
        }
        if (!startTime.isAfter(now)) {
            return "ONGOING"
        }
        if (upper == "ONGOING") {
            return "PUBLISHED"
        }
        return upper
    }

    fun isHiddenEnded(
        rawStatus: String,
        startTime: Instant,
        endTime: Instant,
        now: Instant = Instant.now()
    ): Boolean = resolveEffectiveStatus(rawStatus, startTime, endTime, now) == "ENDED"
}

data class EventStatusSyncResult(
    val startedToOngoing: Int,
    val expiredToEnded: Int,
    val rescheduledToPublished: Int
)

/**
 * Tác vụ nền đồng bộ cột dbo.events.status trong SQL Server theo thời gian thực:
 * - Chạy ngay khi ứng dụng khởi động xong (ApplicationReadyEvent).
 * - Chạy định kỳ mỗi 30 giây (có thể cấu hình qua app.event.status-sync-interval-ms).
 */
@Component
class EventStatusSyncScheduler(
    private val eventRepository: EventRepository
) {
    private val log = LoggerFactory.getLogger(EventStatusSyncScheduler::class.java)

    @EventListener(ApplicationReadyEvent::class)
    @Transactional
    fun onApplicationReady() {
        runCatching { syncEventStatuses() }
            .onFailure { ex -> log.warn("Không thể đồng bộ trạng thái sự kiện lúc khởi động: {}", ex.message) }
    }

    @Scheduled(fixedRateString = "\${app.event.status-sync-interval-ms:30000}")
    @Transactional
    fun syncEventStatuses(): EventStatusSyncResult {
        val expired = eventRepository.markExpiredEventsAsEnded()
        val started = eventRepository.markStartedEventsAsOngoing()
        val rescheduled = eventRepository.markFutureOngoingEventsAsPublished()

        if (expired > 0 || started > 0 || rescheduled > 0) {
            log.info(
                "Đã đồng bộ trạng thái sự kiện theo thời gian thực: started->ONGOING={}, expired->ENDED={}, future->PUBLISHED={}",
                started, expired, rescheduled
            )
        }
        return EventStatusSyncResult(
            startedToOngoing = started,
            expiredToEnded = expired,
            rescheduledToPublished = rescheduled
        )
    }
}
