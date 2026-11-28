package com.group29.eventhub.notification.repository

import com.group29.eventhub.notification.entity.NotificationEntity
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface NotificationRepository : JpaRepository<NotificationEntity, UUID> {

    fun findByIdAndDeletedAtIsNull(id: UUID): NotificationEntity?
    fun findByLegacyCodeAndDeletedAtIsNull(legacyCode: String): NotificationEntity?

    @Query(
        """
        SELECT n FROM NotificationEntity n
        WHERE n.userId = :userId
          AND n.deletedAt IS NULL
          AND (:type IS NULL OR n.type = :type)
          AND (:unreadOnly IS NULL OR :unreadOnly = false OR n.isRead = false)
        ORDER BY n.createdAt DESC, n.id ASC
        """
    )
    fun findUserNotifications(
        @Param("userId") userId: UUID,
        @Param("type") type: String?,
        @Param("unreadOnly") unreadOnly: Boolean?,
        pageable: Pageable
    ): Page<NotificationEntity>

    @Modifying
    @Query("UPDATE NotificationEntity n SET n.isRead = true WHERE n.userId = :userId AND n.isRead = false AND n.deletedAt IS NULL")
    fun markAllReadByUserId(@Param("userId") userId: UUID): Int

    fun countByUserIdAndIsReadFalseAndDeletedAtIsNull(userId: UUID): Long
}
