package com.group29.eventhub.auth.service

import com.group29.eventhub.auth.dto.*
import com.group29.eventhub.auth.entity.*
import com.group29.eventhub.auth.repository.*
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.mail.EmailService
import com.group29.eventhub.common.mail.LoggingEmailService
import com.group29.eventhub.common.security.JwtProperties
import com.group29.eventhub.common.security.JwtTokenProvider
import com.group29.eventhub.common.security.RateLimitProperties
import com.group29.eventhub.common.util.UuidV7Generator
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.env.Environment
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val userProfileRepository: UserProfileRepository,
    private val privacySettingRepository: PrivacySettingRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordResetTokenRepository: PasswordResetTokenRepository,
    private val deviceTokenRepository: DeviceTokenRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtTokenProvider: JwtTokenProvider,
    private val jwtProperties: JwtProperties,
    private val environment: Environment,
    private val emailService: EmailService = LoggingEmailService(),
    private val rateLimitProperties: RateLimitProperties = RateLimitProperties(),
    @Value("\${app.reset-password-url-template:eventhub://reset-password?token={token}}")
    private val resetPasswordUrlTemplate: String = "eventhub://reset-password?token={token}",
    @Value("\${app.auth.reset-token-ttl-minutes:20}")
    private val resetTokenTtlMinutes: Long = 20,
    @Value("\${app.auth.expose-dev-reset-token:false}")
    private val exposeDevResetToken: Boolean = false
) {
    private val log = LoggerFactory.getLogger(AuthService::class.java)
    private val secureRandom = SecureRandom()

    private data class EmailWindowCounter(
        @Volatile var windowEpochMinute: Long,
        val count: AtomicInteger = AtomicInteger(0)
    )

    private val forgotEmailBuckets = ConcurrentHashMap<String, EmailWindowCounter>()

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
        var resolvedUserId: UUID? = userId

        val cleanRefresh = request?.refreshToken?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanRefresh != null) {
            val hash = jwtTokenProvider.hashToken(cleanRefresh)
            refreshTokenRepository.findByTokenHash(hash)?.let { token ->
                refreshTokenRepository.revokeFamily(token.familyId, now)
                if (resolvedUserId == null) {
                    resolvedUserId = token.userId
                }
            }
        } else if (userId != null) {
            refreshTokenRepository.revokeAllByUserId(userId, now)
        }

        val cleanFcm = request?.fcmToken?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanFcm != null && resolvedUserId != null) {
            deviceTokenRepository.deleteByUserIdAndFcmToken(resolvedUserId!!, cleanFcm)
        }
    }

    @Transactional
    fun forgotPassword(request: ForgotPasswordRequest): ForgotPasswordResponse {
        val normalizedEmail = request.email.trim().lowercase()
        enforceForgotPasswordEmailRateLimit(normalizedEmail)

        val user = userRepository.findByEmailAndDeletedAtIsNull(normalizedEmail)
        var rawToken: String? = null
        if (user != null && user.status == "ACTIVE") {
            val now = Instant.now()
            val effectiveTtlMinutes = resetTokenTtlMinutes.coerceIn(15, 30)

            // Vô hiệu toàn bộ token cũ chưa sử dụng của user này trước khi phát hành token mới
            passwordResetTokenRepository.invalidateAllUnusedByUserId(user.id, now)

            val generatedToken = generateRandomToken()
            rawToken = generatedToken
            passwordResetTokenRepository.save(
                PasswordResetTokenEntity(
                    id = UuidV7Generator.next(),
                    userId = user.id,
                    tokenHash = jwtTokenProvider.hashToken(generatedToken),
                    expiresAt = now.plus(effectiveTtlMinutes, ChronoUnit.MINUTES)
                )
            )

            val recipientName = userProfileRepository.findById(user.id).map { it.fullName }.orElse(user.email)
            val resetUrl = buildResetPasswordUrl(generatedToken, user.email)

            runAfterCommitOrNow {
                runCatching {
                    emailService.sendPasswordResetEmail(
                        toEmail = user.email,
                        recipientName = recipientName,
                        resetToken = generatedToken,
                        resetUrl = resetUrl,
                        expiresInMinutes = effectiveTtlMinutes
                    )
                }.onFailure { ex ->
                    log.error("Không thể gửi email đặt lại mật khẩu: {}", ex.message)
                }
            }
        }

        val allowDevToken = environment.activeProfiles.contains("dev") && exposeDevResetToken
        return ForgotPasswordResponse(
            message = "Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi.",
            devResetToken = if (allowDevToken) rawToken else null
        )
    }

    @Transactional
    fun resetPassword(request: ResetPasswordRequest) {
        validatePasswordPolicy(request.newPassword)

        val hash = jwtTokenProvider.hashToken(request.token.trim())
        val resetToken = passwordResetTokenRepository.findByTokenHash(hash)
            ?: throw BusinessException(ErrorCode.INVALID_TOKEN, "Mã đặt lại mật khẩu không hợp lệ.")

        val now = Instant.now()
        if (resetToken.usedAt != null || resetToken.expiresAt.isBefore(now)) {
            throw BusinessException(ErrorCode.INVALID_TOKEN, "Mã đặt lại mật khẩu đã hết hạn hoặc đã sử dụng.")
        }

        val user = userRepository.findById(resetToken.userId).orElseThrow {
            BusinessException(ErrorCode.INVALID_TOKEN)
        }
        if (user.deletedAt != null || user.status != "ACTIVE") {
            throw BusinessException(ErrorCode.PERMISSION_DENIED, "Tài khoản không khả dụng.")
        }

        user.passwordHash = passwordEncoder.encode(request.newPassword)
        userRepository.save(user)

        resetToken.usedAt = now
        passwordResetTokenRepository.save(resetToken)
        passwordResetTokenRepository.invalidateAllUnusedByUserId(user.id, now)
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

    private fun enforceForgotPasswordEmailRateLimit(normalizedEmail: String) {
        val maxPerMinute = rateLimitProperties.forgotPasswordPerEmailMaxPerMinute
        if (maxPerMinute <= 0) return
        val currentMinute = Instant.now().epochSecond / 60
        val counter = forgotEmailBuckets.compute(normalizedEmail) { _, existing ->
            if (existing == null || existing.windowEpochMinute != currentMinute) {
                EmailWindowCounter(currentMinute, AtomicInteger(1))
            } else {
                existing.count.incrementAndGet()
                existing
            }
        }!!
        if (counter.count.get() > maxPerMinute) {
            throw BusinessException(
                ErrorCode.RATE_LIMIT_EXCEEDED,
                "Bạn đã gửi yêu cầu đặt lại mật khẩu quá nhiều lần. Vui lòng thử lại sau ít phút."
            )
        }
    }

    private fun validatePasswordPolicy(password: String) {
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        if (password.length !in 8..128 || !hasLetter || !hasDigit || password.isBlank()) {
            throw BusinessException(
                ErrorCode.VALIDATION_ERROR,
                "Mật khẩu mới phải từ 8 đến 128 ký tự, bao gồm ít nhất 1 chữ cái và 1 chữ số."
            )
        }
    }

    private fun buildResetPasswordUrl(rawToken: String, email: String): String {
        val encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8)
        val encodedEmail = URLEncoder.encode(email, StandardCharsets.UTF_8)
        return resetPasswordUrlTemplate
            .replace("{token}", encodedToken)
            .replace("{email}", encodedEmail)
    }

    private fun runAfterCommitOrNow(action: () -> Unit) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() {
                    action()
                }
            })
        } else {
            action()
        }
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
