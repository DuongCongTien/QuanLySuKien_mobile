package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.data.model.RegistrationModel
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.domain.repository.RegistrationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.UUID

class RemoteRegistrationRepository(
    private val api: EventHubApiService = ApiClient.apiService
) : RegistrationRepository {

    override fun getUserRegistrations(userId: String): Flow<List<RegistrationModel>> = flow {
        val response = api.getMyEvents()
        if (!response.isSuccessful || response.body() == null) {
            throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể tải danh sách vé."))
        }
        val body = response.body()!!
        val all = (body.upcoming + body.attended + body.cancelled).map { it.registration.toModel() }
        emit(all)
    }

    override suspend fun getRegistration(userId: String, eventId: String): RegistrationModel? {
        return try {
            val resolvedEventUuid = if (runCatching { UUID.fromString(eventId) }.isSuccess) {
                eventId
            } else {
                api.getEventDetail(eventId).body()?.id ?: eventId
            }
            val response = api.getMyEvents()
            if (!response.isSuccessful || response.body() == null) return null
            val body = response.body()!!
            val activeRegs = (body.upcoming + body.attended).map { it.registration.toModel() }
            activeRegs.firstOrNull { it.eventId == resolvedEventUuid }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun registerEvent(
        userId: String,
        userName: String,
        userEmail: String,
        eventId: String
    ): Result<RegistrationModel> {
        return runCatching {
            val response = api.registerEvent(RegisterEventRequestDto(eventId = eventId))
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Đăng ký sự kiện thất bại."))
            }
            response.body()!!.toModel()
        }
    }

    override suspend fun cancelRegistration(registrationId: String): Boolean {
        return try {
            api.cancelRegistration(registrationId).isSuccessful
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun verifyAndCheckInTicket(ticketCode: String, eventId: String?): Result<RegistrationModel> {
        return runCatching {
            val response = api.manualCheckIn(
                ManualCheckInRequestDto(
                    ticketCode = ticketCode,
                    eventId = eventId
                )
            )
            if (!response.isSuccessful || response.body() == null) {
                throw IllegalStateException(ApiClient.extractErrorMessage(response, "Check-in thất bại."))
            }
            val scan = response.body()!!
            if (scan.scanResult != "VALID" && scan.scanResult != "ALREADY_CHECKED_IN") {
                throw IllegalStateException(scan.message)
            }
            RegistrationModel(
                id = scan.ticketCode ?: ticketCode,
                eventId = eventId ?: "",
                userId = "",
                userName = scan.attendeeName ?: "Người tham dự",
                userEmail = scan.attendeeEmail ?: "",
                status = com.group29.eventapp.data.model.RegistrationStatus.Registered,
                checkInStatus = com.group29.eventapp.data.model.CheckInStatus.CheckedIn,
                ticketCode = scan.ticketCode ?: ticketCode,
                registeredAt = scan.checkedInAtMillis ?: System.currentTimeMillis(),
                checkInAt = scan.checkedInAtMillis
            )
        }
    }

    override fun getEventAttendees(eventId: String): Flow<List<RegistrationModel>> = flow {
        val response = api.getOrganizerEventAttendees(eventId)
        if (!response.isSuccessful || response.body() == null) {
            throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể tải danh sách người tham dự."))
        }
        emit(response.body()!!.map { it.toModel() })
    }
}
