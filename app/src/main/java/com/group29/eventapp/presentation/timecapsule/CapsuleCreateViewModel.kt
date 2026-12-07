package com.group29.eventapp.presentation.timecapsule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group29.eventapp.data.model.TimeCapsuleModel
import com.group29.eventapp.data.model.TimeCapsuleStatus
import com.group29.eventapp.data.model.TimeCapsuleType
import com.group29.eventapp.di.ServiceLocator
import com.group29.eventapp.domain.repository.TimeCapsuleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MultipartBody
import java.util.concurrent.TimeUnit

class CapsuleCreateViewModel(
    private val capsuleRepo: TimeCapsuleRepository = ServiceLocator.timeCapsuleRepository
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun createAndSealCapsule(
        title: String,
        message: String,
        recipient: String,
        type: TimeCapsuleType,
        isPublic: Boolean,
        unlockAt: Long,
        attachmentParts: List<MultipartBody.Part> = emptyList(),
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            val capsule = TimeCapsuleModel(
                id = "tc_${System.currentTimeMillis()}",
                eventId = "event_2",
                creatorId = com.group29.eventapp.common.SessionManager.currentUserId.value,
                creatorName = com.group29.eventapp.common.SessionManager.currentUserName.value,
                recipientName = recipient,
                title = title,
                message = message,
                type = type,
                status = TimeCapsuleStatus.Sealed,
                createdAt = System.currentTimeMillis(),
                unlockAt = unlockAt,
                isPublic = isPublic
            )

            val result = capsuleRepo.createCapsule(capsule)
            if (result.isSuccess) {
                val created = result.getOrThrow()
                if (attachmentParts.isNotEmpty()) {
                    val uploadResult = capsuleRepo.uploadAttachments(created.id, attachmentParts)
                    _isLoading.value = false
                    if (uploadResult.isFailure) {
                        onResult(
                            true,
                            "Đã tạo Hộp thời gian, nhưng tải tệp đính kèm gặp lỗi: ${uploadResult.exceptionOrNull()?.message}"
                        )
                        return@launch
                    }
                } else {
                    _isLoading.value = false
                }
                onResult(true, "Đã niêm phong Hộp thời gian thành công!")
            } else {
                _isLoading.value = false
                onResult(false, result.exceptionOrNull()?.message ?: "Không thể tạo hộp thời gian.")
            }
        }
    }
}
