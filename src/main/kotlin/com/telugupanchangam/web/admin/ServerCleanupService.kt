package com.telugupanchangam.web.admin

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import java.io.File

data class ServerStatus(val usedPercent: Int, val freeGb: String, val pending: Boolean, val lastCleanedAt: Long?, val lastResult: String?)

/**
 * "Clean server junk". The website runs inside a container and is deliberately given no control over the server:
 * it can only leave a request in the database. deploy/server-cleanup.sh, run every minute on the server, picks it
 * up and removes a fixed list of things (old Docker build files and old deploy backups).
 */
@Service
class ServerCleanupService(private val db: JdbcClient) {
    fun status(): ServerStatus {
        // The container's root folder sits on the server's disk, so these are the server's own numbers.
        val root = File("/")
        val total = root.totalSpace.coerceAtLeast(1)
        val free = root.usableSpace
        val usedPercent = ((total - free) * 100 / total).toInt()
        val freeGb = String.format(java.util.Locale.ENGLISH, "%.1f", free / 1_073_741_824.0)
        return db.sql("SELECT requested_at, finished_at, result FROM server_cleanup WHERE id = 1").query { rs, _ ->
            val requested = rs.getLong("requested_at")
            val finished = rs.getLong("finished_at")
            ServerStatus(usedPercent, freeGb, requested > finished, finished.takeIf { it > 0 }, rs.getString("result"))
        }.single()
    }

    fun request(now: Long = System.currentTimeMillis()) {
        db.sql("UPDATE server_cleanup SET requested_at = :now WHERE id = 1").param("now", now).update()
    }
}
