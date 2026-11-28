package com.group29.eventhub.common.storage

import com.group29.eventhub.common.util.UuidV7Generator
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption

@ConfigurationProperties(prefix = "app.storage")
data class StorageProperties(
    val localDir: String = "./uploads"
)

/**
 * Interface lưu trữ tệp tin (ảnh bìa sự kiện, avatar, bằng chứng nhiệm vụ, đính kèm capsule).
 * Mặc định cài đặt LocalStorageService; có thể thay thế bằng S3StorageService không cần sửa nghiệp vụ.
 */
interface StorageService {
    fun store(file: MultipartFile, folder: String): String
    fun storeBytes(bytes: ByteArray, originalFileName: String, folder: String): String
    fun delete(fileUrl: String)
}

@Service
class LocalStorageService(
    private val properties: StorageProperties
) : StorageService {

    private val rootLocation: Path = Paths.get(properties.localDir).toAbsolutePath().normalize()

    init {
        Files.createDirectories(rootLocation)
    }

    override fun store(file: MultipartFile, folder: String): String {
        val ext = file.originalFilename?.substringAfterLast('.', "bin")?.take(10) ?: "bin"
        val cleanFolder = folder.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val targetDir = rootLocation.resolve(cleanFolder).normalize()
        Files.createDirectories(targetDir)

        val fileName = "${UuidV7Generator.next()}.$ext"
        val destination = targetDir.resolve(fileName).normalize()
        require(destination.startsWith(rootLocation)) { "Invalid storage path" }

        file.inputStream.use { input ->
            Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING)
        }
        return "/uploads/$cleanFolder/$fileName"
    }

    override fun storeBytes(bytes: ByteArray, originalFileName: String, folder: String): String {
        val ext = originalFileName.substringAfterLast('.', "bin").take(10)
        val cleanFolder = folder.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val targetDir = rootLocation.resolve(cleanFolder).normalize()
        Files.createDirectories(targetDir)

        val fileName = "${UuidV7Generator.next()}.$ext"
        val destination = targetDir.resolve(fileName).normalize()
        require(destination.startsWith(rootLocation)) { "Invalid storage path" }

        Files.write(destination, bytes)
        return "/uploads/$cleanFolder/$fileName"
    }

    override fun delete(fileUrl: String) {
        if (!fileUrl.startsWith("/uploads/")) return
        val relative = fileUrl.removePrefix("/uploads/")
        val target = rootLocation.resolve(relative).normalize()
        if (target.startsWith(rootLocation)) {
            Files.deleteIfExists(target)
        }
    }
}
