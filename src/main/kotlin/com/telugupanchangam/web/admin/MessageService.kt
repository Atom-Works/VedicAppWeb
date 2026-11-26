package com.telugupanchangam.web.admin

import com.telugupanchangam.web.account.AccountService
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.Clock

enum class MessageTarget { ALL, PREMIUM, FREE, ONE }

data class SentMessage(
    val id: Long, val subject: String, val body: String, val target: MessageTarget, val targetUid: String?,
    val sentCount: Int, val failedCount: Int, val sentAt: Long
)

/**
 * Lets an admin email one user, or a whole group, from the dashboard — the "send a reminder/announcement"
 * feature. Every send is logged in `admin_message`, so the dashboard can show what was sent and when.
 */
@Service
class MessageService(
    private val db: JdbcClient,
    private val accounts: AccountService,
    // Nullable on purpose: no spring.mail.host is configured outside the "aws" profile, so Spring Boot's
    // mail autoconfiguration does not create this bean there. Kotlin's nullable type tells Spring the
    // dependency is optional, instead of failing the whole application to start.
    private val mailSender: JavaMailSender?,
    @Value("\${vedic.mail.from:}") private val fromAddress: String,
    @Value("\${vedic.mail.enabled:false}") private val enabled: Boolean
) {
    private val log = LoggerFactory.getLogger(MessageService::class.java)
    private val clock: Clock = Clock.systemUTC()

    /** Sends to every user matching [target] (or just [targetUid] for [MessageTarget.ONE]) and records the result. */
    @Transactional
    fun send(subject: String, body: String, target: MessageTarget, targetUid: String?): SentMessage {
        require(subject.isNotBlank() && subject.length <= 200) { "Subject must be 1-200 characters." }
        require(body.isNotBlank() && body.length <= 10_000) { "Message must be 1-10,000 characters." }

        val recipients = recipientsFor(target, targetUid)
        var sent = 0
        var failed = 0
        val sender = mailSender
        if (!enabled || sender == null) {
            log.warn("Email sending is off (vedic.mail.enabled=false or no SMTP configured): not emailing ${recipients.size} recipient(s). Subject: $subject")
            failed = recipients.size
        } else {
            for (email in recipients) {
                runCatching {
                    val message = SimpleMailMessage()
                    message.setFrom(fromAddress)
                    message.setTo(email)
                    message.setSubject(subject)
                    message.setText(body)
                    sender.send(message)
                }.onSuccess { sent++ }.onFailure {
                    failed++
                    log.warn("Could not email $email: ${it.message}")
                }
            }
        }
        val now = clock.millis()
        db.sql(
            """INSERT INTO admin_message (subject, body, target, target_uid, sent_count, failed_count, sent_at)
               VALUES (:subject, :body, :target, :targetUid, :sent, :failed, :now)"""
        )
            .param("subject", subject).param("body", body).param("target", target.name).param("targetUid", targetUid)
            .param("sent", sent).param("failed", failed).param("now", now)
            .update()
        // Same transaction, same thread, same pooled connection: LAST_INSERT_ID() reliably refers to the row just inserted.
        val id = db.sql("SELECT LAST_INSERT_ID()").query(Long::class.java).single()
        return SentMessage(id, subject, body, target, targetUid, sent, failed, now)
    }

    @Transactional(readOnly = true)
    fun history(limit: Int = 50): List<SentMessage> =
        db.sql("SELECT * FROM admin_message ORDER BY sent_at DESC LIMIT :limit").param("limit", limit)
            .query { rs, _ -> map(rs) }.list()

    private fun recipientsFor(target: MessageTarget, targetUid: String?): List<String> = when (target) {
        MessageTarget.ONE -> listOfNotNull(targetUid?.let(accounts::find)?.email)
        MessageTarget.ALL -> accounts.list(null).mapNotNull { it.email }
        MessageTarget.PREMIUM -> accounts.list(null).filter { (it.premiumUntil ?: 0) > clock.millis() }.mapNotNull { it.email }
        MessageTarget.FREE -> accounts.list(null).filter { (it.premiumUntil ?: 0) <= clock.millis() }.mapNotNull { it.email }
    }

    private fun map(rs: ResultSet) = SentMessage(
        rs.getLong("id"), rs.getString("subject"), rs.getString("body"),
        MessageTarget.valueOf(rs.getString("target")), rs.getString("target_uid"),
        rs.getInt("sent_count"), rs.getInt("failed_count"), rs.getLong("sent_at")
    )
}
