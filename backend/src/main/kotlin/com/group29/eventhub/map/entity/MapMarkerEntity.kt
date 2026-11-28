package com.group29.eventhub.map.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "map_markers", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class MapMarkerEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "title", nullable = false, length = 200)
    var title: String,

    @Column(name = "marker_type", nullable = false, length = 20)
    var markerType: String,

    @Column(name = "x_percent", nullable = false, precision = 5, scale = 4)
    var xPercent: BigDecimal,

    @Column(name = "y_percent", nullable = false, precision = 5, scale = 4)
    var yPercent: BigDecimal,

    @Column(name = "current_activity", nullable = false, length = 300)
    var currentActivity: String,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)
