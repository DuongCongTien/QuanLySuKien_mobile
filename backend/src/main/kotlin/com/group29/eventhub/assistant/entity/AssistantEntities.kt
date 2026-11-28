package com.group29.eventhub.assistant.entity

import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "ai_chat_messages", schema = "dbo")
class AiChatMessageEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "user_id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var userId: UUID,

    @Column(name = "event_id", columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID? = null,

    @Column(name = "sender_label", nullable = false, length = 80)
    var senderLabel: String,

    @Column(name = "message", nullable = false, columnDefinition = "NVARCHAR(MAX)")
    var message: String,

    @Column(name = "is_from_ai", nullable = false)
    var isFromAi: Boolean,

    @Column(name = "source_reference", length = 250)
    var sourceReference: String? = null,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "ai_quick_suggestions", schema = "dbo")
class AiQuickSuggestionEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "legacy_code", length = 64)
    var legacyCode: String? = null,

    @Column(name = "event_id", columnDefinition = "UNIQUEIDENTIFIER")
    var eventId: UUID? = null,

    @Column(name = "category", nullable = false, length = 100)
    var category: String,

    @Column(name = "question_text", nullable = false, length = 300)
    var questionText: String,

    @Column(name = "answer_text", nullable = false, columnDefinition = "NVARCHAR(MAX)")
    var answerText: String,

    @Column(name = "source_reference", nullable = false, length = 250)
    var sourceReference: String,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = 0,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true
)
