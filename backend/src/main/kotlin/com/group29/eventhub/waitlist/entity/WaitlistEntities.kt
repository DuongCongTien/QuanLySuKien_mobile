package com.group29.eventhub.waitlist.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "waitlist_entries", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class WaitlistEntryEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "position", nullable = false)
    var position: Int,

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "WAITING",

    @Column(name = "joined_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var joinedAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now(),

    @Column(name = "deleted_at", columnDefinition = "DATETIME2(3)")
    var deletedAt: Instant? = null
)

@Entity
@Table(name = "seat_offers", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class SeatOfferEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "waitlist_entry_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var waitlistEntryId: UUID,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "offered_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var offeredAt: Instant = Instant.now(),

    @Column(name = "expires_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var expiresAt: Instant,

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "PENDING",

    @Column(name = "responded_at", columnDefinition = "DATETIME2(3)")
    var respondedAt: Instant? = null,

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)
