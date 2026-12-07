package com.group29.eventhub.auth.repository

import com.group29.eventhub.auth.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.util.UUID

interface UserRepository : JpaRepository<UserEntity, UUID> {
    fun findByEmailAndDeletedAtIsNull(email: String): UserEntity?
    fun findByLegacyCodeAndDeletedAtIsNull(legacyCode: String): UserEntity?
    fun existsByEmailAndDeletedAtIsNull(email: String): Boolean
    fun findAllByDeletedAtIsNullAndStatus(status: String): List<UserEntity>
}

interface UserProfileRepository : JpaRepository<UserProfileEntity, UUID>

interface UserInterestRepository : JpaRepository<UserInterestEntity, UUID> {
    fun findAllByUserId(userId: UUID): List<UserInterestEntity>
    fun findAllByUserIdIn(userIds: Collection<UUID>): List<UserInterestEntity>
    fun deleteAllByUserIdAndInterestType(userId: UUID, interestType: String)
}

interface PrivacySettingRepository : JpaRepository<PrivacySettingEntity, UUID>

interface RefreshTokenRepository : JpaRepository<RefreshTokenEntity, UUID> {
    fun findByTokenHash(tokenHash: String): RefreshTokenEntity?

    @Modifying
    @Query("UPDATE RefreshTokenEntity r SET r.revokedAt = :now WHERE r.familyId = :familyId AND r.revokedAt IS NULL")
    fun revokeFamily(@Param("familyId") familyId: UUID, @Param("now") now: Instant): Int

    @Modifying
    @Query("UPDATE RefreshTokenEntity r SET r.revokedAt = :now WHERE r.userId = :userId AND r.revokedAt IS NULL")
    fun revokeAllByUserId(@Param("userId") userId: UUID, @Param("now") now: Instant): Int
}

interface PasswordResetTokenRepository : JpaRepository<PasswordResetTokenEntity, UUID> {
    fun findByTokenHash(tokenHash: String): PasswordResetTokenEntity?

    @Modifying
    @Query("UPDATE PasswordResetTokenEntity t SET t.usedAt = :now WHERE t.userId = :userId AND t.usedAt IS NULL")
    fun invalidateAllUnusedByUserId(@Param("userId") userId: UUID, @Param("now") now: Instant): Int
}

interface DeviceTokenRepository : JpaRepository<DeviceTokenEntity, UUID> {
    fun findByFcmToken(fcmToken: String): DeviceTokenEntity?
    fun findAllByUserIdAndIsActiveTrue(userId: UUID): List<DeviceTokenEntity>
    fun deleteByUserIdAndFcmToken(userId: UUID, fcmToken: String): Int
    fun deleteAllByUserId(userId: UUID): Int
    fun deleteByFcmTokenIn(fcmTokens: Collection<String>): Int
}
