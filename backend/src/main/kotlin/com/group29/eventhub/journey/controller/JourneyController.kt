package com.group29.eventhub.journey.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.journey.dto.*
import com.group29.eventhub.journey.service.JourneyService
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
@Tag(name = "Event Journey", description = "Cá nhân hóa hành trình tham dự sự kiện, check-in step, phát hiện trùng giờ & điều chỉnh lịch")
class JourneyController(
    private val journeyService: JourneyService
) {

    @GetMapping("/events/{eventIdOrCode}/journey")
    @Operation(summary = "Lấy lộ trình Event Journey cá nhân của người dùng tại sự kiện")
    fun getUserJourney(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String
    ): ResponseEntity<UserJourneyDto> {
        return ResponseEntity.ok(journeyService.getUserJourney(eventIdOrCode, principal.userId))
    }

    @PostMapping("/events/{eventIdOrCode}/journey/setup")
    @Operation(summary = "Thiết lập hoặc khởi tạo lại Event Journey từ mục tiêu và lịch phiên")
    fun setupJourney(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String,
        @Valid @RequestBody request: SetupJourneyRequest
    ): ResponseEntity<UserJourneyDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(journeyService.setupJourney(eventIdOrCode, principal.userId, request))
    }

    @PostMapping("/journey/steps/{stepIdOrCode}/check-in")
    @Operation(summary = "Check-in có mặt tại bước hành trình")
    fun checkInStep(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable stepIdOrCode: String
    ): ResponseEntity<JourneyStepDto> {
        return ResponseEntity.ok(journeyService.checkInStep(principal.userId, stepIdOrCode))
    }

    @PostMapping("/journey/steps/{stepIdOrCode}/complete")
    @Operation(summary = "Đánh dấu hoàn thành bước hành trình")
    fun completeStep(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable stepIdOrCode: String
    ): ResponseEntity<JourneyStepDto> {
        return ResponseEntity.ok(journeyService.completeStep(principal.userId, stepIdOrCode))
    }

    @PostMapping("/journey/steps/{stepIdOrCode}/skip")
    @Operation(summary = "Bỏ qua bước không bắt buộc kèm lý do")
    fun skipStep(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable stepIdOrCode: String,
        @Valid @RequestBody request: SkipStepRequest
    ): ResponseEntity<JourneyStepDto> {
        return ResponseEntity.ok(journeyService.skipStep(principal.userId, stepIdOrCode, request))
    }

    @PostMapping("/journey/steps/{stepIdOrCode}/apply-alternative")
    @Operation(summary = "Áp dụng phương án thay thế khi bước hành trình bị trùng giờ")
    fun applyAlternative(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable stepIdOrCode: String,
        @Valid @RequestBody request: ApplyAlternativeRequest
    ): ResponseEntity<UserJourneyDto> {
        return ResponseEntity.ok(journeyService.applyAlternative(principal.userId, stepIdOrCode, request))
    }

    @PostMapping("/organizer/events/{eventIdOrCode}/schedule-change")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức điều chỉnh lịch phiên, kích hoạt NEEDS_UPDATE và thông báo người tham dự")
    fun triggerScheduleChange(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String,
        @RequestBody(required = false) request: ScheduleChangeRequest?
    ): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(
            journeyService.triggerScheduleChange(principal.userId, eventIdOrCode, request ?: ScheduleChangeRequest())
        )
    }
}
