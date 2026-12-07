package com.group29.eventhub.capsule

import com.group29.eventhub.capsule.controller.CapsuleController
import com.group29.eventhub.capsule.controller.PublicCapsuleController
import com.group29.eventhub.capsule.dto.CapsuleAttachmentDto
import com.group29.eventhub.capsule.dto.PublicCapsuleDto
import com.group29.eventhub.capsule.entity.CapsuleAttachmentEntity
import com.group29.eventhub.capsule.service.CapsuleService
import com.group29.eventhub.capsule.service.DownloadedAttachment
import com.group29.eventhub.common.config.LocaleConfig
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.exception.GlobalExceptionHandler
import com.group29.eventhub.common.security.JwtProperties
import com.group29.eventhub.common.security.JwtTokenProvider
import com.group29.eventhub.common.security.RateLimitProperties
import com.group29.eventhub.common.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.core.io.PathResource
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

@WebMvcTest(controllers = [CapsuleController::class, PublicCapsuleController::class])
@Import(
    SecurityConfig::class,
    JwtTokenProvider::class,
    GlobalExceptionHandler::class,
    LocaleConfig::class
)
@EnableConfigurationProperties(JwtProperties::class, RateLimitProperties::class)
@ActiveProfiles("test")
class CapsuleControllerTest {

    @TempDir
    lateinit var tempDir: Path

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jwtTokenProvider: JwtTokenProvider

    @MockitoBean
    private lateinit var capsuleService: CapsuleService

    @Test
    fun `multipart upload and streaming download support full content and HTTP Range`() {
        val userId = UUID.randomUUID()
        val capsuleId = UUID.randomUUID()
        val attId = UUID.randomUUID()
        val token = jwtTokenProvider.generateAccessToken(userId, "a@group29.vn", "ATTENDEE")

        whenever(capsuleService.uploadAttachments(eq(userId), eq(capsuleId.toString()), any())).thenReturn(
            listOf(
                CapsuleAttachmentDto(
                    id = attId,
                    fileName = "tai-lieu.txt",
                    contentType = "text/plain",
                    size = 16,
                    downloadUrl = "/api/v1/capsules/$capsuleId/attachments/$attId/download",
                    createdAtMillis = 1000L
                )
            )
        )

        val filePart = MockMultipartFile("files", "tai-lieu.txt", "text/plain", "0123456789ABCDEF".toByteArray())
        mockMvc.perform(
            multipart("/api/v1/capsules/$capsuleId/attachments")
                .file(filePart)
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$[0].fileName").value("tai-lieu.txt"))

        val diskFile = tempDir.resolve("random.txt")
        Files.write(diskFile, "0123456789ABCDEF".toByteArray(StandardCharsets.UTF_8))

        val entity = CapsuleAttachmentEntity(
            id = attId,
            capsuleId = capsuleId,
            ownerUserId = userId,
            fileName = "tai-lieu.txt",
            contentType = "text/plain",
            sizeBytes = 16,
            storageKey = "capsule-attachments/random.txt"
        )
        whenever(capsuleService.downloadAttachment(userId, capsuleId.toString(), attId)).thenReturn(
            DownloadedAttachment(entity, PathResource(diskFile))
        )

        // Full download
        mockMvc.perform(
            get("/api/v1/capsules/$capsuleId/attachments/$attId/download")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(header().exists(HttpHeaders.CONTENT_DISPOSITION))
            .andExpect(content().string("0123456789ABCDEF"))

        // Partial HTTP Range download (206 Partial Content)
        mockMvc.perform(
            get("/api/v1/capsules/$capsuleId/attachments/$attId/download")
                .header("Authorization", "Bearer $token")
                .header(HttpHeaders.RANGE, "bytes=0-4")
        )
            .andExpect(status().isPartialContent)
            .andExpect(content().string("01234"))
    }

    @Test
    fun `public shared capsule endpoint is permitAll and returns generic 404 on invalid token`() {
        val validToken = "valid_secure_token_1234567890abcdef"
        whenever(capsuleService.getPublicSharedCapsule(validToken)).thenReturn(
            PublicCapsuleDto(
                title = "Lời cảm ơn 2025",
                message = "Nội dung đã mở khóa",
                type = "COMMUNITY",
                creatorDisplayName = "Nguyễn Văn A",
                eventTitle = "Diễn đàn 2025",
                createdAtMillis = 100L,
                unlockAtMillis = 200L,
                openedAtMillis = 250L,
                attachments = emptyList()
            )
        )
        whenever(capsuleService.getPublicSharedCapsule("expired_token")).thenThrow(
            BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Liên kết chia sẻ không tồn tại hoặc không khả dụng.")
        )

        mockMvc.perform(get("/api/v1/public/capsules/$validToken"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("Lời cảm ơn 2025"))
            .andExpect(jsonPath("$.creatorDisplayName").value("Nguyễn Văn A"))

        mockMvc.perform(get("/api/v1/public/capsules/expired_token"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
    }
}
