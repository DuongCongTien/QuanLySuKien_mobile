package com.group29.eventhub.common.mail

import org.slf4j.LoggerFactory
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.JavaMailSenderImpl
import org.springframework.mail.javamail.MimeMessageHelper
import org.springframework.scheduling.annotation.Async
import org.springframework.web.util.HtmlUtils
import java.nio.charset.StandardCharsets

@ConfigurationProperties(prefix = "app.mail")
data class AppMailProperties(
    val host: String = "",
    val port: Int = 587,
    val username: String = "",
    val password: String = "",
    val from: String = "noreply@eventhub.local",
    val smtpAuth: Boolean = true,
    val startTls: Boolean = true
)

interface EmailService {
    fun sendPasswordResetEmail(
        toEmail: String,
        recipientName: String,
        resetToken: String,
        resetUrl: String,
        expiresInMinutes: Long
    )
}

open class SmtpEmailService(
    private val mailSender: JavaMailSender,
    private val fromAddress: String
) : EmailService {

    private val log = LoggerFactory.getLogger(SmtpEmailService::class.java)

    @Async("appTaskExecutor")
    override fun sendPasswordResetEmail(
        toEmail: String,
        recipientName: String,
        resetToken: String,
        resetUrl: String,
        expiresInMinutes: Long
    ) {
        try {
            val mimeMessage = mailSender.createMimeMessage()
            val helper = MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name())
            helper.setFrom(fromAddress)
            helper.setTo(toEmail)
            helper.setSubject("[Smart Event Hub] Hướng dẫn đặt lại mật khẩu")

            val plainText = buildPlainTextBody(recipientName, resetToken, resetUrl, expiresInMinutes)
            val htmlBody = buildHtmlBody(recipientName, resetToken, resetUrl, expiresInMinutes)
            helper.setText(plainText, htmlBody)

            mailSender.send(mimeMessage)
            log.info("Đã gửi email đặt lại mật khẩu thành công tới {}", maskEmail(toEmail))
        } catch (ex: Exception) {
            // Lỗi gửi mail tuyệt đối không được làm hỏng HTTP request
            log.error("Lỗi khi gửi email đặt lại mật khẩu tới {}: {}", maskEmail(toEmail), ex.message)
        }
    }

    companion object {
        fun buildPlainTextBody(
            recipientName: String,
            resetToken: String,
            resetUrl: String,
            expiresInMinutes: Long
        ): String = """
            Xin chào $recipientName,

            Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản Smart Event Hub của bạn.
            Vui lòng mở liên kết sau để đặt lại mật khẩu (hiệu lực trong $expiresInMinutes phút, chỉ sử dụng 1 lần):
            $resetUrl

            Hoặc nhập mã đặt lại mật khẩu trên ứng dụng:
            $resetToken

            Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này. Mật khẩu hiện tại của bạn vẫn an toàn.

            Trân trọng,
            Đội ngũ Smart Event Hub
        """.trimIndent()

        fun buildHtmlBody(
            recipientName: String,
            resetToken: String,
            resetUrl: String,
            expiresInMinutes: Long
        ): String {
            val safeName = HtmlUtils.htmlEscape(recipientName)
            val safeUrl = HtmlUtils.htmlEscape(resetUrl)
            val safeToken = HtmlUtils.htmlEscape(resetToken)
            return """
                <!DOCTYPE html>
                <html lang="vi">
                <head><meta charset="UTF-8"><title>Đặt lại mật khẩu</title></head>
                <body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.6;">
                  <div style="max-width: 560px; margin: 0 auto; padding: 24px; border: 1px solid #e5e7eb; border-radius: 12px;">
                    <h2 style="color: #2563eb; margin-top: 0;">Đặt lại mật khẩu Smart Event Hub</h2>
                    <p>Xin chào <strong>$safeName</strong>,</p>
                    <p>Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn. Liên kết và mã bên dưới có hiệu lực trong <strong>$expiresInMinutes phút</strong> và chỉ sử dụng <strong>một lần duy nhất</strong>.</p>
                    <p style="margin: 24px 0;">
                      <a href="$safeUrl" style="background-color: #2563eb; color: #ffffff; padding: 12px 20px; text-decoration: none; border-radius: 8px; font-weight: bold;">
                        Đặt lại mật khẩu ngay
                      </a>
                    </p>
                    <p>Hoặc sao chép mã xác thực sau vào ứng dụng:</p>
                    <pre style="background: #f3f4f6; padding: 12px; border-radius: 6px; font-size: 14px; word-break: break-all;">$safeToken</pre>
                    <p style="font-size: 13px; color: #6b7280;">Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này.</p>
                  </div>
                </body>
                </html>
            """.trimIndent()
        }

        fun maskEmail(email: String): String {
            val parts = email.split("@")
            if (parts.size != 2) return "***"
            val local = parts[0]
            val prefix = local.take(2)
            return "$prefix***@${parts[1]}"
        }
    }
}

class LoggingEmailService : EmailService {

    private val log = LoggerFactory.getLogger(LoggingEmailService::class.java)

    override fun sendPasswordResetEmail(
        toEmail: String,
        recipientName: String,
        resetToken: String,
        resetUrl: String,
        expiresInMinutes: Long
    ) {
        log.info(
            "[LoggingEmailService] Bỏ qua gửi SMTP thực tế cho {} (hiệu lực {} phút). Cấu hình MAIL_HOST để gửi email thật.",
            SmtpEmailService.maskEmail(toEmail),
            expiresInMinutes
        )
    }
}

@Configuration
class EmailServiceConfig {

    private val log = LoggerFactory.getLogger(EmailServiceConfig::class.java)

    @Bean
    fun emailService(
        props: AppMailProperties,
        environment: Environment
    ): EmailService {
        val isTestProfile = environment.activeProfiles.contains("test")
        if (props.host.isBlank() || isTestProfile) {
            log.warn(
                "SMTP chưa được cấu hình đầy đủ (MAIL_HOST trống hoặc profile test) -> kích hoạt LoggingEmailService fallback an toàn."
            )
            return LoggingEmailService()
        }

        val sender = JavaMailSenderImpl().apply {
            host = props.host.trim()
            port = props.port
            defaultEncoding = StandardCharsets.UTF_8.name()
            if (props.username.isNotBlank()) {
                username = props.username.trim()
                password = props.password
            }
            javaMailProperties.apply {
                put("mail.transport.protocol", "smtp")
                put("mail.smtp.auth", (props.smtpAuth && props.username.isNotBlank()).toString())
                put("mail.smtp.starttls.enable", props.startTls.toString())
                put("mail.smtp.connectiontimeout", "5000")
                put("mail.smtp.timeout", "5000")
                put("mail.smtp.writetimeout", "5000")
            }
        }
        log.info("Đã kích hoạt SmtpEmailService với máy chủ {}:{}", props.host, props.port)
        return SmtpEmailService(sender, props.from.ifBlank { "noreply@eventhub.local" })
    }
}
