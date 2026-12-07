package com.group29.eventapp.presentation.organizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.QuestModel
import com.group29.eventapp.data.model.QuestStatus
import com.group29.eventapp.di.ServiceLocator
import com.group29.eventapp.domain.repository.QuestRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OrganizerQuestEditorViewModel(
    private val questRepo: QuestRepository = ServiceLocator.questRepository
) : ViewModel() {

    private val _questsState = MutableStateFlow<UiState<List<QuestModel>>>(UiState.Loading)
    val questsState: StateFlow<UiState<List<QuestModel>>> = _questsState.asStateFlow()

    private var currentEventId: String = "event_2"

    fun loadQuests(eventId: String = "event_2") {
        currentEventId = eventId
        viewModelScope.launch {
            _questsState.value = UiState.Loading
            questRepo.getQuests(eventId).collect { list ->
                if (list.isEmpty()) {
                    _questsState.value = UiState.Empty()
                } else {
                    _questsState.value = UiState.Success(list)
                }
            }
        }
    }

    fun createQuest(
        title: String,
        desc: String,
        points: Int,
        maxAttempts: Int,
        verification: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val newQuest = QuestModel(
                id = "quest_${System.currentTimeMillis()}",
                eventId = currentEventId,
                title = title,
                description = desc,
                points = points,
                maxAttempts = maxAttempts,
                verificationMethod = verification,
                status = QuestStatus.Active
            )
            val success = questRepo.createQuest(newQuest)
            if (success) {
                onResult(true, "Tạo nhiệm vụ thành công!")
            } else {
                onResult(false, "Không thể tạo nhiệm vụ.")
            }
        }
    }

    fun updateQuest(
        original: QuestModel,
        title: String,
        desc: String,
        points: Int,
        maxAttempts: Int,
        verification: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val updated = original.copy(
                title = title,
                description = desc,
                points = points,
                maxAttempts = maxAttempts,
                verificationMethod = verification
            )
            val success = questRepo.updateQuest(updated)
            if (success) {
                onResult(true, "Đã cập nhật nhiệm vụ!")
            } else {
                onResult(false, "Không thể cập nhật nhiệm vụ.")
            }
        }
    }

    fun deleteQuest(questId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val success = questRepo.deleteQuest(questId)
            if (success) {
                onResult(true, "Đã xóa nhiệm vụ!")
            } else {
                onResult(false, "Không thể xóa nhiệm vụ.")
            }
        }
    }
}
