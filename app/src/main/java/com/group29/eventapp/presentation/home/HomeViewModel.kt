package com.group29.eventapp.presentation.home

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

data class HomeData(
    val featuredEvents: List<EventModel>,
    val recommendedEvents: List<EventModel>,
    val upcomingEvents: List<EventModel>
)

class HomeViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<HomeData>>(UiState.Loading)
    val uiState: StateFlow<UiState<HomeData>> = _uiState.asStateFlow()

    private var selectedCategory: String = "Tất cả"

    init {
        loadHomeData()
    }

    fun setCategory(category: String) {
        selectedCategory = category
        loadHomeData()
    }

    fun refresh() {
        loadHomeData(silent = false)
    }

    fun refreshSilently() {
        loadHomeData(silent = _uiState.value is UiState.Success)
    }

    fun loadHomeData(silent: Boolean = false) {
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

            ServiceLocator.eventRepository.getEvents()
                .catch {
                    if (!silent || _uiState.value !is UiState.Success) {
                        _uiState.value = UiState.Error(AppError.NETWORK_SIMULATED_ERROR, it.message ?: "Lỗi tải dữ liệu")
                    }
                }
                .collect { allEvents ->
                    val now = System.currentTimeMillis()
                    // Đồng bộ trạng thái theo thời gian thực & ẩn sự kiện bản nháp / đã kết thúc khỏi giao diện (vẫn lưu trong database)
                    val activeEvents = allEvents.map { ev ->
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
                            it.endTime > now
                    }
                    // Lọc theo danh mục nếu có
                    val filtered = if (selectedCategory == "Tất cả") {
                        activeEvents
                    } else {
                        activeEvents.filter { it.category == selectedCategory }
                    }

                    if (filtered.isEmpty()) {
                        _uiState.value = UiState.Empty("Không có sự kiện nào thuộc danh mục này")
                    } else {
                        val featured = filtered.filter { it.isFeatured }
                        val recommended = filtered
                            .filter { it.status == EventStatus.Ongoing || it.status == EventStatus.Published }
                            .sortedBy { if (it.status == EventStatus.Ongoing) 0 else 1 }
                        val upcoming = filtered
                            .filter {
                                it.status == EventStatus.Ongoing ||
                                    it.status == EventStatus.Published ||
                                    it.status == EventStatus.RegistrationClosed
                            }
                            .sortedBy { if (it.status == EventStatus.Ongoing) 0 else 1 }

                        _uiState.value = UiState.Success(
                            HomeData(
                                featuredEvents = if (featured.isNotEmpty()) featured else filtered.take(2),
                                recommendedEvents = if (recommended.isNotEmpty()) recommended else filtered,
                                upcomingEvents = if (upcoming.isNotEmpty()) upcoming else filtered
                            )
                        )
                    }
                }
        }
    }
}
