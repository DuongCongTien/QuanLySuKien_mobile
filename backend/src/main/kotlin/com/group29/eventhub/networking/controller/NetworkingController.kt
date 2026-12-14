package com.group29.eventhub.networking.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.networking.dto.*
import com.group29.eventhub.networking.service.NetworkingService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Smart Match & Networking", description = "Gợi ý kết nối thông minh theo sở thích, tôn trọng cài đặt riêng tư")
class NetworkingController(
    private val networkingService: NetworkingService
) {

    @GetMapping("/events/{eventIdOrCode}/networking/matches")
    @Operation(summary = "Danh sách gợi ý kết nối Smart Match tại sự kiện")
    fun getSuggestedMatches(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String
    ): ResponseEntity<List<NetworkingMatchDto>> {
        return ResponseEntity.ok(networkingService.getSuggestedMatches(eventIdOrCode, principal.userId))
    }

    @GetMapping("/networking/discover")
    @Operation(summary = "Tìm kiếm & gợi ý kết nối theo sở thích hồ sơ, tên hoặc Gmail/email")
    fun discoverPeople(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(required = false) query: String?,
        @RequestParam(required = false) interest: String?,
        @RequestParam(required = false) eventId: String?
    ): ResponseEntity<List<NetworkingMatchDto>> {
        return ResponseEntity.ok(networkingService.discoverPeople(principal.userId, query, interest, eventId))
    }

    @GetMapping("/networking/connections")
    @Operation(summary = "Danh sách người dùng đã kết nối (ACCEPTED) để nhắn tin 1-1 hoặc tạo nhóm")
    fun getAcceptedConnections(
        @AuthenticationPrincipal principal: UserPrincipal
    ): ResponseEntity<List<NetworkingMatchDto>> {
        return ResponseEntity.ok(networkingService.getAcceptedConnections(principal.userId))
    }

    @GetMapping("/networking/invitations")
    @Operation(summary = "Danh sách lời mời kết nối đang chờ phản hồi")
    fun getPendingInvitations(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(required = false) eventId: String?
    ): ResponseEntity<List<NetworkingMatchDto>> {
        return ResponseEntity.ok(networkingService.getPendingInvitations(principal.userId, eventId))
    }

    @PostMapping("/networking/invitations")
    @Operation(summary = "Gửi lời mời kết nối đến người tham dự khác")
    fun sendInvitation(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: SendConnectionInvitationRequest
    ): ResponseEntity<NetworkingMatchDto> {
        return ResponseEntity.ok(networkingService.sendInvitation(principal.userId, request))
    }

    @PostMapping("/networking/invitations/{invitationId}/respond")
    @Operation(summary = "Chấp nhận hoặc từ chối lời mời kết nối theo invitationId")
    fun respondById(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable invitationId: UUID,
        @RequestBody request: RespondConnectionInvitationRequest
    ): ResponseEntity<NetworkingMatchDto> {
        return ResponseEntity.ok(
            networkingService.respondToInvitationById(principal.userId, invitationId, request.accepted)
        )
    }

    @PostMapping("/networking/users/{targetUserIdOrCode}/respond")
    @Operation(summary = "Chấp nhận hoặc từ chối lời mời kết nối từ người dùng mục tiêu")
    fun respondByUser(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable targetUserIdOrCode: String,
        @RequestBody request: RespondConnectionInvitationRequest
    ): ResponseEntity<NetworkingMatchDto> {
        return ResponseEntity.ok(
            networkingService.respondToInvitationByUser(
                userId = principal.userId,
                targetUserIdOrCode = targetUserIdOrCode,
                accepted = request.accepted,
                eventIdOrCode = request.eventId
            )
        )
    }
}
