package com.group29.eventhub.mission.repository

import com.group29.eventhub.mission.entity.*
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface SecretMissionRepository : JpaRepository<SecretMissionEntity, UUID> {
    fun findAllByEventIdAndDeletedAtIsNullAndIsActiveTrueOrderByCreatedAtAsc(eventId: UUID): List<SecretMissionEntity>
    fun findAllByEventIdAndDeletedAtIsNullOrderByCreatedAtAsc(eventId: UUID): List<SecretMissionEntity>
    fun findByIdAndDeletedAtIsNull(id: UUID): SecretMissionEntity?
    fun findByLegacyCodeAndDeletedAtIsNull(legacyCode: String): SecretMissionEntity?
}

interface SecretMissionHintRepository : JpaRepository<SecretMissionHintEntity, UUID> {
    fun findAllByMissionIdInOrderByHintLevelAsc(missionIds: List<UUID>): List<SecretMissionHintEntity>
    fun findAllByMissionIdOrderByHintLevelAsc(missionId: UUID): List<SecretMissionHintEntity>
}

interface MissionSubmissionRepository : JpaRepository<MissionSubmissionEntity, UUID> {
    fun findByIdAndDeletedAtIsNull(id: UUID): MissionSubmissionEntity?
    fun findByMissionIdAndUserIdAndDeletedAtIsNull(missionId: UUID, userId: UUID): MissionSubmissionEntity?
    fun findAllByUserIdAndMissionIdInAndDeletedAtIsNull(userId: UUID, missionIds: List<UUID>): List<MissionSubmissionEntity>
    fun findAllByMissionIdInAndDeletedAtIsNullOrderByUpdatedAtDesc(missionIds: List<UUID>): List<MissionSubmissionEntity>
    fun findAllByMissionIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(missionId: UUID, status: String): List<MissionSubmissionEntity>
}
