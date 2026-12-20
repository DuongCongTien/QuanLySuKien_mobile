package com.group29.eventapp.data.remote

import com.google.gson.annotations.SerializedName

data class ApiErrorDto(
    val code: String? = null,
    val message: String? = null
)

data class PagedResponseDto<T>(
    val items: List<T> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val last: Boolean = true
)

// ==================== AUTH ====================

data class LoginRequestDto(val email: String, val password: String)
data class RegisterRequestDto(val fullName: String, val email: String, val password: String, val role: String = "ATTENDEE")
data class RefreshTokenRequestDto(val refreshToken: String)
data class LogoutRequestDto(val refreshToken: String? = null, val fcmToken: String? = null)
data class ForgotPasswordRequestDto(val email: String)
data class ResetPasswordRequestDto(val token: String, val newPassword: String)
data class RegisterDeviceTokenRequestDto(val fcmToken: String, val platform: String = "ANDROID")

data class AuthUserDto(
    val id: String,
    val legacyCode: String? = null,
    val email: String,
    val fullName: String,
    val role: String,
    val avatarUrl: String? = null,
    val company: String? = null,
    val jobTitle: String? = null
)

data class AuthResponseDto(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresInSeconds: Long = 900,
    val user: AuthUserDto
)

data class ForgotPasswordResponseDto(
    val message: String,
    val devResetToken: String? = null
)

data class ProfileDto(
    val id: String,
    val email: String,
    val fullName: String,
    val role: String,
    val avatarUrl: String? = null,
    val company: String? = null,
    val jobTitle: String? = null,
    val bio: String? = null,
    val interests: List<String> = emptyList(),
    val goals: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val isProfileSearchable: Boolean = true,
    val showEmailToConnections: Boolean = false,
    val allowSmartMatch: Boolean = true
)

data class UpdateProfileRequestDto(
    val fullName: String,
    val company: String? = null,
    val jobTitle: String? = null,
    val bio: String? = null,
    val avatarUrl: String? = null
)

data class UpdateInterestsRequestDto(
    val interests: List<String> = emptyList(),
    val goals: List<String> = emptyList(),
    val skills: List<String> = emptyList()
)

data class UpdatePrivacyRequestDto(
    val isProfileSearchable: Boolean = true,
    val showEmailToConnections: Boolean = false,
    val allowSmartMatch: Boolean = true
)

data class OrganizerDashboardDto(
    val totalRegistered: Int = 0,
    val totalCheckedIn: Int = 0,
    val totalPending: Int = 0,
    val totalCancelled: Int = 0,
    val remainingCapacity: Int = 0,
    val totalRevenue: Double = 0.0,
    val attendanceRate: Float = 0f,
    val managedEvents: List<EventSummaryDto> = emptyList()
)

data class LeaderboardEntryDto(
    val rank: Int,
    val userId: String,
    val name: String,
    val subtitle: String,
    val totalPoints: Int
)

// ==================== EVENTS & REGISTRATIONS ====================

data class EventSessionDto(
    val id: String,
    val legacyCode: String? = null,
    val eventId: String,
    val title: String,
    val speaker: String,
    val room: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val isMandatory: Boolean = false
)

data class EventSummaryDto(
    val id: String,
    val legacyCode: String? = null,
    val title: String,
    val description: String = "",
    val category: String,
    val coverUrl: String? = null,
    val location: String,
    val isOnline: Boolean = false,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val capacity: Int,
    val registeredCount: Int = 0,
    val ticketPrice: Double = 0.0,
    val status: String,
    val organizerId: String = "",
    val organizerName: String,
    val isFeatured: Boolean = false,
    val requirements: String = ""
)

data class EventUtilitiesDto(
    val enableMap: Boolean = true,
    val enableQuests: Boolean = true,
    val enableAi: Boolean = true,
    val enableCapsule: Boolean = true,
    val enableJourney: Boolean = true,
    val enableSecretMission: Boolean = true,
    val enableWaitlist: Boolean = true
)

data class EventFaqDto(
    val id: String = "",
    val category: String = "Thông tin sự kiện",
    val question: String,
    val answer: String
)

data class SpeakerDto(
    val id: String = "",
    val fullName: String,
    val titleOrg: String? = null,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val role: String = "Diễn giả"
)

data class CreateSpeakerInputDto(
    val fullName: String,
    val titleOrg: String? = null,
    val bio: String? = null,
    val role: String = "Diễn giả"
)

data class CreateSessionInputDto(
    val title: String,
    val speaker: String,
    val room: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val isMandatory: Boolean = false
)

data class CreateFaqInputDto(
    val category: String = "Thông tin sự kiện",
    val question: String,
    val answer: String
)

data class CreateMapMarkerInputDto(
    val title: String,
    val markerType: String = "ROOM",
    val xPercent: Double = 0.5,
    val yPercent: Double = 0.5,
    val currentActivity: String = ""
)

data class EventDetailDto(
    val id: String,
    val legacyCode: String? = null,
    val title: String,
    val description: String = "",
    val category: String,
    val coverUrl: String? = null,
    val location: String,
    val isOnline: Boolean = false,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val capacity: Int,
    val registeredCount: Int = 0,
    val ticketPrice: Double = 0.0,
    val status: String,
    val organizerName: String,
    val speakerNames: List<String> = emptyList(),
    val speakers: List<SpeakerDto> = emptyList(),
    val requirements: String = "",
    val isFeatured: Boolean = false,
    val sessions: List<EventSessionDto> = emptyList(),
    val utilities: EventUtilitiesDto = EventUtilitiesDto(),
    val faqs: List<EventFaqDto> = emptyList()
)

data class CreateEventRequestDto(
    val title: String,
    val description: String? = null,
    val category: String,
    val coverUrl: String? = null,
    val location: String,
    val isOnline: Boolean = false,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val capacity: Int,
    val ticketPrice: Double = 0.0,
    val status: String = "DRAFT",
    val isFeatured: Boolean = false,
    val requirements: String? = null,
    val speakers: List<CreateSpeakerInputDto>? = null,
    val sessions: List<CreateSessionInputDto>? = null,
    val utilities: EventUtilitiesDto = EventUtilitiesDto(),
    val faqs: List<CreateFaqInputDto>? = null,
    val mapMarkers: List<CreateMapMarkerInputDto>? = null
)

data class RegisterEventRequestDto(val eventId: String)

data class RegistrationDto(
    val id: String,
    val legacyCode: String? = null,
    val eventId: String,
    val userId: String,
    val userName: String,
    val userEmail: String,
    val status: String,
    val checkInStatus: String,
    val ticketCode: String,
    val qrToken: String = "",
    val registeredAtMillis: Long,
    val checkInAtMillis: Long? = null
)

data class MyEventItemDto(
    val registration: RegistrationDto,
    val event: EventSummaryDto
)

data class MyEventsResponseDto(
    val upcoming: List<MyEventItemDto> = emptyList(),
    val attended: List<MyEventItemDto> = emptyList(),
    val cancelled: List<MyEventItemDto> = emptyList()
)

data class ScanQrRequestDto(val qrToken: String, val eventId: String? = null)

data class ManualCheckInRequestDto(
    val registrationId: String? = null,
    val ticketCode: String? = null,
    val eventId: String? = null,
    val notes: String? = null
)

data class ScanQrResponseDto(
    val scanResult: String,
    val detailCode: String,
    val message: String,
    val attendeeName: String? = null,
    val attendeeEmail: String? = null,
    val ticketCode: String? = null,
    val checkedInAtMillis: Long? = null
)

// ==================== QUEST & SECRET MISSION ====================

data class QuestDto(
    val id: String,
    val legacyCode: String? = null,
    val eventId: String,
    val title: String,
    val description: String,
    val points: Int,
    val maxAttempts: Int,
    val verificationMethod: String,
    val status: String,
    val completionStatus: String
)

data class CreateQuestRequestDto(
    val title: String,
    val description: String,
    val points: Int,
    val maxAttempts: Int = 1,
    val verificationMethod: String,
    val status: String = "ACTIVE"
)

data class SecretMissionDto(
    val id: String,
    val legacyCode: String? = null,
    val eventId: String,
    val title: String,
    val description: String,
    val hints: List<String> = emptyList(),
    val unlockedHintsCount: Int = 0,
    val totalHintsCount: Int = 0,
    val targetAction: String,
    val difficulty: String = "MEDIUM",
    val rewardPoints: Int,
    val badgeName: String,
    val assignmentStatus: String,
    val expiresAtMillis: Long,
    val evidenceSubmitted: String? = null,
    val evidenceFileUrl: String? = null,
    val rejectionReason: String? = null,
    val isClaimed: Boolean = false
)

data class EvidenceUploadResponseDto(
    val fileUrl: String
)

data class SubmitMissionEvidenceRequestDto(
    val evidenceText: String,
    val evidenceFileUrl: String? = null
)

data class ReviewMissionRequestDto(
    val approved: Boolean,
    val rejectionReason: String? = null,
    val userId: String? = null
)

data class OrganizerMissionSubmissionDto(
    val submissionId: String,
    val missionId: String,
    val missionLegacyCode: String? = null,
    val eventId: String,
    val userId: String,
    val userName: String,
    val userEmail: String,
    val missionTitle: String,
    val targetAction: String,
    val rewardPoints: Int,
    val badgeName: String,
    val assignmentStatus: String,
    val evidenceSubmitted: String? = null,
    val evidenceFileUrl: String? = null,
    val rejectionReason: String? = null,
    val isClaimed: Boolean = false
)

// ==================== NETWORKING & ASSISTANT ====================

data class MatchedUserDto(
    val id: String,
    val legacyCode: String? = null,
    val name: String,
    val email: String? = null,
    val title: String = "",
    val company: String = "",
    val bio: String = "",
    val interests: List<String> = emptyList(),
    val goals: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val eventId: String
)

data class NetworkingMatchDto(
    val user: MatchedUserDto,
    val matchScore: Int,
    val matchReason: String,
    val connectionStatus: String,
    val invitationId: String? = null,
    val direction: String = "NONE"
)

data class SendConnectionInvitationRequestDto(val eventId: String? = null, val targetUserId: String)
data class RespondConnectionInvitationRequestDto(val accepted: Boolean, val eventId: String? = null)

// ==================== MEDIA UPLOAD & MULTICHAT MESSAGING ====================

data class MediaUploadResponseDto(
    val url: String,
    val coverUrl: String = "",
    val fileName: String = "",
    val contentType: String = "",
    val fileSizeBytes: Long = 0L,
    val messageType: String = "IMAGE",
    val sha256: String = ""
)

data class ChatMemberDto(
    val userId: String,
    val fullName: String,
    val email: String = "",
    val role: String = "MEMBER",
    val isOnline: Boolean = false
)

data class ChatReactionSummaryDto(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean = false
)

data class SharedContactDto(
    val userId: String,
    val fullName: String,
    val email: String = "",
    val jobTitle: String = ""
)

data class DirectChatMessageDto(
    val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val isMine: Boolean = false,
    val messageType: String = "TEXT", // TEXT | STICKER | IMAGE | VIDEO | VOICE | FILE | CONTACT_CARD | SYSTEM
    val content: String = "",
    val mediaUrl: String? = null,
    val fileName: String? = null,
    val fileSizeBytes: Long? = null,
    val fileSha256: String? = null,
    val durationSeconds: Int? = null,
    val replyToMessageId: String? = null,
    val replyToPreview: String? = null,
    val forwardedFromName: String? = null,
    val ttlSeconds: Int? = null,
    val expiresAtMillis: Long? = null,
    val isExpired: Boolean = false,
    val sharedContact: SharedContactDto? = null,
    val isRecalled: Boolean = false,
    val isPinned: Boolean = false,
    val deliveryStatus: String = "SENT", // SENDING | SENT | DELIVERED | SEEN
    val isSeenByOthers: Boolean = false,
    val reactions: List<ChatReactionSummaryDto> = emptyList(),
    val createdAtMillis: Long = 0L
)

data class ChatRoomSummaryDto(
    val id: String,
    val roomType: String = "DIRECT", // DIRECT | GROUP
    val roomCode: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val avatarUrl: String? = null,
    val otherUserId: String? = null,
    val otherUserEmail: String? = null,
    val isOnline: Boolean = false,
    val isBlockedByMe: Boolean = false,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val nickname: String? = null,
    val memberCount: Int = 2,
    val unreadCount: Int = 0,
    val lastMessagePreview: String = "",
    val lastMessageAtMillis: Long = 0L,
    val pinnedMessage: DirectChatMessageDto? = null,
    val members: List<ChatMemberDto> = emptyList()
)

data class RoomMediaResponseDto(
    val media: List<DirectChatMessageDto> = emptyList(),
    val files: List<DirectChatMessageDto> = emptyList()
)

data class OpenDirectChatRequestDto(val targetUserId: String)
data class CreateGroupChatRequestDto(val name: String, val memberIds: List<String>)
data class InviteGroupMembersRequestDto(val memberIds: List<String>)
data class SendDirectChatMessageRequestDto(
    val messageType: String = "TEXT",
    val content: String = "",
    val mediaUrl: String? = null,
    val fileName: String? = null,
    val fileSizeBytes: Long? = null,
    val fileSha256: String? = null,
    val durationSeconds: Int? = null,
    val replyToMessageId: String? = null,
    val ttlSeconds: Int? = null,
    val sharedUserId: String? = null
)
data class ForwardMessageRequestDto(val targetRoomId: String)
data class UpdateRoomPreferencesRequestDto(
    val isPinned: Boolean? = null,
    val isMuted: Boolean? = null,
    val nickname: String? = null
)
data class ReactMessageRequestDto(val emoji: String)

data class ChatMessageDto(
    val id: String,
    val eventId: String? = null,
    val sender: String,
    val message: String,
    val timestampMillis: Long,
    val isFromAi: Boolean,
    val sourceReference: String? = null,
    val source: String? = null
)

data class AskAssistantRequestDto(val question: String, val eventId: String? = null)

// ==================== JOURNEY & TIME CAPSULE ====================

data class JourneyAlternativeDto(
    val id: String,
    val alternativeSessionId: String? = null,
    val alternativeTitle: String,
    val alternativeLocation: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val reason: String,
    val fitScore: Int,
    val isApplied: Boolean = false
)

data class JourneyStepDto(
    val id: String,
    val legacyCode: String? = null,
    val journeyId: String,
    val eventId: String,
    val title: String,
    val location: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMinutes: Int,
    val isMandatory: Boolean,
    val progress: String,
    val fitScore: Int,
    val recommendationReason: String = "",
    val requiresCheckIn: Boolean = true,
    val isCheckedIn: Boolean = false,
    val prerequisiteStepId: String? = null,
    val skipReason: String? = null,
    val hasConflict: Boolean = false,
    val alternatives: List<JourneyAlternativeDto> = emptyList()
)

data class UserJourneyDto(
    val id: String,
    val legacyCode: String? = null,
    val userId: String,
    val eventId: String,
    val goal: String,
    val topics: List<String> = emptyList(),
    val availableTime: String,
    val priority: String,
    val status: String,
    val steps: List<JourneyStepDto> = emptyList(),
    val progressPercent: Int = 0
)

data class SetupJourneyRequestDto(
    val goal: String,
    val topics: List<String>,
    val availableTime: String,
    val priority: String
)

data class SkipStepRequestDto(val reason: String)
data class ApplyAlternativeRequestDto(val alternativeId: String)
data class ScheduleChangeRequestDto(val changeSummary: String = "Ban tổ chức điều chỉnh lịch trình")

data class CapsuleAttachmentDto(
    val id: String,
    val fileName: String,
    val contentType: String,
    val size: Long,
    val downloadUrl: String,
    val createdAtMillis: Long
)

data class TimeCapsuleDto(
    val id: String,
    val legacyCode: String? = null,
    val eventId: String,
    val creatorId: String,
    val creatorName: String,
    val recipientName: String,
    val title: String,
    val message: String,
    val type: String,
    val status: String,
    val createdAtMillis: Long,
    val unlockAtMillis: Long,
    val openedAtMillis: Long? = null,
    val isPublic: Boolean = false,
    val isLocked: Boolean = true,
    val attachmentCount: Int = 0,
    val attachments: List<CapsuleAttachmentDto> = emptyList()
)

data class CapsuleReplyDto(
    val id: String,
    val capsuleId: String,
    val authorUserId: String,
    val authorName: String,
    val content: String,
    val createdAtMillis: Long
)

data class CreateCapsuleReplyRequestDto(val content: String)
data class CreateCapsuleShareRequestDto(val expiresInHours: Long? = null)
data class CapsuleShareCreatedDto(
    val id: String,
    val capsuleId: String,
    val shareUrl: String,
    val expiresAtMillis: Long? = null,
    val createdAtMillis: Long
)

data class CreateTimeCapsuleRequestDto(
    val eventId: String,
    val type: String,
    val title: String,
    val message: String,
    val recipientName: String? = null,
    val unlockAtMillis: Long,
    val isPublic: Boolean = false
)

// ==================== WAITLIST, NOTIFICATIONS, MAP, MEMORY ====================

data class WaitlistEntryDto(
    val id: String,
    val legacyCode: String? = null,
    val eventId: String,
    val userId: String,
    val userName: String,
    val userEmail: String,
    val queuePosition: Int,
    val joinedAtMillis: Long,
    val status: String
)

data class SeatOfferDto(
    val id: String,
    val legacyCode: String? = null,
    val waitlistEntryId: String,
    val eventId: String,
    val eventTitle: String,
    val userId: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val status: String
)

data class WaitlistStatusResponseDto(
    val entry: WaitlistEntryDto? = null,
    val activeOffer: SeatOfferDto? = null
)

data class JoinWaitlistRequestDto(val eventId: String)
data class RespondOfferRequestDto(val accepted: Boolean)

data class RespondOfferResponseDto(
    val accepted: Boolean,
    val message: String,
    val registration: RegistrationDto? = null
)

data class OrganizerWaitlistResponseDto(
    val confirmedCount: Int = 0,
    val heldCount: Int = 0,
    val waitingCount: Int = 0,
    val entries: List<WaitlistEntryDto> = emptyList()
)

data class NotificationDto(
    val id: String,
    val legacyCode: String? = null,
    val title: String,
    val summary: String,
    val type: String,
    val timestampMillis: Long,
    val isRead: Boolean,
    val targetId: String? = null
)

data class MapMarkerDto(
    val id: String,
    val legacyCode: String? = null,
    val eventId: String,
    val title: String,
    val markerType: String,
    val category: String,
    val xPercent: Float,
    val yPercent: Float,
    val currentActivity: String
)

data class UpsertMapMarkerRequestDto(
    val title: String,
    val markerType: String,
    val xPercent: Double,
    val yPercent: Double,
    val currentActivity: String
)

data class EventMemoryDto(
    val id: String,
    val legacyCode: String? = null,
    val eventId: String,
    val eventTitle: String,
    val checkInTimeMillis: Long,
    val completedQuestsCount: Int,
    val earnedPoints: Int,
    val badgeName: String,
    val certificateTitle: String,
    val connectedUsers: List<String> = emptyList(),
    val isPublic: Boolean = true
)

data class UpdateMemoryVisibilityRequestDto(val isPublic: Boolean)
