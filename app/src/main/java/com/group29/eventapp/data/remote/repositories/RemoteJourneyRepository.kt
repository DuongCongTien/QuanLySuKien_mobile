package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.data.model.JourneyStepModel
import com.group29.eventapp.data.model.UserJourneyModel
import com.group29.eventapp.data.model.UserJourneyStatus
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.domain.repository.JourneyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart

class RemoteJourneyRepository(
    private val api: EventHubApiService = ApiClient.apiService
) : JourneyRepository {

    private val journeyFlow = MutableStateFlow<UserJourneyModel?>(null)
    private var currentEventId: String = "event_2"

    override fun getUserJourney(eventId: String, userId: String): Flow<UserJourneyModel?> {
        currentEventId = eventId
        return journeyFlow.onStart {
            refreshJourney(eventId)
        }
    }

    private suspend fun refreshJourney(eventId: String) {
        try {
            val response = api.getUserJourney(eventId)
            journeyFlow.value = if (response.isSuccessful && response.body() != null) {
                response.body()!!.toModel()
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            journeyFlow.value = null
        }
    }

    override suspend fun setupJourney(
        eventId: String,
        userId: String,
        goal: String,
        topics: List<String>,
        availableTime: String,
        priority: String
    ): Result<UserJourneyModel> {
        return runCatching {
            currentEventId = eventId
            val response = api.setupJourney(
                eventIdOrCode = eventId,
                request = SetupJourneyRequestDto(
                    goal = goal,
                    topics = topics,
                    availableTime = availableTime,
                    priority = priority
                )
            )
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể thiết lập lộ trình."))
            }
            val model = response.body()!!.toModel()
            journeyFlow.value = model
            model
        }
    }

    override suspend fun checkInStep(stepId: String): Result<JourneyStepModel> {
        return runCatching {
            val response = api.checkInStep(stepId)
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Check-in bước thất bại."))
            }
            val step = response.body()!!.toModel()
            refreshJourney(currentEventId)
            step
        }
    }

    override suspend fun completeStep(stepId: String): Result<JourneyStepModel> {
        return runCatching {
            val response = api.completeStep(stepId)
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể hoàn thành bước."))
            }
            val step = response.body()!!.toModel()
            refreshJourney(currentEventId)
            step
        }
    }

    override suspend fun skipStep(stepId: String, reason: String): Result<JourneyStepModel> {
        return runCatching {
            val response = api.skipStep(stepId, SkipStepRequestDto(reason = reason))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể bỏ qua bước này."))
            }
            val step = response.body()!!.toModel()
            refreshJourney(currentEventId)
            step
        }
    }

    override suspend fun applyAlternative(stepId: String, alternativeId: String): Result<UserJourneyModel> {
        return runCatching {
            val response = api.applyJourneyAlternative(stepId, ApplyAlternativeRequestDto(alternativeId = alternativeId))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể áp dụng phương án thay thế."))
            }
            val model = response.body()!!.toModel()
            journeyFlow.value = model
            model
        }
    }

    override suspend fun simulateScheduleChange(eventId: String): Boolean {
        val response = api.triggerScheduleChange(eventId)
        if (response.isSuccessful) {
            refreshJourney(eventId)
            return true
        }
        journeyFlow.value = journeyFlow.value?.copy(status = UserJourneyStatus.NeedsUpdate)
        return false
    }
}
