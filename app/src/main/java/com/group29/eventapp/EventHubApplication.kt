package com.group29.eventapp

import android.app.Application
import com.group29.eventapp.common.ChatThemePrefs
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.data.remote.ApiEndpointManager
import com.group29.eventapp.data.remote.TokenStore

class EventHubApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ApiEndpointManager.init(this)
        ChatThemePrefs.applySavedNightMode(this)
        TokenStore.init(this)
        SessionManager.restoreFromTokenStore()
    }
}
