package com.group29.eventhub.common.mail

import jakarta.mail.Session
import jakarta.mail.internet.MimeMessage
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import org.springframework.mail.MailSendException
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mock.env.MockEnvironment
import java.util.Properties

class EmailServiceTest {

    @Test
    fun `EmailServiceConfig falls back to LoggingEmailService when MAIL_HOST is blank`() {
        val config = EmailServiceConfig()
        val env = MockEnvironment().apply { setActiveProfiles("prod") }
        val service = config.emailService(AppMailProperties(host = ""), env)
        assertTrue(service is LoggingEmailService)
    }

    @Test
    fun `SmtpEmailService sends multipart Vietnamese HTML and plain text and swallows SMTP exceptions`() {
        val mailSender: JavaMailSender = mock()
        val session = Session.getInstance(Properties())
        val mimeMessage = MimeMessage(session)
        whenever(mailSender.createMimeMessage()).thenReturn(mimeMessage)

        val smtpService = SmtpEmailService(mailSender, "noreply@eventhub.group29.vn")
        smtpService.sendPasswordResetEmail(
            toEmail = "attendee@group29.vn",
            recipientName = "Nguyễn Văn A <script>",
            resetToken = "tok_abc123",
            resetUrl = "eventhub://reset-password?token=tok_abc123",
            expiresInMinutes = 20
        )

        verify(mailSender, times(1)).send(mimeMessage)
        assertEquals("[Smart Event Hub] Hướng dẫn đặt lại mật khẩu", mimeMessage.subject)

        val html = SmtpEmailService.buildHtmlBody("Nguyễn Văn A <script>", "tok_abc123", "eventhub://reset?t=1", 20)
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;script&gt;"))
        assertTrue(html.contains("20 phút"))

        // When SMTP fails, exception must be caught & logged without throwing
        whenever(mailSender.createMimeMessage()).thenReturn(MimeMessage(session))
        doThrow(MailSendException("SMTP timeout")).whenever(mailSender).send(any<MimeMessage>())
        assertDoesNotThrow {
            smtpService.sendPasswordResetEmail("attendee@group29.vn", "Nguyễn A", "tok", "url", 20)
        }
    }
}
