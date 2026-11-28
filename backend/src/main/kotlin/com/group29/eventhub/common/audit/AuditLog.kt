package com.group29.eventhub.common.audit

import com.fasterxml.jackson.databind.ObjectMapper
import com.group29.eventhub.common.util.UuidV7Generator
import jakarta.persistence.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "audit_logs", schema = "dbo")
class AuditLogEntity(
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "UNIQUEIDENTIFIER")
    var id: UUID = UuidV7Generator.next(),

    @Column(name = "actor_user_id", columnDefinition = "UNIQUEIDENTIFIER")
    var actorUserId: UUID? = null,

    @Column(name = "action", nullable = false, length = 100)
    var action: String,

    @Column(name = "entity_type", nullable = false, length = 100)
    var entityType: String,

    @Column(name = "entity_id", nullable = false, length = 100)
    var entityId: String,

    @Column(name = "metadata_json", columnDefinition = "NVARCHAR(MAX)")
    var metadataJson: String? = null,

    @Column(name = "ip_address", length = 45)
    var ipAddress: String? = null,

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME2(3)")
    var createdAt: Instant = Instant.now()
)

interface AuditLogRepository : JpaRepository<AuditLogEntity, UUID>

@Service
class AuditLogService(
    private val auditLogRepository: AuditLogRepository,
    private val objectMapper: ObjectMapper
) {
    fun record(
        actorUserId: UUID?,
        action: String,
        entityType: String,
        entityId: String,
        metadata: Map<String, Any?>? = null
    ) {
        val json = metadata?.let { runCatching { objectMapper.writeValueAsString(it) }.getOrNull() }
        auditLogRepository.save(
            AuditLogEntity(
                id = UuidV7Generator.next(),
                actorUserId = actorUserId,
                action = action,
                entityType = entityType,
                entityId = entityId,
                metadataJson = json
            )
        )
    }
}
