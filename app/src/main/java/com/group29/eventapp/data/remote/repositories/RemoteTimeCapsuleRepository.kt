package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.data.model.CapsuleAttachmentModel
import com.group29.eventapp.data.model.CapsuleReplyModel
import com.group29.eventapp.data.model.TimeCapsuleModel
import com.group29.eventapp.data.model.TimeCapsuleType
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.domain.repository.TimeCapsuleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import okhttp3.MultipartBody

class RemoteTimeCapsuleRepository(
    private val api: EventHubApiService = ApiClient.apiService
) : TimeCapsuleRepository {

    private val capsulesFlow = MutableStateFlow<List<TimeCapsuleModel>>(emptyList())

    override fun getCapsules(userId: String): Flow<List<TimeCapsuleModel>> {
        return capsulesFlow.onStart {
            try {
                val response = api.getCapsules()
                if (response.isSuccessful && response.body() != null) {
                    capsulesFlow.value = response.body()!!.map { it.toModel() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep safe state
            }
        }
    }

    override suspend fun getCapsuleById(capsuleId: String): TimeCapsuleModel? {
        return try {
            val response = api.getCapsuleById(capsuleId)
            if (response.isSuccessful && response.body() != null) {
                response.body()!!.toModel()
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun createCapsule(capsule: TimeCapsuleModel): Result<TimeCapsuleModel> {
        return runCatching {
            val typeStr = when (capsule.type) {
                TimeCapsuleType.Friend -> "FRIEND"
                TimeCapsuleType.Community -> "COMMUNITY"
                TimeCapsuleType.Personal -> "PERSONAL"
            }
            val response = api.createCapsule(
                CreateTimeCapsuleRequestDto(
                    eventId = capsule.eventId,
                    type = typeStr,
                    title = capsule.title,
                    message = capsule.message,
                    recipientName = capsule.recipientName.takeIf { it.isNotBlank() },
                    unlockAtMillis = capsule.unlockAt,
                    isPublic = capsule.isPublic
                )
            )
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể tạo Hộp thời gian."))
            }
            val model = response.body()!!.toModel()
            capsulesFlow.value = listOf(model) + capsulesFlow.value
            model
        }
    }

    override suspend fun openCapsule(capsuleId: String): Result<TimeCapsuleModel> {
        return runCatching {
            val response = api.openCapsule(capsuleId)
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Chưa đến thời điểm mở khóa Hộp thời gian."))
            }
            val model = response.body()!!.toModel()
            capsulesFlow.value = capsulesFlow.value.map { if (it.id == model.id) model else it }
            model
        }
    }

    override suspend fun uploadAttachments(
        capsuleId: String,
        parts: List<MultipartBody.Part>
    ): Result<List<CapsuleAttachmentModel>> {
        return runCatching {
            val response = api.uploadCapsuleAttachments(capsuleId, parts)
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Tải lên tệp đính kèm thất bại."))
            }
            response.body()!!.map { it.toModel() }
        }
    }

    override suspend fun getReplies(capsuleId: String): Result<List<CapsuleReplyModel>> {
        return runCatching {
            val response = api.getCapsuleReplies(capsuleId)
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể tải phản hồi."))
            }
            response.body()!!.items.map { it.toModel() }
        }
    }

    override suspend fun addReply(capsuleId: String, content: String): Result<CapsuleReplyModel> {
        return runCatching {
            val response = api.addCapsuleReply(capsuleId, CreateCapsuleReplyRequestDto(content = content))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Gửi phản hồi thất bại."))
            }
            response.body()!!.toModel()
        }
    }

    override suspend fun createShareLink(
        capsuleId: String,
        expiresInHours: Long?
    ): Result<CapsuleShareCreatedDto> {
        return runCatching {
            val response = api.createCapsuleShare(capsuleId, CreateCapsuleShareRequestDto(expiresInHours = expiresInHours))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể tạo liên kết chia sẻ."))
            }
            response.body()!!
        }
    }
}
