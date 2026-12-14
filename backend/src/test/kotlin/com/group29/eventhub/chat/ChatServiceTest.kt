package com.group29.eventhub.chat

import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.chat.dto.CreateGroupChatRequest
import com.group29.eventhub.chat.dto.SendChatMessageRequest
import com.group29.eventhub.chat.entity.*
import com.group29.eventhub.chat.repository.*
import com.group29.eventhub.chat.service.ChatService
import com.group29.eventhub.common.exception.BusinessException
import com.group29.eventhub.common.exception.ErrorCode
import com.group29.eventhub.networking.repository.ConnectionInvitationRepository
import com.group29.eventhub.notification.service.NotificationService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.util.Optional
import java.util.UUID

class ChatServiceTest {

    private val roomRepository: ChatRoomRepository = mock()
    private val memberRepository: ChatRoomMemberRepository = mock()
    private val messageRepository: ChatMessageRepository = mock()
    private val reactionRepository: ChatMessageReactionRepository = mock()
    private val blockRepository: UserBlockRepository = mock()
    private val invitationRepository: ConnectionInvitationRepository = mock()
    private val userRepository: UserRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val notificationService: NotificationService = mock()

    private lateinit var chatService: ChatService

    @BeforeEach
    fun setup() {
        chatService = ChatService(
            roomRepository, memberRepository, messageRepository, reactionRepository,
            blockRepository, invitationRepository, userRepository, userProfileRepository, notificationService
        )
    }

    @Test
    fun `openDirectChat requires accepted connection`() {
        val u1 = UUID.randomUUID()
        val u2 = UUID.randomUUID()
        whenever(userRepository.findById(u2)).thenReturn(Optional.of(UserEntity(id = u2, email = "b@gmail.com", passwordHash = "h")))
        whenever(invitationRepository.areUsersConnected(u1, u2)).thenReturn(false)

        val ex = assertThrows(BusinessException::class.java) {
            chatService.openDirectChat(u1, u2.toString())
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.errorCode)
    }

    @Test
    fun `createGroupChat rejects non-connected members`() {
        val creator = UUID.randomUUID()
        val stranger = UUID.randomUUID()
        whenever(userRepository.findById(stranger)).thenReturn(Optional.of(UserEntity(id = stranger, email = "s@gmail.com", passwordHash = "h")))
        whenever(invitationRepository.areUsersConnected(creator, stranger)).thenReturn(false)

        val ex = assertThrows(BusinessException::class.java) {
            chatService.createGroupChat(creator, CreateGroupChatRequest("Nhóm AI", listOf(stranger.toString())))
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.errorCode)
    }

    @Test
    fun `sendMessage and recallMessage enforce sender ownership`() {
        val u1 = UUID.randomUUID()
        val u2 = UUID.randomUUID()
        val roomId = UUID.randomUUID()
        val room = ChatRoomEntity(id = roomId, roomType = "DIRECT", createdBy = u1)
        val m1 = ChatRoomMemberEntity(ChatRoomMemberId(roomId, u1), role = "OWNER")
        val m2 = ChatRoomMemberEntity(ChatRoomMemberId(roomId, u2), role = "MEMBER")

        whenever(roomRepository.findById(roomId)).thenReturn(Optional.of(room))
        whenever(memberRepository.existsByIdRoomIdAndIdUserId(roomId, u1)).thenReturn(true)
        whenever(memberRepository.existsByIdRoomIdAndIdUserId(roomId, u2)).thenReturn(true)
        whenever(memberRepository.findAllByIdRoomIdOrderByJoinedAtAsc(roomId)).thenReturn(listOf(m1, m2))
        whenever(blockRepository.existsByIdBlockerIdAndIdBlockedId(any(), any())).thenReturn(false)
        whenever(messageRepository.save(any<ChatMessageEntity>())).thenAnswer { it.arguments[0] as ChatMessageEntity }
        whenever(roomRepository.save(any<ChatRoomEntity>())).thenAnswer { it.arguments[0] as ChatRoomEntity }
        whenever(userProfileRepository.findById(u1)).thenReturn(Optional.of(UserProfileEntity(userId = u1, fullName = "Tiến")))
        whenever(userProfileRepository.findAllById(any())).thenReturn(listOf(UserProfileEntity(userId = u1, fullName = "Tiến")))

        val sent = chatService.sendMessage(u1, roomId, SendChatMessageRequest(messageType = "TEXT", content = "Xin chào!"))
        assertEquals("Xin chào!", sent.content)
        assertTrue(sent.isMine)

        val entity = ChatMessageEntity(id = sent.id, roomId = roomId, senderId = u1, content = "Xin chào!")
        whenever(messageRepository.findById(sent.id)).thenReturn(Optional.of(entity))

        // u2 cannot recall u1's message
        val ex = assertThrows(BusinessException::class.java) {
            chatService.recallMessage(u2, sent.id)
        }
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.errorCode)

        // u1 can recall own message
        val recalled = chatService.recallMessage(u1, sent.id)
        assertTrue(recalled.isRecalled)
        assertEquals("Tin nhắn đã được thu hồi", recalled.content)
    }

    @Test
    fun `sendMessage with TTL sets expiresAt and respects muted members`() {
        val u1 = UUID.randomUUID()
        val u2 = UUID.randomUUID()
        val roomId = UUID.randomUUID()
        val room = ChatRoomEntity(id = roomId, roomType = "DIRECT", createdBy = u1)
        val m1 = ChatRoomMemberEntity(ChatRoomMemberId(roomId, u1), role = "OWNER")
        val m2 = ChatRoomMemberEntity(ChatRoomMemberId(roomId, u2), role = "MEMBER", isMuted = true)

        whenever(roomRepository.findById(roomId)).thenReturn(Optional.of(room))
        whenever(memberRepository.existsByIdRoomIdAndIdUserId(roomId, u1)).thenReturn(true)
        whenever(memberRepository.findAllByIdRoomIdOrderByJoinedAtAsc(roomId)).thenReturn(listOf(m1, m2))
        whenever(blockRepository.existsByIdBlockerIdAndIdBlockedId(any(), any())).thenReturn(false)
        whenever(messageRepository.save(any<ChatMessageEntity>())).thenAnswer { it.arguments[0] as ChatMessageEntity }
        whenever(roomRepository.save(any<ChatRoomEntity>())).thenAnswer { it.arguments[0] as ChatRoomEntity }
        whenever(userProfileRepository.findById(u1)).thenReturn(Optional.of(UserProfileEntity(userId = u1, fullName = "Tiến")))
        whenever(userProfileRepository.findAllById(any())).thenReturn(listOf(UserProfileEntity(userId = u1, fullName = "Tiến")))

        val sent = chatService.sendMessage(
            u1, roomId,
            SendChatMessageRequest(messageType = "TEXT", content = "Tin mật tự hủy", ttlSeconds = 30)
        )
        assertEquals(30, sent.ttlSeconds)
        assertNotNull(sent.expiresAtMillis)
        verifyNoInteractions(notificationService)
    }
}
