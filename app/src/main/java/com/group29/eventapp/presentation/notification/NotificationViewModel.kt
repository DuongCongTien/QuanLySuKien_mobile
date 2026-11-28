package com.group29.eventapp.presentation.notification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group29.eventapp.common.AppError
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.NotificationModel
import com.group29.eventapp.data.model.NotificationType
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NotificationViewModel : ViewModel() {

    private val _notifications = MutableStateFlow<List<NotificationModel>>(emptyList())
    private val _notificationsState = MutableStateFlow<UiState<List<NotificationModel>>>(UiState.Loading)
    val notificationsState: StateFlow<UiState<List<NotificationModel>>> = _notificationsState.asStateFlow()

    private var currentFilterType: NotificationType? = null

    init {
        loadNotifications()
    }

    fun loadNotifications() {
        viewModelScope.launch {
            _notificationsState.value = UiState.Loading
            try {
                val response = ApiClient.apiService.getNotifications()
                if (!response.isSuccessful || response.body() == null) {
                    _notificationsState.value = UiState.Error(
                        AppError.NETWORK_SIMULATED_ERROR,
                        ApiClient.extractErrorMessage(response, "Không thể tải thông báo.")
                    )
                    return@launch
                }
                _notifications.value = response.body()!!.items.map { it.toModel() }
                applyFilter()
            } catch (e: Exception) {
                _notificationsState.value = UiState.Error(
                    AppError.NETWORK_SIMULATED_ERROR,
                    e.message ?: "Lỗi kết nối máy chủ."
                )
            }
        }
    }

    fun setFilter(type: NotificationType?) {
        currentFilterType = type
        applyFilter()
    }

    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            runCatching { ApiClient.apiService.markNotificationRead(notificationId) }
            _notifications.value = _notifications.value.map {
                if (it.id == notificationId) it.copy(isRead = true) else it
            }
            applyFilter()
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            runCatching { ApiClient.apiService.markAllNotificationsRead() }
            _notifications.value = _notifications.value.map { it.copy(isRead = true) }
            applyFilter()
        }
    }

    private fun applyFilter() {
        val list = if (currentFilterType != null) {
            _notifications.value.filter { it.type == currentFilterType }
        } else {
            _notifications.value
        }

        if (list.isEmpty()) {
            _notificationsState.value = UiState.Empty()
        } else {
            _notificationsState.value = UiState.Success(list)
        }
    }
}
