package com.group29.eventhub.notification.controller

import com.group29.eventhub.common.dto.PagedResponse
import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.notification.dto.NotificationDto
import com.group29.eventhub.notification.service.NotificationService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "Danh sách thông báo, đánh dấu đã đọc và SSE Stream realtime")
class NotificationController(
    private val notificationService: NotificationService
) {

    @GetMapping
    @Operation(summary = "Danh sách thông báo có lọc theo loại & trạng thái chưa đọc")
    fun getNotifications(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(required = false) type: String?,
        @RequestParam(required = false) unreadOnly: Boolean?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<PagedResponse<NotificationDto>> {
        return ResponseEntity.ok(notificationService.getNotifications(principal.userId, type, unreadOnly, page, size))
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Số lượng thông báo chưa đọc")
    fun unreadCount(@AuthenticationPrincipal principal: UserPrincipal): ResponseEntity<Map<String, Long>> {
        return ResponseEntity.ok(mapOf("unreadCount" to notificationService.unreadCount(principal.userId)))
    }

    @PostMapping("/{idOrCode}/read")
    @Operation(summary = "Đánh dấu 1 thông báo đã đọc")
    fun markRead(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable idOrCode: String
    ): ResponseEntity<NotificationDto> {
        return ResponseEntity.ok(notificationService.markAsRead(principal.userId, idOrCode))
    }

    @PostMapping("/read-all")
    @Operation(summary = "Đánh dấu tất cả thông báo đã đọc")
    fun markAllRead(@AuthenticationPrincipal principal: UserPrincipal): ResponseEntity<Map<String, Int>> {
        return ResponseEntity.ok(mapOf("updatedCount" to notificationService.markAllAsRead(principal.userId)))
    }

    @GetMapping("/stream", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    @Operation(summary = "Đăng ký SSE Stream nhận thông báo và Seat Offer realtime")
    fun stream(@AuthenticationPrincipal principal: UserPrincipal): SseEmitter {
        return notificationService.subscribe(principal.userId)
    }
}
