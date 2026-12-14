package com.group29.eventhub.common.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.common.exception.ApiErrorResponse
import com.group29.eventhub.common.exception.ErrorCode
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@ConfigurationProperties(prefix = "app.rate-limit")
data class RateLimitProperties(
    val loginMaxPerMinute: Int = 10,
    val forgotPasswordMaxPerMinute: Int = 5,
    val forgotPasswordPerEmailMaxPerMinute: Int = 3,
    val publicCapsuleMaxPerMinute: Int = 30,
    val assistantMaxPerMinute: Int = 20
)

@Component
class JwtAuthenticationFilter(
    private val jwtTokenProvider: JwtTokenProvider
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val authHeader = request.getHeader(HttpHeaders.AUTHORIZATION)
        if (!authHeader.isNullOrBlank() && authHeader.startsWith("Bearer ")) {
            val token = authHeader.substring(7).trim()
            runCatching {
                val principal = jwtTokenProvider.getUserPrincipal(token)
                val auth = UsernamePasswordAuthenticationToken(principal, null, principal.authorities)
                SecurityContextHolder.getContext().authentication = auth
            }.onFailure {
                SecurityContextHolder.clearContext()
            }
        }
        filterChain.doFilter(request, response)
    }
}

@Component
class RateLimitingFilter(
    private val rateLimitProperties: RateLimitProperties,
    private val objectMapper: ObjectMapper
) : OncePerRequestFilter() {

    private data class WindowCounter(
        @Volatile var windowStartEpochMinute: Long,
        val count: AtomicInteger = AtomicInteger(0)
    )

    private val buckets = ConcurrentHashMap<String, WindowCounter>()

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val path = request.requestURI
        val limit = when {
            path == "/api/v1/auth/login" && request.method == "POST" -> rateLimitProperties.loginMaxPerMinute
            path == "/api/v1/auth/forgot-password" && request.method == "POST" -> rateLimitProperties.forgotPasswordMaxPerMinute
            path.startsWith("/api/v1/public/capsules/") && request.method == "GET" -> rateLimitProperties.publicCapsuleMaxPerMinute
            else -> null
        }

        if (limit != null) {
            val clientIp = request.getHeader("X-Forwarded-For")?.split(",")?.firstOrNull()?.trim()
                ?: request.remoteAddr
                ?: "unknown"
            val key = "$path:$clientIp"
            val currentMinute = Instant.now().epochSecond / 60

            val counter = buckets.compute(key) { _, existing ->
                if (existing == null || existing.windowStartEpochMinute != currentMinute) {
                    WindowCounter(currentMinute, AtomicInteger(1))
                } else {
                    existing.count.incrementAndGet()
                    existing
                }
            }!!

            if (counter.count.get() > limit) {
                response.status = 429
                response.contentType = MediaType.APPLICATION_JSON_VALUE
                response.characterEncoding = "UTF-8"
                val body = ApiErrorResponse(
                    code = ErrorCode.RATE_LIMIT_EXCEEDED.name,
                    message = "Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút.",
                    timestamp = Instant.now()
                )
                response.writer.write(objectMapper.writeValueAsString(body))
                return
            }
        }

        filterChain.doFilter(request, response)
    }
}

@org.springframework.context.annotation.Configuration
@EnableMethodSecurity
class SecurityConfig(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
    private val rateLimitingFilter: RateLimitingFilter,
    private val objectMapper: ObjectMapper
) {

    @org.springframework.context.annotation.Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @org.springframework.context.annotation.Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers(
                    "/api/v1/auth/**",
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/actuator/health",
                    "/uploads/**"
                ).permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/v1/media/**",
                        "/api/v1/public/capsules/**",
                        "/api/v1/categories/**",
                        "/api/v1/events",
                        "/api/v1/events/home",
                        "/api/v1/events/*",
                        "/api/v1/events/*/map",
                        "/api/v1/quests/event/*",
                        "/api/v1/quests/event/*/leaderboard",
                        "/api/v1/assistant/suggestions"
                    ).permitAll()
                    .anyRequest().authenticated()
            }
            .exceptionHandling { ex ->
                ex.authenticationEntryPoint { _, response, _ ->
                    response.status = HttpServletResponse.SC_UNAUTHORIZED
                    response.contentType = MediaType.APPLICATION_JSON_VALUE
                    response.characterEncoding = "UTF-8"
                    response.writer.write(
                        objectMapper.writeValueAsString(
                            ApiErrorResponse(
                                code = ErrorCode.NOT_AUTHENTICATED.name,
                                message = "Bạn chưa đăng nhập hoặc token đã hết hạn."
                            )
                        )
                    )
                }
                ex.accessDeniedHandler { _, response, _ ->
                    response.status = HttpServletResponse.SC_FORBIDDEN
                    response.contentType = MediaType.APPLICATION_JSON_VALUE
                    response.characterEncoding = "UTF-8"
                    response.writer.write(
                        objectMapper.writeValueAsString(
                            ApiErrorResponse(
                                code = ErrorCode.PERMISSION_DENIED.name,
                                message = "Bạn không có quyền thực hiện thao tác này."
                            )
                        )
                    )
                }
            }
            .addFilterBefore(rateLimitingFilter, UsernamePasswordAuthenticationFilter::class.java)
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)

        return http.build()
    }
}
