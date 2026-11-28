package com.group29.eventhub.capsule.controller

import com.group29.eventhub.capsule.dto.*
import com.group29.eventhub.capsule.service.CapsuleService
import com.group29.eventhub.common.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/capsules")
@Tag(name = "Time Capsules", description = "Kho lưu trữ Hộp thời gian niêm phong và mở khóa đúng hạn")
class CapsuleController(
    private val capsuleService: CapsuleService
) {

    @GetMapping
    @Operation(summary = "Danh sách Hộp thời gian mà người dùng có quyền xem")
    fun getCapsules(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(required = false) eventId: String?
    ): ResponseEntity<List<TimeCapsuleDto>> {
        return ResponseEntity.ok(capsuleService.getCapsulesForUser(principal.userId, eventId))
    }

    @GetMapping("/{capsuleIdOrCode}")
    @Operation(summary = "Chi tiết Hộp thời gian (nội dung bị ẩn trước unlockAt)")
    fun getCapsuleById(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String
    ): ResponseEntity<TimeCapsuleDto> {
        return ResponseEntity.ok(capsuleService.getCapsuleById(principal.userId, capsuleIdOrCode))
    }

    @PostMapping
    @Operation(summary = "Tạo và niêm phong Hộp thời gian mới")
    fun createCapsule(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: CreateTimeCapsuleRequest
    ): ResponseEntity<TimeCapsuleDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(capsuleService.createCapsule(principal.userId, request))
    }

    @PostMapping("/{capsuleIdOrCode}/open")
    @Operation(summary = "Mở khóa Hộp thời gian khi đã đến hạn unlockAt")
    fun openCapsule(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String
    ): ResponseEntity<TimeCapsuleDto> {
        return ResponseEntity.ok(capsuleService.openCapsule(principal.userId, capsuleIdOrCode))
    }
}
