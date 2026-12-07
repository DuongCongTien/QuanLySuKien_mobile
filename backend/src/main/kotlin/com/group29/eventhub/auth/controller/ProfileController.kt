package com.group29.eventhub.auth.controller

import com.group29.eventhub.auth.dto.*
import com.group29.eventhub.auth.service.ProfileService
import com.group29.eventhub.common.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/profile")
@Tag(name = "Profile", description = "Xem và cập nhật hồ sơ, sở thích, quyền riêng tư, FCM token")
class ProfileController(
    private val profileService: ProfileService
) {

    @GetMapping
    @Operation(summary = "Lấy hồ sơ người dùng hiện tại")
    fun getProfile(@AuthenticationPrincipal principal: UserPrincipal): ResponseEntity<ProfileDto> {
        return ResponseEntity.ok(profileService.getProfile(principal.userId))
    }

    @PutMapping
    @Operation(summary = "Cập nhật thông tin hồ sơ")
    fun updateProfile(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: UpdateProfileRequest
    ): ResponseEntity<ProfileDto> {
        return ResponseEntity.ok(profileService.updateProfile(principal.userId, request))
    }

    @PutMapping("/interests")
    @Operation(summary = "Cập nhật sở thích, mục tiêu và kỹ năng")
    fun updateInterests(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestBody request: UpdateInterestsRequest
    ): ResponseEntity<ProfileDto> {
        return ResponseEntity.ok(profileService.updateInterests(principal.userId, request))
    }

    @PutMapping("/privacy")
    @Operation(summary = "Cập nhật cài đặt quyền riêng tư")
    fun updatePrivacy(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestBody request: UpdatePrivacyRequest
    ): ResponseEntity<ProfileDto> {
        return ResponseEntity.ok(profileService.updatePrivacy(principal.userId, request))
    }

    @PostMapping("/device-token")
    @Operation(summary = "Đăng ký hoặc cập nhật FCM device token nhận thông báo đẩy")
    fun registerDeviceToken(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: RegisterDeviceTokenRequest
    ): ResponseEntity<Map<String, String>> {
        profileService.registerDeviceToken(principal.userId, request)
        return ResponseEntity.ok(mapOf("message" to "Đã lưu device token"))
    }

    @DeleteMapping("/device-token")
    @Operation(summary = "Hủy đăng ký FCM device token (1 thiết bị hoặc tất cả thiết bị của người dùng)")
    fun unregisterDeviceToken(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(required = false) fcmToken: String?
    ): ResponseEntity<Map<String, String>> {
        profileService.unregisterDeviceToken(principal.userId, fcmToken)
        return ResponseEntity.ok(mapOf("message" to "Đã gỡ device token"))
    }
}
