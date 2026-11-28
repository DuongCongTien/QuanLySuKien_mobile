package com.group29.eventhub.notification.dto

import java.util.UUID

data class NotificationDto(
    val id: UUID,
    val legacyCode: String?,
    val type: String,
    val title: String,
    val summary: String,
    val targetId: String?,
    val payloadJson: String?,
    val isRead: Boolean,
    val timestampMillis: Long
)
