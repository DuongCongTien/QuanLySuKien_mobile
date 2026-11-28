package com.group29.eventapp.di

import com.group29.eventapp.data.remote.repositories.*
import com.group29.eventapp.domain.repository.*

/**
 * ServiceLocator cung cấp toàn bộ Remote Repository kết nối trực tiếp Backend REST API & SQL Server.
 */
object ServiceLocator {

    val authRemoteRepository: RemoteAuthRepository by lazy { RemoteAuthRepository() }

    val eventRepository: EventRepository by lazy { RemoteEventRepository() }
    val registrationRepository: RegistrationRepository by lazy { RemoteRegistrationRepository() }
    val questRepository: QuestRepository by lazy { RemoteQuestRepository() }
    val networkingRepository: NetworkingRepository by lazy { RemoteNetworkingRepository() }
    val assistantRepository: AssistantRepository by lazy { RemoteAssistantRepository() }
    val journeyRepository: JourneyRepository by lazy { RemoteJourneyRepository() }
    val timeCapsuleRepository: TimeCapsuleRepository by lazy { RemoteTimeCapsuleRepository() }
    val waitlistRepository: WaitlistRepository by lazy { RemoteWaitlistRepository() }
}
