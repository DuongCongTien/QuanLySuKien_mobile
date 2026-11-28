package com.group29.eventhub.map.repository

import com.group29.eventhub.map.entity.MapMarkerEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface MapMarkerRepository : JpaRepository<MapMarkerEntity, UUID> {
    fun findAllByEventIdOrderByCreatedAtAsc(eventId: UUID): List<MapMarkerEntity>
    fun findAllByEventIdAndMarkerTypeOrderByCreatedAtAsc(eventId: UUID, markerType: String): List<MapMarkerEntity>
    fun findByLegacyCode(legacyCode: String): MapMarkerEntity?
}
