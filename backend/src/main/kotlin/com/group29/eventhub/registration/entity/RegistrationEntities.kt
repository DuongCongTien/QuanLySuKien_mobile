package com.group29.eventhub.registration.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "registrations", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class RegistrationEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "REGISTERED",

    @Column(name = "ticket_code", nullable = false, length = 64)
    var ticketCode: String,

    @Column(name = "qr_token", nullable = false, length = 512)
    var qrToken: String,

    @Column(name = "registered_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var registeredAt: Instant = Instant.now(),

    @Column(name = "cancelled_at", columnDefinition = "DATETIME2(3)")
    var cancelledAt: Instant? = null,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now(),

    @Column(name = "deleted_at", columnDefinition = "DATETIME2(3)")
    var deletedAt: Instant? = null
)

@Entity
@Table(name = "check_ins", schema = "dbo")
class CheckInEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "registration_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var registrationId: UUID,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "checked_in_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var checkedInAt: Instant = Instant.now(),

    @Column(name = "method", nullable = false, length = 20)
    var method: String = "QR",

    @Column(name = "performed_by_user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var performedByUserId: UUID,

    @Column(name = "notes", length = 300)
    var notes: String? = null
)

@Entity
@Table(name = "scan_logs", schema = "dbo")
class ScanLogEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "event_id", columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID? = null,

    @Column(name = "registration_id", columnDefinition = "UNIQUEIDENTIFIER")
    var registrationId: UUID? = null,

    @Column(name = "scanned_token", nullable = false, length = 512)
    var scannedToken: String,

    @Column(name = "scan_result", nullable = false, length = 30)
    var scanResult: String,

    @Column(name = "detail_code", length = 60)
    var detailCode: String? = null,

    @Column(name = "detail_message", length = 500)
    var detailMessage: String? = null,

    @Column(name = "scanner_user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var scannerUserId: UUID,

    @Column(name = "scanned_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var scannedAt: Instant = Instant.now()
)
