package com.group29.eventhub.auth.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

data class RegisterRequest(
    @field:NotBlank(message = "Họ tên không được để trống")
    val fullName: String,
    @field:NotBlank(message = "Email không được để trống")
    @field:Email(message = "Định dạng email không hợp lệ")
    val email: String,
    @field:NotBlank(message = "Mật khẩu không được để trống")
    @field:Size(min = 6, message = "Mật khẩu tối thiểu 6 ký tự")
    val password: String,
    val role: String = "ATTENDEE"
)

data class LoginRequest(
    @field:NotBlank(message = "Email không được để trống")
    @field:Email(message = "Định dạng email không hợp lệ")
    val email: String,
    @field:NotBlank(message = "Mật khẩu không được để trống")
    val password: String
)

data class RefreshTokenRequest(
    @field:NotBlank(message = "Refresh token không được để trống")
    val refreshToken: String
)

data class LogoutRequest(
    val refreshToken: String? = null,
    val fcmToken: String? = null
)

data class ForgotPasswordRequest(
    @field:NotBlank @field:Email
    val email: String
)

data class ResetPasswordRequest(
    @field:NotBlank(message = "Mã đặt lại mật khẩu không được để trống")
    val token: String,
    @field:NotBlank(message = "Mật khẩu mới không được để trống")
    @field:Size(min = 8, max = 128, message = "Mật khẩu mới phải từ 8 đến 128 ký tự")
    val newPassword: String
)

data class DemoLoginRequest(
    val role: String = "ATTENDEE"
)

data class AuthUserDto(
    val id: UUID,
    val legacyCode: String?,
    val email: String,
    val fullName: String,
    val role: String,
    val avatarUrl: String?,
    val company: String?,
    val jobTitle: String?
)

data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresInSeconds: Long,
    val user: AuthUserDto
)

data class ForgotPasswordResponse(
    val message: String,
    val devResetToken: String? = null
)

data class ProfileDto(
    val id: UUID,
    val email: String,
    val fullName: String,
    val role: String,
    val avatarUrl: String?,
    val company: String?,
    val jobTitle: String?,
    val bio: String?,
    val interests: List<String>,
    val goals: List<String>,
    val skills: List<String>,
    val isProfileSearchable: Boolean,
    val showEmailToConnections: Boolean,
    val allowSmartMatch: Boolean
)

data class UpdateProfileRequest(
    @field:NotBlank
    val fullName: String,
    val company: String? = null,
    val jobTitle: String? = null,
    val bio: String? = null,
    val avatarUrl: String? = null
)

data class UpdateInterestsRequest(
    val interests: List<String> = emptyList(),
    val goals: List<String> = emptyList(),
    val skills: List<String> = emptyList()
)

data class UpdatePrivacyRequest(
    val isProfileSearchable: Boolean = true,
    val showEmailToConnections: Boolean = false,
    val allowSmartMatch: Boolean = true
)

data class SwitchRoleRequest(
    @field:NotBlank
    val role: String
)

data class RegisterDeviceTokenRequest(
    @field:NotBlank
    val fcmToken: String,
    val platform: String = "ANDROID"
)
