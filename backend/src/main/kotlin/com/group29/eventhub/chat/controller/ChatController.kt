package com.group29.eventhub.chat.controller

import com.group29.eventhub.chat.dto.*
import com.group29.eventhub.chat.service.ChatService
import com.group29.eventhub.common.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1/chat")
@Tag(name = "Messaging & Group Chat", description = "Nhắn tin 1-1 & Nhóm chat chuẩn MultiChat (text, 32 sticker, ảnh/video/thoại/file 50MB + SHA-256, TTL tự hủy, chuyển tiếp, danh thiếp, ghim/tắt chuông/biệt danh, chặn)")
class ChatController(
    private val chatService: ChatService
) {

    @GetMapping("/rooms")
    @Operation(summary = "Danh sách tất cả cuộc trò chuyện 1-1 và nhóm chat (ưu tiên hội thoại ghim)")
    fun listRooms(@AuthenticationPrincipal principal: UserPrincipal): ResponseEntity<List<ChatRoomSummaryDto>> {
        return ResponseEntity.ok(chatService.listRooms(principal.userId))
    }

    @PostMapping("/direct")
    @Operation(summary = "Mở hoặc tạo phòng chat 1-1 với người đã kết nối")
    fun openDirectChat(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: OpenDirectChatRequest
    ): ResponseEntity<ChatRoomSummaryDto> {
        return ResponseEntity.ok(chatService.openDirectChat(principal.userId, request.targetUserId))
    }

    @PostMapping("/groups")
    @Operation(summary = "Tạo nhóm chat mới (kèm mã hex #xxxxxx) từ danh sách người đã kết nối")
    fun createGroupChat(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: CreateGroupChatRequest
    ): ResponseEntity<ChatRoomSummaryDto> {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.createGroupChat(principal.userId, request))
    }

    @GetMapping("/rooms/{roomId}")
    @Operation(summary = "Chi tiết phòng chat, thành viên và tin nhắn ghim")
    fun getRoomDetail(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID
    ): ResponseEntity<ChatRoomSummaryDto> {
        return ResponseEntity.ok(chatService.getRoomDetail(principal.userId, roomId))
    }

    @GetMapping("/rooms/{roomId}/media")
    @Operation(summary = "Danh sách ảnh/video (lưới 2 cột) và tệp tin trong hội thoại")
    fun getRoomMedia(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID
    ): ResponseEntity<RoomMediaResponseDto> {
        return ResponseEntity.ok(chatService.getRoomMedia(principal.userId, roomId))
    }

    @PatchMapping("/rooms/{roomId}/preferences")
    @Operation(summary = "Cập nhật ghim hội thoại, tắt chuông (Mute) và biệt danh (Nickname)")
    fun updatePreferences(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID,
        @RequestBody request: UpdateRoomPreferencesRequest
    ): ResponseEntity<ChatRoomSummaryDto> {
        return ResponseEntity.ok(chatService.updateRoomPreferences(principal.userId, roomId, request))
    }

    @PostMapping("/rooms/{roomId}/clear")
    @Operation(summary = "Xóa lịch sử trò chuyện cục bộ của người dùng hiện tại")
    fun clearHistory(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID
    ): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(chatService.clearChatHistory(principal.userId, roomId))
    }

    @PostMapping("/rooms/{roomId}/members")
    @Operation(summary = "Mời thêm người đã kết nối vào nhóm chat")
    fun inviteMembers(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID,
        @Valid @RequestBody request: InviteGroupMembersRequest
    ): ResponseEntity<ChatRoomSummaryDto> {
        return ResponseEntity.ok(chatService.inviteMembers(principal.userId, roomId, request))
    }

    @PostMapping("/rooms/{roomId}/leave")
    @Operation(summary = "Rời khỏi nhóm chat")
    fun leaveGroup(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID
    ): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(chatService.leaveGroup(principal.userId, roomId))
    }

    @GetMapping("/rooms/{roomId}/messages")
    @Operation(summary = "Danh sách tin nhắn (hỗ trợ tìm kiếm không dấu tiếng Việt)")
    fun getMessages(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID,
        @RequestParam(required = false) query: String?
    ): ResponseEntity<List<ChatMessageDto>> {
        return ResponseEntity.ok(chatService.getMessages(principal.userId, roomId, query))
    }

    @PostMapping("/rooms/{roomId}/messages")
    @Operation(summary = "Gửi tin nhắn (TEXT, STICKER, IMAGE, VIDEO, VOICE, FILE, CONTACT_CARD) hỗ trợ Reply & TTL tự hủy")
    fun sendMessage(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID,
        @Valid @RequestBody request: SendChatMessageRequest
    ): ResponseEntity<ChatMessageDto> {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.sendMessage(principal.userId, roomId, request))
    }

    @PostMapping("/messages/{messageId}/forward")
    @Operation(summary = "Chuyển tiếp tin nhắn sang hội thoại khác")
    fun forwardMessage(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable messageId: UUID,
        @RequestBody request: ForwardMessageRequest
    ): ResponseEntity<ChatMessageDto> {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(chatService.forwardMessage(principal.userId, messageId, request.targetRoomId))
    }

    @PostMapping("/rooms/{roomId}/read")
    @Operation(summary = "Đánh dấu đã xem tất cả tin nhắn trong phòng")
    fun markRead(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable roomId: UUID
    ): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(chatService.markRoomRead(principal.userId, roomId))
    }

    @PostMapping("/messages/{messageId}/react")
    @Operation(summary = "Thả hoặc gỡ 8 biểu cảm (👍 ❤️ 😂 😮 😭 😡 🎉 🔥) trên tin nhắn")
    fun reactMessage(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable messageId: UUID,
        @Valid @RequestBody request: ReactMessageRequest
    ): ResponseEntity<ChatMessageDto> {
        return ResponseEntity.ok(chatService.reactMessage(principal.userId, messageId, request.emoji))
    }

    @PostMapping("/messages/{messageId}/recall")
    @Operation(summary = "Thu hồi tin nhắn do mình gửi")
    fun recallMessage(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable messageId: UUID
    ): ResponseEntity<ChatMessageDto> {
        return ResponseEntity.ok(chatService.recallMessage(principal.userId, messageId))
    }

    @PostMapping("/messages/{messageId}/pin")
    @Operation(summary = "Ghim hoặc bỏ ghim tin nhắn trong phòng chat")
    fun togglePin(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable messageId: UUID
    ): ResponseEntity<ChatMessageDto> {
        return ResponseEntity.ok(chatService.togglePinMessage(principal.userId, messageId))
    }

    @PostMapping("/block/{targetUserId}")
    @Operation(summary = "Chặn nhắn tin từ một người dùng")
    fun blockUser(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable targetUserId: String
    ): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(chatService.blockUser(principal.userId, targetUserId))
    }

    @DeleteMapping("/block/{targetUserId}")
    @Operation(summary = "Bỏ chặn người dùng")
    fun unblockUser(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable targetUserId: String
    ): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(chatService.unblockUser(principal.userId, targetUserId))
    }
}
