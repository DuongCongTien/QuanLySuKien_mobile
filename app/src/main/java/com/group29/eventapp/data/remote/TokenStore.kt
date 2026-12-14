package com.group29.eventapp.data.remote

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import java.security.GeneralSecurityException

object TokenStore {
    private const val TAG = "TokenStore"
    private const val LEGACY_PREF_NAME = "eventhub_auth_prefs"
    private const val ENCRYPTED_PREF_NAME = "eventhub_auth_prefs_encrypted"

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

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val appContext = context.applicationContext
        val securePrefs = createEncryptedPrefsWithRecovery(appContext)
        prefs = securePrefs
        migrateAndWipeLegacyPlaintextPrefs(appContext, securePrefs)
        memoryAccessToken = securePrefs.getString(KEY_ACCESS_TOKEN, null)
        memoryRefreshToken = securePrefs.getString(KEY_REFRESH_TOKEN, null)
    }

    private fun createEncryptedPrefsWithRecovery(appContext: Context): SharedPreferences {
        return try {
            openEncryptedPrefs(appContext)
        } catch (ex: GeneralSecurityException) {
            Log.w(TAG, "EncryptedSharedPreferences keyset corrupted; resetting secure store.", ex)
            appContext.deleteSharedPreferences(ENCRYPTED_PREF_NAME)
            openEncryptedPrefs(appContext)
        } catch (ex: Exception) {
            Log.w(TAG, "Failed to open EncryptedSharedPreferences; resetting secure store.", ex)
            appContext.deleteSharedPreferences(ENCRYPTED_PREF_NAME)
            openEncryptedPrefs(appContext)
        }
    }

    private fun openEncryptedPrefs(appContext: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            ENCRYPTED_PREF_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun migrateAndWipeLegacyPlaintextPrefs(
        appContext: Context,
        securePrefs: SharedPreferences
    ) {
        val legacyFile = File(File(appContext.dataDir, "shared_prefs"), "$LEGACY_PREF_NAME.xml")
        if (!legacyFile.exists()) return
        try {
            val legacy = appContext.getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE)
            if (securePrefs.getString(KEY_ACCESS_TOKEN, null).isNullOrBlank()) {
                val legacyAccess = legacy.getString(KEY_ACCESS_TOKEN, null)
                if (!legacyAccess.isNullOrBlank()) {
                    securePrefs.edit()
                        .putString(KEY_ACCESS_TOKEN, legacyAccess)
                        .putString(KEY_REFRESH_TOKEN, legacy.getString(KEY_REFRESH_TOKEN, null))
                        .putString(KEY_USER_ID, legacy.getString(KEY_USER_ID, null))
                        .putString(KEY_USER_NAME, legacy.getString(KEY_USER_NAME, null))
                        .putString(KEY_USER_EMAIL, legacy.getString(KEY_USER_EMAIL, null))
                        .putString(KEY_USER_ROLE, legacy.getString(KEY_USER_ROLE, null))
                        .putString(KEY_FCM_TOKEN, legacy.getString(KEY_FCM_TOKEN, null))
                        .apply()
                }
            }
            legacy.edit().clear().apply()
        } catch (ex: Exception) {
            Log.w(TAG, "Legacy plaintext prefs migration skipped: ${ex.message}")
        } finally {
            appContext.deleteSharedPreferences(LEGACY_PREF_NAME)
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
            ?.commit()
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
            ?.commit()
    }
}
