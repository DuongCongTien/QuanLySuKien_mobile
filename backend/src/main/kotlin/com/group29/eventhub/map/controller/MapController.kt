package com.group29.eventhub.map.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.map.dto.MapMarkerDto
import com.group29.eventhub.map.dto.UpsertMapMarkerRequest
import com.group29.eventhub.map.service.MapService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Live Map", description = "Sơ đồ trực tuyến, bộ lọc khu vực và cập nhật hoạt động theo thời gian thực")
class MapController(
    private val mapService: MapService
) {

    @GetMapping("/events/{eventIdOrCode}/map")
    @Operation(summary = "Danh sách marker trên sơ đồ sự kiện (hỗ trợ lọc theo loại)")
    fun getMarkers(
        @PathVariable eventIdOrCode: String,
        @RequestParam(required = false) type: String?
    ): ResponseEntity<List<MapMarkerDto>> {
        return ResponseEntity.ok(mapService.getMarkersForEvent(eventIdOrCode, type))
    }

    @PostMapping("/organizer/events/{eventIdOrCode}/map/markers")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức thêm điểm marker trên sơ đồ")
    fun createMarker(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String,
        @Valid @RequestBody request: UpsertMapMarkerRequest
    ): ResponseEntity<MapMarkerDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(mapService.createMarker(principal.userId, eventIdOrCode, request))
    }

    @PutMapping("/organizer/map/markers/{markerIdOrCode}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức cập nhật vị trí hoặc hoạt động hiện tại của marker")
    fun updateMarker(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable markerIdOrCode: String,
        @Valid @RequestBody request: UpsertMapMarkerRequest
    ): ResponseEntity<MapMarkerDto> {
        return ResponseEntity.ok(mapService.updateMarker(principal.userId, markerIdOrCode, request))
    }

    @DeleteMapping("/organizer/map/markers/{markerIdOrCode}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức xóa marker khỏi sơ đồ")
    fun deleteMarker(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable markerIdOrCode: String
    ): ResponseEntity<Map<String, String>> {
        mapService.deleteMarker(principal.userId, markerIdOrCode)
        return ResponseEntity.ok(mapOf("message" to "Đã xóa điểm đánh dấu"))
    }
}
