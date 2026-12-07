package com.group29.eventapp.presentation.journey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.UserJourneyModel
import com.group29.eventapp.data.model.UserJourneyStatus
import com.group29.eventapp.di.ServiceLocator
import com.group29.eventapp.domain.repository.JourneyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class JourneyOverviewViewModel(
    private val journeyRepo: JourneyRepository = ServiceLocator.journeyRepository
) : ViewModel() {

    private val _journeyState = MutableStateFlow<UiState<UserJourneyModel>>(UiState.Loading)
    val journeyState: StateFlow<UiState<UserJourneyModel>> = _journeyState.asStateFlow()

    private var currentEventId: String = "event_2"

    fun loadJourney(eventId: String = "event_2", userId: String = com.group29.eventapp.common.SessionManager.currentUserId.value) {
        currentEventId = eventId
        viewModelScope.launch {
            _journeyState.value = UiState.Loading
            journeyRepo.getUserJourney(eventId, userId).collect { journey ->
                if (journey == null) {
                    _journeyState.value = UiState.Empty()
                } else {
                    _journeyState.value = UiState.Success(journey)
                }
            }
        }
    }

    fun simulateScheduleChange() {
        viewModelScope.launch {
            journeyRepo.simulateScheduleChange(currentEventId)
        }
    }

    fun applyAlternative(stepId: String, alternativeId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = journeyRepo.applyAlternative(stepId, alternativeId)
            if (result.isSuccess) {
                _journeyState.value = UiState.Success(result.getOrThrow())
                onResult(true, "Đã áp dụng phương án thay thế thành công!")
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "Không thể áp dụng phương án thay thế.")
            }
        }
    }
}
