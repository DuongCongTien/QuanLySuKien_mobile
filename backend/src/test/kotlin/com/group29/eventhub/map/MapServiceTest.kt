package com.group29.eventhub.map

import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.map.entity.MapMarkerEntity
import com.group29.eventhub.map.repository.MapMarkerRepository
import com.group29.eventhub.map.service.MapService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.math.BigDecimal
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

class MapServiceTest {

    private val mapMarkerRepository: MapMarkerRepository = mock()
    private val eventService: EventService = mock()

    private lateinit var mapService: MapService

    @BeforeEach
    fun setup() {
        mapService = MapService(mapMarkerRepository, eventService)
    }

    @Test
    fun `getMarkersForEvent normalizes Vietnamese category filter and converts decimal coordinates`() {
        val eventId = UUID.randomUUID()
        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = UUID.randomUUID(),
            organizerDisplayName = "BTC", title = "Ev", location = "DN",
            startTime = Instant.now(), endTime = Instant.now().plus(2, ChronoUnit.HOURS), capacity = 50
        )
        val marker = MapMarkerEntity(
            eventId = eventId, title = "Sân khấu chính", markerType = "STAGE",
            xPercent = BigDecimal("0.5000"), yPercent = BigDecimal("0.2200"),
            currentActivity = "Đang khai mạc"
        )

        whenever(eventService.resolveEventEntity("event_2")).thenReturn(event)
        whenever(mapMarkerRepository.findAllByEventIdAndMarkerTypeOrderByCreatedAtAsc(eventId, "STAGE")).thenReturn(listOf(marker))

        val result = mapService.getMarkersForEvent("event_2", "SanKhau")

        assertEquals(1, result.size)
        assertEquals("STAGE", result[0].markerType)
        assertEquals("SanKhau", result[0].category)
        assertEquals(0.5f, result[0].xPercent)
        assertEquals(0.22f, result[0].yPercent)
    }
}
