package com.group29.eventhub.contract

import com.fasterxml.jackson.databind.ObjectMapper
import com.google.zxing.BinaryBitmap
import com.google.zxing.client.j2se.BufferedImageLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.group29.eventhub.auth.controller.AuthController
import com.group29.eventhub.auth.dto.ResetPasswordRequest
import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.auth.service.AuthService
import com.group29.eventhub.common.audit.AuditLogService
import com.group29.eventhub.common.config.LocaleConfig
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.exception.GlobalExceptionHandler
import com.group29.eventhub.common.security.*
import com.group29.eventhub.common.storage.StorageService
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.repository.CategoryRepository
import com.group29.eventhub.event.repository.EventRepository
import com.group29.eventhub.event.repository.EventSessionRepository
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.journey.controller.JourneyController
import com.group29.eventhub.journey.dto.ApplyAlternativeRequest
import com.group29.eventhub.journey.dto.UserJourneyDto
import com.group29.eventhub.journey.entity.JourneyAlternativeEntity
import com.group29.eventhub.journey.entity.JourneyProfileEntity
import com.group29.eventhub.journey.entity.JourneyStepEntity
import com.group29.eventhub.journey.repository.JourneyAlternativeRepository
import com.group29.eventhub.journey.repository.JourneyProfileRepository
import com.group29.eventhub.journey.repository.JourneyStepRepository
import com.group29.eventhub.journey.repository.ScheduleChangeNoticeRepository
import com.group29.eventhub.journey.service.JourneyService
import com.group29.eventhub.map.controller.MapController
import com.group29.eventhub.map.dto.MapMarkerDto
import com.group29.eventhub.map.dto.UpsertMapMarkerRequest
import com.group29.eventhub.map.entity.MapMarkerEntity
import com.group29.eventhub.map.repository.MapMarkerRepository
import com.group29.eventhub.map.service.MapService
import com.group29.eventhub.mission.controller.MissionController
import com.group29.eventhub.mission.dto.EvidenceUploadResponse
import com.group29.eventhub.mission.dto.SecretMissionDto
import com.group29.eventhub.mission.dto.SubmitMissionEvidenceRequest
import com.group29.eventhub.mission.entity.SecretMissionEntity
import com.group29.eventhub.mission.repository.MissionSubmissionRepository
import com.group29.eventhub.mission.repository.SecretMissionHintRepository
import com.group29.eventhub.mission.repository.SecretMissionRepository
import com.group29.eventhub.mission.service.MissionService
import com.group29.eventhub.notification.controller.NotificationController
import com.group29.eventhub.notification.service.NotificationService
import com.group29.eventhub.organizer.controller.OrganizerController
import com.group29.eventhub.organizer.service.OrganizerService
import com.group29.eventhub.quest.dto.CreateQuestRequest
import com.group29.eventhub.quest.dto.QuestDto
import com.group29.eventhub.quest.entity.QuestEntity
import com.group29.eventhub.quest.repository.*
import com.group29.eventhub.quest.service.QuestService
import com.group29.eventhub.registration.controller.RegistrationController
import com.group29.eventhub.registration.entity.RegistrationEntity
import com.group29.eventhub.registration.repository.CheckInRepository
import com.group29.eventhub.registration.repository.RegistrationRepository
import com.group29.eventhub.registration.service.RegistrationService
import com.group29.eventhub.waitlist.controller.WaitlistController
import com.group29.eventhub.waitlist.dto.WaitlistEntryDto
import com.group29.eventhub.waitlist.dto.WaitlistStatusResponse
import com.group29.eventhub.waitlist.service.WaitlistService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.SimpleTransactionStatus
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional
import java.util.UUID
import javax.imageio.ImageIO

class Phase6ServiceVerificationTest {

    @Test
    fun `getTicketQrPng generates decodable ZXing PNG for ticket owner and rejects stranger or cancelled ticket`() {
        val registrationRepository: RegistrationRepository = mock()
        val checkInRepository: CheckInRepository = mock()
        val userRepository: UserRepository = mock()
        val userProfileRepository: UserProfileRepository = mock()
        val qrTokenService = QrTokenService(QrProperties("test-only-qr-hmac-secret-key-at-least-32-characters-2026"))
        val txManager = object : PlatformTransactionManager {
            override fun getTransaction(definition: TransactionDefinition?): TransactionStatus = SimpleTransactionStatus()
            override fun commit(status: TransactionStatus) {}
            override fun rollback(status: TransactionStatus) {}
        }

        val service = RegistrationService(
            eventRepository = mock<EventRepository>(),
            categoryRepository = mock<CategoryRepository>(),
            registrationRepository = registrationRepository,
            checkInRepository = checkInRepository,
            userRepository = userRepository,
            userProfileRepository = userProfileRepository,
            eventService = mock<EventService>(),
            qrTokenService = qrTokenService,
            eventPublisher = mock<ApplicationEventPublisher>(),
            transactionManager = txManager
        )

        val ownerId = UUID.randomUUID()
        val strangerId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val regId = UUID.randomUUID()
        val signedQr = qrTokenService.generateQrToken(regId, eventId, "SEH-QR-2026")

        val reg = RegistrationEntity(
            id = regId,
            eventId = eventId,
            userId = ownerId,
            status = "REGISTERED",
            ticketCode = "SEH-QR-2026",
            qrToken = signedQr
        )
        whenever(registrationRepository.findByIdAndDeletedAtIsNull(regId)).thenReturn(reg)
        whenever(userRepository.findById(ownerId)).thenReturn(Optional.of(UserEntity(id = ownerId, email = "o@b.vn", passwordHash = "h")))
        whenever(userProfileRepository.findById(ownerId)).thenReturn(Optional.of(UserProfileEntity(ownerId, "Owner")))
        whenever(checkInRepository.findByRegistrationId(regId)).thenReturn(null)

        // Stranger rejected (403)
        val permEx = assertThrows(BusinessException::class.java) {
            service.getTicketQrPng(strangerId, regId.toString(), 256)
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, permEx.errorCode)

        // Owner receives valid PNG encoding exact signedQr
        val pngBytes = service.getTicketQrPng(ownerId, regId.toString(), 256)
        assertTrue(pngBytes.size > 100)
        val image = ImageIO.read(ByteArrayInputStream(pngBytes))
        assertEquals(256, image.width)
        val decoded = QRCodeReader().decode(
            BinaryBitmap(HybridBinarizer(BufferedImageLuminanceSource(image)))
        ).text
        assertEquals(signedQr, decoded)

        // Cancelled ticket rejected (400)
        reg.status = "CANCELLED"
        assertThrows(BusinessException::class.java) {
            service.getTicketQrPng(ownerId, regId.toString(), 256)
        }
    }

    @Test
    fun `Journey applyAlternative, Organizer Quest update-delete, Map CRUD ownership, and Mission evidence upload work securely`() {
        val ownerOrg = UUID.randomUUID()
        val otherOrg = UUID.randomUUID()
        val attendee = UUID.randomUUID()
        val eventId = UUID.randomUUID()

        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = ownerOrg,
            organizerDisplayName = "BTC", title = "Ev", location = "DN",
            startTime = Instant.now(), endTime = Instant.now().plus(4, ChronoUnit.HOURS), capacity = 100
        )
        val eventService: EventService = mock()
        whenever(eventService.resolveEventEntity(eventId.toString())).thenReturn(event)

        // 1. Journey applyAlternative updates step and resets NEEDS_UPDATE -> ACTIVE
        val profileRepo: JourneyProfileRepository = mock()
        val stepRepo: JourneyStepRepository = mock()
        val altRepo: JourneyAlternativeRepository = mock()
        val journeyService = JourneyService(
            profileRepo, stepRepo, altRepo, mock<ScheduleChangeNoticeRepository>(),
            mock<EventSessionRepository>(), eventService, mock<NotificationService>(), ObjectMapper()
        )
        val journeyId = UUID.randomUUID()
        val stepId = UUID.randomUUID()
        val altId = UUID.randomUUID()
        val profile = JourneyProfileEntity(
            id = journeyId, eventId = eventId, userId = attendee,
            goal = "AI", topicsJson = "[]", availableTime = "All", priority = "High", status = "NEEDS_UPDATE"
        )
        val step = JourneyStepEntity(
            id = stepId, journeyId = journeyId, eventId = eventId, stepOrder = 1,
            title = "Old Session", location = "Room A",
            startTime = Instant.now(), endTime = Instant.now().plus(1, ChronoUnit.HOURS), durationMinutes = 60
        )
        val alt = JourneyAlternativeEntity(
            id = altId, stepId = stepId, alternativeTitle = "New Alt Session",
            alternativeLocation = "Room B", startTime = Instant.now().plus(2, ChronoUnit.HOURS),
            endTime = Instant.now().plus(3, ChronoUnit.HOURS), reason = "Avoid conflict", fitScore = 93
        )
        whenever(stepRepo.findById(stepId)).thenReturn(Optional.of(step))
        whenever(profileRepo.findById(journeyId)).thenReturn(Optional.of(profile))
        whenever(altRepo.findAllByStepIdOrderByFitScoreDesc(stepId)).thenReturn(listOf(alt))
        whenever(altRepo.findAllByStepIdInOrderByFitScoreDesc(any())).thenReturn(listOf(alt))
        whenever(stepRepo.findAllByJourneyIdOrderByStepOrderAscStartTimeAsc(journeyId)).thenReturn(listOf(step))
        whenever(stepRepo.save(any())).thenAnswer { it.arguments[0] }
        whenever(profileRepo.save(any())).thenAnswer { it.arguments[0] }

        val updatedJourney = journeyService.applyAlternative(attendee, stepId.toString(), ApplyAlternativeRequest(altId))
        assertEquals("ACTIVE", updatedJourney.status)
        assertEquals("New Alt Session", step.title)
        assertTrue(alt.isApplied)

        // 2. Organizer Quest update & delete enforce event ownership
        val questRepo: QuestRepository = mock()
        val questService = QuestService(questRepo, mock<QuestCompletionRepository>(), mock<ExpLedgerRepository>(), eventService)
        val questId = UUID.randomUUID()
        val quest = QuestEntity(
            id = questId, eventId = eventId, title = "Old Quest",
            description = "Desc", points = 50, verificationMethod = "QR"
        )
        whenever(questRepo.findByIdAndDeletedAtIsNull(questId)).thenReturn(quest)
        whenever(questRepo.save(any())).thenAnswer { it.arguments[0] }

        assertThrows(BusinessException::class.java) {
            questService.updateQuest(otherOrg, questId.toString(), CreateQuestRequest("Hack", "Desc", 10, 1, "QR"))
        }
        val updatedQuest = questService.updateQuest(ownerOrg, questId.toString(), CreateQuestRequest("Updated Quest", "New Desc", 80, 2, "QR"))
        assertEquals("Updated Quest", updatedQuest.title)
        questService.deleteQuest(ownerOrg, questId.toString())
        assertNotNull(quest.deletedAt)

        // 3. Map marker CRUD enforces event ownership
        val mapRepo: MapMarkerRepository = mock()
        val mapService = MapService(mapRepo, eventService)
        val markerId = UUID.randomUUID()
        val marker = MapMarkerEntity(
            id = markerId, eventId = eventId, title = "Stage", markerType = "STAGE",
            xPercent = BigDecimal("0.5000"), yPercent = BigDecimal("0.5000"), currentActivity = "Live"
        )
        whenever(mapRepo.findById(markerId)).thenReturn(Optional.of(marker))
        whenever(mapRepo.save(any())).thenAnswer { it.arguments[0] }

        assertThrows(BusinessException::class.java) {
            mapService.updateMarker(otherOrg, markerId.toString(), UpsertMapMarkerRequest("S", "STAGE", BigDecimal("0.4"), BigDecimal("0.4"), "Act"))
        }
        val updatedMarker = mapService.updateMarker(ownerOrg, markerId.toString(), UpsertMapMarkerRequest("Main Stage", "STAGE", BigDecimal("0.4"), BigDecimal("0.4"), "Closing"))
        assertEquals("Main Stage", updatedMarker.title)
        mapService.deleteMarker(ownerOrg, markerId.toString())
        verify(mapRepo).delete(marker)

        // 4. Secret Mission evidence upload rejects .exe and accepts .png
        val missionRepo: SecretMissionRepository = mock()
        val subRepo: MissionSubmissionRepository = mock()
        val storageService: StorageService = mock()
        val missionService = MissionService(
            missionRepo, mock<SecretMissionHintRepository>(), subRepo, eventService,
            mock<ExpLedgerRepository>(), mock<BadgeRepository>(), mock<UserBadgeRepository>(),
            mock<UserRepository>(), mock<UserProfileRepository>(), mock<NotificationService>(),
            storageService, mock<AuditLogService>()
        )
        val missionId = UUID.randomUUID()
        val mission = SecretMissionEntity(
            id = missionId, eventId = eventId, title = "Mission", description = "D",
            targetAction = "QR", rewardPoints = 100, badgeName = "B", deadlineAt = Instant.now().plus(2, ChronoUnit.HOURS)
        )
        whenever(missionRepo.findByIdAndDeletedAtIsNull(missionId)).thenReturn(mission)
        whenever(subRepo.findByMissionIdAndUserIdAndDeletedAtIsNull(missionId, attendee)).thenReturn(null)
        whenever(subRepo.save(any())).thenAnswer { it.arguments[0] }
        whenever(storageService.store(any(), eq("mission-evidence"))).thenReturn("/uploads/mission-evidence/rand.png")

        val badExe = MockMultipartFile("file", "bad.exe", "application/octet-stream", "EXE".toByteArray())
        assertThrows(BusinessException::class.java) {
            missionService.uploadEvidenceFile(attendee, missionId.toString(), badExe)
        }

        val okPng = MockMultipartFile("file", "proof.png", "image/png", "PNG".toByteArray())
        val uploadRes = missionService.uploadEvidenceFile(attendee, missionId.toString(), okPng)
        assertEquals("/uploads/mission-evidence/rand.png", uploadRes.fileUrl)
    }
}

@WebMvcTest(
    controllers = [
        MissionController::class,
        JourneyController::class,
        WaitlistController::class,
        OrganizerController::class,
        MapController::class,
        AuthController::class,
        NotificationController::class,
        RegistrationController::class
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
class Phase6MobileEndpointsSmokeControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Autowired
    private lateinit var jwtTokenProvider: JwtTokenProvider

    @MockitoBean
    private lateinit var missionService: MissionService

    @MockitoBean
    private lateinit var journeyService: JourneyService

    @MockitoBean
    private lateinit var waitlistService: WaitlistService

    @MockitoBean
    private lateinit var organizerService: OrganizerService

    @MockitoBean
    private lateinit var questService: QuestService

    @MockitoBean
    private lateinit var mapService: MapService

    @MockitoBean
    private lateinit var authService: AuthService

    @MockitoBean
    private lateinit var notificationService: NotificationService

    @MockitoBean
    private lateinit var registrationService: RegistrationService

    @Test
    fun `all Category C endpoints and ticket qr png endpoint work with proper role authorization`() {
        val attendeeId = UUID.randomUUID()
        val organizerId = UUID.randomUUID()
        val attendeeJwt = jwtTokenProvider.generateAccessToken(attendeeId, "att@group29.vn", "ATTENDEE")
        val organizerJwt = jwtTokenProvider.generateAccessToken(organizerId, "org@group29.vn", "ORGANIZER")

        // 1. Secret Mission upload (/evidence/upload alias) + QR evidence submit
        whenever(missionService.uploadEvidenceFile(eq(attendeeId), eq("sm_1"), any()))
            .thenReturn(EvidenceUploadResponse("/uploads/mission-evidence/proof.png"))
        val filePart = MockMultipartFile("file", "proof.png", "image/png", "PNG".toByteArray())
        mockMvc.perform(
            multipart("/api/v1/missions/sm_1/evidence/upload")
                .file(filePart)
                .header("Authorization", "Bearer $attendeeJwt")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.fileUrl").value("/uploads/mission-evidence/proof.png"))

        whenever(missionService.submitEvidence(eq(attendeeId), eq("sm_1"), any())).thenReturn(
            SecretMissionDto(
                id = UUID.randomUUID(), legacyCode = "sm_1", eventId = UUID.randomUUID(),
                title = "Mật vụ", description = "Desc", hints = emptyList(), unlockedHintsCount = 1,
                totalHintsCount = 3, targetAction = "QR", difficulty = "HARD", rewardPoints = 200,
                badgeName = "Badge", badgeIcon = "ic", assignmentStatus = "PENDING_VERIFICATION",
                expiresAtMillis = 999999L, evidenceSubmitted = "QR_CODE_LAB_302",
                evidenceFileUrl = "/uploads/mission-evidence/proof.png", rejectionReason = null, isClaimed = false
            )
        )
        mockMvc.perform(
            post("/api/v1/missions/sm_1/submit")
                .header("Authorization", "Bearer $attendeeJwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(SubmitMissionEvidenceRequest("QR_CODE_LAB_302", "/uploads/mission-evidence/proof.png")))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.assignmentStatus").value("PENDING_VERIFICATION"))

        // 2. Journey apply-alternative
        val altId = UUID.randomUUID()
        whenever(journeyService.applyAlternative(eq(attendeeId), eq("js_4"), any())).thenReturn(
            UserJourneyDto(
                id = UUID.randomUUID(), legacyCode = "j1", userId = attendeeId, eventId = UUID.randomUUID(),
                goal = "AI", topics = listOf("AI"), availableTime = "All", priority = "Tech",
                status = "ACTIVE", steps = emptyList(), progressPercent = 50
            )
        )
        mockMvc.perform(
            post("/api/v1/journey/steps/js_4/apply-alternative")
                .header("Authorization", "Bearer $attendeeJwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"alternativeId":"$altId"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("ACTIVE"))

        // 3. Waitlist join, status, leave
        val wlId = UUID.randomUUID()
        val wlEntry = WaitlistEntryDto(wlId, "wl_9", UUID.randomUUID(), attendeeId, "Nguyễn A", "att@group29.vn", 2, 100L, "WAITING")
        whenever(waitlistService.joinWaitlist(attendeeId, "event_4")).thenReturn(wlEntry)
        whenever(waitlistService.getStatus(attendeeId, "event_4")).thenReturn(WaitlistStatusResponse(wlEntry, null))

        mockMvc.perform(
            post("/api/v1/waitlist/join")
                .header("Authorization", "Bearer $attendeeJwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"eventId":"event_4"}""")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.queuePosition").value(2))

        mockMvc.perform(
            get("/api/v1/waitlist/status/event_4")
                .header("Authorization", "Bearer $attendeeJwt")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.entry.status").value("WAITING"))

        mockMvc.perform(
            delete("/api/v1/waitlist/entries/$wlId")
                .header("Authorization", "Bearer $attendeeJwt")
        )
            .andExpect(status().isOk)

        // 4. Organizer Quest PUT / DELETE (403 for Attendee, 200 for Organizer)
        mockMvc.perform(
            delete("/api/v1/organizer/quests/q_1")
                .header("Authorization", "Bearer $attendeeJwt")
        ).andExpect(status().isForbidden)

        whenever(questService.updateQuest(eq(organizerId), eq("q_1"), any())).thenReturn(
            QuestDto(UUID.randomUUID(), "q_1", UUID.randomUUID(), "Updated", "Desc", 100, 1, "QR", "ACTIVE", "IN_PROGRESS")
        )
        mockMvc.perform(
            put("/api/v1/organizer/quests/q_1")
                .header("Authorization", "Bearer $organizerJwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(CreateQuestRequest("Updated", "Desc", 100, 1, "QR")))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("Updated"))

        mockMvc.perform(
            delete("/api/v1/organizer/quests/q_1")
                .header("Authorization", "Bearer $organizerJwt")
        ).andExpect(status().isOk)

        // 5. Map Marker CRUD (403 for Attendee, 201/200 for Organizer)
        val markerReq = UpsertMapMarkerRequest("Booth A", "BOOTH", BigDecimal("0.3"), BigDecimal("0.6"), "Demo AI")
        mockMvc.perform(
            post("/api/v1/organizer/events/event_2/map/markers")
                .header("Authorization", "Bearer $attendeeJwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(markerReq))
        ).andExpect(status().isForbidden)

        val markerDto = MapMarkerDto(UUID.randomUUID(), "m_10", UUID.randomUUID(), "Booth A", "BOOTH", "GianHang", 0.3f, 0.6f, "Demo AI")
        whenever(mapService.createMarker(eq(organizerId), eq("event_2"), any())).thenReturn(markerDto)
        whenever(mapService.updateMarker(eq(organizerId), eq("m_10"), any())).thenReturn(markerDto)

        mockMvc.perform(
            post("/api/v1/organizer/events/event_2/map/markers")
                .header("Authorization", "Bearer $organizerJwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(markerReq))
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.xPercent").value(0.3))
            .andExpect(jsonPath("$.yPercent").value(0.6))

        mockMvc.perform(
            put("/api/v1/organizer/map/markers/m_10")
                .header("Authorization", "Bearer $organizerJwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(markerReq))
        ).andExpect(status().isOk)

        mockMvc.perform(
            delete("/api/v1/organizer/map/markers/m_10")
                .header("Authorization", "Bearer $organizerJwt")
        ).andExpect(status().isOk)

        // 6. Reset password & SSE stream JWT check & Ticket QR PNG
        mockMvc.perform(
            post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(ResetPasswordRequest("valid_tok", "NewPass2026")))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value("Đổi mật khẩu thành công"))

        mockMvc.perform(get("/api/v1/notifications/stream"))
            .andExpect(status().isUnauthorized)

        whenever(notificationService.subscribe(attendeeId)).thenReturn(SseEmitter())
        mockMvc.perform(
            get("/api/v1/notifications/stream")
                .header("Authorization", "Bearer $attendeeJwt")
        ).andExpect(status().isOk)

        whenever(registrationService.getTicketQrPng(attendeeId, "event_1", 256))
            .thenReturn(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
        mockMvc.perform(
            get("/api/v1/registrations/event_1/qr.png")
                .param("size", "256")
                .header("Authorization", "Bearer $attendeeJwt")
        )
            .andExpect(status().isOk)
            .andExpect(content().contentType(MediaType.IMAGE_PNG))
    }
}
