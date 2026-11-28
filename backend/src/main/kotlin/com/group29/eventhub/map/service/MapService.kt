package com.group29.eventhub.map.service

import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.map.dto.MapMarkerDto
import com.group29.eventhub.map.dto.UpsertMapMarkerRequest
import com.group29.eventhub.map.entity.MapMarkerEntity
import com.group29.eventhub.map.repository.MapMarkerRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class MapService(
    private val mapMarkerRepository: MapMarkerRepository,
    private val eventService: EventService
) {

    private val allowedTypes = setOf("STAGE", "ROOM", "BOOTH", "FOOD", "WC", "SUPPORT", "EXIT")

    @Transactional(readOnly = true)
    fun getMarkersForEvent(eventIdOrCode: String, typeFilter: String?): List<MapMarkerDto> {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        val normalizedType = typeFilter?.takeIf { it.isNotBlank() }?.let(::normalizeMarkerType)
        val markers = if (normalizedType != null) {
            mapMarkerRepository.findAllByEventIdAndMarkerTypeOrderByCreatedAtAsc(event.id, normalizedType)
        } else {
            mapMarkerRepository.findAllByEventIdOrderByCreatedAtAsc(event.id)
        }
        return markers.map(::toDto)
    }

    @Transactional
    fun createMarker(organizerId: UUID, eventIdOrCode: String, request: UpsertMapMarkerRequest): MapMarkerDto {
        val event = eventService.resolveEventEntity(eventIdOrCode)
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        val markerType = normalizeMarkerType(request.markerType)
        val entity = mapMarkerRepository.save(
            MapMarkerEntity(
                id = UuidV7Generator.next(),
                eventId = event.id,
                title = request.title.trim(),
                markerType = markerType,
                xPercent = request.xPercent,
                yPercent = request.yPercent,
                currentActivity = request.currentActivity.trim()
            )
        )
        return toDto(entity)
    }

    @Transactional
    fun updateMarker(organizerId: UUID, markerIdOrCode: String, request: UpsertMapMarkerRequest): MapMarkerDto {
        val entity = resolveMarker(markerIdOrCode)
        val event = eventService.resolveEventEntity(entity.eventId.toString())
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        entity.title = request.title.trim()
        entity.markerType = normalizeMarkerType(request.markerType)
        entity.xPercent = request.xPercent
        entity.yPercent = request.yPercent
        entity.currentActivity = request.currentActivity.trim()
        return toDto(mapMarkerRepository.save(entity))
    }

    @Transactional
    fun deleteMarker(organizerId: UUID, markerIdOrCode: String) {
        val entity = resolveMarker(markerIdOrCode)
        val event = eventService.resolveEventEntity(entity.eventId.toString())
        if (event.organizerId != organizerId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }
        mapMarkerRepository.delete(entity)
    }

    private fun resolveMarker(markerIdOrCode: String): MapMarkerEntity {
        val uuid = runCatching { UUID.fromString(markerIdOrCode) }.getOrNull()
        val entity = if (uuid != null) {
            mapMarkerRepository.findById(uuid).orElse(null)
        } else {
            mapMarkerRepository.findByLegacyCode(markerIdOrCode)
        }
        return entity ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy điểm đánh dấu trên sơ đồ.")
    }

    private fun normalizeMarkerType(input: String): String {
        val mapped = when (input.trim().uppercase()) {
            "SANKHAU", "STAGE" -> "STAGE"
            "PHONGHOITHAO", "ROOM" -> "ROOM"
            "GIANHANG", "BOOTH" -> "BOOTH"
            "ANUONG", "FOOD" -> "FOOD"
            "VESINH", "WC" -> "WC"
            "HOTRO", "SUPPORT" -> "SUPPORT"
            "THOATHIEM", "EXIT" -> "EXIT"
            else -> input.trim().uppercase()
        }
        if (mapped !in allowedTypes) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Loại marker không hợp lệ: $input")
        }
        return mapped
    }

    private fun toCategoryLabel(markerType: String): String = when (markerType) {
        "STAGE" -> "SanKhau"
        "ROOM" -> "PhongHoiThao"
        "BOOTH" -> "GianHang"
        "FOOD" -> "AnUong"
        "WC" -> "VeSinh"
        "SUPPORT" -> "HoTro"
        "EXIT" -> "ThoatHiem"
        else -> markerType
    }

    private fun toDto(entity: MapMarkerEntity): MapMarkerDto {
        return MapMarkerDto(
            id = entity.id,
            legacyCode = entity.legacyCode,
            eventId = entity.eventId,
            title = entity.title,
            markerType = entity.markerType,
            category = toCategoryLabel(entity.markerType),
            xPercent = entity.xPercent.toFloat(),
            yPercent = entity.yPercent.toFloat(),
            currentActivity = entity.currentActivity
        )
    }
}
