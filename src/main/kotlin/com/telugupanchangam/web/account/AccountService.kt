package com.telugupanchangam.web.account

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.Clock

data class AppUser(
    val uid: String, val email: String?, val createdAt: Long, val lastSeenAt: Long,
    val blocked: Boolean, val blockReason: String?, val premiumUntil: Long?, val lastNotificationSeen: Long,
    val lastNotificationCleared: Long
)

/** What the signed-in app/website checks before letting the user do anything: can they use their account, and are they premium. */
data class AccountStatus(val blocked: Boolean, val blockReason: String?, val premium: Boolean, val premiumUntil: Long?)

/**
 * The account row backing [AccountStatus]: created the first time a user's token is seen, and changed only
 * by an admin (or, later, a payment webhook) — never by the user themselves. This is what makes "block a
 * user" and "grant premium" from the dashboard actually take effect: the phone and the website both ask
 * this service, on the server, every time; neither one decides its own premium/blocked state locally.
 */
@Service
class AccountService(private val db: JdbcClient) {
    private val clock: Clock = Clock.systemUTC()

    /** Creates the user's row on first sight, records that they were seen, and returns their current status. */
    @Transactional
    fun touch(uid: String, email: String?): AccountStatus {
        val now = clock.millis()
        db.sql(
            """INSERT INTO app_user (uid, email, created_at, last_seen_at, blocked, premium_until)
               VALUES (:uid, :email, :now, :now, FALSE, NULL)
               ON DUPLICATE KEY UPDATE last_seen_at = :now, email = COALESCE(:email, email)"""
        ).param("uid", uid).param("email", email).param("now", now).update()
        return statusOf(find(uid)!!)
    }

    @Transactional(readOnly = true)
    fun status(uid: String): AccountStatus = find(uid)?.let(::statusOf) ?: AccountStatus(false, null, false, null)

    @Transactional(readOnly = true)
    fun list(query: String?): List<AppUser> {
        val q = query?.trim()?.take(120)
        val rows = if (q.isNullOrEmpty()) {
            db.sql("SELECT * FROM app_user ORDER BY last_seen_at DESC LIMIT 500").query { rs, _ -> map(rs) }.list()
        } else {
            db.sql("SELECT * FROM app_user WHERE uid LIKE :q OR email LIKE :q ORDER BY last_seen_at DESC LIMIT 500")
                .param("q", "%$q%").query { rs, _ -> map(rs) }.list()
        }
        return rows
    }

    @Transactional(readOnly = true)
    fun find(uid: String): AppUser? =
        db.sql("SELECT * FROM app_user WHERE uid = :uid").param("uid", uid).query { rs, _ -> map(rs) }.list().firstOrNull()

    /** Admin action: block or unblock [uid]. A blocked user is refused by the sync and status APIs right away. */
    @Transactional
    fun setBlocked(uid: String, blocked: Boolean, reason: String?) {
        db.sql("UPDATE app_user SET blocked = :blocked, block_reason = :reason WHERE uid = :uid")
            .param("blocked", blocked).param("reason", if (blocked) reason?.take(255) else null).param("uid", uid).update()
    }

    /** Admin action: grant premium through [untilEpochMillis] (null clears it, ending premium now). */
    @Transactional
    fun setPremiumUntil(uid: String, untilEpochMillis: Long?) {
        db.sql("UPDATE app_user SET premium_until = :until WHERE uid = :uid").param("until", untilEpochMillis).param("uid", uid).update()
    }

    /** The website bell: everything with a higher admin_message id than this is still unread for [uid]. */
    @Transactional
    fun markNotificationsSeen(uid: String, upToMessageId: Long) {
        db.sql("UPDATE app_user SET last_notification_seen = :id WHERE uid = :uid AND last_notification_seen < :id")
            .param("id", upToMessageId).param("uid", uid).update()
    }

    /** The bell's "Clear all": everything with this id or lower stops showing in [uid]'s bell, though it
     *  stays in admin_message for the admin's Notification Logs page. Also marks it seen, since a cleared
     *  message is by definition no longer unread. */
    @Transactional
    fun clearNotifications(uid: String, upToMessageId: Long) {
        db.sql(
            """UPDATE app_user SET last_notification_cleared = :id, last_notification_seen = :id
               WHERE uid = :uid AND last_notification_cleared < :id"""
        ).param("id", upToMessageId).param("uid", uid).update()
    }

    private fun statusOf(u: AppUser) = AccountStatus(u.blocked, u.blockReason, u.premiumUntil?.let { it > clock.millis() } ?: false, u.premiumUntil)

    private fun map(rs: ResultSet) = AppUser(
        rs.getString("uid"), rs.getString("email"), rs.getLong("created_at"), rs.getLong("last_seen_at"),
        rs.getBoolean("blocked"), rs.getString("block_reason"),
        rs.getObject("premium_until") as Long?, rs.getLong("last_notification_seen"), rs.getLong("last_notification_cleared")
    )
}
