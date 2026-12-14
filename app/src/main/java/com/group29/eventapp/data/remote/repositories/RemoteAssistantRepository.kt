package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.data.model.ChatMessageModel
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.domain.repository.AssistantRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart

class RemoteAssistantRepository(
    private val api: EventHubApiService = ApiClient.apiService
) : AssistantRepository {

    private val messagesFlow = MutableStateFlow<List<ChatMessageModel>>(emptyList())

    override fun getMessages(): Flow<List<ChatMessageModel>> {
        return messagesFlow.onStart {
            try {
                val response = api.getAssistantMessages()
                if (response.isSuccessful && response.body() != null) {
                    messagesFlow.value = response.body()!!.map { it.toModel() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep safe state
            }
        }
    }

    override suspend fun askAssistant(question: String): ChatMessageModel {
        val userMsg = ChatMessageModel(
            id = "user_${System.currentTimeMillis()}",
            sender = "Bạn",
            message = question,
            timestamp = System.currentTimeMillis(),
            isFromAi = false
        )
        messagesFlow.value = messagesFlow.value + userMsg

        return try {
            val response = api.askAssistant(AskAssistantRequestDto(question = question))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể kết nối AI Assistant."))
            }
            val aiMsg = response.body()!!.toModel()
            messagesFlow.value = messagesFlow.value + aiMsg
            aiMsg
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fallback = ChatMessageModel(
                id = "ai_err_${System.currentTimeMillis()}",
                sender = "AI Assistant",
                message = e.message ?: "Tạm thời không thể kết nối Trợ lý AI. Vui lòng thử lại sau.",
                timestamp = System.currentTimeMillis(),
                isFromAi = true
            )
            messagesFlow.value = messagesFlow.value + fallback
            fallback
        }
    }
}
