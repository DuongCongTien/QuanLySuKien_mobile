package com.group29.eventhub.organizer.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.organizer.dto.OrganizerDashboardDto
import com.group29.eventhub.organizer.service.OrganizerService
import com.group29.eventhub.quest.dto.CreateQuestRequest
import com.group29.eventhub.quest.dto.QuestDto
import com.group29.eventhub.quest.service.QuestService
import com.group29.eventhub.registration.dto.RegistrationDto
import com.group29.eventhub.waitlist.dto.OrganizerWaitlistResponse
import com.group29.eventhub.waitlist.service.WaitlistService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/organizer")
@PreAuthorize("hasRole('ORGANIZER')")
@Tag(name = "Organizer", description = "Dashboard KPI, quản lý người tham dự, waitlist và CRUD quest")
class OrganizerController(
    private val organizerService: OrganizerService,
    private val waitlistService: WaitlistService,
    private val questService: QuestService
) {

    @GetMapping("/dashboard")
    @Operation(summary = "Thống kê KPI tổng quan sự kiện do Ban tổ chức sở hữu")
    fun getDashboard(@AuthenticationPrincipal principal: UserPrincipal): ResponseEntity<OrganizerDashboardDto> {
        return ResponseEntity.ok(organizerService.getDashboard(principal.userId))
    }

    @GetMapping("/events/{eventIdOrCode}/attendees")
    @Operation(summary = "Danh sách người tham dự của sự kiện (tìm theo tên/email/mã vé, lọc check-in)")
    fun getAttendees(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String,
        @RequestParam(required = false) query: String?,
        @RequestParam(required = false) filter: String?
    ): ResponseEntity<List<RegistrationDto>> {
        return ResponseEntity.ok(organizerService.getEventAttendees(principal.userId, eventIdOrCode, query, filter))
    }

    @GetMapping("/events/{eventIdOrCode}/waitlist")
    @Operation(summary = "Quản lý hàng đợi danh sách chờ sự kiện")
    fun getEventWaitlist(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String
    ): ResponseEntity<OrganizerWaitlistResponse> {
        return ResponseEntity.ok(waitlistService.getOrganizerWaitlist(principal.userId, eventIdOrCode))
    }

    @PostMapping("/events/{eventIdOrCode}/quests")
    @Operation(summary = "Tạo nhiệm vụ Quest mới cho sự kiện")
    fun createQuest(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String,
        @Valid @RequestBody request: CreateQuestRequest
    ): ResponseEntity<QuestDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(questService.createQuest(principal.userId, eventIdOrCode, request))
    }

    @PutMapping("/quests/{questIdOrCode}")
    @Operation(summary = "Cập nhật nhiệm vụ Quest")
    fun updateQuest(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable questIdOrCode: String,
        @Valid @RequestBody request: CreateQuestRequest
    ): ResponseEntity<QuestDto> {
        return ResponseEntity.ok(questService.updateQuest(principal.userId, questIdOrCode, request))
    }

    @DeleteMapping("/quests/{questIdOrCode}")
    @Operation(summary = "Xóa mềm nhiệm vụ Quest")
    fun deleteQuest(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable questIdOrCode: String
    ): ResponseEntity<Map<String, String>> {
        questService.deleteQuest(principal.userId, questIdOrCode)
        return ResponseEntity.ok(mapOf("message" to "Đã xóa nhiệm vụ"))
    }
}
