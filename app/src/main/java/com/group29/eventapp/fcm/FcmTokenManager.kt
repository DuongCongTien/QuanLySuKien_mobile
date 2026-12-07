package com.group29.eventapp.fcm

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.RegisterDeviceTokenRequestDto
import com.group29.eventapp.data.remote.TokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object FcmTokenManager {
    private const val TAG = "FcmTokenManager"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun syncCurrentTokenAsync() {
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        registerTokenAsync(token)
                    }
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "Không thể lấy FCM token hiện tại: ${err.message}")
                }
        }.onFailure { err ->
            Log.w(TAG, "FirebaseMessaging chưa sẵn sàng: ${err.message}")
        }
    }

    fun registerTokenAsync(token: String) {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) return
        TokenStore.saveFcmToken(cleanToken)
        if (TokenStore.getAccessToken().isNullOrBlank()) return

        scope.launch {
            runCatching {
                ApiClient.apiService.registerDeviceToken(
                    RegisterDeviceTokenRequestDto(fcmToken = cleanToken, platform = "ANDROID")
                )
            }.onFailure { err ->
                Log.w(TAG, "Đăng ký device-token lên backend thất bại: ${err.message}")
            }
        }
    }
}
