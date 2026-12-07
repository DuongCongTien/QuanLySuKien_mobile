package com.group29.eventhub.capsule.controller

import com.group29.eventhub.capsule.dto.*
import com.group29.eventhub.capsule.service.CapsuleService
import com.group29.eventhub.common.dto.PagedResponse
import com.group29.eventhub.common.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.core.io.Resource
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.nio.charset.StandardCharsets
import java.util.UUID

@RestController
@RequestMapping("/api/v1/capsules")
@Tag(name = "Time Capsules", description = "Kho lưu trữ Hộp thời gian niêm phong, tệp đính kèm, phản hồi và chia sẻ")
class CapsuleController(
    private val capsuleService: CapsuleService
) {

    @GetMapping
    @Operation(summary = "Danh sách Hộp thời gian mà người dùng có quyền xem")
    fun getCapsules(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(required = false) eventId: String?
    ): ResponseEntity<List<TimeCapsuleDto>> {
        return ResponseEntity.ok(capsuleService.getCapsulesForUser(principal.userId, eventId))
    }

    @GetMapping("/{capsuleIdOrCode}")
    @Operation(summary = "Chi tiết Hộp thời gian (nội dung & tệp đính kèm bị ẩn trước unlockAt)")
    fun getCapsuleById(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String
    ): ResponseEntity<TimeCapsuleDto> {
        return ResponseEntity.ok(capsuleService.getCapsuleById(principal.userId, capsuleIdOrCode))
    }

    @PostMapping
    @Operation(summary = "Tạo và niêm phong Hộp thời gian mới")
    fun createCapsule(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: CreateTimeCapsuleRequest
    ): ResponseEntity<TimeCapsuleDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(capsuleService.createCapsule(principal.userId, request))
    }

    @PostMapping("/{capsuleIdOrCode}/open")
    @Operation(summary = "Mở khóa Hộp thời gian khi đã đến hạn unlockAt")
    fun openCapsule(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String
    ): ResponseEntity<TimeCapsuleDto> {
        return ResponseEntity.ok(capsuleService.openCapsule(principal.userId, capsuleIdOrCode))
    }

    // ==================== 2.1 ATTACHMENTS ====================

    @PostMapping(
        "/{capsuleIdOrCode}/attachments",
        consumes = [MediaType.MULTIPART_FORM_DATA_VALUE]
    )
    @Operation(summary = "Tải lên một hoặc nhiều tệp đính kèm cho Hộp thời gian (chỉ chủ sở hữu)")
    fun uploadAttachments(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String,
        @RequestParam("files") files: List<MultipartFile>
    ): ResponseEntity<List<CapsuleAttachmentDto>> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(capsuleService.uploadAttachments(principal.userId, capsuleIdOrCode, files))
    }

    @GetMapping("/{capsuleIdOrCode}/attachments")
    @Operation(summary = "Danh sách metadata tệp đính kèm (yêu cầu đã đến hạn mở khóa)")
    fun listAttachments(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String
    ): ResponseEntity<List<CapsuleAttachmentDto>> {
        return ResponseEntity.ok(capsuleService.listAttachments(principal.userId, capsuleIdOrCode))
    }

    @GetMapping("/{capsuleIdOrCode}/attachments/{attId}/download")
    @Operation(summary = "Tải tệp đính kèm (streaming, hỗ trợ tải lại và HTTP Range)")
    fun downloadAttachment(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String,
        @PathVariable attId: UUID
    ): ResponseEntity<Resource> {
        val downloaded = capsuleService.downloadAttachment(principal.userId, capsuleIdOrCode, attId)
        val contentType = runCatching { MediaType.parseMediaType(downloaded.entity.contentType) }
            .getOrDefault(MediaType.APPLICATION_OCTET_STREAM)
        val disposition = ContentDisposition.attachment()
            .filename(downloaded.entity.fileName, StandardCharsets.UTF_8)
            .build()
            .toString()

        return ResponseEntity.ok()
            .contentType(contentType)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
            .header(HttpHeaders.ACCEPT_RANGES, "bytes")
            .body(downloaded.resource)
    }

    @DeleteMapping("/{capsuleIdOrCode}/attachments/{attId}")
    @Operation(summary = "Xóa tệp đính kèm khỏi Hộp thời gian (chỉ chủ sở hữu)")
    fun deleteAttachment(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String,
        @PathVariable attId: UUID
    ): ResponseEntity<Map<String, String>> {
        capsuleService.deleteAttachment(principal.userId, capsuleIdOrCode, attId)
        return ResponseEntity.ok(mapOf("message" to "Đã xóa tệp đính kèm"))
    }

    // ==================== 2.2 REPLIES ====================

    @PostMapping("/{capsuleIdOrCode}/replies")
    @Operation(summary = "Gửi phản hồi thông điệp cho Hộp thời gian đã mở khóa")
    fun createReply(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String,
        @Valid @RequestBody request: CreateCapsuleReplyRequest
    ): ResponseEntity<CapsuleReplyDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(capsuleService.createReply(principal.userId, capsuleIdOrCode, request))
    }

    @GetMapping("/{capsuleIdOrCode}/replies")
    @Operation(summary = "Danh sách phản hồi thông điệp Hộp thời gian (phân trang)")
    fun getReplies(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<PagedResponse<CapsuleReplyDto>> {
        return ResponseEntity.ok(capsuleService.getReplies(principal.userId, capsuleIdOrCode, page, size))
    }

    // ==================== 2.3 SHARES ====================

    @PostMapping("/{capsuleIdOrCode}/share")
    @Operation(summary = "Tạo liên kết chia sẻ công khai (token gốc chỉ trả một lần duy nhất)")
    fun createShare(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String,
        @Valid @RequestBody(required = false) request: CreateCapsuleShareRequest?
    ): ResponseEntity<CapsuleShareCreatedDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(capsuleService.createShareLink(principal.userId, capsuleIdOrCode, request))
    }

    @GetMapping("/{capsuleIdOrCode}/shares")
    @Operation(summary = "Danh sách các liên kết chia sẻ đã tạo của Hộp thời gian (chỉ chủ sở hữu)")
    fun listShares(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String
    ): ResponseEntity<List<CapsuleShareDto>> {
        return ResponseEntity.ok(capsuleService.listShareLinks(principal.userId, capsuleIdOrCode))
    }

    @DeleteMapping("/{capsuleIdOrCode}/shares/{shareId}")
    @Operation(summary = "Thu hồi liên kết chia sẻ Hộp thời gian (chỉ chủ sở hữu)")
    fun revokeShare(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable capsuleIdOrCode: String,
        @PathVariable shareId: UUID
    ): ResponseEntity<Map<String, String>> {
        capsuleService.revokeShareLink(principal.userId, capsuleIdOrCode, shareId)
        return ResponseEntity.ok(mapOf("message" to "Đã thu hồi liên kết chia sẻ"))
    }
}

@RestController
@RequestMapping("/api/v1/public/capsules")
@Tag(name = "Public Shared Capsules", description = "Xem Hộp thời gian đã mở khóa qua liên kết chia sẻ công khai")
class PublicCapsuleController(
    private val capsuleService: CapsuleService
) {

    @GetMapping("/{token}")
    @Operation(summary = "Xem công khai Hộp thời gian đã mở khóa bằng share token")
    fun getPublicCapsule(@PathVariable token: String): ResponseEntity<PublicCapsuleDto> {
        return ResponseEntity.ok(capsuleService.getPublicSharedCapsule(token))
    }

    @GetMapping("/{token}/attachments/{attId}/download")
    @Operation(summary = "Tải tệp đính kèm của Hộp thời gian công khai qua share token")
    fun downloadPublicAttachment(
        @PathVariable token: String,
        @PathVariable attId: UUID
    ): ResponseEntity<Resource> {
        val downloaded = capsuleService.downloadPublicSharedAttachment(token, attId)
        val contentType = runCatching { MediaType.parseMediaType(downloaded.entity.contentType) }
            .getOrDefault(MediaType.APPLICATION_OCTET_STREAM)
        val disposition = ContentDisposition.attachment()
            .filename(downloaded.entity.fileName, StandardCharsets.UTF_8)
            .build()
            .toString()

        return ResponseEntity.ok()
            .contentType(contentType)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
            .header(HttpHeaders.ACCEPT_RANGES, "bytes")
            .body(downloaded.resource)
    }
}
