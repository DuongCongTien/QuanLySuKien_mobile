package com.group29.eventhub.auth.service

import com.group29.eventhub.auth.dto.*
import com.group29.eventhub.auth.entity.*
import com.group29.eventhub.auth.repository.*
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.JwtProperties
import com.group29.eventhub.common.security.JwtTokenProvider
import com.group29.eventhub.common.util.UuidV7Generator
import org.springframework.core.env.Environment
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val privacySettingRepository: PrivacySettingRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordResetTokenRepository: PasswordResetTokenRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtTokenProvider: JwtTokenProvider,
    private val jwtProperties: JwtProperties,
    private val environment: Environment
) {
    private val secureRandom = SecureRandom()

    @Transactional
    fun register(request: RegisterRequest): AuthResponse {
        val normalizedEmail = request.email.trim().lowercase()
        if (userRepository.existsByEmailAndDeletedAtIsNull(normalizedEmail)) {
            throw BusinessException(ErrorCode.EMAIL_EXISTS)
        }

        val allowedRole = if (request.role.uppercase() == "ORGANIZER") "ORGANIZER" else "ATTENDEE"
        val user = userRepository.save(
            UserEntity(
                id = UuidV7Generator.next(),
                email = normalizedEmail,
                passwordHash = passwordEncoder.encode(request.password),
                role = allowedRole,
                status = "ACTIVE"
            )
        )

        val profile = userProfileRepository.save(
            UserProfileEntity(
                userId = user.id,
                fullName = request.fullName.trim()
            )
        )

        privacySettingRepository.save(
            PrivacySettingEntity(userId = user.id)
        )

        return issueTokenPair(user, profile, familyId = UuidV7Generator.next())
    }

    @Transactional
    fun login(request: LoginRequest): AuthResponse {
        val user = userRepository.findByEmailAndDeletedAtIsNull(request.email.trim().lowercase())
            ?: throw BusinessException(ErrorCode.INVALID_CREDENTIALS)

        if (user.status != "ACTIVE") {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Tài khoản đang bị tạm khóa hoặc chưa kích hoạt.")
        }

        if (!passwordEncoder.matches(request.password, user.passwordHash)) {
            throw BusinessException(ErrorCode.INVALID_CREDENTIALS)
        }

        val profile = userProfileRepository.findById(user.id).orElse(
            UserProfileEntity(userId = user.id, fullName = user.email)
        )
        return issueTokenPair(user, profile, familyId = UuidV7Generator.next())
    }

    @Transactional
    fun refresh(request: RefreshTokenRequest): AuthResponse {
        val hash = jwtTokenProvider.hashToken(request.refreshToken)
        val existing = refreshTokenRepository.findByTokenHash(hash)
            ?: throw BusinessException(ErrorCode.INVALID_TOKEN)

        val now = Instant.now()
        // Refresh token reuse detection: nếu token đã bị revoke trước đó, thu hồi toàn bộ family
        if (existing.revokedAt != null) {
            refreshTokenRepository.revokeFamily(existing.familyId, now)
            throw BusinessException(ErrorCode.INVALID_TOKEN, "Phát hiện tái sử dụng refresh token. Phiên đăng nhập đã bị hủy.")
        }

        if (existing.expiresAt.isBefore(now)) {
            throw BusinessException(ErrorCode.INVALID_TOKEN, "Refresh token đã hết hạn.")
        }

        val user = userRepository.findById(existing.userId).orElseThrow {
            BusinessException(ErrorCode.INVALID_TOKEN)
        }
        val profile = userProfileRepository.findById(user.id).orElse(
            UserProfileEntity(userId = user.id, fullName = user.email)
        )

        val newTokenId = UuidV7Generator.next()
        existing.revokedAt = now
        existing.replacedByTokenId = newTokenId
        refreshTokenRepository.save(existing)

        return issueTokenPair(user, profile, familyId = existing.familyId, explicitTokenId = newTokenId)
    }

    @Transactional
    fun logout(userId: UUID?, request: LogoutRequest?) {
        val now = Instant.now()
        if (!request?.refreshToken.isNullOrBlank()) {
            val hash = jwtTokenProvider.hashToken(request!!.refreshToken!!)
            refreshTokenRepository.findByTokenHash(hash)?.let { token ->
                refreshTokenRepository.revokeFamily(token.familyId, now)
            }
        } else if (userId != null) {
            refreshTokenRepository.revokeAllByUserId(userId, now)
        }
    }

    @Transactional
    fun forgotPassword(request: ForgotPasswordRequest): ForgotPasswordResponse {
        val user = userRepository.findByEmailAndDeletedAtIsNull(request.email.trim().lowercase())
        var rawToken: String? = null
        if (user != null) {
            rawToken = generateRandomToken()
            passwordResetTokenRepository.save(
                PasswordResetTokenEntity(
                    id = UuidV7Generator.next(),
                    userId = user.id,
                    tokenHash = jwtTokenProvider.hashToken(rawToken),
                    expiresAt = Instant.now().plus(15, ChronoUnit.MINUTES)
                )
            )
        }
        val isDev = environment.activeProfiles.contains("dev")
        return ForgotPasswordResponse(
            message = "Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi.",
            devResetToken = if (isDev) rawToken else null
        )
    }

    @Transactional
    fun resetPassword(request: ResetPasswordRequest) {
        val hash = jwtTokenProvider.hashToken(request.token)
        val resetToken = passwordResetTokenRepository.findByTokenHash(hash)
            ?: throw BusinessException(ErrorCode.INVALID_TOKEN, "Mã đặt lại mật khẩu không hợp lệ.")

        val now = Instant.now()
        if (resetToken.usedAt != null || resetToken.expiresAt.isBefore(now)) {
            throw BusinessException(ErrorCode.INVALID_TOKEN, "Mã đặt lại mật khẩu đã hết hạn hoặc đã sử dụng.")
        }

        val user = userRepository.findById(resetToken.userId).orElseThrow {
            BusinessException(ErrorCode.INVALID_TOKEN)
        }
        user.passwordHash = passwordEncoder.encode(request.newPassword)
        userRepository.save(user)

        resetToken.usedAt = now
        passwordResetTokenRepository.save(resetToken)
        refreshTokenRepository.revokeAllByUserId(user.id, now)
    }

    @Transactional
    fun demoLogin(role: String): AuthResponse {
        val targetLegacy = if (role.uppercase() == "ORGANIZER") "user_demo_organizer" else "user_demo_attendee"
        val user = userRepository.findByLegacyCodeAndDeletedAtIsNull(targetLegacy)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tài khoản demo $targetLegacy.")
        val profile = userProfileRepository.findById(user.id).orElse(
            UserProfileEntity(userId = user.id, fullName = user.email)
        )
        return issueTokenPair(user, profile, familyId = UuidV7Generator.next())
    }

    private fun issueTokenPair(
        user: UserEntity,
        profile: UserProfileEntity,
        familyId: UUID,
        explicitTokenId: UUID = UuidV7Generator.next()
    ): AuthResponse {
        val accessToken = jwtTokenProvider.generateAccessToken(user.id, user.email, user.role)
        val rawRefreshToken = generateRandomToken()
        val refreshHash = jwtTokenProvider.hashToken(rawRefreshToken)

        refreshTokenRepository.save(
            RefreshTokenEntity(
                id = explicitTokenId,
                userId = user.id,
                tokenHash = refreshHash,
                familyId = familyId,
                expiresAt = Instant.now().plus(jwtProperties.refreshExpirationDays, ChronoUnit.DAYS)
            )
        )

        return AuthResponse(
            accessToken = accessToken,
            refreshToken = rawRefreshToken,
            expiresInSeconds = jwtProperties.accessExpirationMinutes * 60,
            user = AuthUserDto(
                id = user.id,
                legacyCode = user.legacyCode,
                email = user.email,
                fullName = profile.fullName,
                role = user.role,
                avatarUrl = profile.avatarUrl,
                company = profile.company,
                jobTitle = profile.jobTitle
            )
        )
    }

    private fun generateRandomToken(): String {
        val bytes = ByteArray(48)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
