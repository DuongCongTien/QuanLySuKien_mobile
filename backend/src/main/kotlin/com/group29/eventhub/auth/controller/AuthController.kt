package com.group29.eventhub.auth.controller

import com.group29.eventhub.auth.dto.*
import com.group29.eventhub.auth.service.AuthService
import com.group29.eventhub.common.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Đăng ký, đăng nhập JWT, refresh token rotation, đặt lại mật khẩu")
class AuthController(
    private val authService: AuthService
) {

    @PostMapping("/register")
    @Operation(summary = "Đăng ký tài khoản mới")
    fun register(@Valid @RequestBody request: RegisterRequest): ResponseEntity<AuthResponse> {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request))
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập bằng email và mật khẩu")
    fun login(@Valid @RequestBody request: LoginRequest): ResponseEntity<AuthResponse> {
        return ResponseEntity.ok(authService.login(request))
    }

    @PostMapping("/refresh")
    @Operation(summary = "Làm mới Access Token (Refresh Token Rotation)")
    fun refresh(@Valid @RequestBody request: RefreshTokenRequest): ResponseEntity<AuthResponse> {
        return ResponseEntity.ok(authService.refresh(request))
    }

    @PostMapping("/logout")
    @Operation(summary = "Đăng xuất và thu hồi refresh token")
    fun logout(
        @AuthenticationPrincipal principal: UserPrincipal?,
        @RequestBody(required = false) request: LogoutRequest?
    ): ResponseEntity<Map<String, String>> {
        authService.logout(principal?.userId, request)
        return ResponseEntity.ok(mapOf("message" to "Đăng xuất thành công"))
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Yêu cầu đặt lại mật khẩu")
    fun forgotPassword(@Valid @RequestBody request: ForgotPasswordRequest): ResponseEntity<ForgotPasswordResponse> {
        return ResponseEntity.ok(authService.forgotPassword(request))
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Đặt lại mật khẩu bằng token")
    fun resetPassword(@Valid @RequestBody request: ResetPasswordRequest): ResponseEntity<Map<String, String>> {
        authService.resetPassword(request)
        return ResponseEntity.ok(mapOf("message" to "Đổi mật khẩu thành công"))
    }
}

@RestController
@RequestMapping("/api/v1/auth")
@Profile("dev")
@Tag(name = "Auth (Dev)", description = "Đăng nhập demo nhanh theo vai trò (chỉ bật ở profile dev)")
class DevAuthController(
    private val authService: AuthService
) {

    @PostMapping("/demo-login")
    @Operation(summary = "Đăng nhập demo theo role ATTENDEE hoặc ORGANIZER (dev only)")
    fun demoLogin(@RequestBody request: DemoLoginRequest): ResponseEntity<AuthResponse> {
        return ResponseEntity.ok(authService.demoLogin(request.role))
    }
}
