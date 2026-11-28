package com.group29.eventapp.presentation.organizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group29.eventapp.common.AppError
import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.EventModel
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class OrganizerDashboardData(
    val totalRegistered: Int,
    val totalCheckedIn: Int,
    val totalPending: Int,
    val totalCancelled: Int,
    val attendanceRate: Float,
    val managedEvents: List<EventModel>
)

class OrganizerDashboardViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<OrganizerDashboardData>>(UiState.Loading)
    val uiState: StateFlow<UiState<OrganizerDashboardData>> = _uiState.asStateFlow()

    init {
        loadDashboard()
    }

    fun loadDashboard() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading

            if (SessionManager.simulateNetworkError.value) {
                _uiState.value = UiState.Error(
                    AppError.NETWORK_SIMULATED_ERROR,
                    AppError.NETWORK_SIMULATED_ERROR.defaultMessage
                )
                return@launch
            }

            try {
                val res = ApiClient.apiService.getOrganizerDashboard()
                if (!res.isSuccessful || res.body() == null) {
                    _uiState.value = UiState.Error(
                        AppError.NETWORK_SIMULATED_ERROR,
                        ApiClient.extractErrorMessage(res, "Không thể tải dữ liệu Dashboard BTC.")
                    )
                    return@launch
                }
                val dto = res.body()!!
                _uiState.value = UiState.Success(
                    OrganizerDashboardData(
                        totalRegistered = dto.totalRegistered,
                        totalCheckedIn = dto.totalCheckedIn,
                        totalPending = dto.totalPending,
                        totalCancelled = dto.totalCancelled,
                        attendanceRate = dto.attendanceRate,
                        managedEvents = dto.managedEvents.map { it.toModel() }
                    )
                )
            } catch (e: Exception) {
                _uiState.value = UiState.Error(
                    AppError.NETWORK_SIMULATED_ERROR,
                    e.message ?: "Lỗi kết nối máy chủ."
                )
            }
        }
    }
}
