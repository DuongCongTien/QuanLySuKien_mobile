package com.group29.eventhub.quest.controller

import com.group29.eventhub.common.security.UserPrincipal
import com.group29.eventhub.quest.dto.*
import com.group29.eventhub.quest.service.QuestService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/quests")
@Tag(name = "Quests", description = "Danh sách nhiệm vụ, hoàn thành, tiến độ EXP & bảng xếp hạng")
class QuestController(
    private val questService: QuestService
) {

    @GetMapping("/event/{eventIdOrCode}")
    @Operation(summary = "Danh sách quest của sự kiện kèm trạng thái của user")
    fun getQuests(
        @PathVariable eventIdOrCode: String,
        @AuthenticationPrincipal principal: UserPrincipal?
    ): ResponseEntity<List<QuestDto>> {
        return ResponseEntity.ok(questService.getQuestsForEvent(eventIdOrCode, principal?.userId))
    }

    @PostMapping("/{questIdOrCode}/complete")
    @Operation(summary = "Hoàn thành nhiệm vụ và cộng EXP vào sổ cái")
    fun completeQuest(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable questIdOrCode: String
    ): ResponseEntity<QuestDto> {
        return ResponseEntity.ok(questService.completeQuest(principal.userId, questIdOrCode))
    }

    @GetMapping("/event/{eventIdOrCode}/progress")
    @Operation(summary = "Tiến độ hoàn thành và tổng EXP tại sự kiện")
    fun getProgress(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable eventIdOrCode: String
    ): ResponseEntity<QuestProgressDto> {
        return ResponseEntity.ok(questService.getProgress(eventIdOrCode, principal.userId))
    }

    @GetMapping("/event/{eventIdOrCode}/leaderboard")
    @Operation(summary = "Bảng xếp hạng EXP của sự kiện (SQL Server RANK() VIEW)")
    fun getLeaderboard(@PathVariable eventIdOrCode: String): ResponseEntity<List<LeaderboardEntryDto>> {
        return ResponseEntity.ok(questService.getLeaderboard(eventIdOrCode))
    }
}
