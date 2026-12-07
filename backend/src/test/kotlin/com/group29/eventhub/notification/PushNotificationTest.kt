package com.group29.eventhub.notification

import com.fasterxml.jackson.databind.ObjectMapper
import com.google.firebase.messaging.BatchResponse
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingException
import com.google.firebase.messaging.MessagingErrorCode
import com.google.firebase.messaging.MulticastMessage
import com.google.firebase.messaging.SendResponse
import com.group29.eventhub.auth.entity.DeviceTokenEntity
import com.group29.eventhub.auth.repository.DeviceTokenRepository
import com.group29.eventhub.notification.push.*
import com.group29.eventhub.notification.repository.NotificationRepository
import com.group29.eventhub.notification.service.NotificationAfterCommitListener
import com.group29.eventhub.notification.service.NotificationService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.event.TransactionalEventListenerFactory
import org.springframework.transaction.support.AbstractPlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionStatus
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.beans.factory.annotation.Autowired
import java.util.UUID

class PushSenderUnitTest {

    @Test
    fun `FirebaseConfig falls back to NoopPushSender when credentials are missing`() {
        val sender = FirebaseConfig().pushSender(FirebaseProperties(), mock())
        assertTrue(sender is NoopPushSender)
    }

    @Test
    fun `FcmPushSender chunks multicast by 500, retries transient errors, and deletes UNREGISTERED and INVALID_ARGUMENT tokens`() {
        val firebaseMessaging: FirebaseMessaging = mock()
        val deviceTokenRepository: DeviceTokenRepository = mock()
        val fcmPushSender = FcmPushSender(firebaseMessaging, deviceTokenRepository)

        val userId = UUID.randomUUID()
        val tokens = (1..502).map { idx ->
            val tok = when (idx) {
                1 -> "tok_unregistered"
                2 -> "tok_invalid_arg"
                3 -> "tok_transient_unavailable"
                else -> "tok_ok_$idx"
            }
            DeviceTokenEntity(userId = userId, fcmToken = tok, platform = "ANDROID")
        }
        whenever(deviceTokenRepository.findAllByUserIdAndIsActiveTrue(userId)).thenReturn(tokens)

        val unregEx: FirebaseMessagingException = mock {
            on { messagingErrorCode } doReturn MessagingErrorCode.UNREGISTERED
        }
        val invalidArgEx: FirebaseMessagingException = mock {
            on { messagingErrorCode } doReturn MessagingErrorCode.INVALID_ARGUMENT
        }
        val transientEx: FirebaseMessagingException = mock {
            on { messagingErrorCode } doReturn MessagingErrorCode.UNAVAILABLE
        }
        val okResp: SendResponse = mock {
            on { isSuccessful } doReturn true
        }
        val unregResp: SendResponse = mock {
            on { isSuccessful } doReturn false
            on { exception } doReturn unregEx
        }
        val invalidResp: SendResponse = mock {
            on { isSuccessful } doReturn false
            on { exception } doReturn invalidArgEx
        }
        val transientFailResp: SendResponse = mock {
            on { isSuccessful } doReturn false
            on { exception } doReturn transientEx
        }

        var callIndex = 0
        whenever(firebaseMessaging.sendEachForMulticast(any<MulticastMessage>())).thenAnswer {
            callIndex++
            val batchResponse: BatchResponse = mock()
            when (callIndex) {
                // First batch of 500 tokens
                1 -> {
                    val list = MutableList(500) { i ->
                        when (i) {
                            0 -> unregResp
                            1 -> invalidResp
                            2 -> transientFailResp
                            else -> okResp
                        }
                    }
                    whenever(batchResponse.responses).thenReturn(list)
                }
                // Retry for tok_transient_unavailable (1 token)
                2 -> whenever(batchResponse.responses).thenReturn(listOf(okResp))
                // Second batch of remaining 2 tokens (501, 502)
                else -> whenever(batchResponse.responses).thenReturn(listOf(okResp, okResp))
            }
            batchResponse
        }

        fcmPushSender.sendToUser(
            PushMessageCommand(
                userId = userId,
                notificationId = UUID.randomUUID(),
                type = "SEAT_OFFER",
                title = "Có ghế trống",
                body = "Xác nhận trong 15 phút",
                targetId = "offer_1",
                eventId = "event_4",
                deepLink = "eventhub://waitlist/offer?targetId=offer_1"
            )
        )

        // 1st batch (500) + 1 retry (1) + 2nd batch (2) = 3 multicast calls
        verify(firebaseMessaging, times(3)).sendEachForMulticast(any())
        verify(deviceTokenRepository, times(1)).deleteByFcmTokenIn(eq(setOf("tok_unregistered", "tok_invalid_arg")))
    }
}

@SpringJUnitConfig(PushTransactionRollbackTest.TestTxConfig::class)
class PushTransactionRollbackTest {

    @Configuration
    @EnableTransactionManagement
    class TestTxConfig {

        @Bean
        fun transactionalEventListenerFactory(): TransactionalEventListenerFactory =
            TransactionalEventListenerFactory()

        @Bean
        fun transactionManager(): PlatformTransactionManager = object : AbstractPlatformTransactionManager() {
            private val txActive = ThreadLocal.withInitial { false }

            override fun doGetTransaction(): Any = txActive.get()

            override fun isExistingTransaction(transaction: Any): Boolean = transaction as Boolean

            override fun doBegin(transaction: Any, definition: TransactionDefinition) {
                txActive.set(true)
            }

            override fun doCommit(status: DefaultTransactionStatus) {}

            override fun doRollback(status: DefaultTransactionStatus) {}

            override fun doCleanupAfterCompletion(transaction: Any) {
                txActive.set(false)
            }
        }

        @Bean
        fun notificationRepository(): NotificationRepository = mock<NotificationRepository>().also { repo ->
            whenever(repo.save(any())).thenAnswer { it.arguments[0] }
        }

        @Bean
        fun pushSender(): PushSender = mock()

        @Bean
        fun asyncPushDispatcher(pushSender: PushSender): AsyncPushDispatcher = AsyncPushDispatcher(pushSender)

        @Bean
        fun notificationService(
            notificationRepository: NotificationRepository,
            eventPublisher: ApplicationEventPublisher
        ): NotificationService = NotificationService(notificationRepository, ObjectMapper(), eventPublisher)

        @Bean
        fun afterCommitListener(
            notificationService: NotificationService,
            asyncPushDispatcher: AsyncPushDispatcher
        ): NotificationAfterCommitListener = NotificationAfterCommitListener(notificationService, asyncPushDispatcher)
    }

    @Autowired
    private lateinit var txManager: PlatformTransactionManager

    @Autowired
    private lateinit var notificationService: NotificationService

    @Autowired
    private lateinit var pushSender: PushSender

    @Test
    fun `push notification is NOT sent when transaction rolls back and IS sent when transaction commits`() {
        reset(pushSender)
        val userId = UUID.randomUUID()
        val txTemplate = TransactionTemplate(txManager)

        // 1. Rollback -> AFTER_COMMIT listener must NOT fire
        txTemplate.execute { status ->
            notificationService.createAndPush(
                userId = userId,
                type = "SEAT_OFFER",
                title = "Rollback Offer",
                summary = "Should not be pushed",
                targetId = "offer_rb"
            )
            status.setRollbackOnly()
            null
        }
        verify(pushSender, never()).sendToUser(any())

        // 2. Commit -> AFTER_COMMIT listener fires and dispatches push with deepLink
        txTemplate.execute {
            notificationService.createAndPush(
                userId = userId,
                type = "SEAT_OFFER",
                title = "Commit Offer",
                summary = "Should be pushed",
                targetId = "offer_ok",
                payload = mapOf("eventId" to "event_4")
            )
            null
        }
        verify(pushSender, times(1)).sendToUser(check {
            assertEquals(userId, it.userId)
            assertEquals("SEAT_OFFER", it.type)
            assertEquals("Commit Offer", it.title)
            assertEquals("event_4", it.eventId)
            assertTrue(it.deepLink.startsWith("eventhub://waitlist/offer"))
        })
    }
}
