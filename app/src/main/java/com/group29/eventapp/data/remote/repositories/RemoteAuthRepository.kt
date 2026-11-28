package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.data.remote.*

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

    suspend fun register(fullName: String, email: String, password: String, role: String = "ATTENDEE"): Result<AuthResponseDto> {
        return runCatching {
            val response = api.register(RegisterRequestDto(fullName = fullName, email = email, password = password, role = role))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Đăng ký thất bại."))
            }
            persistSession(response.body()!!)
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
        return auth
    }
}
