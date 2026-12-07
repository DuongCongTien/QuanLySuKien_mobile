package com.group29.eventhub.auth

import com.group29.eventhub.auth.dto.*
import com.group29.eventhub.auth.entity.*
import com.group29.eventhub.auth.repository.*
import com.group29.eventhub.auth.service.AuthService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.mail.EmailService
import com.group29.eventhub.common.security.JwtProperties
import com.group29.eventhub.common.security.JwtTokenProvider
import com.group29.eventhub.common.security.RateLimitProperties
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import org.springframework.mock.env.MockEnvironment
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import java.time.Instant
import java.util.Optional
import java.util.UUID

class AuthServiceTest {

    private val userRepository: UserRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val privacySettingRepository: PrivacySettingRepository = mock()
    private val refreshTokenRepository: RefreshTokenRepository = mock()
    private val passwordResetTokenRepository: PasswordResetTokenRepository = mock()
    private val deviceTokenRepository: DeviceTokenRepository = mock()
    private val emailService: EmailService = mock()
    private val passwordEncoder = BCryptPasswordEncoder()
    private val jwtProperties = JwtProperties(
        secret = "test-only-jwt-secret-key-at-least-64-characters-long-for-hs512-signing-2026",
        accessExpirationMinutes = 15,
        refreshExpirationDays = 7
    )
    private val jwtTokenProvider = JwtTokenProvider(jwtProperties)
    private val environment = MockEnvironment().apply { setActiveProfiles("dev") }

    private lateinit var authService: AuthService

    @BeforeEach
    fun setup() {
        authService = AuthService(
            userRepository = userRepository,
            userProfileRepository = userProfileRepository,
            privacySettingRepository = privacySettingRepository,
            refreshTokenRepository = refreshTokenRepository,
            passwordResetTokenRepository = passwordResetTokenRepository,
            deviceTokenRepository = deviceTokenRepository,
            passwordEncoder = passwordEncoder,
            jwtTokenProvider = jwtTokenProvider,
            jwtProperties = jwtProperties,
            environment = environment,
            emailService = emailService,
            rateLimitProperties = RateLimitProperties(forgotPasswordPerEmailMaxPerMinute = 2),
            resetPasswordUrlTemplate = "eventhub://reset-password?token={token}&email={email}",
            resetTokenTtlMinutes = 20,
            exposeDevResetToken = false
        )
    }

    @Test
    fun `register succeeds and issues JWT plus refresh token`() {
        whenever(userRepository.existsByEmailAndDeletedAtIsNull("newuser@group29.vn")).thenReturn(false)
        whenever(userRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(userProfileRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(privacySettingRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(refreshTokenRepository.save(any())).thenAnswer { it.arguments[0] }

        val res = authService.register(RegisterRequest("Trần Minh", "newuser@group29.vn", "Secret123"))

        assertEquals("newuser@group29.vn", res.user.email)
        assertEquals("ATTENDEE", res.user.role)
        assertTrue(res.accessToken.isNotBlank())
        assertTrue(res.refreshToken.isNotBlank())
        verify(refreshTokenRepository, times(1)).save(any())
    }

    @Test
    fun `refresh rotates token and reuse revokes entire family`() {
        val userId = UUID.randomUUID()
        val familyId = UUID.randomUUID()
        val rawToken = "old-raw-refresh-token"
        val hash = jwtTokenProvider.hashToken(rawToken)
        val user = UserEntity(id = userId, email = "a@group29.vn", passwordHash = "h", role = "ATTENDEE")

        val storedToken = RefreshTokenEntity(
            id = UUID.randomUUID(),
            userId = userId,
            tokenHash = hash,
            familyId = familyId,
            expiresAt = Instant.now().plusSeconds(3600),
            revokedAt = null
        )

        whenever(refreshTokenRepository.findByTokenHash(hash)).thenReturn(storedToken)
        whenever(userRepository.findById(userId)).thenReturn(Optional.of(user))
        whenever(userProfileRepository.findById(userId)).thenReturn(Optional.of(UserProfileEntity(userId, "Nguyễn A")))
        whenever(refreshTokenRepository.save(any())).thenAnswer { it.arguments[0] }

        val rotated = authService.refresh(RefreshTokenRequest(rawToken))
        assertNotNull(storedToken.revokedAt)
        assertNotNull(storedToken.replacedByTokenId)
        assertNotEquals(rawToken, rotated.refreshToken)

        // Reuse the already-revoked token -> must revoke entire family!
        val ex = assertThrows(BusinessException::class.java) {
            authService.refresh(RefreshTokenRequest(rawToken))
        }
        assertEquals(ErrorCode.INVALID_TOKEN, ex.errorCode)
        verify(refreshTokenRepository).revokeFamily(eq(familyId), any())
    }

    @Test
    fun `logout revokes refresh token family and removes fcm device token idempotently`() {
        val userId = UUID.randomUUID()
        val familyId = UUID.randomUUID()
        val rawRefresh = "logout-refresh-token"
        val hash = jwtTokenProvider.hashToken(rawRefresh)
        val storedToken = RefreshTokenEntity(
            id = UUID.randomUUID(),
            userId = userId,
            tokenHash = hash,
            familyId = familyId,
            expiresAt = Instant.now().plusSeconds(3600)
        )
        whenever(refreshTokenRepository.findByTokenHash(hash)).thenReturn(storedToken)

        // Call even without authenticated userId (e.g. expired access token) -> resolves userId from refresh token
        authService.logout(null, LogoutRequest(refreshToken = rawRefresh, fcmToken = "fcm_device_abc"))
        // Second call is idempotent
        authService.logout(userId, LogoutRequest(refreshToken = rawRefresh, fcmToken = "fcm_device_abc"))

        verify(refreshTokenRepository, times(2)).revokeFamily(eq(familyId), any())
        verify(deviceTokenRepository, times(2)).deleteByUserIdAndFcmToken(userId, "fcm_device_abc")
    }

    @Test
    fun `forgotPassword invalidates old tokens, sends email, hides devResetToken by default, and enforces email rate limit`() {
        val userId = UUID.randomUUID()
        val user = UserEntity(id = userId, email = "user@group29.vn", passwordHash = "h", role = "ATTENDEE")
        whenever(userRepository.findByEmailAndDeletedAtIsNull("user@group29.vn")).thenReturn(user)
        whenever(userProfileRepository.findById(userId)).thenReturn(Optional.of(UserProfileEntity(userId, "Nguyễn A")))
        whenever(passwordResetTokenRepository.save(any())).thenAnswer { it.arguments[0] }

        // 1. Unknown email returns identical generic message without sending email
        val unknownRes = authService.forgotPassword(ForgotPasswordRequest("unknown@group29.vn"))
        assertNull(unknownRes.devResetToken)
        verify(emailService, never()).sendPasswordResetEmail(any(), any(), any(), any(), any())

        // 2. Existing user invalidates old unused tokens & sends email; devResetToken hidden when flag is false
        var capturedRawToken = ""
        var capturedUrl = ""
        whenever(emailService.sendPasswordResetEmail(any(), any(), any(), any(), any())).thenAnswer {
            capturedRawToken = it.arguments[2] as String
            capturedUrl = it.arguments[3] as String
            Unit
        }
        val res1 = authService.forgotPassword(ForgotPasswordRequest("user@group29.vn"))
        assertEquals(unknownRes.message, res1.message)
        assertNull(res1.devResetToken)
        assertTrue(capturedRawToken.length >= 32)
        assertTrue(capturedUrl.startsWith("eventhub://reset-password?token="))
        verify(passwordResetTokenRepository).invalidateAllUnusedByUserId(eq(userId), any())

        // 3. Even if emailService throws, forgotPassword still succeeds gracefully
        doThrow(RuntimeException("SMTP down")).whenever(emailService)
            .sendPasswordResetEmail(any(), any(), any(), any(), any())
        val res2 = authService.forgotPassword(ForgotPasswordRequest("user@group29.vn"))
        assertEquals(unknownRes.message, res2.message)

        // 4. Third call within same minute exceeds forgotPasswordPerEmailMaxPerMinute = 2
        val rateEx = assertThrows(BusinessException::class.java) {
            authService.forgotPassword(ForgotPasswordRequest("user@group29.vn"))
        }
        assertEquals(ErrorCode.RATE_LIMIT_EXCEEDED, rateEx.errorCode)
    }

    @Test
    fun `resetPassword enforces password policy, rejects expired or reused token, and revokes all refresh tokens`() {
        val userId = UUID.randomUUID()
        val user = UserEntity(id = userId, email = "user@group29.vn", passwordHash = passwordEncoder.encode("OldPass123"), role = "ATTENDEE")
        val rawToken = "valid_reset_token_1234567890"
        val hash = jwtTokenProvider.hashToken(rawToken)
        val storedReset = PasswordResetTokenEntity(
            id = UUID.randomUUID(),
            userId = userId,
            tokenHash = hash,
            expiresAt = Instant.now().plusSeconds(900),
            usedAt = null
        )

        whenever(passwordResetTokenRepository.findByTokenHash(hash)).thenReturn(storedReset)
        whenever(userRepository.findById(userId)).thenReturn(Optional.of(user))
        whenever(userRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(passwordResetTokenRepository.save(any())).thenAnswer { it.arguments[0] }

        // 1. Weak password rejected
        val weakEx = assertThrows(BusinessException::class.java) {
            authService.resetPassword(ResetPasswordRequest(token = rawToken, newPassword = "onlyletters"))
        }
        assertEquals(ErrorCode.VALIDATION_ERROR, weakEx.errorCode)

        // 2. Expired token rejected
        storedReset.expiresAt = Instant.now().minusSeconds(10)
        val expEx = assertThrows(BusinessException::class.java) {
            authService.resetPassword(ResetPasswordRequest(token = rawToken, newPassword = "StrongPass2026"))
        }
        assertEquals(ErrorCode.INVALID_TOKEN, expEx.errorCode)

        // 3. Valid token succeeds, updates password hash, marks usedAt, revokes refresh tokens
        storedReset.expiresAt = Instant.now().plusSeconds(900)
        authService.resetPassword(ResetPasswordRequest(token = rawToken, newPassword = "StrongPass2026"))
        assertTrue(passwordEncoder.matches("StrongPass2026", user.passwordHash))
        assertNotNull(storedReset.usedAt)
        verify(refreshTokenRepository).revokeAllByUserId(eq(userId), any())

        // 4. Reusing already-used token is rejected!
        val reuseEx = assertThrows(BusinessException::class.java) {
            authService.resetPassword(ResetPasswordRequest(token = rawToken, newPassword = "AnotherPass2026"))
        }
        assertEquals(ErrorCode.INVALID_TOKEN, reuseEx.errorCode)
    }
}
