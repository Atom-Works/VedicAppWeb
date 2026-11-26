package com.telugupanchangam.web.sync

import com.telugupanchangam.web.account.AccountService
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.sql.ResultSet
import java.time.Clock

/** One change sent by a phone or browser. [updatedAt] is when the user made the edit (epoch milliseconds). */
data class Change(
    val collection: String,
    val id: String,
    val payload: JsonNode? = null,
    val deleted: Boolean = false,
    val updatedAt: Long
)

data class SyncRecord(
    val collection: String,
    val id: String,
    val payload: JsonNode?,
    val deleted: Boolean,
    val updatedAt: Long,
    val seq: Long
)

/** [cursor] is passed back as `since` next time. */
data class PullResult(val records: List<SyncRecord>, val cursor: Long, val hasMore: Boolean)

/** [rejected] holds the server's newer copy of every change that lost, so the sender can take it. */
data class PushResult(val accepted: Int, val rejected: List<SyncRecord>)

class SyncRequestException(message: String) : RuntimeException(message)

/** Thrown for a blocked account, so sync stops working the moment an admin blocks someone, on every device. */
class AccountBlockedException(val reason: String?) : RuntimeException("This account has been blocked.")

/**
 * Keeps one user's data the same on all of that user's devices. Every method takes the user id from the
 * verified sign-in token, never from the request body, so nobody can reach another person's rows.
 *
 * Conflicts: the edit made last wins. Order of delivery is tracked separately by `seq`, a per-user number
 * handed out by the server, so a device with a wrong clock can never make another device skip changes.
 */
@Service
class SyncService(private val db: JdbcClient, private val json: ObjectMapper, private val accounts: AccountService) {
    private val clock: Clock = Clock.systemUTC()

    // READ_COMMITTED: after waiting for the user's lock, MySQL must show the rows the previous writer saved.
    // Its default level would still show the older snapshot.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun push(uid: String, changes: List<Change>): PushResult {
        requireNotBlocked(uid)
        if (changes.size > MAX_BATCH) throw SyncRequestException("Send at most $MAX_BATCH changes at a time.")
        changes.forEach(::validate)

        var seq = lockCursor(uid)
        var accepted = 0
        val rejected = mutableListOf<SyncRecord>()
        val now = clock.millis()
        for (c in changes) {
            // A clock set in the future must not let one device win every later conflict.
            val updatedAt = minOf(c.updatedAt, now)
            val current = find(uid, c.collection, c.id)
            if (current != null && updatedAt <= current.updatedAt) {
                rejected += current
                continue
            }
            val payload = if (c.deleted) null else json.writeValueAsString(c.payload)
            seq += 1
            val sql = if (current == null) {
                """INSERT INTO sync_record (user_uid, collection, record_id, payload, deleted, client_updated_at, seq)
                   VALUES (:uid, :collection, :id, :payload, :deleted, :updatedAt, :seq)"""
            } else {
                """UPDATE sync_record SET payload = :payload, deleted = :deleted, client_updated_at = :updatedAt, seq = :seq
                   WHERE user_uid = :uid AND collection = :collection AND record_id = :id"""
            }
            db.sql(sql)
                .param("uid", uid).param("collection", c.collection).param("id", c.id)
                .param("payload", payload).param("deleted", c.deleted).param("updatedAt", updatedAt).param("seq", seq)
                .update()
            accepted += 1
        }
        db.sql("UPDATE sync_cursor SET last_seq = :seq WHERE user_uid = :uid").param("seq", seq).param("uid", uid).update()
        return PushResult(accepted, rejected)
    }

    @Transactional(readOnly = true)
    fun pull(uid: String, since: Long, limit: Int): PullResult {
        requireNotBlocked(uid)
        val size = limit.coerceIn(1, MAX_BATCH)
        val rows = db.sql(
            """SELECT collection, record_id, payload, deleted, client_updated_at, seq FROM sync_record
               WHERE user_uid = :uid AND seq > :since ORDER BY seq LIMIT :size"""
        )
            .param("uid", uid).param("since", since).param("size", size + 1)
            .query { rs, _ -> map(rs) }
            .list()
        val page = rows.take(size)
        return PullResult(page, page.lastOrNull()?.seq ?: since, rows.size > size)
    }

    /** Erases everything stored for this user (used by "delete my data" and account deletion). */
    @Transactional
    fun deleteAll(uid: String) {
        db.sql("DELETE FROM sync_record WHERE user_uid = :uid").param("uid", uid).update()
        // The counter is kept: if it restarted at 0, a device that had already synced would miss new changes.
    }

    /** Creates the user's counter row if needed, then locks it until the transaction ends. */
    private fun lockCursor(uid: String): Long {
        db.sql("INSERT INTO sync_cursor (user_uid, last_seq) VALUES (:uid, 0) ON DUPLICATE KEY UPDATE last_seq = last_seq")
            .param("uid", uid).update()
        return db.sql("SELECT last_seq FROM sync_cursor WHERE user_uid = :uid FOR UPDATE")
            .param("uid", uid).query(Long::class.java).single()
    }

    private fun find(uid: String, collection: String, id: String): SyncRecord? = db.sql(
        """SELECT collection, record_id, payload, deleted, client_updated_at, seq FROM sync_record
           WHERE user_uid = :uid AND collection = :collection AND record_id = :id"""
    )
        .param("uid", uid).param("collection", collection).param("id", id)
        .query { rs, _ -> map(rs) }
        .list().firstOrNull()

    private fun map(rs: ResultSet) = SyncRecord(
        rs.getString("collection"), rs.getString("record_id"),
        rs.getString("payload")?.let { json.readTree(it) },
        rs.getBoolean("deleted"), rs.getLong("client_updated_at"), rs.getLong("seq")
    )

    /** Checked on every call so a block an admin makes takes effect immediately, not just at the next sign-in. */
    private fun requireNotBlocked(uid: String) {
        val status = accounts.status(uid)
        if (status.blocked) throw AccountBlockedException(status.blockReason)
    }

    private fun validate(c: Change) {
        if (c.collection !in COLLECTIONS) throw SyncRequestException("Unknown collection: ${c.collection.take(40)}")
        if (!ID.matches(c.id)) throw SyncRequestException("A record id must be 1-100 letters, digits or . _ : | -")
        if (c.updatedAt <= 0) throw SyncRequestException("updatedAt must be a time in epoch milliseconds.")
        if (!c.deleted) {
            val payload = c.payload
            if (payload == null || !payload.isObject) throw SyncRequestException("payload must be a JSON object.")
            if (json.writeValueAsString(payload).length > MAX_PAYLOAD_CHARS) throw SyncRequestException("payload is too large.")
        }
    }

    companion object {
        const val MAX_BATCH = 500
        const val MAX_PAYLOAD_CHARS = 64_000
        private val ID = Regex("[A-Za-z0-9._:|-]{1,100}")

        /** The kinds of data the Android app keeps for a user today. Floor-plan photos are files and are not covered yet. */
        val COLLECTIONS = setOf(
            "setting", "birth_profile", "person", "habit", "japa", "custom_reminder",
            "vastu_property", "vastu_room", "vastu_assessment", "vastu_floor_plan", "vastu_floor_plan_pin"
        )
    }
}
