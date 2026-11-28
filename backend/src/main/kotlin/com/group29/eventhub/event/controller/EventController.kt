package com.group29.eventhub.event.controller

import com.group29.eventhub.common.dto.PagedResponse
import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.event.dto.*
import com.group29.eventhub.event.service.EventService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Events", description = "Danh mục, trang chủ, tìm kiếm không dấu, chi tiết sự kiện & CRUD Ban tổ chức")
class EventController(
    private val eventService: EventService
) {

    @GetMapping("/categories")
    @Operation(summary = "Danh sách danh mục sự kiện")
    fun getCategories(): ResponseEntity<List<CategoryDto>> {
        return ResponseEntity.ok(eventService.getCategories())
    }

    @GetMapping("/events/home")
    @Operation(summary = "Dữ liệu Trang chủ (Banner nổi bật, Dành cho bạn, Sắp diễn ra)")
    fun getHomeFeed(@RequestParam(required = false) category: String?): ResponseEntity<HomeFeedDto> {
        return ResponseEntity.ok(eventService.getHomeFeed(category))
    }

    @GetMapping("/events")
    @Operation(summary = "Tìm kiếm và lọc sự kiện (hỗ trợ tiếng Việt không dấu, phân trang)")
    fun searchEvents(
        @RequestParam(required = false) query: String?,
        @RequestParam(required = false) category: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) isOnline: Boolean?,
        @RequestParam(required = false) location: String?,
        @RequestParam(required = false) fromMillis: Long?,
        @RequestParam(required = false) toMillis: Long?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<PagedResponse<EventSummaryDto>> {
        return ResponseEntity.ok(
            eventService.searchEvents(query, category, status, isOnline, location, fromMillis, toMillis, page, size)
        )
    }

    @GetMapping("/events/{idOrCode}")
    @Operation(summary = "Chi tiết sự kiện kèm sessions, speakers, 7 utilities và trạng thái CTA")
    fun getEventDetail(
        @PathVariable idOrCode: String,
        @AuthenticationPrincipal principal: UserPrincipal?
    ): ResponseEntity<EventDetailDto> {
        return ResponseEntity.ok(eventService.getEventDetail(idOrCode, principal?.userId))
    }

    @PostMapping("/events")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức tạo sự kiện mới (lưu nháp hoặc công bố)")
    fun createEvent(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: CreateEventRequest
    ): ResponseEntity<EventDetailDto> {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createEvent(principal.userId, request))
    }

    @PutMapping("/events/{idOrCode}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức cập nhật sự kiện sở hữu")
    fun updateEvent(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable idOrCode: String,
        @Valid @RequestBody request: UpdateEventRequest
    ): ResponseEntity<EventDetailDto> {
        return ResponseEntity.ok(eventService.updateEvent(principal.userId, idOrCode, request))
    }

    @PostMapping("/events/{idOrCode}/publish")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Công bố sự kiện")
    fun publishEvent(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable idOrCode: String
    ): ResponseEntity<EventDetailDto> {
        return ResponseEntity.ok(eventService.changeEventStatus(principal.userId, idOrCode, "PUBLISHED"))
    }

    @PostMapping("/events/{idOrCode}/cancel")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Hủy sự kiện")
    fun cancelEvent(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable idOrCode: String
    ): ResponseEntity<EventDetailDto> {
        return ResponseEntity.ok(eventService.changeEventStatus(principal.userId, idOrCode, "CANCELLED"))
    }
}
