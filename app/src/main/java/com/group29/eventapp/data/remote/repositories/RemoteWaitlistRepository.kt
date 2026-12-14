package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.common.SessionManager
import com.group29.eventapp.data.model.RegistrationModel
import com.group29.eventapp.data.model.SeatOfferModel
import com.group29.eventapp.data.model.WaitlistEntryModel
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.domain.repository.WaitlistRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart

class RemoteWaitlistRepository(
    private val api: EventHubApiService = ApiClient.apiService
) : WaitlistRepository {

    private val entriesFlow = MutableStateFlow<List<WaitlistEntryModel>>(emptyList())
    private val activeOfferFlow = MutableStateFlow<SeatOfferModel?>(null)

    override fun getWaitlistEntries(eventId: String): Flow<List<WaitlistEntryModel>> {
        return entriesFlow.onStart {
            try {
                if (SessionManager.isOrganizer()) {
                    val res = api.getOrganizerWaitlist(eventId)
                    if (res.isSuccessful && res.body() != null) {
                        entriesFlow.value = res.body()!!.entries.map { it.toModel() }
                    }
                } else {
                    val res = api.getWaitlistStatus(eventId)
                    if (res.isSuccessful && res.body() != null) {
                        entriesFlow.value = listOfNotNull(res.body()!!.entry?.toModel())
                        activeOfferFlow.value = res.body()!!.activeOffer?.toModel()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep last safe state instead of crashing UI
            }
        }
    }

    override suspend fun getUserWaitlistEntry(eventId: String, userId: String): WaitlistEntryModel? {
        return try {
            val response = api.getWaitlistStatus(eventId)
            if (!response.isSuccessful || response.body() == null) return null
            val body = response.body()!!
            activeOfferFlow.value = body.activeOffer?.toModel()
            body.entry?.toModel()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun joinWaitlist(
        eventId: String,
        userId: String,
        userName: String,
        userEmail: String
    ): Result<WaitlistEntryModel> {
        return runCatching {
            val response = api.joinWaitlist(JoinWaitlistRequestDto(eventId = eventId))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể tham gia danh sách chờ."))
            }
            val model = response.body()!!.toModel()
            entriesFlow.value = listOf(model)
            model
        }
    }

    override suspend fun leaveWaitlist(entryId: String): Boolean {
        return try {
            val response = api.leaveWaitlist(entryId)
            if (response.isSuccessful) {
                entriesFlow.value = entriesFlow.value.filterNot { it.id == entryId }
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

    override fun getActiveSeatOffer(userId: String): Flow<SeatOfferModel?> {
        return activeOfferFlow.onStart {
            try {
                val response = api.getActiveSeatOffer()
                if (response.isSuccessful) {
                    activeOfferFlow.value = response.body()?.toModel()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                activeOfferFlow.value = null
            }
        }
    }

    override suspend fun respondToSeatOffer(offerId: String, isAccepted: Boolean): Result<RegistrationModel?> {
        return runCatching {
            val response = api.respondToSeatOffer(offerId, RespondOfferRequestDto(accepted = isAccepted))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Phản hồi lời mời thất bại."))
            }
            activeOfferFlow.value = null
            response.body()!!.registration?.toModel()
        }
    }
}
