package com.group29.eventapp.data.remote

import android.content.Context
import android.content.SharedPreferences

object TokenStore {
    private const val PREF_NAME = "eventhub_auth_prefs"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_REFRESH_TOKEN = "refresh_token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_USER_EMAIL = "user_email"
    private const val KEY_USER_ROLE = "user_role"
    private const val KEY_FCM_TOKEN = "fcm_token"

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var memoryAccessToken: String? = null

    @Volatile
    private var memoryRefreshToken: String? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            memoryAccessToken = prefs?.getString(KEY_ACCESS_TOKEN, null)
            memoryRefreshToken = prefs?.getString(KEY_REFRESH_TOKEN, null)
        }
    }

    fun saveSession(
        accessToken: String,
        refreshToken: String,
        userId: String,
        userName: String,
        userEmail: String,
        role: String
    ) {
        memoryAccessToken = accessToken
        memoryRefreshToken = refreshToken
        prefs?.edit()
            ?.putString(KEY_ACCESS_TOKEN, accessToken)
            ?.putString(KEY_REFRESH_TOKEN, refreshToken)
            ?.putString(KEY_USER_ID, userId)
            ?.putString(KEY_USER_NAME, userName)
            ?.putString(KEY_USER_EMAIL, userEmail)
            ?.putString(KEY_USER_ROLE, role)
            ?.apply()
    }

    fun getAccessToken(): String? = memoryAccessToken ?: prefs?.getString(KEY_ACCESS_TOKEN, null)

    fun getRefreshToken(): String? = memoryRefreshToken ?: prefs?.getString(KEY_REFRESH_TOKEN, null)

    fun getUserId(): String? = prefs?.getString(KEY_USER_ID, null)
    fun getUserName(): String? = prefs?.getString(KEY_USER_NAME, null)
    fun getUserEmail(): String? = prefs?.getString(KEY_USER_EMAIL, null)
    fun getUserRole(): String? = prefs?.getString(KEY_USER_ROLE, null)

    fun saveFcmToken(token: String) {
        if (token.isBlank()) return
        prefs?.edit()?.putString(KEY_FCM_TOKEN, token.trim())?.apply()
    }

    fun getFcmToken(): String? = prefs?.getString(KEY_FCM_TOKEN, null)

    fun clear() {
        memoryAccessToken = null
        memoryRefreshToken = null
        prefs?.edit()
            ?.remove(KEY_ACCESS_TOKEN)
            ?.remove(KEY_REFRESH_TOKEN)
            ?.remove(KEY_USER_ID)
            ?.remove(KEY_USER_NAME)
            ?.remove(KEY_USER_EMAIL)
            ?.remove(KEY_USER_ROLE)
            ?.apply()
    }
}
