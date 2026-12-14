package com.group29.eventapp.data.remote.repositories

import com.group29.eventapp.data.model.EventModel
import com.group29.eventapp.data.model.EventStatus
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.fromEventStatus
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import com.group29.eventapp.domain.repository.EventRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

class RemoteEventRepository(
    private val api: EventHubApiService = ApiClient.apiService
) : EventRepository {

    private val cachedEvents = MutableStateFlow<List<EventModel>>(emptyList())

    override fun getEvents(): Flow<List<EventModel>> = flow {
        val response = api.searchEvents(page = 0, size = 50)
        if (!response.isSuccessful || response.body() == null) {
            throw IllegalStateException(ApiClient.extractErrorMessage(response, "Không thể tải danh sách sự kiện."))
        }
        val mapped = response.body()!!.items.map { it.toModel() }
        cachedEvents.value = mapped
        emit(mapped)
    }

    override suspend fun getEventById(id: String): EventModel? {
        return try {
            val response = api.getEventDetail(id)
            if (response.isSuccessful && response.body() != null) {
                response.body()!!.toModel()
            } else {
                null
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override fun searchEvents(
        query: String,
        category: String?,
        status: EventStatus?,
        isOnline: Boolean?
    ): Flow<List<EventModel>> = flow {
        val response = api.searchEvents(
            query = query.takeIf { it.isNotBlank() },
            category = category?.takeIf { it.isNotBlank() && it != "Tất cả" },
            status = status?.let { fromEventStatus(it) },
            isOnline = isOnline,
            page = 0,
            size = 50
        )
        if (!response.isSuccessful || response.body() == null) {
            throw IllegalStateException(ApiClient.extractErrorMessage(response, "Lỗi tìm kiếm sự kiện."))
        }
        emit(response.body()!!.items.map { it.toModel() })
    }

    override suspend fun createEvent(event: EventModel): Boolean {
        val request = CreateEventRequestDto(
            title = event.title,
            description = event.description,
            category = event.category.ifBlank { "Công nghệ" },
            location = event.location,
            isOnline = event.isOnline,
            startTimeMillis = event.startTime,
            endTimeMillis = event.endTime,
            capacity = event.capacity,
            status = fromEventStatus(event.status),
            isFeatured = event.isFeatured,
            requirements = event.requirements
        )
        return api.createEvent(request).isSuccessful
    }

    override suspend fun updateEvent(event: EventModel): Boolean {
        val request = CreateEventRequestDto(
            title = event.title,
            description = event.description,
            category = event.category.ifBlank { "Công nghệ" },
            location = event.location,
            isOnline = event.isOnline,
            startTimeMillis = event.startTime,
            endTimeMillis = event.endTime,
            capacity = event.capacity,
            status = fromEventStatus(event.status),
            isFeatured = event.isFeatured,
            requirements = event.requirements
        )
        return api.updateEvent(event.id, request).isSuccessful
    }

    override suspend fun cancelEvent(id: String): Boolean {
        return api.cancelEvent(id).isSuccessful
    }
}
