package com.group29.eventhub.networking

import com.group29.eventhub.auth.entity.PrivacySettingEntity
import com.group29.eventhub.auth.entity.UserEntity
import com.group29.eventhub.auth.entity.UserProfileEntity
import com.group29.eventhub.auth.repository.PrivacySettingRepository
import com.group29.eventhub.auth.repository.UserInterestRepository
import com.group29.eventhub.auth.repository.UserProfileRepository
import com.group29.eventhub.auth.repository.UserRepository
import com.group29.eventhub.event.entity.EventEntity
import com.group29.eventhub.event.service.EventService
import com.group29.eventhub.networking.dto.ConnectionStatusDto
import com.group29.eventhub.networking.dto.SendConnectionInvitationRequest
import com.group29.eventhub.networking.entity.MatchScoreEntity
import com.group29.eventhub.networking.repository.ConnectionInvitationRepository
import com.group29.eventhub.networking.repository.MatchScoreRepository
import com.group29.eventhub.networking.service.NetworkingService
import com.group29.eventhub.notification.service.NotificationService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional
import java.util.UUID

class NetworkingServiceTest {

    private val matchScoreRepository: MatchScoreRepository = mock()
    private val invitationRepository: ConnectionInvitationRepository = mock()
    private val userRepository: UserRepository = mock()
    private val userProfileRepository: UserProfileRepository = mock()
    private val userInterestRepository: UserInterestRepository = mock()
    private val privacySettingRepository: PrivacySettingRepository = mock()
    private val eventService: EventService = mock()
    private val notificationService: NotificationService = mock()

    private lateinit var networkingService: NetworkingService

    @BeforeEach
    fun setup() {
        networkingService = NetworkingService(
            matchScoreRepository, invitationRepository, userRepository,
            userProfileRepository, userInterestRepository, privacySettingRepository,
            eventService, notificationService
        )
    }

    @Test
    fun `getSuggestedMatches filters hidden privacy users and redacts email before accepted`() {
        val userId = UUID.randomUUID()
        val eventId = UUID.randomUUID()
        val visibleTargetId = UUID.randomUUID()
        val hiddenTargetId = UUID.randomUUID()

        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = UUID.randomUUID(),
            organizerDisplayName = "BTC", title = "Ev", location = "DN",
            startTime = Instant.now(), endTime = Instant.now().plus(2, ChronoUnit.HOURS), capacity = 50
        )

        whenever(eventService.resolveEventEntity("event_2")).thenReturn(event)
        whenever(privacySettingRepository.findById(userId)).thenReturn(Optional.of(PrivacySettingEntity(userId = userId, allowSmartMatch = true)))
        whenever(matchScoreRepository.findAllByEventIdAndUserIdOrderByScorePercentDesc(eventId, userId)).thenReturn(
            listOf(
                MatchScoreEntity(eventId = eventId, userId = userId, targetUserId = visibleTargetId, scorePercent = 95, reason = "AI"),
                MatchScoreEntity(eventId = eventId, userId = userId, targetUserId = hiddenTargetId, scorePercent = 90, reason = "Hidden")
            )
        )
        whenever(userRepository.findAllById(any())).thenReturn(
            listOf(
                UserEntity(id = visibleTargetId, email = "visible@test.vn", passwordHash = "h"),
                UserEntity(id = hiddenTargetId, email = "hidden@test.vn", passwordHash = "h")
            )
        )
        whenever(userProfileRepository.findAllById(any())).thenReturn(
            listOf(UserProfileEntity(userId = visibleTargetId, fullName = "Ngọc"))
        )
        whenever(privacySettingRepository.findAllById(any())).thenReturn(
            listOf(
                PrivacySettingEntity(userId = visibleTargetId, isProfileSearchable = true, showEmailToConnections = false, allowSmartMatch = true),
                PrivacySettingEntity(userId = hiddenTargetId, isProfileSearchable = false, allowSmartMatch = false)
            )
        )
        whenever(userInterestRepository.findAllByUserIdIn(any())).thenReturn(emptyList())
        whenever(invitationRepository.findAllInEventForUser(eventId, userId)).thenReturn(emptyList())

        val matches = networkingService.getSuggestedMatches("event_2", userId)

        assertEquals(1, matches.size)
        assertEquals("Ngọc", matches[0].user.name)
        assertEquals(ConnectionStatusDto.NONE, matches[0].connectionStatus)
        assertNull(matches[0].user.email)
    }

    @Test
    fun `sendInvitation creates pending request and pushes notification`() {
        val senderId = UUID.randomUUID()
        val targetId = UUID.randomUUID()
        val eventId = UUID.randomUUID()

        val event = EventEntity(
            id = eventId, categoryId = UUID.randomUUID(), organizerId = UUID.randomUUID(),
            organizerDisplayName = "BTC", title = "Ev", location = "DN",
            startTime = Instant.now(), endTime = Instant.now().plus(2, ChronoUnit.HOURS), capacity = 50
        )

        whenever(eventService.resolveEventEntity("event_2")).thenReturn(event)
        whenever(userRepository.findById(targetId)).thenReturn(Optional.of(UserEntity(id = targetId, email = "t@test.vn", passwordHash = "h")))
        whenever(privacySettingRepository.findById(targetId)).thenReturn(Optional.of(PrivacySettingEntity(userId = targetId, allowSmartMatch = true)))
        whenever(invitationRepository.findBetweenUsersInEvent(eventId, senderId, targetId)).thenReturn(null)
        whenever(invitationRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(userProfileRepository.findById(senderId)).thenReturn(Optional.of(UserProfileEntity(userId = senderId, fullName = "Văn A")))
        whenever(userProfileRepository.findById(targetId)).thenReturn(Optional.of(UserProfileEntity(userId = targetId, fullName = "Bảo Ngọc")))
        whenever(userInterestRepository.findAllByUserId(targetId)).thenReturn(emptyList())
        whenever(matchScoreRepository.findByEventIdAndUserIdAndTargetUserId(eventId, senderId, targetId)).thenReturn(null)

        val result = networkingService.sendInvitation(
            senderId,
            SendConnectionInvitationRequest(eventId = "event_2", targetUserId = targetId.toString())
        )

        assertEquals(ConnectionStatusDto.PENDING, result.connectionStatus)
        assertEquals("SENT", result.direction)
        verify(notificationService, times(1)).createAndPush(
            eq(targetId), eq("NETWORKING"), any(), any(), anyOrNull(), anyOrNull()
        )
    }
}
