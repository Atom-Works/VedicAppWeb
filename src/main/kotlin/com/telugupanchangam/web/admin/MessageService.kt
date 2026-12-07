package com.telugupanchangam.web.admin

import com.telugupanchangam.web.account.AccountService
import com.telugupanchangam.web.account.AppUser
import com.telugupanchangam.web.release.DeviceTokenService
import com.telugupanchangam.web.release.ReleaseNotifier
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.Clock

/** Every notification is shown as "VedicApp : message". */
const val APP_NAME = "VedicApp"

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
    @Value("\${vedic.mail.enabled:false}") private val enabled: Boolean,
    private val notifier: ReleaseNotifier,
    private val deviceTokens: DeviceTokenService
) {
    private val log = LoggerFactory.getLogger(MessageService::class.java)
    private val clock: Clock = Clock.systemUTC()

    /** Sends to every user matching [target] (or just [targetUid] for [MessageTarget.ONE]) and records the result. */
    @Transactional
    fun send(subject: String, body: String, target: MessageTarget, targetUid: String?): SentMessage {
        require(subject.isNotBlank() && subject.length <= 200) { "Subject must be 1-200 characters." }
        require(body.isNotBlank() && body.length <= 10_000) { "Message must be 1-10,000 characters." }

        val recipientUsers = recipientsFor(target, targetUid)
        val recipients = recipientUsers.mapNotNull { it.email }
        var sent = 0
        var failed = 0
        val sender = mailSender
        if (!enabled || sender == null || fromAddress.isBlank()) {
            log.warn("Email sending is off or has no from-address configured (vedic.mail.enabled=$enabled, SMTP bean present=${sender != null}, from='$fromAddress'): not emailing ${recipients.size} recipient(s). Subject: $subject")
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

        // The website bell picks this up on its own (it reads admin_message directly by target). For the
        // Android bell: "everyone" goes out on the shared topic every signed-in phone is subscribed to;
        // a targeted send instead goes straight to that group's registered device tokens, if any.
        if (target == MessageTarget.ALL) {
            notifier.notifyCustom(APP_NAME, body)
        } else {
            val tokens = deviceTokens.tokensFor(recipientUsers.map { it.uid })
            notifier.notifyTokens(tokens, APP_NAME, body)
        }

        return SentMessage(id, subject, body, target, targetUid, sent, failed, now)
    }

    /** The Dashboard's quick "push to everyone" composer: bell + Android push only, deliberately never
     *  email (unlike [send], which always tries email too) — this is for a short heads-up, not a blast. */
    @Transactional
    fun sendPushOnly(subject: String, body: String): Boolean = sendInApp(subject, body, MessageTarget.ALL, null, null)

    /**
     * An in-app notification: it appears in the website and Android bells and is pushed to phones, never emailed.
     * [senderUid] is the signed-in admin, whose own bell skips a group message; a message to one chosen person is
     * always shown to them, even when that is the admin. Returns false if the push for "everyone" did not go out
     * (the bells still show the message).
     */
    @Transactional
    fun sendInApp(subject: String, body: String, target: MessageTarget, targetUid: String?, senderUid: String?): Boolean {
        require(subject.isNotBlank() && subject.length <= 200) { "Title must be 1-200 characters." }
        require(body.isNotBlank() && body.length <= 10_000) { "Message must be 1-10,000 characters." }
        val one = targetUid?.takeIf { target == MessageTarget.ONE }
        require(target != MessageTarget.ONE || (one != null && accounts.find(one) != null)) { "Choose a user." }
        val excluded = senderUid?.takeIf { target != MessageTarget.ONE }
        db.sql(
            """INSERT INTO admin_message (subject, body, target, target_uid, sent_count, failed_count, sent_at, excluded_uid)
               VALUES (:subject, :body, :target, :targetUid, 0, 0, :now, :excluded)"""
        ).param("subject", subject).param("body", body).param("target", target.name).param("targetUid", one)
            .param("now", clock.millis()).param("excluded", excluded).update()

        if (target == MessageTarget.ALL) return notifier.notifyCustom(APP_NAME, body)
        val uids = recipientsFor(target, one).map { it.uid }.filter { it != excluded }
        notifier.notifyTokens(deviceTokens.tokensFor(uids), APP_NAME, body)
        return true
    }

    @Transactional(readOnly = true)
    fun history(limit: Int = 50): List<SentMessage> =
        db.sql("SELECT * FROM admin_message ORDER BY sent_at DESC LIMIT :limit").param("limit", limit)
            .query { rs, _ -> map(rs) }.list()

    /** Permanently removes a log entry. Unlike a user's own "clear" (just a per-user seen marker), this
     *  actually deletes the row, so it also stops showing in that user's bell. */
    @Transactional
    fun delete(id: Long) {
        db.sql("DELETE FROM admin_message WHERE id = :id").param("id", id).update()
    }

    /** "Clear all" on the Notification Logs page: delete every checked row in one go. */
    @Transactional
    fun deleteMany(ids: List<Long>) {
        if (ids.isEmpty()) return
        db.sql("DELETE FROM admin_message WHERE id IN (:ids)").param("ids", ids).update()
    }

    private fun recipientsFor(target: MessageTarget, targetUid: String?): List<AppUser> = when (target) {
        MessageTarget.ONE -> listOfNotNull(targetUid?.let(accounts::find))
        MessageTarget.ALL -> accounts.list(null)
        MessageTarget.PREMIUM -> accounts.list(null).filter { (it.premiumUntil ?: 0) > clock.millis() }
        MessageTarget.FREE -> accounts.list(null).filter { (it.premiumUntil ?: 0) <= clock.millis() }
    }

    private fun map(rs: ResultSet) = SentMessage(
        rs.getLong("id"), rs.getString("subject"), rs.getString("body"),
        MessageTarget.valueOf(rs.getString("target")), rs.getString("target_uid"),
        rs.getInt("sent_count"), rs.getInt("failed_count"), rs.getLong("sent_at")
    )
}
