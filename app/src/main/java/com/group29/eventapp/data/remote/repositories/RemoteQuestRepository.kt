package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.data.model.QuestModel
import com.group29.eventapp.data.model.SecretMissionModel
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.toMissionModel
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.domain.repository.QuestRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import okhttp3.MultipartBody

class RemoteQuestRepository(
    private val api: EventHubApiService = ApiClient.apiService
) : QuestRepository {

    private val questsFlow = MutableStateFlow<List<QuestModel>>(emptyList())
    private val missionsFlow = MutableStateFlow<List<SecretMissionModel>>(emptyList())
    private var lastEventId: String = "event_2"

    override fun getQuests(eventId: String): Flow<List<QuestModel>> {
        lastEventId = eventId
        return questsFlow.onStart {
            try {
                val response = api.getQuests(eventId)
                if (response.isSuccessful && response.body() != null) {
                    questsFlow.value = response.body()!!.map { it.toModel() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing state on transient errors
            }
        }
    }

    override fun getSecretMissions(eventId: String): Flow<List<SecretMissionModel>> {
        lastEventId = eventId
        return missionsFlow.onStart {
            refreshMissions(eventId)
        }
    }

    private suspend fun refreshMissions(eventId: String) {
        try {
            if (SessionManager.isOrganizer()) {
                val response = api.getOrganizerMissionSubmissions(eventId)
                if (response.isSuccessful && response.body() != null) {
                    missionsFlow.value = response.body()!!.map { it.toMissionModel() }
                }
            } else {
                val response = api.getSecretMissions(eventId)
                if (response.isSuccessful && response.body() != null) {
                    missionsFlow.value = response.body()!!.map { it.toModel() }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep existing state on transient errors
        }
    }

    override suspend fun unlockMissionHint(missionId: String): Result<SecretMissionModel> {
        return runCatching {
            val response = api.unlockMissionHint(missionId)
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể mở khóa gợi ý."))
            }
            val model = response.body()!!.toModel()
            missionsFlow.value = missionsFlow.value.map { if (it.id == model.id) model else it }
            model
        }
    }

    override suspend fun uploadMissionEvidenceFile(missionId: String, filePart: MultipartBody.Part): Result<String> {
        return runCatching {
            val response = api.uploadMissionEvidence(missionId, filePart)
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Tải ảnh minh chứng thất bại."))
            }
            response.body()!!.fileUrl
        }
    }

    override suspend fun submitMissionEvidence(
        missionId: String,
        evidence: String,
        evidenceFileUrl: String?
    ): Result<SecretMissionModel> {
        return runCatching {
            val response = api.submitMissionEvidence(
                missionId,
                SubmitMissionEvidenceRequestDto(
                    evidenceText = evidence,
                    evidenceFileUrl = evidenceFileUrl
                )
            )
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Gửi bằng chứng thất bại."))
            }
            val model = response.body()!!.toModel()
            missionsFlow.value = missionsFlow.value.map { if (it.id == model.id) model else it }
            model
        }
    }

    override suspend fun reviewMission(
        missionId: String,
        isApproved: Boolean,
        rejectionReason: String?
    ): Result<SecretMissionModel> {
        return runCatching {
            val response = api.reviewMission(
                missionId,
                ReviewMissionRequestDto(approved = isApproved, rejectionReason = rejectionReason)
            )
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Duyệt nhiệm vụ thất bại."))
            }
            val model = response.body()!!.toMissionModel()
            refreshMissions(lastEventId)
            model
        }
    }

    override suspend fun claimMissionReward(missionId: String): Result<SecretMissionModel> {
        return runCatching {
            val response = api.claimMissionReward(missionId)
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Nhận thưởng thất bại."))
            }
            val model = response.body()!!.toModel()
            missionsFlow.value = missionsFlow.value.map { if (it.id == model.id) model else it }
            model
        }
    }

    override suspend fun createQuest(quest: QuestModel): Boolean {
        val response = api.createQuest(
            eventIdOrCode = quest.eventId.ifBlank { lastEventId },
            request = CreateQuestRequestDto(
                title = quest.title,
                description = quest.description,
                points = quest.points,
                maxAttempts = quest.maxAttempts,
                verificationMethod = quest.verificationMethod
            )
        )
        if (response.isSuccessful && response.body() != null) {
            questsFlow.value = listOf(response.body()!!.toModel()) + questsFlow.value
            return true
        }
        return false
    }

    override suspend fun updateQuest(quest: QuestModel): Boolean {
        val response = api.updateQuest(
            questIdOrCode = quest.id,
            request = CreateQuestRequestDto(
                title = quest.title,
                description = quest.description,
                points = quest.points,
                maxAttempts = quest.maxAttempts,
                verificationMethod = quest.verificationMethod
            )
        )
        if (response.isSuccessful && response.body() != null) {
            val updated = response.body()!!.toModel()
            questsFlow.value = questsFlow.value.map { if (it.id == updated.id) updated else it }
            return true
        }
        return false
    }

    override suspend fun deleteQuest(questId: String): Boolean {
        val response = api.deleteQuest(questId)
        if (response.isSuccessful) {
            questsFlow.value = questsFlow.value.filterNot { it.id == questId }
            return true
        }
        return false
    }
}
