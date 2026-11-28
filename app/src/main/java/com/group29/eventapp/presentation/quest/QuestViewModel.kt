package com.group29.eventapp.presentation.quest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group29.eventapp.common.UiState
import com.group29.eventapp.data.model.QuestCompletionStatus
import com.group29.eventapp.data.model.QuestModel
import com.group29.eventapp.data.remote.ApiClient
import com.group29.eventapp.di.ServiceLocator
import com.group29.eventapp.domain.repository.QuestRepository
import com.group29.eventapp.presentation.quest.adapter.LeaderboardUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class QuestViewModel(
    private val questRepo: QuestRepository = ServiceLocator.questRepository
) : ViewModel() {

    private val _questsState = MutableStateFlow<UiState<List<QuestModel>>>(UiState.Loading)
    val questsState: StateFlow<UiState<List<QuestModel>>> = _questsState.asStateFlow()

    private val _leaderboardUsers = MutableStateFlow<List<LeaderboardUser>>(emptyList())
    val leaderboardUsers: StateFlow<List<LeaderboardUser>> = _leaderboardUsers.asStateFlow()

    private var allQuests: List<QuestModel> = emptyList()
    private var currentFilterIndex = 0
    private var currentEventId: String = "event_2"

    val totalPoints: Int
        get() = allQuests.filter { it.completionStatus == QuestCompletionStatus.Completed }.sumOf { it.points }

    val completedCount: Int
        get() = allQuests.count { it.completionStatus == QuestCompletionStatus.Completed }

    val totalCount: Int
        get() = allQuests.size

    fun loadQuests(eventId: String = "event_2") {
        currentEventId = eventId
        viewModelScope.launch {
            _questsState.value = UiState.Loading
            try {
                questRepo.getQuests(eventId).collect { list ->
                    allQuests = list
                    applyFilter()
                }
            } catch (e: Exception) {
                _questsState.value = UiState.Error(
                    com.group29.eventapp.common.AppError.NETWORK_SIMULATED_ERROR,
                    e.message ?: "Lỗi tải danh sách nhiệm vụ"
                )
            }
        }

        viewModelScope.launch {
            runCatching {
                val res = ApiClient.apiService.getLeaderboard(eventId)
                if (res.isSuccessful && res.body() != null) {
                    _leaderboardUsers.value = res.body()!!.map {
                        LeaderboardUser(it.rank, it.name, it.subtitle, it.totalPoints)
                    }
                }
            }
        }
    }

    fun completeQuest(questId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val res = ApiClient.apiService.completeQuest(questId)
                if (res.isSuccessful) {
                    loadQuests(currentEventId)
                    onResult(true, "Hoàn thành nhiệm vụ và cộng EXP thành công!")
                } else {
                    onResult(false, ApiClient.extractErrorMessage(res, "Không thể hoàn thành nhiệm vụ."))
                }
            } catch (e: Exception) {
                onResult(false, e.message ?: "Lỗi kết nối máy chủ.")
            }
        }
    }

    fun setFilterIndex(index: Int) {
        currentFilterIndex = index
        applyFilter()
    }

    private fun applyFilter() {
        val filtered = when (currentFilterIndex) {
            1 -> allQuests.filter { it.completionStatus == QuestCompletionStatus.InProgress }
            2 -> allQuests.filter { it.completionStatus == QuestCompletionStatus.PendingVerification }
            3 -> allQuests.filter { it.completionStatus == QuestCompletionStatus.Completed }
            4 -> allQuests.filter { it.completionStatus == QuestCompletionStatus.Rejected }
            else -> allQuests
        }

        if (filtered.isEmpty()) {
            _questsState.value = UiState.Empty()
        } else {
            _questsState.value = UiState.Success(filtered)
        }
    }
}
