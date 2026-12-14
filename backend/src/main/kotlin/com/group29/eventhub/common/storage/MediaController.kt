package com.group29.eventhub.common.storage

import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.core.io.Resource
import org.springframework.http.CacheControl
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class MediaUploadResponse(
    val url: String,
    val coverUrl: String,
    val fileName: String,
    val contentType: String,
    val fileSizeBytes: Long,
    val messageType: String, // IMAGE | VIDEO | VOICE | FILE
    val sha256: String = ""
)

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Media", description = "Tải lên và phục vụ ảnh bìa sự kiện, ảnh/video/thoại/tệp tin nhắn (tối đa 50MB, kèm SHA-256)")
class MediaController(
    private val storageService: StorageService
) {
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
    private val videoExts = setOf("mp4", "mov", "mkv", "webm", "avi", "wmv", "flv")
    private val audioExts = setOf("m4a", "wav", "mp3", "ogg", "3gp", "aac")
    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "zip", "rar", "csv", "json")

    @PostMapping("/events/cover/upload", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức tải ảnh bìa sự kiện từ bộ sưu tập")
    fun uploadEventCover(@RequestPart("file") file: MultipartFile): ResponseEntity<MediaUploadResponse> {
        if (file.isEmpty) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Vui lòng chọn một hình ảnh hợp lệ.")
        }
        if (file.size > 15L * 1024L * 1024L) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Ảnh bìa không được vượt quá 15MB.")
        }
        val original = file.originalFilename?.trim().orEmpty().ifBlank { "cover.jpg" }
        val ext = original.substringAfterLast('.', "jpg").lowercase()
        val contentType = file.contentType?.lowercase().orEmpty()
        if (ext !in imageExts && !contentType.startsWith("image/")) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Chỉ hỗ trợ định dạng ảnh JPG, PNG, WEBP, GIF.")
        }
        val safeExt = if (ext in imageExts) ext else "jpg"
        val sha256 = computeSha256(file)
        val key = storageService.storeWithRandomKey(file, "covers", safeExt)
        val url = "/api/v1/media/$key"
        return ResponseEntity.ok(
            MediaUploadResponse(
                url = url,
                coverUrl = url,
                fileName = original,
                contentType = contentType.ifBlank { "image/jpeg" },
                fileSizeBytes = file.size,
                messageType = "IMAGE",
                sha256 = sha256
            )
        )
    }

    @PostMapping("/chat/media/upload", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Tải ảnh, video, tin nhắn thoại hoặc tệp đính kèm (tối đa 50MB, tính SHA-256)")
    fun uploadChatMedia(@RequestPart("file") file: MultipartFile): ResponseEntity<MediaUploadResponse> {
        if (file.isEmpty) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Tệp đính kèm trống.")
        }
        if (file.size > 50L * 1024L * 1024L) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Tệp đính kèm không được vượt quá 50MB.")
        }
        val original = file.originalFilename?.trim().orEmpty().ifBlank { "attachment.bin" }
        val ext = original.substringAfterLast('.', "").lowercase()
        val contentType = file.contentType?.lowercase().orEmpty()

        val msgType = when {
            ext in imageExts || contentType.startsWith("image/") -> "IMAGE"
            ext in videoExts || contentType.startsWith("video/") -> "VIDEO"
            ext in audioExts || contentType.startsWith("audio/") -> "VOICE"
            else -> "FILE"
        }

        val allAllowed = imageExts + videoExts + audioExts + docExts
        val safeExt = when {
            ext in allAllowed -> ext
            msgType == "IMAGE" -> "jpg"
            msgType == "VIDEO" -> "mp4"
            msgType == "VOICE" -> "m4a"
            else -> "bin"
        }

        val sha256 = computeSha256(file)
        val key = storageService.storeWithRandomKey(file, "chat", safeExt)
        val url = "/api/v1/media/$key"
        return ResponseEntity.ok(
            MediaUploadResponse(
                url = url,
                coverUrl = url,
                fileName = original,
                contentType = contentType.ifBlank {
                    when (msgType) {
                        "IMAGE" -> "image/jpeg"
                        "VIDEO" -> "video/mp4"
                        "VOICE" -> "audio/mp4"
                        else -> "application/octet-stream"
                    }
                },
                fileSizeBytes = file.size,
                messageType = msgType,
                sha256 = sha256
            )
        )
    }

    @GetMapping("/media/{folder}/{filename:.+}")
    @Operation(summary = "Phục vụ tệp ảnh bìa sự kiện và đa phương tiện phòng chat")
    fun serveMedia(
        @PathVariable folder: String,
        @PathVariable filename: String
    ): ResponseEntity<Resource> {
        val cleanFolder = folder.trim().lowercase()
        if (cleanFolder !in setOf("covers", "chat")) {
            throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tệp.")
        }
        if (filename.contains("..") || filename.contains('/') || filename.contains('\\')) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Tên tệp không hợp lệ.")
        }
        val resource = storageService.loadAsResource("$cleanFolder/$filename")
        val ext = filename.substringAfterLast('.', "").lowercase()
        val mediaType = when (ext) {
            "jpg", "jpeg" -> MediaType.IMAGE_JPEG
            "png" -> MediaType.IMAGE_PNG
            "webp" -> MediaType.parseMediaType("image/webp")
            "gif" -> MediaType.IMAGE_GIF
            "bmp" -> MediaType.parseMediaType("image/bmp")
            "mp4" -> MediaType.parseMediaType("video/mp4")
            "mov" -> MediaType.parseMediaType("video/quicktime")
            "webm" -> MediaType.parseMediaType("video/webm")
            "mkv" -> MediaType.parseMediaType("video/x-matroska")
            "m4a", "aac" -> MediaType.parseMediaType("audio/mp4")
            "wav" -> MediaType.parseMediaType("audio/wav")
            "mp3" -> MediaType.parseMediaType("audio/mpeg")
            "ogg" -> MediaType.parseMediaType("audio/ogg")
            "pdf" -> MediaType.APPLICATION_PDF
            else -> MediaType.APPLICATION_OCTET_STREAM
        }
        return ResponseEntity.ok()
            .contentType(mediaType)
            .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic())
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"$filename\"")
            .body(resource)
    }

    private fun computeSha256(file: MultipartFile): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream.use { input ->
            val buf = ByteArray(8192)
            var read = input.read(buf)
            while (read > 0) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
