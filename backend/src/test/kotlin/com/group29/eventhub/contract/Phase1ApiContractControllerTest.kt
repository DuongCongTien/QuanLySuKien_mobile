package com.group29.eventhub.contract

import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.auth.controller.AuthController
import com.group29.eventhub.auth.dto.LogoutRequest
import com.group29.eventhub.auth.service.AuthService
import com.group29.eventhub.common.config.LocaleConfig
import com.group29.eventhub.common.exception.GlobalExceptionHandler
import com.group29.eventhub.common.security.JwtProperties
import com.group29.eventhub.common.security.JwtTokenProvider
import com.group29.eventhub.common.security.RateLimitProperties
import com.group29.eventhub.common.security.SecurityConfig
import com.group29.eventhub.event.dto.EventSummaryDto
import com.group29.eventhub.networking.controller.NetworkingController
import com.group29.eventhub.networking.dto.ConnectionStatusDto
import com.group29.eventhub.networking.dto.MatchedUserDto
import com.group29.eventhub.networking.dto.NetworkingMatchDto
import com.group29.eventhub.networking.service.NetworkingService
import com.group29.eventhub.registration.controller.CheckInController
import com.group29.eventhub.registration.controller.RegistrationController
import com.group29.eventhub.registration.dto.*
import com.group29.eventhub.registration.service.CheckInService
import com.group29.eventhub.registration.service.RegistrationService
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.math.BigDecimal
import java.util.UUID

@WebMvcTest(
    controllers = [
        RegistrationController::class,
        CheckInController::class,
        NetworkingController::class,
        AuthController::class
    ]
)
@Import(
    SecurityConfig::class,
    JwtTokenProvider::class,
    GlobalExceptionHandler::class,
    LocaleConfig::class
)
@EnableConfigurationProperties(JwtProperties::class, RateLimitProperties::class)
@ActiveProfiles("test")
class Phase1ApiContractControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Autowired
    private lateinit var jwtTokenProvider: JwtTokenProvider

    @MockitoBean
    private lateinit var registrationService: RegistrationService

    @MockitoBean
    private lateinit var checkInService: CheckInService

    @MockitoBean
    private lateinit var networkingService: NetworkingService

    @MockitoBean
    private lateinit var authService: AuthService

    @Test
    fun `GET registrations my serializes checkInStatus as CHECKED_IN and NOT_CHECKED_IN`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val token = jwtTokenProvider.generateAccessToken(userId, "user@group29.vn", "ATTENDEE")

        val summary = EventSummaryDto(
            id = eventId, legacyCode = "event_1", title = "Tech Summit", description = "",
            category = "Công nghệ", coverUrl = null, location = "Đà Nẵng", isOnline = false,
            startTimeMillis = 1000L, endTimeMillis = 2000L, capacity = 100, registeredCount = 10,
            ticketPrice = BigDecimal.ZERO, status = "PUBLISHED", organizerId = UUID.randomUUID(),
            organizerName = "BTC", isFeatured = true, requirements = ""
        )
        val regUpcoming = RegistrationDto(
            id = UUID.randomUUID(), legacyCode = null, eventId = eventId, userId = userId,
            userName = "Nguyễn A", userEmail = "user@group29.vn", status = "REGISTERED",
            checkInStatus = CheckInStatusDto.NOT_CHECKED_IN, ticketCode = "SEH-1001", qrToken = "qr1",
            registeredAtMillis = 100L, checkInAtMillis = null
        )
        val regAttended = regUpcoming.copy(
            id = UUID.randomUUID(),
            status = "ATTENDED",
            checkInStatus = CheckInStatusDto.CHECKED_IN,
            ticketCode = "SEH-1002",
            checkInAtMillis = 500L
        )

        whenever(registrationService.getMyEvents(userId)).thenReturn(
            MyEventsResponse(
                upcoming = listOf(MyEventItemDto(regUpcoming, summary)),
                attended = listOf(MyEventItemDto(regAttended, summary)),
                cancelled = emptyList()
            )
        )

        mockMvc.perform(
            get("/api/v1/registrations/my")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.upcoming[0].registration.checkInStatus").value("NOT_CHECKED_IN"))
            .andExpect(jsonPath("$.attended[0].registration.checkInStatus").value("CHECKED_IN"))
    }

    @Test
    fun `GET networking matches serializes connectionStatus as NONE when uninvited`() {
        val userId = UUID.randomUUID()
        val targetId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val token = jwtTokenProvider.generateAccessToken(userId, "user@group29.vn", "ATTENDEE")

        whenever(networkingService.getSuggestedMatches("event_2", userId)).thenReturn(
            listOf(
                NetworkingMatchDto(
                    user = MatchedUserDto(
                        id = targetId, legacyCode = null, name = "Bảo Ngọc", email = null,
                        title = "AI Engineer", company = "FPT", bio = "", avatarUrl = null,
                        interests = listOf("AI"), goals = emptyList(), skills = emptyList(), eventId = eventId
                    ),
                    matchScore = 92,
                    matchReason = "Trùng 1 chủ đề",
                    connectionStatus = ConnectionStatusDto.NONE,
                    invitationId = null,
                    direction = "NONE"
                )
            )
        )

        mockMvc.perform(
            get("/api/v1/events/event_2/networking/matches")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].connectionStatus").value("NONE"))
    }

    @Test
    fun `POST checkin manual requires ORGANIZER role and returns ScanQrResponse JSON`() {
        val orgId = UUID.randomUUID()
        val attendeeId = UUID.randomUUID()
        val orgToken = jwtTokenProvider.generateAccessToken(orgId, "org@group29.vn", "ORGANIZER")
        val attendeeToken = jwtTokenProvider.generateAccessToken(attendeeId, "att@group29.vn", "ATTENDEE")

        // Attendee blocked with 403
        mockMvc.perform(
            post("/api/v1/checkin/manual")
                .header("Authorization", "Bearer $attendeeToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"ticketCode":"SEH-EVENT1-1234","eventId":"event_1"}""")
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"))

        whenever(checkInService.manualCheckIn(eq(orgId), any())).thenReturn(
            ScanQrResponse(
                scanResult = ScanResult.VALID,
                detailCode = "OK",
                message = "Check-in thủ công thành công!",
                attendeeName = "Trần Văn B",
                attendeeEmail = "b@group29.vn",
                ticketCode = "SEH-EVENT1-1234",
                checkedInAtMillis = 123456789L
            )
        )

        mockMvc.perform(
            post("/api/v1/checkin/manual")
                .header("Authorization", "Bearer $orgToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"ticketCode":"SEH-EVENT1-1234","eventId":"event_1"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.scanResult").value("VALID"))
            .andExpect(jsonPath("$.detailCode").value("OK"))
            .andExpect(jsonPath("$.ticketCode").value("SEH-EVENT1-1234"))
    }

    @Test
    fun `POST auth logout accepts refreshToken and fcmToken and returns 200`() {
        val userId = UUID.randomUUID()
        val token = jwtTokenProvider.generateAccessToken(userId, "user@group29.vn", "ATTENDEE")

        mockMvc.perform(
            post("/api/v1/auth/logout")
                .header("Authorization", "Bearer $token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(LogoutRequest(refreshToken = "rt_123", fcmToken = "fcm_456")))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value("Đăng xuất thành công"))

        verify(authService).logout(eq(userId), eq(LogoutRequest(refreshToken = "rt_123", fcmToken = "fcm_456")))
    }
}
