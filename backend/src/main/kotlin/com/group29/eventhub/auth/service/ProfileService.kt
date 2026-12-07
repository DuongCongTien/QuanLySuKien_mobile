package com.group29.eventhub.auth.service

import com.group29.eventhub.auth.dto.*
import com.group29.eventhub.auth.entity.DeviceTokenEntity
import com.group29.eventhub.auth.entity.PrivacySettingEntity
import com.group29.eventhub.auth.entity.UserInterestEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.*
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class ProfileService(
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userInterestRepository: UserInterestRepository,
    private val privacySettingRepository: PrivacySettingRepository,
    private val deviceTokenRepository: DeviceTokenRepository
) {

    @Transactional(readOnly = true)
    fun getProfile(userId: UUID): ProfileDto {
        val user = userRepository.findById(userId).orElseThrow {
            BusinessException(ErrorCode.NOT_AUTHENTICATED)
        }
        val profile = userProfileRepository.findById(userId).orElse(
            UserProfileEntity(userId = userId, fullName = user.email)
        )
        val interests = userInterestRepository.findAllByUserId(userId)
        val privacy = privacySettingRepository.findById(userId).orElse(PrivacySettingEntity(userId = userId))

        return ProfileDto(
            id = user.id,
            email = user.email,
            fullName = profile.fullName,
            role = user.role,
            avatarUrl = profile.avatarUrl,
            company = profile.company,
            jobTitle = profile.jobTitle,
            bio = profile.bio,
            interests = interests.filter { it.interestType == "INTEREST" }.map { it.interestName },
            goals = interests.filter { it.interestType == "GOAL" }.map { it.interestName },
            skills = interests.filter { it.interestType == "SKILL" }.map { it.interestName },
            isProfileSearchable = privacy.isProfileSearchable,
            showEmailToConnections = privacy.showEmailToConnections,
            allowSmartMatch = privacy.allowSmartMatch
        )
    }

    @Transactional
    fun updateProfile(userId: UUID, request: UpdateProfileRequest): ProfileDto {
        val profile = userProfileRepository.findById(userId).orElse(
            UserProfileEntity(userId = userId, fullName = request.fullName.trim())
        )
        profile.fullName = request.fullName.trim()
        profile.company = request.company?.trim()
        profile.jobTitle = request.jobTitle?.trim()
        profile.bio = request.bio?.trim()
        if (request.avatarUrl != null) {
            profile.avatarUrl = request.avatarUrl
        }
        userProfileRepository.save(profile)
        return getProfile(userId)
    }

    @Transactional
    fun updateInterests(userId: UUID, request: UpdateInterestsRequest): ProfileDto {
        replaceInterests(userId, "INTEREST", request.interests)
        replaceInterests(userId, "GOAL", request.goals)
        replaceInterests(userId, "SKILL", request.skills)
        return getProfile(userId)
    }

    private fun replaceInterests(userId: UUID, type: String, items: List<String>) {
        userInterestRepository.deleteAllByUserIdAndInterestType(userId, type)
        val entities = items.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { name ->
            UserInterestEntity(
                id = UuidV7Generator.next(),
                userId = userId,
                interestType = type,
                interestName = name
            )
        }
        if (entities.isNotEmpty()) {
            userInterestRepository.saveAll(entities)
        }
    }

    @Transactional
    fun updatePrivacy(userId: UUID, request: UpdatePrivacyRequest): ProfileDto {
        val privacy = privacySettingRepository.findById(userId).orElse(PrivacySettingEntity(userId = userId))
        privacy.isProfileSearchable = request.isProfileSearchable
        privacy.showEmailToConnections = request.showEmailToConnections
        privacy.allowSmartMatch = request.allowSmartMatch
        privacySettingRepository.save(privacy)
        return getProfile(userId)
    }

    @Transactional
    fun registerDeviceToken(userId: UUID, request: RegisterDeviceTokenRequest) {
        val cleanToken = request.fcmToken.trim()
        if (cleanToken.isEmpty() || cleanToken.length > 512) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "FCM token không hợp lệ.")
        }
        val normalizedPlatform = request.platform.trim().uppercase().ifBlank { "ANDROID" }
        if (normalizedPlatform !in setOf("ANDROID", "IOS", "WEB")) {
            throw BusinessException(
                ErrorCode.BAD_REQUEST,
                "Nền tảng thiết bị không hợp lệ (chỉ chấp nhận ANDROID, IOS, WEB)."
            )
        }

        val existing = deviceTokenRepository.findByFcmToken(cleanToken)
        if (existing != null) {
            existing.userId = userId
            existing.platform = normalizedPlatform
            existing.isActive = true
            existing.updatedAt = Instant.now()
            deviceTokenRepository.save(existing)
        } else {
            deviceTokenRepository.save(
                DeviceTokenEntity(
                    id = UuidV7Generator.next(),
                    userId = userId,
                    fcmToken = cleanToken,
                    platform = normalizedPlatform,
                    isActive = true
                )
            )
        }
    }

    @Transactional
    fun unregisterDeviceToken(userId: UUID, fcmToken: String?) {
        val cleanToken = fcmToken?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanToken != null) {
            deviceTokenRepository.deleteByUserIdAndFcmToken(userId, cleanToken)
        } else {
            deviceTokenRepository.deleteAllByUserId(userId)
        }
    }
}
