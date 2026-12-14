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

    @Volatile
    private var lastSyncedKey: String? = null

    @Volatile
    private var inFlightKey: String? = null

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
        val accessToken = TokenStore.getAccessToken()
        if (accessToken.isNullOrBlank()) return

        val syncKey = "${TokenStore.getUserId().orEmpty()}:$cleanToken"
        synchronized(this) {
            if (lastSyncedKey == syncKey || inFlightKey == syncKey) return
            inFlightKey = syncKey
        }

        scope.launch {
            try {
                val res = ApiClient.apiService.registerDeviceToken(
                    RegisterDeviceTokenRequestDto(fcmToken = cleanToken, platform = "ANDROID")
                )
                if (res.isSuccessful) {
                    lastSyncedKey = syncKey
                } else {
                    Log.w(TAG, "Đăng ký device-token bị từ chối (${res.code()})")
                }
            } catch (err: Exception) {
                Log.w(TAG, "Đăng ký device-token lên backend thất bại: ${err.message}")
            } finally {
                synchronized(this@FcmTokenManager) {
                    if (inFlightKey == syncKey) inFlightKey = null
                }
            }
        }
    }

    fun resetSyncState() {
        synchronized(this) {
            lastSyncedKey = null
            inFlightKey = null
        }
    }
}
