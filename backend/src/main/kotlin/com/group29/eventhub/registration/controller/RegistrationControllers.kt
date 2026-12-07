package com.group29.eventhub.registration.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.registration.dto.*
import com.group29.eventhub.registration.service.CheckInService
import com.group29.eventhub.registration.service.RegistrationService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/registrations")
@Tag(name = "Registrations", description = "Đăng ký sự kiện, hủy vé, xem Sự kiện của tôi & Vé QR")
class RegistrationController(
    private val registrationService: RegistrationService
) {

    @PostMapping
    @Operation(summary = "Đăng ký tham gia sự kiện (an toàn đồng thời)")
    fun registerEvent(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: RegisterEventRequest
    ): ResponseEntity<RegistrationDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(registrationService.registerEvent(principal.userId, request.eventId))
    }

    @PostMapping("/{registrationIdOrCode}/cancel")
    @Operation(summary = "Hủy đăng ký vé và kích hoạt nhường ghế cho Waitlist FIFO")
    fun cancelRegistration(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable registrationIdOrCode: String
    ): ResponseEntity<RegistrationDto> {
        return ResponseEntity.ok(registrationService.cancelRegistration(principal.userId, registrationIdOrCode))
    }

    @GetMapping("/my")
    @Operation(summary = "Danh sách Sự kiện của tôi chia 3 tab (upcoming, attended, cancelled)")
    fun getMyEvents(@AuthenticationPrincipal principal: UserPrincipal): ResponseEntity<MyEventsResponse> {
        return ResponseEntity.ok(registrationService.getMyEvents(principal.userId))
    }

    @GetMapping("/{idOrEventCode}/ticket")
    @Operation(summary = "Lấy thông tin vé điện tử & mã QR đã ký")
    fun getTicket(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable idOrEventCode: String
    ): ResponseEntity<RegistrationDto> {
        return ResponseEntity.ok(registrationService.getTicket(principal.userId, idOrEventCode))
    }

    @GetMapping("/{idOrEventCode}/qr.png", produces = [MediaType.IMAGE_PNG_VALUE])
    @Operation(summary = "Lấy ảnh PNG mã QR đã ký của vé điện tử (chỉ chủ sở hữu vé)")
    fun getTicketQrPng(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable idOrEventCode: String,
        @RequestParam(defaultValue = "512") size: Int
    ): ResponseEntity<ByteArray> {
        val pngBytes = registrationService.getTicketQrPng(principal.userId, idOrEventCode, size)
        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_PNG)
            .cacheControl(CacheControl.noStore())
            .body(pngBytes)
    }
}

@RestController
@RequestMapping("/api/v1/checkin")
@Tag(name = "Check-in", description = "Soát vé QR & check-in thủ công dành cho Ban tổ chức")
class CheckInController(
    private val checkInService: CheckInService
) {

    @PostMapping("/scan")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Quét mã QR check-in (trả 4 kết quả VALID / ALREADY_CHECKED_IN / INVALID_TICKET / EVENT_ENDED)")
    fun scanQr(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: ScanQrRequest
    ): ResponseEntity<ScanQrResponse> {
        return ResponseEntity.ok(checkInService.scanQr(principal.userId, request))
    }

    @PostMapping("/manual")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Check-in thủ công theo registrationId hoặc ticketCode")
    fun manualCheckIn(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestBody request: ManualCheckInRequest
    ): ResponseEntity<ScanQrResponse> {
        return ResponseEntity.ok(checkInService.manualCheckIn(principal.userId, request))
    }
}
