package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.fcm.FcmTokenManager

class RemoteAuthRepository(
    private val api: EventHubApiService = ApiClient.apiService
) {

    suspend fun login(email: String, password: String): Result<AuthResponseDto> {
        return runCatching {
            val response = api.login(LoginRequestDto(email = email, password = password))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Đăng nhập thất bại."))
            }
            persistSession(response.body()!!)
        }
    }

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        role: String = "ATTENDEE",
        autoLogin: Boolean = false
    ): Result<AuthResponseDto> {
        return runCatching {
            val response = api.register(RegisterRequestDto(fullName = fullName, email = email, password = password, role = role))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Đăng ký thất bại."))
            }
            val body = response.body()!!
            if (autoLogin) {
                persistSession(body)
            } else {
                body
            }
        }
    }

    suspend fun forgotPassword(email: String): Result<String> {
        return runCatching {
            val response = api.forgotPassword(ForgotPasswordRequestDto(email = email))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể gửi yêu cầu."))
            }
            response.body()!!.message
        }
    }

    suspend fun resetPassword(token: String, newPassword: String): Result<String> {
        return runCatching {
            val response = api.resetPassword(ResetPasswordRequestDto(token = token, newPassword = newPassword))
            if (!response.isSuccessful) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Đặt lại mật khẩu thất bại."))
            }
            response.body()?.get("message") ?: "Đổi mật khẩu thành công!"
        }
    }

    suspend fun logout() {
        val refreshToken = TokenStore.getRefreshToken()
        val fcmToken = TokenStore.getFcmToken()
        runCatching {
            api.logout(LogoutRequestDto(refreshToken = refreshToken, fcmToken = fcmToken))
        }
        SessionManager.logout()
    }

    private fun persistSession(auth: AuthResponseDto): AuthResponseDto {
        TokenStore.saveSession(
            accessToken = auth.accessToken,
            refreshToken = auth.refreshToken,
            userId = auth.user.id,
            userName = auth.user.fullName,
            userEmail = auth.user.email,
            role = auth.user.role
        )
        SessionManager.setAuthenticatedSession(
            userId = auth.user.id,
            name = auth.user.fullName,
            email = auth.user.email,
            role = auth.user.role
        )
        FcmTokenManager.syncCurrentTokenAsync()
        return auth
    }
}
