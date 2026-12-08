package com.telugupanchangam.web.admin

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import java.io.File

data class ServerStatus(
    val usedPercent: Int, val freeGb: String, val usedGb: String, val totalGb: String,
    /** Null where the machine has no /proc/meminfo (a Windows development PC). */
    val memoryFreeMb: Long?, val memoryTotalMb: Long?,
    val pending: Boolean, val lastCleanedAt: Long?, val lastResult: String?
)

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
        fun gb(bytes: Long) = String.format(java.util.Locale.ENGLISH, "%.1f", bytes / 1_073_741_824.0)
        // Inside the container this file still reports the whole server's memory.
        val memory = File("/proc/meminfo").takeIf { it.canRead() }?.readLines().orEmpty()
        fun megabytes(key: String) = memory.firstOrNull { it.startsWith("$key:") }?.filter { it.isDigit() }?.toLongOrNull()?.div(1024)
        return db.sql("SELECT requested_at, finished_at, result FROM server_cleanup WHERE id = 1").query { rs, _ ->
            val requested = rs.getLong("requested_at")
            val finished = rs.getLong("finished_at")
            ServerStatus(
                usedPercent, gb(free), gb(total - free), gb(total), megabytes("MemAvailable"), megabytes("MemTotal"), requested > finished, finished.takeIf { it > 0 }, rs.getString("result")
            )
        }.single()
    }

    fun request(now: Long = System.currentTimeMillis()) {
        db.sql("UPDATE server_cleanup SET requested_at = :now WHERE id = 1").param("now", now).update()
    }
}
