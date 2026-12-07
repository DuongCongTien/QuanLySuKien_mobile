package com.group29.eventhub.capsule

import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.capsule.dto.CreateCapsuleReplyRequest
import com.group29.eventhub.capsule.dto.CreateCapsuleShareRequest
import com.group29.eventhub.capsule.dto.CreateTimeCapsuleRequest
import com.group29.eventhub.capsule.entity.*
import com.group29.eventhub.capsule.repository.*
import com.group29.eventhub.capsule.service.CapsuleProperties
import com.group29.eventhub.capsule.service.CapsuleService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.storage.LocalFileStorageService
import com.group29.eventhub.common.storage.StorageProperties
import com.group29.eventhub.common.storage.StorageService
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.notification.service.NotificationService
import com.group29.eventhub.quest.repository.BadgeRepository
import com.group29.eventhub.quest.repository.ExpLedgerRepository
import com.group29.eventhub.quest.repository.UserBadgeRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.*
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.mock.web.MockMultipartFile
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional
import java.util.UUID

class CapsuleServiceTest {

    @TempDir
    lateinit var tempStorageDir: Path

    private val capsuleRepository: CapsuleRepository = mock()
    private val recipientRepository: CapsuleRecipientRepository = mock()
    private val attachmentRepository: CapsuleAttachmentRepository = mock()
    private val replyRepository: CapsuleReplyRepository = mock()
    private val shareRepository: CapsuleShareRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val userRepository: UserRepository = mock()
    private val eventService: EventService = mock()
    private val expLedgerRepository: ExpLedgerRepository = mock()
    private val badgeRepository: BadgeRepository = mock()
    private val userBadgeRepository: UserBadgeRepository = mock()
    private val notificationService: NotificationService = mock()

    private lateinit var storageService: StorageService
    private lateinit var capsuleService: CapsuleService

    @BeforeEach
    fun setup() {
        storageService = LocalFileStorageService(StorageProperties(root = tempStorageDir.toString()))
        val props = CapsuleProperties(
            maxAttachmentsPerCapsule = 2,
            maxFileSizeBytes = 1024L, // 1 KB for test
            defaultShareExpiryHours = 24
        )
        capsuleService = CapsuleService(
            capsuleRepository = capsuleRepository,
            recipientRepository = recipientRepository,
            attachmentRepository = attachmentRepository,
            replyRepository = replyRepository,
            shareRepository = shareRepository,
            userProfileRepository = userProfileRepository,
            userRepository = userRepository,
            eventService = eventService,
            expLedgerRepository = expLedgerRepository,
            badgeRepository = badgeRepository,
            userBadgeRepository = userBadgeRepository,
            notificationService = notificationService,
            storageService = storageService,
            capsuleProperties = props,
            publicBaseUrl = "https://eventhub.group29.vn"
        )
    }

    @Test
    fun `createCapsule rejects unlockAt in the past`() {
        val userId = UUID.randomUUID()
        val req = CreateTimeCapsuleRequest(
            eventId = "event_2",
            type = "PERSONAL",
            title = "Gửi tương lai",
            message = "Hello",
            unlockAtMillis = Instant.now().minus(1, ChronoUnit.HOURS).toEpochMilli()
        )

        assertThrows(BusinessException::class.java) {
            capsuleService.createCapsule(userId, req)
        }
    }

    @Test
    fun `capsule hides sealed content and attachments before unlockAt and opens when due`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val capsuleId = UUID.randomUUID()

        val lockedCapsule = CapsuleEntity(
            id = capsuleId, eventId = eventId, creatorId = userId,
            type = "PERSONAL", title = "Bí mật", content = "Nội dung bí mật thật",
            unlockAt = Instant.now().plus(2, ChronoUnit.HOURS), status = "LOCKED"
        )
        val att = CapsuleAttachmentEntity(
            id = UUID.randomUUID(), capsuleId = capsuleId, ownerUserId = userId,
            fileName = "note.pdf", contentType = "application/pdf", sizeBytes = 100, storageKey = "capsule-attachments/abc.pdf"
        )

        whenever(capsuleRepository.findByIdAndDeletedAtIsNull(capsuleId)).thenReturn(lockedCapsule)
        whenever(recipientRepository.findAllByCapsuleId(capsuleId)).thenReturn(emptyList())
        whenever(attachmentRepository.findAllByCapsuleIdOrderByCreatedAtAsc(capsuleId)).thenReturn(listOf(att))
        whenever(userProfileRepository.findById(userId)).thenReturn(Optional.empty())

        val detail = capsuleService.getCapsuleById(userId, capsuleId.toString())
        assertTrue(detail.isLocked)
        assertFalse(detail.message.contains("Nội dung bí mật thật"))
        assertEquals(1, detail.attachmentCount)
        assertTrue(detail.attachments.isEmpty())

        assertThrows(BusinessException::class.java) {
            capsuleService.openCapsule(userId, capsuleId.toString())
        }

        // Now set unlockAt in the past -> allow opening, expose attachments, and award EXP
        lockedCapsule.unlockAt = Instant.now().minus(1, ChronoUnit.MINUTES)
        whenever(capsuleRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(expLedgerRepository.existsBySourceTypeAndSourceIdAndUserId("CAPSULE", capsuleId, userId)).thenReturn(false)
        whenever(expLedgerRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(badgeRepository.findByName(any())).thenReturn(null)

        val opened = capsuleService.openCapsule(userId, capsuleId.toString())
        assertEquals("OPENED", opened.status)
        assertFalse(opened.isLocked)
        assertEquals("Nội dung bí mật thật", opened.message)
        assertEquals(1, opened.attachments.size)
        verify(expLedgerRepository, times(1)).save(any())
    }

    @Test
    fun `uploadAttachments enforces ownership, file limits, MIME-ext whitelist, and lock on download`() {
        val ownerId = UUID.randomUUID()
        val recipientId = UUID.randomUUID()
        val strangerId = UUID.randomUUID()
        val capsuleId = UUID.randomUUID()

        val capsule = CapsuleEntity(
            id = capsuleId, eventId = UUID.randomUUID(), creatorId = ownerId,
            type = "FRIEND", title = "Kỷ niệm", content = "Lời nhắn",
            unlockAt = Instant.now().plus(1, ChronoUnit.HOURS), status = "LOCKED"
        )
        val recipient = CapsuleRecipientEntity(capsuleId = capsuleId, recipientUserId = recipientId, recipientName = "Bạn B")

        whenever(capsuleRepository.findByIdAndDeletedAtIsNull(capsuleId)).thenReturn(capsule)
        whenever(recipientRepository.findAllByCapsuleId(capsuleId)).thenReturn(listOf(recipient))
        whenever(attachmentRepository.countByCapsuleId(capsuleId)).thenReturn(0L)
        whenever(attachmentRepository.saveAll(any<List<CapsuleAttachmentEntity>>())).thenAnswer { it.arguments[0] }

        val validPng = MockMultipartFile("files", "../../kỷ niệm.png", "image/png", "PNGDATA123".toByteArray())

        // 1. Non-owner upload rejected (403)
        val nonOwnerEx = assertThrows(BusinessException::class.java) {
            capsuleService.uploadAttachments(recipientId, capsuleId.toString(), listOf(validPng))
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, nonOwnerEx.errorCode)

        // 2. Disallowed extension / spoofed MIME rejected
        val exeSpoof = MockMultipartFile("files", "virus.exe", "image/png", "BAD".toByteArray())
        assertThrows(BusinessException::class.java) {
            capsuleService.uploadAttachments(ownerId, capsuleId.toString(), listOf(exeSpoof))
        }
        val mismatchedMime = MockMultipartFile("files", "doc.pdf", "image/png", "BAD".toByteArray())
        assertThrows(BusinessException::class.java) {
            capsuleService.uploadAttachments(ownerId, capsuleId.toString(), listOf(mismatchedMime))
        }

        // 3. Oversized file (> 1024 bytes) rejected
        val tooBig = MockMultipartFile("files", "big.png", "image/png", ByteArray(2048) { 1 })
        assertThrows(BusinessException::class.java) {
            capsuleService.uploadAttachments(ownerId, capsuleId.toString(), listOf(tooBig))
        }

        // 4. Exceeding maxAttachmentsPerCapsule (max = 2) rejected
        assertThrows(BusinessException::class.java) {
            capsuleService.uploadAttachments(ownerId, capsuleId.toString(), listOf(validPng, validPng, validPng))
        }

        // 5. Owner upload succeeds; path traversal stripped from display name & random storageKey used
        var savedEntity: CapsuleAttachmentEntity? = null
        @Suppress("UNCHECKED_CAST")
        whenever(attachmentRepository.saveAll(any<List<CapsuleAttachmentEntity>>())).thenAnswer {
            val list = it.arguments[0] as List<CapsuleAttachmentEntity>
            savedEntity = list.first()
            list
        }
        val uploaded = capsuleService.uploadAttachments(ownerId, capsuleId.toString(), listOf(validPng))
        assertEquals(1, uploaded.size)
        assertEquals("kỷ niệm.png", uploaded[0].fileName)
        assertNotNull(savedEntity)
        assertFalse(savedEntity!!.storageKey.contains(".."))
        assertFalse(savedEntity!!.storageKey.contains("kỷ niệm"))

        whenever(attachmentRepository.findByIdAndCapsuleId(savedEntity!!.id, capsuleId)).thenReturn(savedEntity)

        // 6. Download while capsule is LOCKED -> 400 BAD_REQUEST
        assertThrows(BusinessException::class.java) {
            capsuleService.downloadAttachment(recipientId, capsuleId.toString(), savedEntity!!.id)
        }

        // 7. Unlock capsule -> recipient can download exact bytes; stranger blocked with 403
        capsule.unlockAt = Instant.now().minusSeconds(10)
        val strangerDlEx = assertThrows(BusinessException::class.java) {
            capsuleService.downloadAttachment(strangerId, capsuleId.toString(), savedEntity!!.id)
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, strangerDlEx.errorCode)

        val downloaded = capsuleService.downloadAttachment(recipientId, capsuleId.toString(), savedEntity!!.id)
        val bytes = downloaded.resource.inputStream.use { it.readBytes() }
        assertEquals("PNGDATA123", String(bytes, StandardCharsets.UTF_8))

        // 8. Delete by owner removes file from disk
        capsuleService.deleteAttachment(ownerId, capsuleId.toString(), savedEntity!!.id)
        verify(attachmentRepository).delete(savedEntity!!)
        assertThrows(BusinessException::class.java) {
            storageService.loadAsResource(savedEntity!!.storageKey)
        }
    }

    @Test
    fun `replies enforce lock and recipient access and notify capsule owner`() {
        val ownerId = UUID.randomUUID()
        val recipientId = UUID.randomUUID()
        val strangerId = UUID.randomUUID()
        val capsuleId = UUID.randomUUID()

        val capsule = CapsuleEntity(
            id = capsuleId, eventId = UUID.randomUUID(), creatorId = ownerId,
            type = "FRIEND", title = "Hẹn gặp lại", content = "Xin chào!",
            unlockAt = Instant.now().plus(30, ChronoUnit.MINUTES), status = "LOCKED"
        )
        val recipient = CapsuleRecipientEntity(capsuleId = capsuleId, recipientUserId = recipientId, recipientName = "Ngọc")

        whenever(capsuleRepository.findByIdAndDeletedAtIsNull(capsuleId)).thenReturn(capsule)
        whenever(recipientRepository.findAllByCapsuleId(capsuleId)).thenReturn(listOf(recipient))
        whenever(replyRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(userProfileRepository.findById(recipientId)).thenReturn(
            Optional.of(UserProfileEntity(userId = recipientId, fullName = "Lê Bảo Ngọc"))
        )

        // Locked -> rejected
        assertThrows(BusinessException::class.java) {
            capsuleService.createReply(recipientId, capsuleId.toString(), CreateCapsuleReplyRequest("Cảm ơn bạn!"))
        }

        // Unlocked -> stranger rejected (403), recipient succeeds & notifies owner
        capsule.unlockAt = Instant.now().minusSeconds(5)
        val strangerEx = assertThrows(BusinessException::class.java) {
            capsuleService.createReply(strangerId, capsuleId.toString(), CreateCapsuleReplyRequest("Hi"))
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, strangerEx.errorCode)

        val reply = capsuleService.createReply(recipientId, capsuleId.toString(), CreateCapsuleReplyRequest("Cảm ơn bạn nhé!"))
        assertEquals("Lê Bảo Ngọc", reply.authorName)
        assertEquals("Cảm ơn bạn nhé!", reply.content)
        verify(notificationService, times(1)).createAndPush(
            eq(ownerId), eq("TIME_CAPSULE"), any(), any(), anyOrNull(), anyOrNull()
        )

        whenever(replyRepository.findAllByCapsuleIdOrderByCreatedAtAsc(eq(capsuleId), any<Pageable>())).thenReturn(
            PageImpl(listOf(CapsuleReplyEntity(id = reply.id, capsuleId = capsuleId, authorUserId = recipientId, content = reply.content)))
        )
        whenever(userProfileRepository.findAllById(any())).thenReturn(
            listOf(UserProfileEntity(userId = recipientId, fullName = "Lê Bảo Ngọc"))
        )
        val paged = capsuleService.getReplies(ownerId, capsuleId.toString(), 0, 10)
        assertEquals(1, paged.items.size)
    }

    @Test
    fun `share links store SHA-256 hash only and return generic 404 when locked, expired, revoked, or invalid`() {
        val ownerId = UUID.randomUUID()
        val otherUserId = UUID.randomUUID()
        val capsuleId = UUID.randomUUID()

        val capsule = CapsuleEntity(
            id = capsuleId, eventId = UUID.randomUUID(), creatorId = ownerId,
            type = "PERSONAL", title = "Dự đoán 2027", content = "Edge AI bùng nổ",
            unlockAt = Instant.now().plus(1, ChronoUnit.HOURS), status = "LOCKED"
        )

        val storedShares = mutableMapOf<String, CapsuleShareEntity>()
        whenever(capsuleRepository.findByIdAndDeletedAtIsNull(capsuleId)).thenReturn(capsule)
        whenever(shareRepository.save(any())).thenAnswer {
            val s = it.arguments[0] as CapsuleShareEntity
            storedShares[s.tokenHash] = s
            s
        }
        whenever(shareRepository.findByTokenHash(any())).thenAnswer {
            storedShares[it.arguments[0] as String]
        }
        whenever(shareRepository.findByIdAndCapsuleId(any(), eq(capsuleId))).thenAnswer {
            val id = it.arguments[0] as UUID
            storedShares.values.find { s -> s.id == id }
        }
        whenever(userProfileRepository.findById(ownerId)).thenReturn(
            Optional.of(UserProfileEntity(userId = ownerId, fullName = "Nguyễn Văn A"))
        )
        whenever(attachmentRepository.findAllByCapsuleIdOrderByCreatedAtAsc(capsuleId)).thenReturn(emptyList())

        // Non-owner cannot create share link
        val permEx = assertThrows(BusinessException::class.java) {
            capsuleService.createShareLink(otherUserId, capsuleId.toString(), null)
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, permEx.errorCode)

        val created = capsuleService.createShareLink(ownerId, capsuleId.toString(), CreateCapsuleShareRequest(expiresInHours = 12))
        assertTrue(created.shareUrl.startsWith("https://eventhub.group29.vn/api/v1/public/capsules/"))
        val rawToken = created.shareUrl.substringAfterLast('/')
        assertFalse(storedShares.containsKey(rawToken)) // Raw token is NOT stored in DB!
        assertEquals(1, storedShares.size)

        // 1. While capsule is still LOCKED -> generic 404
        val lockedEx = assertThrows(BusinessException::class.java) {
            capsuleService.getPublicSharedCapsule(rawToken)
        }
        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, lockedEx.errorCode)

        // 2. Unlock capsule -> public view succeeds and increments viewCount
        capsule.unlockAt = Instant.now().minusSeconds(10)
        val publicDto = capsuleService.getPublicSharedCapsule(rawToken)
        assertEquals("Dự đoán 2027", publicDto.title)
        assertEquals("Edge AI bùng nổ", publicDto.message)
        assertEquals("Nguyễn Văn A", publicDto.creatorDisplayName)
        assertEquals(1L, storedShares.values.first().viewCount)

        // 3. Expired token -> generic 404
        val shareEntity = storedShares.values.first()
        shareEntity.expiresAt = Instant.now().minusSeconds(1)
        val expEx = assertThrows(BusinessException::class.java) {
            capsuleService.getPublicSharedCapsule(rawToken)
        }
        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, expEx.errorCode)

        // 4. Revoked token -> generic 404
        shareEntity.expiresAt = Instant.now().plusSeconds(3600)
        capsuleService.revokeShareLink(ownerId, capsuleId.toString(), shareEntity.id)
        val revEx = assertThrows(BusinessException::class.java) {
            capsuleService.getPublicSharedCapsule(rawToken)
        }
        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, revEx.errorCode)

        // 5. Invalid random token -> generic 404
        val wrongEx = assertThrows(BusinessException::class.java) {
            capsuleService.getPublicSharedCapsule("invalid_random_token_1234567890abcdef")
        }
        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, wrongEx.errorCode)
    }
}
