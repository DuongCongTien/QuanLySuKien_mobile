package com.group29.eventhub.map.dto

import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import java.math.BigDecimal
import java.util.UUID

data class MapMarkerDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID,
    val title: String,
    val markerType: String,
    val category: String,
    val xPercent: Float,
    val yPercent: Float,
    val currentActivity: String
)

data class UpsertMapMarkerRequest(
    @field:NotBlank val title: String,
    @field:NotBlank val markerType: String,
    @field:DecimalMin("0.0") @field:DecimalMax("1.0") val xPercent: BigDecimal,
    @field:DecimalMin("0.0") @field:DecimalMax("1.0") val yPercent: BigDecimal,
    @field:NotBlank val currentActivity: String
)
