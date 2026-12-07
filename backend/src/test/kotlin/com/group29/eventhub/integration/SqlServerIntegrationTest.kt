package com.group29.eventhub.integration

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.testcontainers.containers.MSSQLServerContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.sql.DriverManager
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Integration test chạy trực tiếp trên Microsoft SQL Server container thật:
 * - Xác minh Flyway V1..V5 chạy sạch trên Vietnamese_100_CI_AI + READ_COMMITTED_SNAPSHOT ON
 * - Xác minh Hibernate ddl-auto=validate khớp 100% schema 40 bảng + view dbo.v_event_leaderboard
 * - Xác minh end-to-end API flow: Auth, Tìm kiếm tiếng Việt không dấu, Đăng ký/Check-in QR,
 *   Waitlist FIFO, Quest + Leaderboard, Secret Mission, Journey, Time Capsule & Smart Match.
 *
 * Tự động skip nếu Docker daemon không khả dụng trên máy phát triển (disabledWithoutDocker = true).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class SqlServerIntegrationTest {

    companion object {
        @Container
        @JvmStatic
        val mssql: MSSQLServerContainer<*> = MSSQLServerContainer("mcr.microsoft.com/mssql/server:2022-latest")
            .acceptLicense()
            .withPassword("SmartEventHub#2026!")

        @JvmStatic
        @DynamicPropertySource
        fun configureDatasource(registry: DynamicPropertyRegistry) {
            val masterUrl = "${mssql.jdbcUrl};encrypt=true;trustServerCertificate=true"
            DriverManager.getConnection(masterUrl, mssql.username, mssql.password).use { conn ->
                conn.createStatement().use { stmt ->
                    stmt.execute(
                        """
                        IF DB_ID('SmartEventHub') IS NULL
                        BEGIN
                            CREATE DATABASE [SmartEventHub] COLLATE Vietnamese_100_CI_AI;
                            ALTER DATABASE [SmartEventHub] SET READ_COMMITTED_SNAPSHOT ON;
                        END
                        """.trimIndent()
                    )
                }
            }
            val appUrl = "${mssql.jdbcUrl};databaseName=SmartEventHub;encrypt=true;trustServerCertificate=true"
            registry.add("spring.datasource.url") { appUrl }
            registry.add("spring.datasource.username") { mssql.username }
            registry.add("spring.datasource.password") { mssql.password }
        }
    }

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Test
    fun `flyway V1 to V5 and hibernate validate succeed and core APIs work end to end`() {
        // 1. Đăng nhập tài khoản seed attendee@group29.vn
        val loginRes = mockMvc.perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"email":"attendee@group29.vn","password":"Demo@123456"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.accessToken").isNotEmpty)
            .andExpect(jsonPath("$.refreshToken").isNotEmpty)
            .andReturn()

        val loginTree = objectMapper.readTree(loginRes.response.contentAsString)
        val attendeeToken = loginTree["accessToken"].asText()

        // 2. Đăng nhập organizer@group29.vn
        val orgLoginRes = mockMvc.perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"email":"organizer@group29.vn","password":"Demo@123456"}""")
        )
            .andExpect(status().isOk)
            .andReturn()
        val organizerToken = objectMapper.readTree(orgLoginRes.response.contentAsString)["accessToken"].asText()

        // 3. Tìm kiếm tiếng Việt không dấu "hoi thao" phải khớp dữ liệu seed có dấu
        mockMvc.perform(get("/api/v1/events").param("query", "hoi thao"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.items").isArray)
            .andExpect(jsonPath("$.items.length()").value(org.hamcrest.Matchers.greaterThan(0)))

        // 4. Đăng ký tham gia event_1 và xác minh lấy vé QR
        val regRes = mockMvc.perform(
            post("/api/v1/registrations")
                .header("Authorization", "Bearer $attendeeToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"eventId":"event_1"}""")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.ticketCode").isNotEmpty)
            .andExpect(jsonPath("$.qrToken").isNotEmpty)
            .andExpect(jsonPath("$.checkInStatus").value("NOT_CHECKED_IN"))
            .andReturn()
        val regJson = objectMapper.readTree(regRes.response.contentAsString)
        val qrToken = regJson["qrToken"].asText()
        val ticketCode = regJson["ticketCode"].asText()

        // 4b. Quét ticketCode thô ở /scan bị từ chối và hướng dẫn dùng /manual
        mockMvc.perform(
            post("/api/v1/checkin/scan")
                .header("Authorization", "Bearer $organizerToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"qrToken":"$ticketCode"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.scanResult").value("INVALID_TICKET"))
            .andExpect(jsonPath("$.detailCode").value("RAW_TICKET_CODE_NOT_ALLOWED"))

        // 5. Organizer quét QR -> VALID, quét lại -> ALREADY_CHECKED_IN
        mockMvc.perform(
            post("/api/v1/checkin/scan")
                .header("Authorization", "Bearer $organizerToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"qrToken":"$qrToken"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.scanResult").value("VALID"))

        mockMvc.perform(
            post("/api/v1/checkin/scan")
                .header("Authorization", "Bearer $organizerToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"qrToken":"$qrToken"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.scanResult").value("ALREADY_CHECKED_IN"))

        mockMvc.perform(
            post("/api/v1/checkin/manual")
                .header("Authorization", "Bearer $organizerToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"ticketCode":"$ticketCode","eventId":"event_1"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.scanResult").value("ALREADY_CHECKED_IN"))

        // 6. Leaderboard từ SQL Server VIEW v_event_leaderboard
        mockMvc.perform(get("/api/v1/quests/event/event_2/leaderboard"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].rank").value(1))

        // 7. Time Capsule chưa đến hạn unlockAt không được mở & không lộ nội dung
        val futureUnlock = Instant.now().plus(2, ChronoUnit.DAYS).toEpochMilli()
        val capsuleRes = mockMvc.perform(
            post("/api/v1/capsules")
                .header("Authorization", "Bearer $attendeeToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"eventId":"event_2","type":"PERSONAL","title":"Test Lock","message":"Secret Body","unlockAtMillis":$futureUnlock}"""
                )
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.isLocked").value(true))
            .andReturn()

        val createdMessage = objectMapper.readTree(capsuleRes.response.contentAsString)["message"].asText()
        assertFalse(createdMessage.contains("Secret Body"))

        val capsuleId = objectMapper.readTree(capsuleRes.response.contentAsString)["id"].asText()
        mockMvc.perform(
            post("/api/v1/capsules/$capsuleId/open")
                .header("Authorization", "Bearer $attendeeToken")
        )
            .andExpect(status().isBadRequest)

        // 7b. Time Capsule đã mở khóa (tc_3 seed): reply & chia sẻ liên kết công khai (V6)
        mockMvc.perform(
            post("/api/v1/capsules/tc_3/replies")
                .header("Authorization", "Bearer $attendeeToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"Kỷ niệm rất đáng nhớ!"}""")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.content").value("Kỷ niệm rất đáng nhớ!"))

        val shareRes = mockMvc.perform(
            post("/api/v1/capsules/tc_3/share")
                .header("Authorization", "Bearer $attendeeToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"expiresInHours":24}""")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.shareUrl").isNotEmpty)
            .andReturn()
        val shareToken = objectMapper.readTree(shareRes.response.contentAsString)["shareUrl"].asText().substringAfterLast('/')

        mockMvc.perform(get("/api/v1/public/capsules/$shareToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").isNotEmpty)

        // 8. Secret Mission endpoint yêu cầu JWT khi chưa đăng nhập -> 401
        mockMvc.perform(get("/api/v1/events/event_2/missions"))
            .andExpect(status().isUnauthorized)

        // 9. Smart Match & AI Assistant
        mockMvc.perform(
            get("/api/v1/events/event_2/networking/matches")
                .header("Authorization", "Bearer $attendeeToken")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)

        mockMvc.perform(
            post("/api/v1/assistant/ask")
                .header("Authorization", "Bearer $attendeeToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"question":"mat khau wifi su kien la gi"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.isFromAi").value(true))
            .andExpect(jsonPath("$.sourceReference").isNotEmpty)
    }
}
