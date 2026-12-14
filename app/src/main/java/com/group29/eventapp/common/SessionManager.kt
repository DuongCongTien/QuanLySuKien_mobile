package com.group29.eventapp.common

import com.group29.eventapp.data.remote.TokenStore
import com.group29.eventapp.fcm.FcmTokenManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class UserRole {
    ATTENDEE,
    ORGANIZER
}

object SessionManager {
    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _currentUserId = MutableStateFlow("")
    val currentUserId: StateFlow<String> = _currentUserId.asStateFlow()

    private val _currentUserName = MutableStateFlow("")
    val currentUserName: StateFlow<String> = _currentUserName.asStateFlow()

    private val _currentUserEmail = MutableStateFlow("")
    val currentUserEmail: StateFlow<String> = _currentUserEmail.asStateFlow()

    private val _currentRole = MutableStateFlow(UserRole.ATTENDEE)
    val currentRole: StateFlow<UserRole> = _currentRole.asStateFlow()

    // Flag giả lập lỗi mạng để kiểm thử UI Error State
    private val _simulateNetworkError = MutableStateFlow(false)
    val simulateNetworkError: StateFlow<Boolean> = _simulateNetworkError.asStateFlow()

    // Quyền riêng tư hồ sơ
    private val _isProfileSearchable = MutableStateFlow(true)
    val isProfileSearchable: StateFlow<Boolean> = _isProfileSearchable.asStateFlow()

    // Tùy chọn giảm hiệu ứng chuyển động (Reduce Motion)
    private val _reduceMotion = MutableStateFlow(false)
    val reduceMotion: StateFlow<Boolean> = _reduceMotion.asStateFlow()

    fun setReduceMotion(enabled: Boolean) {
        _reduceMotion.value = enabled
    }

    fun setAuthenticatedSession(userId: String, name: String, email: String, role: String) {
        _currentUserId.value = userId
        _currentUserName.value = name
        _currentUserEmail.value = email
        _currentRole.value = if (role.equals("ORGANIZER", ignoreCase = true)) {
            UserRole.ORGANIZER
        } else {
            UserRole.ATTENDEE
        }
        _isLoggedIn.value = true
    }

    fun restoreFromTokenStore() {
        val token = TokenStore.getAccessToken()
        val uid = TokenStore.getUserId()
        if (!token.isNullOrBlank() && !uid.isNullOrBlank()) {
            setAuthenticatedSession(
                userId = uid,
                name = TokenStore.getUserName() ?: "Người dùng",
                email = TokenStore.getUserEmail() ?: "",
                role = TokenStore.getUserRole() ?: "ATTENDEE"
            )
        }
    }

    fun logout() {
        FcmTokenManager.resetSyncState()
        TokenStore.clear()
        _isLoggedIn.value = false
        _currentUserId.value = ""
        _currentRole.value = UserRole.ATTENDEE
    }

    fun setSimulateNetworkError(enabled: Boolean) {
        _simulateNetworkError.value = enabled
    }

    fun setProfileSearchable(enabled: Boolean) {
        _isProfileSearchable.value = enabled
    }

    fun isOrganizer(): Boolean = _currentRole.value == UserRole.ORGANIZER
}
