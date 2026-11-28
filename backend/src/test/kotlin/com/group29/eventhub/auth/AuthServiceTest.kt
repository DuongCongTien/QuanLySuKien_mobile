package com.group29.eventhub.auth

import com.group29.eventhub.auth.dto.*
import com.group29.eventhub.auth.entity.*
import com.group29.eventhub.auth.repository.*
import com.group29.eventhub.auth.service.AuthService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.security.JwtProperties
import com.group29.eventhub.common.security.JwtTokenProvider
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
    private val passwordEncoder = BCryptPasswordEncoder()
    private val jwtProperties = JwtProperties(
        secret = "test-only-jwt-secret-key-at-least-64-characters-long-for-hs512-signing-2026",
        accessExpirationMinutes = 15,
        refreshExpirationDays = 7
    )
    private val jwtTokenProvider = JwtTokenProvider(jwtProperties)
    private val environment = MockEnvironment().withProperty("spring.profiles.active", "dev")

    private lateinit var authService: AuthService

    @BeforeEach
    fun setup() {
        authService = AuthService(
            userRepository,
            userProfileRepository,
            privacySettingRepository,
            refreshTokenRepository,
            passwordResetTokenRepository,
            passwordEncoder,
            jwtTokenProvider,
            jwtProperties,
            environment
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
}
