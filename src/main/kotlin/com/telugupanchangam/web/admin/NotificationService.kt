package com.telugupanchangam.web.admin

import com.telugupanchangam.web.account.AccountService
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet

data class BellNotification(val id: Long, val subject: String, val body: String, val sentAt: Long, val unread: Boolean)

/** The website bell: which of the admin's sent messages apply to the signed-in user, and whether they've
 *  already seen each one — reusing admin_message (the same "Messages" feature) rather than a second store. */
@Service
class NotificationService(private val db: JdbcClient, private val accounts: AccountService) {

    @Transactional(readOnly = true)
    fun forUser(uid: String, limit: Int = 20): List<BellNotification> {
        val user = accounts.find(uid) ?: return emptyList()
        val premium = (user.premiumUntil ?: 0) > System.currentTimeMillis()
        val rows = db.sql(
            """SELECT id, subject, body, sent_at FROM admin_message
               WHERE id > :cleared AND (excluded_uid IS NULL OR excluded_uid <> :uid)
                  AND (target = 'ALL' OR (target = 'ONE' AND target_uid = :uid)
                  OR (target = 'PREMIUM' AND :premium) OR (target = 'FREE' AND :free))
               ORDER BY sent_at DESC LIMIT :limit"""
        ).param("uid", uid).param("premium", premium).param("free", !premium).param("limit", limit)
            .param("cleared", user.lastNotificationCleared)
            .query { rs, _ -> map(rs, user.lastNotificationSeen) }.list()
        return rows
    }

    @Transactional(readOnly = true)
    fun unreadCount(uid: String): Int = forUser(uid, 50).count { it.unread }

    /** "Clear all" in the bell: hides every message currently visible to [uid], without touching
     *  admin_message itself (the admin's Notification Logs page still shows everything). */
    @Transactional
    fun clearAll(uid: String) {
        val maxId = db.sql("SELECT COALESCE(MAX(id), 0) FROM admin_message").query(Long::class.java).single()
        accounts.clearNotifications(uid, maxId)
    }

    private fun map(rs: ResultSet, lastSeen: Long): BellNotification {
        val id = rs.getLong("id")
        return BellNotification(id, rs.getString("subject"), rs.getString("body"), rs.getLong("sent_at"), id > lastSeen)
    }
}
