package com.group29.eventhub.notification.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.common.dto.PagedResponse
import com.group29.eventhub.common.event.NotificationCreatedEvent
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.common.util.UuidV7Generator
import com.group29.eventhub.notification.dto.NotificationDto
import com.group29.eventhub.notification.entity.NotificationEntity
import com.group29.eventhub.notification.push.AsyncPushDispatcher
import com.group29.eventhub.notification.push.PushMessageCommand
import com.group29.eventhub.notification.repository.NotificationRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

@Service
class NotificationService(
    private val notificationRepository: NotificationRepository,
    private val objectMapper: ObjectMapper,
    private val eventPublisher: ApplicationEventPublisher? = null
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
        val stringData = payload
            ?.mapNotNull { (k, v) -> v?.toString()?.let { k to it } }
            ?.toMap()
            .orEmpty()

        if (eventPublisher != null) {
            eventPublisher.publishEvent(
                NotificationCreatedEvent(
                    userId = userId,
                    notification = dto,
                    dataPayload = stringData
                )
            )
        } else {
            pushToSse(userId, type, dto)
        }
        return dto
    }

    fun subscribe(userId: UUID): SseEmitter {
        val emitter = SseEmitter(30 * 60 * 1000L) // 30 minutes
        val list = emitters.computeIfAbsent(userId) { CopyOnWriteArrayList() }
        list.add(emitter)

        val cleanup = { removeEmitter(userId, emitter) }
        emitter.onCompletion(cleanup)
        emitter.onTimeout {
            runCatching { emitter.complete() }
            cleanup()
        }
        emitter.onError {
            runCatching { emitter.complete() }
            cleanup()
        }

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
                runCatching { emitter.complete() }
                dead.add(emitter)
            }
        }
        if (dead.isNotEmpty()) {
            list.removeAll(dead)
            if (list.isEmpty()) {
                emitters.remove(userId, list)
            }
        }
    }

    /**
     * Heartbeat định kỳ giữ kết nối SSE qua proxy/NAT và chủ động dọn các emitter đã đóng/lỗi.
     */
    @Scheduled(fixedDelayString = "\${app.notification.sse-heartbeat-ms:25000}")
    fun sendSseHeartbeats() {
        if (emitters.isEmpty()) return
        val nowMillis = Instant.now().toEpochMilli()
        emitters.keys.toList().forEach { userId ->
            val list = emitters[userId] ?: return@forEach
            val dead = mutableListOf<SseEmitter>()
            list.forEach { emitter ->
                runCatching {
                    emitter.send(
                        SseEmitter.event()
                            .name("HEARTBEAT")
                            .comment("keep-alive")
                            .data(mapOf("timestampMillis" to nowMillis))
                    )
                }.onFailure {
                    runCatching { emitter.complete() }
                    dead.add(emitter)
                }
            }
            if (dead.isNotEmpty()) {
                list.removeAll(dead)
            }
            if (list.isEmpty()) {
                emitters.remove(userId, list)
            }
        }
    }

    fun activeEmitterCount(userId: UUID): Int = emitters[userId]?.size ?: 0

    private fun removeEmitter(userId: UUID, emitter: SseEmitter) {
        val list = emitters[userId] ?: return
        list.remove(emitter)
        if (list.isEmpty()) {
            emitters.remove(userId, list)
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

@Component
class NotificationAfterCommitListener(
    private val notificationService: NotificationService,
    private val asyncPushDispatcher: AsyncPushDispatcher
) {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onNotificationCreated(event: NotificationCreatedEvent) {
        val dto = event.notification
        notificationService.pushToSse(event.userId, dto.type, dto)

        val deepLink = buildDeepLink(dto.type, dto.targetId)
        val eventId = event.dataPayload["eventId"]
            ?: if (dto.type == "EVENT_UPDATE") dto.targetId else null

        asyncPushDispatcher.dispatchAsync(
            PushMessageCommand(
                userId = event.userId,
                notificationId = dto.id,
                type = dto.type,
                title = dto.title,
                body = dto.summary,
                targetId = dto.targetId,
                eventId = eventId,
                deepLink = deepLink,
                extraData = event.dataPayload
            )
        )
    }

    private fun buildDeepLink(type: String, targetId: String?): String {
        val suffix = targetId?.let { "?targetId=$it" }.orEmpty()
        return when (type.uppercase()) {
            "SEAT_OFFER" -> "eventhub://waitlist/offer$suffix"
            "MISSION" -> "eventhub://missions$suffix"
            "TIME_CAPSULE" -> "eventhub://capsules$suffix"
            "NETWORKING" -> "eventhub://networking$suffix"
            "EVENT_UPDATE" -> "eventhub://events$suffix"
            else -> "eventhub://notifications$suffix"
        }
    }
}
