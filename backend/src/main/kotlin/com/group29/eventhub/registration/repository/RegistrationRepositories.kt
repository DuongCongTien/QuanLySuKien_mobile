package com.group29.eventhub.registration.repository

import com.group29.eventhub.registration.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface RegistrationRepository : JpaRepository<RegistrationEntity, UUID> {

    fun findByIdAndDeletedAtIsNull(id: UUID): RegistrationEntity?

    fun findByTicketCodeAndDeletedAtIsNull(ticketCode: String): RegistrationEntity?

    fun findByQrTokenAndDeletedAtIsNull(qrToken: String): RegistrationEntity?

    @Query(
        """
        SELECT r FROM RegistrationEntity r
        WHERE r.userId = :userId AND r.eventId = :eventId
          AND r.status <> 'CANCELLED' AND r.deletedAt IS NULL
        """
    )
    fun findActiveByUserIdAndEventId(@Param("userId") userId: UUID, @Param("eventId") eventId: UUID): RegistrationEntity?

    fun findAllByUserIdAndDeletedAtIsNullOrderByRegisteredAtDesc(userId: UUID): List<RegistrationEntity>

    fun findAllByEventIdAndDeletedAtIsNullOrderByRegisteredAtDesc(eventId: UUID): List<RegistrationEntity>
}

interface CheckInRepository : JpaRepository<CheckInEntity, UUID> {
    fun findByRegistrationId(registrationId: UUID): CheckInEntity?
    fun findAllByEventId(eventId: UUID): List<CheckInEntity>
    fun countByEventId(eventId: UUID): Long
}

interface ScanLogRepository : JpaRepository<ScanLogEntity, UUID> {
    fun findAllByEventIdOrderByScannedAtDesc(eventId: UUID): List<ScanLogEntity>
}
