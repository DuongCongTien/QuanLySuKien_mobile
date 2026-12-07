package com.group29.eventhub.common.storage

import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.core.io.PathResource
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption

@ConfigurationProperties(prefix = "app.storage")
data class StorageProperties(
    val root: String = "",
    val localDir: String = "./uploads"
) {
    val effectiveRoot: String
        get() = root.takeIf { it.isNotBlank() } ?: localDir.ifBlank { "./uploads" }
}

/**
 * Interface lưu trữ tệp tin (ảnh bìa sự kiện, avatar, bằng chứng nhiệm vụ, đính kèm capsule).
 * Mặc định cài đặt LocalFileStorageService; có thể thay thế bằng S3StorageService không cần sửa nghiệp vụ.
 */
interface StorageService {
    fun store(file: MultipartFile, folder: String): String
    fun storeBytes(bytes: ByteArray, originalFileName: String, folder: String): String
    fun storeWithRandomKey(file: MultipartFile, folder: String, safeExtension: String): String
    fun loadAsResource(storageKey: String): Resource
    fun delete(fileUrl: String)
    fun deleteByKey(storageKey: String)
}

@Service
class LocalFileStorageService(
    private val properties: StorageProperties
) : StorageService {

    private val rootLocation: Path = Paths.get(properties.effectiveRoot).toAbsolutePath().normalize()

    init {
        Files.createDirectories(rootLocation)
    }

    override fun store(file: MultipartFile, folder: String): String {
        val ext = sanitizeExtension(file.originalFilename?.substringAfterLast('.', "bin"))
        val key = storeWithRandomKey(file, folder, ext)
        return "/uploads/$key"
    }

    override fun storeBytes(bytes: ByteArray, originalFileName: String, folder: String): String {
        val ext = sanitizeExtension(originalFileName.substringAfterLast('.', "bin"))
        val cleanFolder = sanitizeFolder(folder)
        val targetDir = rootLocation.resolve(cleanFolder).normalize()
        require(targetDir.startsWith(rootLocation)) { "Invalid storage folder" }
        Files.createDirectories(targetDir)

        val fileName = "${UuidV7Generator.next()}.$ext"
        val destination = targetDir.resolve(fileName).normalize()
        require(destination.startsWith(rootLocation)) { "Invalid storage path" }

        Files.write(destination, bytes)
        return "/uploads/$cleanFolder/$fileName"
    }

    override fun storeWithRandomKey(file: MultipartFile, folder: String, safeExtension: String): String {
        val cleanFolder = sanitizeFolder(folder)
        val cleanExt = sanitizeExtension(safeExtension)
        val targetDir = rootLocation.resolve(cleanFolder).normalize()
        if (!targetDir.startsWith(rootLocation)) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Đường dẫn lưu trữ không hợp lệ.")
        }
        Files.createDirectories(targetDir)

        // Tuyệt đối không dùng tên file người dùng làm đường dẫn trên đĩa
        val randomName = "${UuidV7Generator.next()}.$cleanExt"
        val destination = targetDir.resolve(randomName).normalize()
        if (!destination.startsWith(rootLocation)) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Phát hiện đường dẫn tệp không an toàn.")
        }

        file.inputStream.use { input ->
            Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING)
        }
        return "$cleanFolder/$randomName"
    }

    override fun loadAsResource(storageKey: String): Resource {
        val destination = resolveSafeKey(storageKey)
        if (!Files.exists(destination) || !Files.isRegularFile(destination)) {
            throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tệp đính kèm trên máy chủ.")
        }
        return PathResource(destination)
    }

    override fun delete(fileUrl: String) {
        if (!fileUrl.startsWith("/uploads/")) return
        deleteByKey(fileUrl.removePrefix("/uploads/"))
    }

    override fun deleteByKey(storageKey: String) {
        val cleanKey = storageKey.removePrefix("/uploads/").trim()
        if (cleanKey.isEmpty() || cleanKey.contains("..") || cleanKey.contains('\\')) return
        val target = rootLocation.resolve(cleanKey).normalize()
        if (target.startsWith(rootLocation) && target != rootLocation) {
            Files.deleteIfExists(target)
        }
    }

    private fun resolveSafeKey(storageKey: String): Path {
        val normalizedKey = storageKey.removePrefix("/uploads/").trim()
        if (normalizedKey.isEmpty() || normalizedKey.contains("..") || normalizedKey.contains('\\') || normalizedKey.startsWith("/")) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Khóa lưu trữ tệp không hợp lệ.")
        }
        val target = rootLocation.resolve(normalizedKey).normalize()
        if (!target.startsWith(rootLocation) || target == rootLocation) {
            throw BusinessException(ErrorCode.BAD_REQUEST, "Khóa lưu trữ tệp không hợp lệ.")
        }
        return target
    }

    private fun sanitizeFolder(folder: String): String {
        val cleaned = folder.replace(Regex("[^a-zA-Z0-9_-]"), "")
        return cleaned.ifBlank { "general" }
    }

    private fun sanitizeExtension(ext: String?): String {
        val cleaned = ext.orEmpty().lowercase().replace(Regex("[^a-z0-9]"), "").take(10)
        return cleaned.ifBlank { "bin" }
    }
}
