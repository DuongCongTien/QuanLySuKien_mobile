package com.group29.eventhub.event.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.io.Serializable
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "categories", schema = "dbo")
class CategoryEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "slug", nullable = false, length = 80)
    var slug: String,

    @Column(name = "name", nullable = false, length = 100)
    var name: String,

    @Column(name = "icon_name", length = 80)
    var iconName: String? = null,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = 0,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "events", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class EventEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "category_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var categoryId: UUID,

    @Column(name = "organizer_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var organizerId: UUID,

    @Column(name = "organizer_display_name", nullable = false, length = 150)
    var organizerDisplayName: String,

    @Column(name = "title", nullable = false, length = 250)
    var title: String,

    @Column(name = "description", columnDefinition = "NVARCHAR(MAX)")
    var description: String? = null,

    @Column(name = "cover_url", length = 500)
    var coverUrl: String? = null,

    @Column(name = "location", nullable = false, length = 300)
    var location: String,

    @Column(name = "is_online", nullable = false)
    var isOnline: Boolean = false,

    @Column(name = "start_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var startTime: Instant,

    @Column(name = "end_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var endTime: Instant,

    @Column(name = "capacity", nullable = false)
    var capacity: Int,

    @Column(name = "registered_count", nullable = false)
    var registeredCount: Int = 0,

    @Column(name = "ticket_price", nullable = false, precision = 12, scale = 2)
    var ticketPrice: BigDecimal = BigDecimal.ZERO,

    @Column(name = "status", nullable = false, length = 30)
    var status: String = "DRAFT",

    @Column(name = "is_featured", nullable = false)
    var isFeatured: Boolean = false,

    @Column(name = "requirements", columnDefinition = "NVARCHAR(MAX)")
    var requirements: String? = null,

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
@Table(name = "event_sessions", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class EventSessionEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "title", nullable = false, length = 250)
    var title: String,

    @Column(name = "speaker_name", nullable = false, length = 150)
    var speakerName: String,

    @Column(name = "room", nullable = false, length = 120)
    var room: String,

    @Column(name = "start_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var startTime: Instant,

    @Column(name = "end_time", nullable = false, columnDefinition = "DATETIME2(3)")
    var endTime: Instant,

    @Column(name = "is_mandatory", nullable = false)
    var isMandatory: Boolean = false,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = 0,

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
@Table(name = "speakers", schema = "dbo")
class SpeakerEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "full_name", nullable = false, length = 150)
    var fullName: String,

    @Column(name = "title_org", length = 200)
    var titleOrg: String? = null,

    @Column(name = "bio", length = 1000)
    var bio: String? = null,

    @Column(name = "avatar_url", length = 500)
    var avatarUrl: String? = null,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Embeddable
data class EventSpeakerId(
    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID = UUID(0, 0),
    @Column(name = "speaker_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var speakerId: UUID = UUID(0, 0)
) : Serializable

@Entity
@Table(name = "event_speakers", schema = "dbo")
class EventSpeakerEntity(
    @EmbeddedId
    var id: EventSpeakerId,

    @Column(name = "session_id", columnDefinition = "UNIQUEIDENTIFIER")
    var sessionId: UUID? = null,

    @Column(name = "speaker_role", nullable = false, length = 80)
    var speakerRole: String = "Diễn giả",

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = 0
)

@Entity
@Table(name = "event_utilities", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class EventUtilityEntity(
    @Id
    @Column(name = "event_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID,

    @Column(name = "enable_map", nullable = false)
    var enableMap: Boolean = true,

    @Column(name = "enable_quests", nullable = false)
    var enableQuests: Boolean = true,

    @Column(name = "enable_ai", nullable = false)
    var enableAi: Boolean = true,

    @Column(name = "enable_capsule", nullable = false)
    var enableCapsule: Boolean = true,

    @Column(name = "enable_journey", nullable = false)
    var enableJourney: Boolean = true,

    @Column(name = "enable_secret_mission", nullable = false)
    var enableSecretMission: Boolean = true,

    @Column(name = "enable_waitlist", nullable = false)
    var enableWaitlist: Boolean = true,

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)
