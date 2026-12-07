package com.group29.eventhub.mission.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.mission.dto.*
import com.group29.eventhub.mission.service.MissionService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Secret Missions", description = "Nhiệm vụ bí mật, mở khóa gợi ý, gửi bằng chứng, duyệt & nhận thưởng")
class MissionController(
    private val missionService: MissionService
) {

    @GetMapping("/events/{eventIdOrCode}/missions")
    @Operation(summary = "Danh sách Secret Mission của sự kiện kèm tiến độ mở gợi ý và trạng thái cá nhân")
    fun getMissions(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String
    ): ResponseEntity<List<SecretMissionDto>> {
        return ResponseEntity.ok(missionService.getMissionsForEvent(eventIdOrCode, principal.userId))
    }

    @PostMapping("/missions/{missionIdOrCode}/unlock-hint")
    @Operation(summary = "Mở khóa gợi ý tiếp theo của Secret Mission")
    fun unlockHint(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable missionIdOrCode: String
    ): ResponseEntity<SecretMissionDto> {
        return ResponseEntity.ok(missionService.unlockHint(principal.userId, missionIdOrCode))
    }

    @PostMapping(
        value = [
            "/missions/{missionIdOrCode}/evidence-file",
            "/missions/{missionIdOrCode}/evidence/upload"
        ],
        consumes = [MediaType.MULTIPART_FORM_DATA_VALUE]
    )
    @Operation(summary = "Tải lên ảnh/tệp bằng chứng Secret Mission")
    fun uploadEvidenceFile(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable missionIdOrCode: String,
        @RequestParam("file") file: MultipartFile
    ): ResponseEntity<EvidenceUploadResponse> {
        return ResponseEntity.ok(missionService.uploadEvidenceFile(principal.userId, missionIdOrCode, file))
    }

    @PostMapping("/missions/{missionIdOrCode}/submit")
    @Operation(summary = "Gửi bằng chứng hoàn thành Secret Mission chờ Ban tổ chức duyệt")
    fun submitEvidence(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable missionIdOrCode: String,
        @Valid @RequestBody request: SubmitMissionEvidenceRequest
    ): ResponseEntity<SecretMissionDto> {
        return ResponseEntity.ok(missionService.submitEvidence(principal.userId, missionIdOrCode, request))
    }

    @PostMapping("/missions/{missionIdOrCode}/claim")
    @Operation(summary = "Nhận thưởng EXP và huy hiệu Secret Mission (1 lần duy nhất)")
    fun claimReward(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable missionIdOrCode: String
    ): ResponseEntity<SecretMissionDto> {
        return ResponseEntity.ok(missionService.claimReward(principal.userId, missionIdOrCode))
    }

    @GetMapping("/organizer/events/{eventIdOrCode}/missions/submissions")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức xem hàng đợi duyệt bằng chứng Secret Mission")
    fun getSubmissionsForOrganizer(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String,
        @RequestParam(required = false) status: String?
    ): ResponseEntity<List<OrganizerMissionSubmissionDto>> {
        return ResponseEntity.ok(
            missionService.getSubmissionsForOrganizer(principal.userId, eventIdOrCode, status)
        )
    }

    @PostMapping("/organizer/missions/submissions/{submissionId}/review")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức phê duyệt hoặc từ chối bằng chứng theo submissionId")
    fun reviewSubmission(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable submissionId: UUID,
        @RequestBody request: ReviewMissionRequest
    ): ResponseEntity<OrganizerMissionSubmissionDto> {
        return ResponseEntity.ok(missionService.reviewSubmission(principal.userId, submissionId, request))
    }

    @PostMapping("/organizer/missions/{missionIdOrCode}/review")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Ban tổ chức phê duyệt hoặc từ chối bằng chứng theo missionId")
    fun reviewByMissionId(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable missionIdOrCode: String,
        @RequestBody request: ReviewMissionRequest
    ): ResponseEntity<OrganizerMissionSubmissionDto> {
        return ResponseEntity.ok(
            missionService.reviewMissionByMissionId(principal.userId, missionIdOrCode, request)
        )
    }
}
