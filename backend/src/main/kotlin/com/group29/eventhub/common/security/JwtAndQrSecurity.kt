package com.group29.eventhub.common.security

import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

@ConfigurationProperties(prefix = "app.jwt")
data class JwtProperties(
    val secret: String = "",
    val accessExpirationMinutes: Long = 15,
    val refreshExpirationDays: Long = 7
)

@ConfigurationProperties(prefix = "app.qr")
data class QrProperties(
    val hmacSecret: String = ""
)

data class UserPrincipal(
    val userId: UUID,
    val email: String,
    val role: String,
    private val passwordHash: String = ""
) : UserDetails {
    override fun getAuthorities(): Collection<GrantedAuthority> =
        listOf(SimpleGrantedAuthority("ROLE_$role"))

    override fun getPassword(): String = passwordHash
    override fun getUsername(): String = email
    override fun isAccountNonExpired(): Boolean = true
    override fun isAccountNonLocked(): Boolean = true
    override fun isCredentialsNonExpired(): Boolean = true
    override fun isEnabled(): Boolean = true
}

@Component
class JwtTokenProvider(private val properties: JwtProperties) {

    private val signingKey: SecretKey by lazy {
        val raw = properties.secret.toByteArray(StandardCharsets.UTF_8)
        Keys.hmacShaKeyFor(raw)
    }

    fun generateAccessToken(userId: UUID, email: String, role: String): String {
        val now = Instant.now()
        val exp = now.plus(properties.accessExpirationMinutes, ChronoUnit.MINUTES)
        return Jwts.builder()
            .subject(userId.toString())
            .claim("email", email)
            .claim("role", role)
            .issuedAt(Date.from(now))
            .expiration(Date.from(exp))
            .signWith(signingKey)
            .compact()
    }

    fun parseClaims(token: String): Claims {
        return Jwts.parser()
            .verifyWith(signingKey)
            .build()
            .parseSignedClaims(token)
            .payload
    }

    fun getUserPrincipal(token: String): UserPrincipal {
        val claims = parseClaims(token)
        val userId = UUID.fromString(claims.subject)
        val email = claims["email"] as String
        val role = claims["role"] as String
        return UserPrincipal(userId = userId, email = email, role = role)
    }

    fun hashToken(rawToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawToken.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

@Component
class QrTokenService(private val properties: QrProperties) {

    fun generateQrToken(registrationId: UUID, eventId: UUID, ticketCode: String): String {
        val payload = "$registrationId|$eventId|$ticketCode"
        val signature = sign(payload)
        return "SEH1.$payload.$signature"
    }

    fun verifySignature(qrToken: String): ParsedQrPayload? {
        if (!qrToken.startsWith("SEH1.")) return null
        val parts = qrToken.split('.')
        if (parts.size != 3) return null
        val payload = parts[1]
        val providedSig = parts[2]
        val expectedSig = sign(payload)
        if (!MessageDigest.isEqual(
                providedSig.toByteArray(StandardCharsets.UTF_8),
                expectedSig.toByteArray(StandardCharsets.UTF_8)
            )
        ) {
            return null
        }
        val fields = payload.split('|')
        if (fields.size != 3) return null
        return runCatching {
            ParsedQrPayload(
                registrationId = UUID.fromString(fields[0]),
                eventId = UUID.fromString(fields[1]),
                ticketCode = fields[2]
            )
        }.getOrNull()
    }

    private fun sign(payload: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        val keySpec = SecretKeySpec(properties.hmacSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256")
        mac.init(keySpec)
        val hmacBytes = mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8))
        return hmacBytes.joinToString("") { "%02x".format(it) }
    }

    data class ParsedQrPayload(
        val registrationId: UUID,
        val eventId: UUID,
        val ticketCode: String
    )
}
