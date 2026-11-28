package com.group29.eventhub.assistant.controller

import com.group29.eventhub.assistant.dto.*
import com.group29.eventhub.assistant.service.AssistantService
import com.group29.eventhub.common.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/assistant")
@Tag(name = "AI Assistant", description = "Trợ lý hỏi đáp grounded từ FAQ, lịch trình & sơ đồ sự kiện")
class AssistantController(
    private val assistantService: AssistantService
) {

    @GetMapping("/suggestions")
    @Operation(summary = "Danh sách gợi ý câu hỏi nhanh theo sự kiện hoặc toàn hệ thống")
    fun getQuickSuggestions(
        @RequestParam(required = false) eventId: String?
    ): ResponseEntity<List<FaqSuggestionDto>> {
        return ResponseEntity.ok(assistantService.getQuickSuggestions(eventId))
    }

    @GetMapping("/messages")
    @Operation(summary = "Lịch sử hội thoại với Trợ lý AI của người dùng")
    fun getMessages(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(required = false) eventId: String?
    ): ResponseEntity<List<ChatMessageDto>> {
        return ResponseEntity.ok(assistantService.getChatHistory(principal.userId, eventId))
    }

    @PostMapping("/ask")
    @Operation(summary = "Gửi câu hỏi cho Trợ lý AI (trả lời có trích dẫn nguồn dữ liệu thực)")
    fun askAssistant(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: AskAssistantRequest
    ): ResponseEntity<ChatMessageDto> {
        return ResponseEntity.ok(assistantService.askAssistant(principal.userId, request))
    }
}
