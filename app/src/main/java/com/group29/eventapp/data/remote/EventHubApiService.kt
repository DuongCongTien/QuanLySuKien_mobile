package com.group29.eventapp.data.remote

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.*

interface EventHubApiService {

    // ==================== AUTH ====================
    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequestDto): Response<AuthResponseDto>

    @POST("api/v1/auth/register")
    suspend fun register(@Body request: RegisterRequestDto): Response<AuthResponseDto>

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body request: RefreshTokenRequestDto): Response<AuthResponseDto>

    @POST("api/v1/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequestDto): Response<ForgotPasswordResponseDto>

    @POST("api/v1/auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequestDto): Response<Map<String, String>>

    @POST("api/v1/auth/logout")
    suspend fun logout(@Body request: LogoutRequestDto? = null): Response<Map<String, String>>

    // ==================== PROFILE & ORGANIZER DASHBOARD ====================
    @POST("api/v1/profile/device-token")
    suspend fun registerDeviceToken(@Body request: RegisterDeviceTokenRequestDto): Response<Map<String, String>>

    @DELETE("api/v1/profile/device-token")
    suspend fun unregisterDeviceToken(@Query("fcmToken") fcmToken: String? = null): Response<Map<String, String>>
    @GET("api/v1/profile")
    suspend fun getProfile(): Response<ProfileDto>

    @PUT("api/v1/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequestDto): Response<ProfileDto>

    @PUT("api/v1/profile/interests")
    suspend fun updateInterests(@Body request: UpdateInterestsRequestDto): Response<ProfileDto>

    @PUT("api/v1/profile/privacy")
    suspend fun updatePrivacy(@Body request: UpdatePrivacyRequestDto): Response<ProfileDto>

    @GET("api/v1/organizer/dashboard")
    suspend fun getOrganizerDashboard(): Response<OrganizerDashboardDto>

    // ==================== EVENTS ====================
    @GET("api/v1/events")
    suspend fun searchEvents(
        @Query("query") query: String? = null,
        @Query("category") category: String? = null,
        @Query("status") status: String? = null,
        @Query("isOnline") isOnline: Boolean? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50
    ): Response<PagedResponseDto<EventSummaryDto>>

    @GET("api/v1/events/{idOrCode}")
    suspend fun getEventDetail(@Path("idOrCode") idOrCode: String): Response<EventDetailDto>

    @POST("api/v1/events")
    suspend fun createEvent(@Body request: CreateEventRequestDto): Response<EventDetailDto>

    @PUT("api/v1/events/{idOrCode}")
    suspend fun updateEvent(
        @Path("idOrCode") idOrCode: String,
        @Body request: CreateEventRequestDto
    ): Response<EventDetailDto>

    @POST("api/v1/events/{idOrCode}/cancel")
    suspend fun cancelEvent(@Path("idOrCode") idOrCode: String): Response<EventDetailDto>

    @Multipart
    @POST("api/v1/events/cover/upload")
    suspend fun uploadEventCover(@Part file: MultipartBody.Part): Response<MediaUploadResponseDto>

    // ==================== REGISTRATIONS & CHECK-IN ====================
    @GET("api/v1/registrations/my")
    suspend fun getMyEvents(): Response<MyEventsResponseDto>

    @POST("api/v1/registrations")
    suspend fun registerEvent(@Body request: RegisterEventRequestDto): Response<RegistrationDto>

    @POST("api/v1/registrations/{registrationIdOrCode}/cancel")
    suspend fun cancelRegistration(@Path("registrationIdOrCode") registrationIdOrCode: String): Response<RegistrationDto>

    @POST("api/v1/checkin/scan")
    suspend fun scanQrTicket(@Body request: ScanQrRequestDto): Response<ScanQrResponseDto>

    @POST("api/v1/checkin/manual")
    suspend fun manualCheckIn(@Body request: ManualCheckInRequestDto): Response<ScanQrResponseDto>

    @GET("api/v1/organizer/events/{eventIdOrCode}/attendees")
    suspend fun getOrganizerEventAttendees(
        @Path("eventIdOrCode") eventIdOrCode: String,
        @Query("query") query: String? = null,
        @Query("filter") filter: String? = null
    ): Response<List<RegistrationDto>>

    // ==================== QUESTS & SECRET MISSIONS ====================
    @GET("api/v1/quests/event/{eventIdOrCode}")
    suspend fun getQuests(@Path("eventIdOrCode") eventIdOrCode: String): Response<List<QuestDto>>

    @POST("api/v1/quests/{questIdOrCode}/complete")
    suspend fun completeQuest(@Path("questIdOrCode") questIdOrCode: String): Response<QuestDto>

    @GET("api/v1/quests/event/{eventIdOrCode}/leaderboard")
    suspend fun getLeaderboard(@Path("eventIdOrCode") eventIdOrCode: String): Response<List<LeaderboardEntryDto>>

    @POST("api/v1/organizer/events/{eventIdOrCode}/quests")
    suspend fun createQuest(
        @Path("eventIdOrCode") eventIdOrCode: String,
        @Body request: CreateQuestRequestDto
    ): Response<QuestDto>

    @PUT("api/v1/organizer/quests/{questIdOrCode}")
    suspend fun updateQuest(
        @Path("questIdOrCode") questIdOrCode: String,
        @Body request: CreateQuestRequestDto
    ): Response<QuestDto>

    @DELETE("api/v1/organizer/quests/{questIdOrCode}")
    suspend fun deleteQuest(@Path("questIdOrCode") questIdOrCode: String): Response<Map<String, String>>

    @GET("api/v1/events/{eventIdOrCode}/missions")
    suspend fun getSecretMissions(@Path("eventIdOrCode") eventIdOrCode: String): Response<List<SecretMissionDto>>

    @POST("api/v1/missions/{missionIdOrCode}/unlock-hint")
    suspend fun unlockMissionHint(@Path("missionIdOrCode") missionIdOrCode: String): Response<SecretMissionDto>

    @Multipart
    @POST("api/v1/missions/{missionIdOrCode}/evidence/upload")
    suspend fun uploadMissionEvidence(
        @Path("missionIdOrCode") missionIdOrCode: String,
        @Part file: MultipartBody.Part
    ): Response<EvidenceUploadResponseDto>

    @POST("api/v1/missions/{missionIdOrCode}/submit")
    suspend fun submitMissionEvidence(
        @Path("missionIdOrCode") missionIdOrCode: String,
        @Body request: SubmitMissionEvidenceRequestDto
    ): Response<SecretMissionDto>

    @POST("api/v1/missions/{missionIdOrCode}/claim")
    suspend fun claimMissionReward(@Path("missionIdOrCode") missionIdOrCode: String): Response<SecretMissionDto>

    @GET("api/v1/organizer/events/{eventIdOrCode}/missions/submissions")
    suspend fun getOrganizerMissionSubmissions(@Path("eventIdOrCode") eventIdOrCode: String): Response<List<OrganizerMissionSubmissionDto>>

    @POST("api/v1/organizer/missions/{missionIdOrCode}/review")
    suspend fun reviewMission(
        @Path("missionIdOrCode") missionIdOrCode: String,
        @Body request: ReviewMissionRequestDto
    ): Response<OrganizerMissionSubmissionDto>

    // ==================== NETWORKING & MESSAGING (MULTICHAT) ====================
    @GET("api/v1/events/{eventIdOrCode}/networking/matches")
    suspend fun getSuggestedMatches(@Path("eventIdOrCode") eventIdOrCode: String): Response<List<NetworkingMatchDto>>

    @GET("api/v1/networking/discover")
    suspend fun discoverPeople(
        @Query("query") query: String? = null,
        @Query("interest") interest: String? = null,
        @Query("eventId") eventId: String? = null
    ): Response<List<NetworkingMatchDto>>

    @GET("api/v1/networking/connections")
    suspend fun getAcceptedConnections(): Response<List<NetworkingMatchDto>>

    @GET("api/v1/networking/invitations")
    suspend fun getPendingInvitations(): Response<List<NetworkingMatchDto>>

    @POST("api/v1/networking/invitations")
    suspend fun sendInvitation(@Body request: SendConnectionInvitationRequestDto): Response<NetworkingMatchDto>

    @POST("api/v1/networking/users/{targetUserIdOrCode}/respond")
    suspend fun respondToInvitation(
        @Path("targetUserIdOrCode") targetUserIdOrCode: String,
        @Body request: RespondConnectionInvitationRequestDto
    ): Response<NetworkingMatchDto>

    @GET("api/v1/chat/rooms")
    suspend fun getChatRooms(): Response<List<ChatRoomSummaryDto>>

    @POST("api/v1/chat/direct")
    suspend fun openDirectChat(@Body request: OpenDirectChatRequestDto): Response<ChatRoomSummaryDto>

    @POST("api/v1/chat/groups")
    suspend fun createGroupChat(@Body request: CreateGroupChatRequestDto): Response<ChatRoomSummaryDto>

    @GET("api/v1/chat/rooms/{roomId}")
    suspend fun getChatRoomDetail(@Path("roomId") roomId: String): Response<ChatRoomSummaryDto>

    @GET("api/v1/chat/rooms/{roomId}/media")
    suspend fun getChatRoomMedia(@Path("roomId") roomId: String): Response<RoomMediaResponseDto>

    @PATCH("api/v1/chat/rooms/{roomId}/preferences")
    suspend fun updateChatRoomPreferences(
        @Path("roomId") roomId: String,
        @Body request: UpdateRoomPreferencesRequestDto
    ): Response<ChatRoomSummaryDto>

    @POST("api/v1/chat/rooms/{roomId}/clear")
    suspend fun clearChatHistory(@Path("roomId") roomId: String): Response<Map<String, String>>

    @POST("api/v1/chat/rooms/{roomId}/members")
    suspend fun inviteGroupMembers(
        @Path("roomId") roomId: String,
        @Body request: InviteGroupMembersRequestDto
    ): Response<ChatRoomSummaryDto>

    @POST("api/v1/chat/rooms/{roomId}/leave")
    suspend fun leaveChatGroup(@Path("roomId") roomId: String): Response<Map<String, String>>

    @GET("api/v1/chat/rooms/{roomId}/messages")
    suspend fun getChatMessages(
        @Path("roomId") roomId: String,
        @Query("query") query: String? = null
    ): Response<List<DirectChatMessageDto>>

    @POST("api/v1/chat/rooms/{roomId}/messages")
    suspend fun sendChatMessage(
        @Path("roomId") roomId: String,
        @Body request: SendDirectChatMessageRequestDto
    ): Response<DirectChatMessageDto>

    @POST("api/v1/chat/messages/{messageId}/forward")
    suspend fun forwardChatMessage(
        @Path("messageId") messageId: String,
        @Body request: ForwardMessageRequestDto
    ): Response<DirectChatMessageDto>

    @Multipart
    @POST("api/v1/chat/media/upload")
    suspend fun uploadChatMedia(@Part file: MultipartBody.Part): Response<MediaUploadResponseDto>

    @POST("api/v1/chat/messages/{messageId}/react")
    suspend fun reactChatMessage(
        @Path("messageId") messageId: String,
        @Body request: ReactMessageRequestDto
    ): Response<DirectChatMessageDto>

    @POST("api/v1/chat/messages/{messageId}/recall")
    suspend fun recallChatMessage(@Path("messageId") messageId: String): Response<DirectChatMessageDto>

    @POST("api/v1/chat/messages/{messageId}/pin")
    suspend fun togglePinChatMessage(@Path("messageId") messageId: String): Response<DirectChatMessageDto>

    @POST("api/v1/chat/block/{targetUserId}")
    suspend fun blockChatUser(@Path("targetUserId") targetUserId: String): Response<Map<String, String>>

    @DELETE("api/v1/chat/block/{targetUserId}")
    suspend fun unblockChatUser(@Path("targetUserId") targetUserId: String): Response<Map<String, String>>

    // ==================== AI ASSISTANT ====================
    @GET("api/v1/assistant/messages")
    suspend fun getAssistantMessages(): Response<List<ChatMessageDto>>

    @POST("api/v1/assistant/ask")
    suspend fun askAssistant(@Body request: AskAssistantRequestDto): Response<ChatMessageDto>

    // ==================== EVENT JOURNEY ====================
    @GET("api/v1/events/{eventIdOrCode}/journey")
    suspend fun getUserJourney(@Path("eventIdOrCode") eventIdOrCode: String): Response<UserJourneyDto>

    @POST("api/v1/events/{eventIdOrCode}/journey/setup")
    suspend fun setupJourney(
        @Path("eventIdOrCode") eventIdOrCode: String,
        @Body request: SetupJourneyRequestDto
    ): Response<UserJourneyDto>

    @POST("api/v1/journey/steps/{stepIdOrCode}/check-in")
    suspend fun checkInStep(@Path("stepIdOrCode") stepIdOrCode: String): Response<JourneyStepDto>

    @POST("api/v1/journey/steps/{stepIdOrCode}/complete")
    suspend fun completeStep(@Path("stepIdOrCode") stepIdOrCode: String): Response<JourneyStepDto>

    @POST("api/v1/journey/steps/{stepIdOrCode}/skip")
    suspend fun skipStep(
        @Path("stepIdOrCode") stepIdOrCode: String,
        @Body request: SkipStepRequestDto
    ): Response<JourneyStepDto>

    @POST("api/v1/journey/steps/{stepIdOrCode}/apply-alternative")
    suspend fun applyJourneyAlternative(
        @Path("stepIdOrCode") stepIdOrCode: String,
        @Body request: ApplyAlternativeRequestDto
    ): Response<UserJourneyDto>

    @POST("api/v1/organizer/events/{eventIdOrCode}/schedule-change")
    suspend fun triggerScheduleChange(
        @Path("eventIdOrCode") eventIdOrCode: String,
        @Body request: ScheduleChangeRequestDto = ScheduleChangeRequestDto()
    ): Response<Map<String, Any>>

    // ==================== TIME CAPSULES ====================
    @GET("api/v1/capsules")
    suspend fun getCapsules(): Response<List<TimeCapsuleDto>>

    @GET("api/v1/capsules/{capsuleIdOrCode}")
    suspend fun getCapsuleById(@Path("capsuleIdOrCode") capsuleIdOrCode: String): Response<TimeCapsuleDto>

    @POST("api/v1/capsules")
    suspend fun createCapsule(@Body request: CreateTimeCapsuleRequestDto): Response<TimeCapsuleDto>

    @POST("api/v1/capsules/{capsuleIdOrCode}/open")
    suspend fun openCapsule(@Path("capsuleIdOrCode") capsuleIdOrCode: String): Response<TimeCapsuleDto>

    @Multipart
    @POST("api/v1/capsules/{capsuleIdOrCode}/attachments")
    suspend fun uploadCapsuleAttachments(
        @Path("capsuleIdOrCode") capsuleIdOrCode: String,
        @Part files: List<MultipartBody.Part>
    ): Response<List<CapsuleAttachmentDto>>

    @GET("api/v1/capsules/{capsuleIdOrCode}/replies")
    suspend fun getCapsuleReplies(
        @Path("capsuleIdOrCode") capsuleIdOrCode: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50
    ): Response<PagedResponseDto<CapsuleReplyDto>>

    @POST("api/v1/capsules/{capsuleIdOrCode}/replies")
    suspend fun addCapsuleReply(
        @Path("capsuleIdOrCode") capsuleIdOrCode: String,
        @Body request: CreateCapsuleReplyRequestDto
    ): Response<CapsuleReplyDto>

    @POST("api/v1/capsules/{capsuleIdOrCode}/share")
    suspend fun createCapsuleShare(
        @Path("capsuleIdOrCode") capsuleIdOrCode: String,
        @Body request: CreateCapsuleShareRequestDto = CreateCapsuleShareRequestDto()
    ): Response<CapsuleShareCreatedDto>

    // ==================== WAITLIST ====================
    @GET("api/v1/organizer/events/{eventIdOrCode}/waitlist")
    suspend fun getOrganizerWaitlist(@Path("eventIdOrCode") eventIdOrCode: String): Response<OrganizerWaitlistResponseDto>

    @GET("api/v1/waitlist/status/{eventIdOrCode}")
    suspend fun getWaitlistStatus(@Path("eventIdOrCode") eventIdOrCode: String): Response<WaitlistStatusResponseDto>

    @POST("api/v1/waitlist/join")
    suspend fun joinWaitlist(@Body request: JoinWaitlistRequestDto): Response<WaitlistEntryDto>

    @DELETE("api/v1/waitlist/entries/{entryIdOrCode}")
    suspend fun leaveWaitlist(@Path("entryIdOrCode") entryIdOrCode: String): Response<Map<String, String>>

    @GET("api/v1/waitlist/offers/active")
    suspend fun getActiveSeatOffer(): Response<SeatOfferDto?>

    @POST("api/v1/waitlist/offers/{offerIdOrCode}/respond")
    suspend fun respondToSeatOffer(
        @Path("offerIdOrCode") offerIdOrCode: String,
        @Body request: RespondOfferRequestDto
    ): Response<RespondOfferResponseDto>

    // ==================== NOTIFICATIONS, MAP & MEMORY ====================
    @GET("api/v1/notifications")
    suspend fun getNotifications(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50
    ): Response<PagedResponseDto<NotificationDto>>

    @POST("api/v1/notifications/{idOrCode}/read")
    suspend fun markNotificationRead(@Path("idOrCode") idOrCode: String): Response<NotificationDto>

    @POST("api/v1/notifications/read-all")
    suspend fun markAllNotificationsRead(): Response<Map<String, Int>>

    @GET("api/v1/events/{eventIdOrCode}/map")
    suspend fun getMapMarkers(@Path("eventIdOrCode") eventIdOrCode: String): Response<List<MapMarkerDto>>

    @POST("api/v1/organizer/events/{eventIdOrCode}/map/markers")
    suspend fun createMapMarker(
        @Path("eventIdOrCode") eventIdOrCode: String,
        @Body request: UpsertMapMarkerRequestDto
    ): Response<MapMarkerDto>

    @PUT("api/v1/organizer/map/markers/{markerIdOrCode}")
    suspend fun updateMapMarker(
        @Path("markerIdOrCode") markerIdOrCode: String,
        @Body request: UpsertMapMarkerRequestDto
    ): Response<MapMarkerDto>

    @DELETE("api/v1/organizer/map/markers/{markerIdOrCode}")
    suspend fun deleteMapMarker(@Path("markerIdOrCode") markerIdOrCode: String): Response<Map<String, String>>

    @GET("api/v1/events/{eventIdOrCode}/memory")
    suspend fun getEventMemory(@Path("eventIdOrCode") eventIdOrCode: String): Response<EventMemoryDto>

    @PATCH("api/v1/events/{eventIdOrCode}/memory/visibility")
    suspend fun updateMemoryVisibility(
        @Path("eventIdOrCode") eventIdOrCode: String,
        @Body request: UpdateMemoryVisibilityRequestDto
    ): Response<EventMemoryDto>
}
