package com.group29.eventhub.notification.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.common.dto.PagedResponse
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.notification.dto.NotificationDto
import com.group29.eventhub.notification.entity.NotificationEntity
import com.group29.eventhub.notification.repository.NotificationRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

@Service
class NotificationService(
    private val notificationRepository: NotificationRepository,
    private val objectMapper: ObjectMapper
) {
    private val emitters = ConcurrentHashMap<UUID, CopyOnWriteArrayList<SseEmitter>>()

    @Transactional(readOnly = true)
    fun getNotifications(
        userId: UUID,
        type: String?,
        unreadOnly: Boolean?,
        page: Int,
        size: Int
    ): PagedResponse<NotificationDto> {
        val cleanType = type?.takeIf { it.isNotBlank() }?.uppercase()
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 50))
        val pageData = notificationRepository.findUserNotifications(userId, cleanType, unreadOnly, pageable)
        return PagedResponse.from(pageData.map { toDto(it) })
    }

    @Transactional
    fun markAsRead(userId: UUID, idOrCode: String): NotificationDto {
        val uuid = runCatching { UUID.fromString(idOrCode) }.getOrNull()
        val entity = (if (uuid != null) {
            notificationRepository.findByIdAndDeletedAtIsNull(uuid)
        } else {
            notificationRepository.findByLegacyCodeAndDeletedAtIsNull(idOrCode)
        }) ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy thông báo.")

        if (entity.userId != userId) {
            throw BusinessException(ErrorCode.PERMISSION_DENIED)
        }

        entity.isRead = true
        return toDto(notificationRepository.save(entity))
    }

    @Transactional
    fun markAllAsRead(userId: UUID): Int {
        return notificationRepository.markAllReadByUserId(userId)
    }

    @Transactional(readOnly = true)
    fun unreadCount(userId: UUID): Long {
        return notificationRepository.countByUserIdAndIsReadFalseAndDeletedAtIsNull(userId)
    }

    @Transactional
    fun createAndPush(
        userId: UUID,
        type: String,
        title: String,
        summary: String,
        targetId: String? = null,
        payload: Map<String, Any?>? = null
    ): NotificationDto {
        val payloadJson = payload?.let { objectMapper.writeValueAsString(it) }
        val saved = notificationRepository.save(
            NotificationEntity(
                id = UuidV7Generator.next(),
                userId = userId,
                type = type,
                title = title,
                summary = summary,
                targetId = targetId,
                payloadJson = payloadJson,
                isRead = false,
                createdAt = Instant.now()
            )
        )
        val dto = toDto(saved)
        pushToSse(userId, type, dto)
        return dto
    }

    fun subscribe(userId: UUID): SseEmitter {
        val emitter = SseEmitter(30 * 60 * 1000L) // 30 minutes
        val list = emitters.computeIfAbsent(userId) { CopyOnWriteArrayList() }
        list.add(emitter)

        val cleanup = { list.remove(emitter); Unit }
        emitter.onCompletion(cleanup)
        emitter.onTimeout(cleanup)
        emitter.onError { cleanup() }

        runCatching {
            emitter.send(SseEmitter.event().name("CONNECTED").data(mapOf("userId" to userId.toString())))
        }.onFailure { cleanup() }

        return emitter
    }

    fun pushToSse(userId: UUID, eventName: String, data: Any) {
        val list = emitters[userId] ?: return
        val dead = mutableListOf<SseEmitter>()
        list.forEach { emitter ->
            runCatching {
                emitter.send(SseEmitter.event().name(eventName).data(data))
            }.onFailure {
                dead.add(emitter)
            }
        }
        if (dead.isNotEmpty()) {
            list.removeAll(dead)
        }
    }

    private fun toDto(entity: NotificationEntity) = NotificationDto(
        id = entity.id,
        legacyCode = entity.legacyCode,
        type = entity.type,
        title = entity.title,
        summary = entity.summary,
        targetId = entity.targetId,
        payloadJson = entity.payloadJson,
        isRead = entity.isRead,
        timestampMillis = entity.createdAt.toEpochMilli()
    )
}
