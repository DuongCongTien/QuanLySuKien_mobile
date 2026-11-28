package com.group29.eventhub.waitlist.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.waitlist.dto.*
import com.group29.eventhub.waitlist.service.WaitlistService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/waitlist")
@Tag(name = "Waitlist & Seat Recovery", description = "Danh sách chờ FIFO, lời mời giữ ghế 15 phút & nhường ghế")
class WaitlistController(
    private val waitlistService: WaitlistService
) {

    @PostMapping("/join")
    @Operation(summary = "Tham gia danh sách chờ khi sự kiện hết chỗ")
    fun joinWaitlist(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: JoinWaitlistRequest
    ): ResponseEntity<WaitlistEntryDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(waitlistService.joinWaitlist(principal.userId, request.eventId))
    }

    @GetMapping("/status/{eventIdOrCode}")
    @Operation(summary = "Xem vị trí hàng đợi và lời mời nhận chỗ đang có")
    fun getStatus(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String
    ): ResponseEntity<WaitlistStatusResponse> {
        return ResponseEntity.ok(waitlistService.getStatus(principal.userId, eventIdOrCode))
    }

    @DeleteMapping("/entries/{entryIdOrCode}")
    @Operation(summary = "Rời danh sách chờ")
    fun leaveWaitlist(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable entryIdOrCode: String
    ): ResponseEntity<Map<String, String>> {
        waitlistService.leaveWaitlist(principal.userId, entryIdOrCode)
        return ResponseEntity.ok(mapOf("message" to "Đã rời danh sách chờ"))
    }

    @GetMapping("/offers/active")
    @Operation(summary = "Lấy lời mời nhận chỗ đang PENDING của user")
    fun getActiveOffer(@AuthenticationPrincipal principal: UserPrincipal): ResponseEntity<SeatOfferDto?> {
        return ResponseEntity.ok(waitlistService.getActiveOffer(principal.userId))
    }

    @PostMapping("/offers/{offerIdOrCode}/respond")
    @Operation(summary = "Chấp nhận hoặc từ chối lời mời nhận chỗ")
    fun respondToOffer(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable offerIdOrCode: String,
        @RequestBody request: RespondOfferRequest
    ): ResponseEntity<RespondOfferResponse> {
        return ResponseEntity.ok(waitlistService.respondToSeatOffer(principal.userId, offerIdOrCode, request.accepted))
    }

    @PostMapping("/pass-seat/{registrationIdOrCode}")
    @Operation(summary = "Nhường ghế của bản thân cho hàng đợi FIFO")
    fun passSeat(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable registrationIdOrCode: String
    ): ResponseEntity<Map<String, String>> {
        val msg = waitlistService.passSeat(principal.userId, registrationIdOrCode)
        return ResponseEntity.ok(mapOf("message" to msg))
    }
}
