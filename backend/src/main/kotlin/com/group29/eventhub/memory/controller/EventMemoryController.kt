package com.group29.eventhub.memory.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.memory.dto.EventMemoryDto
import com.group29.eventhub.memory.dto.UpdateMemoryVisibilityRequest
import com.group29.eventhub.memory.service.EventMemoryService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Event Memories", description = "Nhật ký kỷ niệm sự kiện, chứng nhận tham dự và danh sách bạn đồng hành")
class EventMemoryController(
    private val memoryService: EventMemoryService
) {

    @GetMapping("/memories")
    @Operation(summary = "Danh sách kỷ niệm sự kiện của người dùng")
    fun getMemories(@AuthenticationPrincipal principal: UserPrincipal): ResponseEntity<List<EventMemoryDto>> {
        return ResponseEntity.ok(memoryService.getUserMemories(principal.userId))
    }

    @GetMapping("/events/{eventIdOrCode}/memory")
    @Operation(summary = "Xem hoặc tổng hợp tự động Event Memory & chứng nhận cho sự kiện")
    fun getMemoryForEvent(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String
    ): ResponseEntity<EventMemoryDto> {
        return ResponseEntity.ok(memoryService.getOrGenerateMemoryForEvent(principal.userId, eventIdOrCode))
    }

    @PatchMapping("/events/{eventIdOrCode}/memory/visibility")
    @Operation(summary = "Chuyển chế độ công khai hoặc riêng tư cho Event Memory")
    fun updateVisibility(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String,
        @RequestBody request: UpdateMemoryVisibilityRequest
    ): ResponseEntity<EventMemoryDto> {
        return ResponseEntity.ok(
            memoryService.updateVisibility(principal.userId, eventIdOrCode, request.isPublic)
        )
    }
}
