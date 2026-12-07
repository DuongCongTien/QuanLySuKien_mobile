package com.group29.eventhub.notification.push

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.MessagingErrorCode
import com.google.firebase.messaging.MulticastMessage
import com.google.firebase.messaging.Notification
import com.group29.eventhub.auth.repository.DeviceTokenRepository
import org.slf4j.LoggerFactory
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Paths
import java.util.Base64
import java.util.UUID

@ConfigurationProperties(prefix = "app.firebase")
data class FirebaseProperties(
    val credentialsPath: String = "",
    val credentialsJson: String = ""
)

data class PushMessageCommand(
    val userId: UUID,
    val notificationId: UUID,
    val type: String,
    val title: String,
    val body: String,
    val targetId: String? = null,
    val eventId: String? = null,
    val deepLink: String,
    val extraData: Map<String, String> = emptyMap()
)

interface PushSender {
    fun sendToUser(command: PushMessageCommand)
}

class NoopPushSender : PushSender {
    private val log = LoggerFactory.getLogger(NoopPushSender::class.java)

    override fun sendToUser(command: PushMessageCommand) {
        log.debug(
            "[NoopPushSender] Bỏ qua gửi FCM push cho userId={}, notificationId={}, type={}",
            command.userId,
            command.notificationId,
            command.type
        )
    }
}

open class FcmPushSender(
    private val firebaseMessaging: FirebaseMessaging,
    private val deviceTokenRepository: DeviceTokenRepository
) : PushSender {

    private val log = LoggerFactory.getLogger(FcmPushSender::class.java)

    companion object {
        const val MAX_MULTICAST_BATCH_SIZE = 500
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    override fun sendToUser(command: PushMessageCommand) {
        val tokens = deviceTokenRepository.findAllByUserIdAndIsActiveTrue(command.userId)
            .map { it.fcmToken.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        if (tokens.isEmpty()) return

        val dataMap = buildMap {
            putAll(command.extraData)
            put("type", command.type)
            put("notificationId", command.notificationId.toString())
            put("deepLink", command.deepLink)
            command.targetId?.let { put("targetId", it) }
            command.eventId?.let { put("eventId", it) }
        }

        val invalidTokens = mutableSetOf<String>()

        tokens.chunked(MAX_MULTICAST_BATCH_SIZE).forEach { batch ->
            val retryCandidates = sendBatch(batch, command.title, command.body, dataMap, invalidTokens)
            if (retryCandidates.isNotEmpty()) {
                try {
                    Thread.sleep(200L)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                sendBatch(retryCandidates, command.title, command.body, dataMap, invalidTokens)
            }
        }

        if (invalidTokens.isNotEmpty()) {
            runCatching {
                val removed = deviceTokenRepository.deleteByFcmTokenIn(invalidTokens)
                log.info("Đã dọn {} FCM token không còn hợp lệ khỏi device_tokens.", removed)
            }.onFailure { ex ->
                log.warn("Không thể xóa FCM token hỏng: {}", ex.message)
            }
        }
    }

    private fun sendBatch(
        batch: List<String>,
        title: String,
        body: String,
        dataMap: Map<String, String>,
        invalidTokens: MutableSet<String>
    ): List<String> {
        val transientFailedTokens = mutableListOf<String>()
        try {
            val message = MulticastMessage.builder()
                .setNotification(
                    Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build()
                )
                .putAllData(dataMap)
                .addAllTokens(batch)
                .build()

            val batchResponse = firebaseMessaging.sendEachForMulticast(message)
            batchResponse.responses.forEachIndexed { idx, resp ->
                if (!resp.isSuccessful) {
                    val token = batch[idx]
                    val code = resp.exception?.messagingErrorCode
                    when (code) {
                        MessagingErrorCode.UNREGISTERED,
                        MessagingErrorCode.INVALID_ARGUMENT -> invalidTokens.add(token)
                        MessagingErrorCode.UNAVAILABLE,
                        MessagingErrorCode.INTERNAL -> transientFailedTokens.add(token)
                        else -> log.warn(
                            "Gửi FCM thất bại cho 1 thiết bị (code={}): {}",
                            code,
                            resp.exception?.message
                        )
                    }
                }
            }
        } catch (ex: Exception) {
            log.error("Lỗi khi gọi FCM multicast ({} thiết bị): {}", batch.size, ex.message)
        }
        return transientFailedTokens
    }
}

@Component
class AsyncPushDispatcher(
    private val pushSender: PushSender
) {
    private val log = LoggerFactory.getLogger(AsyncPushDispatcher::class.java)

    @Async("appTaskExecutor")
    fun dispatchAsync(command: PushMessageCommand) {
        runCatching {
            pushSender.sendToUser(command)
        }.onFailure { ex ->
            log.error("Lỗi bất đồng bộ khi gửi push notification {}: {}", command.notificationId, ex.message)
        }
    }
}

@Configuration
class FirebaseConfig {

    private val log = LoggerFactory.getLogger(FirebaseConfig::class.java)

    @Bean
    fun pushSender(
        properties: FirebaseProperties,
        deviceTokenRepository: DeviceTokenRepository
    ): PushSender {
        val credentialsBytes = resolveCredentialsBytes(properties)
        if (credentialsBytes == null) {
            log.warn(
                "Firebase chưa được cấu hình (FIREBASE_CREDENTIALS_PATH / FIREBASE_CREDENTIALS_JSON trống) -> sử dụng NoopPushSender an toàn."
            )
            return NoopPushSender()
        }

        return try {
            val credentials = ByteArrayInputStream(credentialsBytes).use { GoogleCredentials.fromStream(it) }
            val appName = "smart-event-hub-fcm"
            val firebaseApp = FirebaseApp.getApps().find { it.name == appName }
                ?: FirebaseApp.initializeApp(
                    FirebaseOptions.builder()
                        .setCredentials(credentials)
                        .build(),
                    appName
                )
            log.info("Đã khởi tạo FirebaseApp ({}) cho FcmPushSender thành công.", appName)
            FcmPushSender(FirebaseMessaging.getInstance(firebaseApp), deviceTokenRepository)
        } catch (ex: Exception) {
            log.warn(
                "Không thể khởi tạo Firebase Admin SDK ({}). Hệ thống chuyển sang NoopPushSender để tiếp tục chạy an toàn.",
                ex.message
            )
            NoopPushSender()
        }
    }

    private fun resolveCredentialsBytes(properties: FirebaseProperties): ByteArray? {
        val jsonInput = properties.credentialsJson.trim()
        if (jsonInput.isNotEmpty()) {
            return if (jsonInput.startsWith("{")) {
                jsonInput.toByteArray(StandardCharsets.UTF_8)
            } else {
                runCatching { Base64.getDecoder().decode(jsonInput) }
                    .getOrElse {
                        log.warn("FIREBASE_CREDENTIALS_JSON không phải chuỗi Base64 hoặc JSON hợp lệ.")
                        null
                    }
            }
        }

        val pathInput = properties.credentialsPath.trim()
        if (pathInput.isNotEmpty()) {
            val path = Paths.get(pathInput)
            if (Files.exists(path) && Files.isRegularFile(path)) {
                return Files.readAllBytes(path)
            }
            log.warn("Không tìm thấy tệp FIREBASE_CREDENTIALS_PATH tại: {}", pathInput)
        }
        return null
    }
}
