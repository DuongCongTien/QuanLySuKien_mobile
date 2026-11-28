package com.group29.eventhub.mission.dto

import jakarta.validation.constraints.NotBlank
import java.util.UUID

data class SecretMissionDto(
    val id: UUID,
    val legacyCode: String?,
    val eventId: UUID,
    val title: String,
    val description: String,
    val hints: List<String>,
    val unlockedHintsCount: Int,
    val totalHintsCount: Int,
    val targetAction: String,
    val difficulty: String,
    val rewardPoints: Int,
    val badgeName: String,
    val badgeIcon: String,
    val assignmentStatus: String,
    val expiresAtMillis: Long,
    val evidenceSubmitted: String?,
    val evidenceFileUrl: String?,
    val rejectionReason: String?,
    val isClaimed: Boolean
)

data class OrganizerMissionSubmissionDto(
    val submissionId: UUID,
    val missionId: UUID,
    val missionLegacyCode: String?,
    val eventId: UUID,
    val userId: UUID,
    val userName: String,
    val userEmail: String,
    val missionTitle: String,
    val targetAction: String,
    val rewardPoints: Int,
    val badgeName: String,
    val assignmentStatus: String,
    val evidenceSubmitted: String?,
    val evidenceFileUrl: String?,
    val rejectionReason: String?,
    val isClaimed: Boolean,
    val submittedAtMillis: Long,
    val reviewedAtMillis: Long?
)

data class SubmitMissionEvidenceRequest(
    @field:NotBlank val evidenceText: String,
    val evidenceFileUrl: String? = null
)

data class ReviewMissionRequest(
    val approved: Boolean,
    val rejectionReason: String? = null,
    val userId: UUID? = null
)

data class EvidenceUploadResponse(
    val fileUrl: String
)
