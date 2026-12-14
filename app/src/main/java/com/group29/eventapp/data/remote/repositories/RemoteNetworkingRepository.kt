package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.data.model.NetworkingMatchModel
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.domain.repository.NetworkingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class RemoteNetworkingRepository(
    private val api: EventHubApiService = ApiClient.apiService
) : NetworkingRepository {

    private val matchesFlow = MutableStateFlow<List<NetworkingMatchModel>>(emptyList())
    private var currentEventId: String = "event_2"

    override fun getSuggestedMatches(eventId: String, userId: String): Flow<List<NetworkingMatchModel>> {
        currentEventId = eventId
        return matchesFlow.onStart {
            try {
                val response = api.getSuggestedMatches(eventId)
                if (response.isSuccessful && response.body() != null) {
                    matchesFlow.value = response.body()!!.map { it.toModel() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep safe state
            }
        }
    }

    override fun getPendingInvitations(): Flow<List<NetworkingMatchModel>> {
        return matchesFlow.onStart {
            try {
                val response = api.getPendingInvitations()
                if (response.isSuccessful && response.body() != null) {
                    val pending = response.body()!!.map { it.toModel() }
                    if (matchesFlow.value.isEmpty()) {
                        matchesFlow.value = pending
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep safe state
            }
        }.map { list -> list.filter { it.connectionStatus == com.group29.eventapp.data.model.ConnectionStatus.Pending } }
    }

    override suspend fun sendInvitation(targetUserId: String): Boolean {
        return try {
            val response = api.sendInvitation(
                SendConnectionInvitationRequestDto(eventId = currentEventId, targetUserId = targetUserId)
            )
            if (response.isSuccessful && response.body() != null) {
                val updated = response.body()!!.toModel()
                matchesFlow.value = matchesFlow.value.map {
                    if (it.user.id == targetUserId) updated else it
                }
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun respondToInvitation(targetUserId: String, isAccepted: Boolean): Boolean {
        return try {
            val response = api.respondToInvitation(
                targetUserId,
                RespondConnectionInvitationRequestDto(accepted = isAccepted, eventId = currentEventId)
            )
            if (response.isSuccessful && response.body() != null) {
                val updated = response.body()!!.toModel()
                matchesFlow.value = matchesFlow.value.map {
                    if (it.user.id == targetUserId) updated else it
                }
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }
}
