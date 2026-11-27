package com.telugupanchangam.web.release

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

data class VersionDownloads(val versionName: String, val downloads: Int)
data class RecentDownload(val userUid: String, val versionName: String, val downloadedAt: Instant)

/** Download history by version — the single `app_release` row only ever holds the current build, so this
 *  table is the only place a count "how many got v1.2 vs v1.3" can come from. */
@Service
class DownloadLogService(private val db: JdbcClient) {
    private val clock: Clock = Clock.systemUTC()

    @Transactional
    fun record(userUid: String, versionName: String, versionCode: Int, ipAddress: String?) {
        db.sql(
            """INSERT INTO download_log (user_uid, version_name, version_code, ip_address, downloaded_at)
               VALUES (:uid, :name, :code, :ip, :now)"""
        ).param("uid", userUid).param("name", versionName).param("code", versionCode)
            .param("ip", ipAddress).param("now", clock.instant()).update()
    }

    @Transactional(readOnly = true)
    fun totalDownloads(days: Int): Int {
        val since = LocalDate.now(clock).minusDays(days - 1L).atStartOfDay(clock.zone).toInstant()
        return db.sql("SELECT COUNT(*) FROM download_log WHERE downloaded_at >= :since")
            .param("since", since).query(Int::class.java).single()
    }

    /** Downloads per version, most-downloaded first — for the Dashboard's bar chart. */
    @Transactional(readOnly = true)
    fun perVersion(limit: Int = 10): List<VersionDownloads> =
        db.sql("SELECT version_name, COUNT(*) AS downloads FROM download_log GROUP BY version_name ORDER BY MIN(downloaded_at) DESC LIMIT :limit")
            .param("limit", limit)
            .query { rs, _ -> VersionDownloads(rs.getString("version_name"), rs.getInt("downloads")) }
            .list()

    /** One user's own download history, for their admin detail page. */
    @Transactional(readOnly = true)
    fun forUser(uid: String, limit: Int = 50): List<RecentDownload> =
        db.sql("SELECT user_uid, version_name, downloaded_at FROM download_log WHERE user_uid = :uid ORDER BY downloaded_at DESC LIMIT :limit")
            .param("uid", uid).param("limit", limit)
            .query { rs, _ -> map(rs) }.list()

    @Transactional(readOnly = true)
    fun recent(limit: Int = 10): List<RecentDownload> =
        db.sql("SELECT user_uid, version_name, downloaded_at FROM download_log ORDER BY downloaded_at DESC LIMIT :limit")
            .param("limit", limit)
            .query { rs, _ -> map(rs) }.list()

    private fun map(rs: ResultSet) = RecentDownload(
        rs.getString("user_uid"), rs.getString("version_name"), rs.getTimestamp("downloaded_at").toInstant()
    )
}
