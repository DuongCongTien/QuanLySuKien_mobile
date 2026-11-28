package com.group29.eventhub.auth.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "users", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class UserEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "email", nullable = false, length = 150)
    var email: String,

    @Column(name = "password_hash", nullable = false, length = 255)
    var passwordHash: String,

    @Column(name = "role", nullable = false, length = 20)
    var role: String = "ATTENDEE",

    @Column(name = "status", nullable = false, length = 20)
    var status: String = "ACTIVE",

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
@Table(name = "user_profiles", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class UserProfileEntity(
    @Id
    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "full_name", nullable = false, length = 150)
    var fullName: String,

    @Column(name = "avatar_url", length = 500)
    var avatarUrl: String? = null,

    @Column(name = "company", length = 150)
    var company: String? = null,

    @Column(name = "job_title", length = 150)
    var jobTitle: String? = null,

    @Column(name = "bio", length = 1000)
    var bio: String? = null,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)

@Entity
@Table(name = "user_interests", schema = "dbo")
class UserInterestEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "interest_type", nullable = false, length = 20)
    var interestType: String = "INTEREST",

    @Column(name = "interest_name", nullable = false, length = 100)
    var interestName: String,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "privacy_settings", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class PrivacySettingEntity(
    @Id
    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "is_profile_searchable", nullable = false)
    var isProfileSearchable: Boolean = true,

    @Column(name = "show_email_to_connections", nullable = false)
    var showEmailToConnections: Boolean = false,

    @Column(name = "allow_smart_match", nullable = false)
    var allowSmartMatch: Boolean = true,

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)

@Entity
@Table(name = "refresh_tokens", schema = "dbo")
class RefreshTokenEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "token_hash", nullable = false, length = 128)
    var tokenHash: String,

    @Column(name = "family_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var familyId: UUID,

    @Column(name = "expires_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var expiresAt: Instant,

    @Column(name = "revoked_at", columnDefinition = "DATETIME2(3)")
    var revokedAt: Instant? = null,

    @Column(name = "replaced_by_token_id", columnDefinition = "UNIQUEIDENTIFIER")
    var replacedByTokenId: UUID? = null,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "password_reset_tokens", schema = "dbo")
class PasswordResetTokenEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "token_hash", nullable = false, length = 128)
    var tokenHash: String,

    @Column(name = "expires_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var expiresAt: Instant,

    @Column(name = "used_at", columnDefinition = "DATETIME2(3)")
    var usedAt: Instant? = null,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "device_tokens", schema = "dbo")
@EntityListeners(AuditingEntityListener::class)
class DeviceTokenEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "fcm_token", nullable = false, length = 512)
    var fcmToken: String,

    @Column(name = "platform", nullable = false, length = 20)
    var platform: String = "ANDROID",

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now(),

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var updatedAt: Instant = Instant.now()
)
