package com.group29.eventapp.presentation.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group29.eventapp.common.AppError
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.EventModel
import com.group29.eventapp.data.model.EventStatus
import com.group29.eventapp.di.ServiceLocator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class SearchFilterViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<List<EventModel>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<EventModel>>> = _uiState.asStateFlow()

    var currentQuery: String = ""
        private set
    var currentCategory: String? = null
        private set
    var currentStatus: EventStatus? = null
        private set
    var currentIsOnline: Boolean? = null
        private set

    init {
        performSearch()
    }

    fun updateQuery(query: String) {
        currentQuery = query
        performSearch()
    }

    fun applyFilters(category: String?, status: EventStatus?, isOnline: Boolean?) {
        currentCategory = category
        currentStatus = status
        currentIsOnline = isOnline
        performSearch()
    }

    fun resetFilters() {
        currentQuery = ""
        currentCategory = null
        currentStatus = null
        currentIsOnline = null
        performSearch()
    }

    fun performSearch(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.value = UiState.Loading
            }

            if (SessionManager.simulateNetworkError.value) {
                _uiState.value = UiState.Error(
                    AppError.NETWORK_SIMULATED_ERROR,
                    AppError.NETWORK_SIMULATED_ERROR.defaultMessage
                )
                return@launch
            }

            ServiceLocator.eventRepository.searchEvents(
                query = currentQuery,
                category = currentCategory,
                status = currentStatus,
                isOnline = currentIsOnline
            ).catch {
                if (!silent || _uiState.value !is UiState.Success) {
                    _uiState.value = UiState.Error(AppError.NETWORK_SIMULATED_ERROR, it.message ?: "Lỗi tìm kiếm")
                }
            }.collect { events ->
                val now = System.currentTimeMillis()
                // Đồng bộ trạng thái theo thời gian thực & ẩn sự kiện Draft / đã kết thúc khỏi giao diện (vẫn lưu trong database)
                val visibleEvents = events.map { ev ->
                    val syncedStatus = when {
                        ev.status == EventStatus.Draft || ev.status == EventStatus.Cancelled || ev.status == EventStatus.Completed -> ev.status
                        ev.endTime <= now -> EventStatus.Completed
                        ev.startTime <= now -> EventStatus.Ongoing
                        ev.status == EventStatus.Ongoing -> EventStatus.Published
                        else -> ev.status
                    }
                    if (syncedStatus != ev.status) ev.copy(status = syncedStatus) else ev
                }.filter {
                    it.status != EventStatus.Draft &&
                        it.status != EventStatus.Completed &&
                        it.endTime > now &&
                        (currentStatus == null || it.status == currentStatus)
                }
                if (visibleEvents.isEmpty()) {
                    _uiState.value = UiState.Empty("Không tìm thấy sự kiện nào phù hợp với điều kiện tìm kiếm và bộ lọc của bạn.")
                } else {
                    _uiState.value = UiState.Success(visibleEvents)
                }
            }
        }
    }
}
