package com.telugupanchangam.web.release

import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import java.io.File
import java.nio.file.Files
import java.sql.ResultSet
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

data class Release(val versionName: String, val versionCode: Int, val fileName: String, val uploadedAt: Instant, val fileSize: Long) {
    /** e.g. "5.8 mb" — the only place the download page needs this, so format it here rather than in Thymeleaf. */
    val sizeLabel: String get() = "%.1f mb".format(fileSize / (1024.0 * 1024.0))
}

/**
 * The one signed release APK the admin dashboard publishes and the public download page serves. There is
 * never more than one: an upload replaces both the file on disk and the single metadata row (id = 1).
 */
@Service
class ReleaseService(
    private val db: JdbcClient,
    @Value("\${vedic.releases.path:./releases}") releasesPath: String
) {
    private val clock: Clock = Clock.systemUTC()
    private val dir = File(releasesPath).apply { mkdirs() }
    private val apkFile = File(dir, "latest.apk")

    @Transactional(readOnly = true)
    fun current(): Release? =
        db.sql("SELECT * FROM app_release WHERE id = 1").query { rs, _ -> map(rs) }.list().firstOrNull()

    fun file(): File? = apkFile.takeIf { it.exists() }

    /** Admin action: store the uploaded APK and replace the published version's metadata. */
    @Transactional
    fun publish(versionName: String, versionCode: Int, originalFileName: String, file: MultipartFile) {
        file.inputStream.use { Files.copy(it, apkFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
        db.sql(
            """INSERT INTO app_release (id, version_name, version_code, file_name, file_size, uploaded_at)
               VALUES (1, :name, :code, :fileName, :size, :now)
               ON DUPLICATE KEY UPDATE version_name = :name, version_code = :code, file_name = :fileName, file_size = :size, uploaded_at = :now"""
        ).param("name", versionName).param("code", versionCode)
            .param("fileName", originalFileName).param("size", file.size).param("now", clock.instant()).update()
    }

    /** Admin action: override the published release's displayed details by hand, without touching the
     *  actual APK file — for fixing a typo'd version name or a size that was never captured. */
    @Transactional
    fun updateMetadata(versionName: String, versionCode: Int, fileName: String, fileSizeMb: Double, releaseDate: LocalDate) {
        val uploadedAt = releaseDate.atStartOfDay(clock.zone).toInstant()
        db.sql(
            """UPDATE app_release SET version_name = :name, version_code = :code, file_name = :fileName,
               file_size = :size, uploaded_at = :uploadedAt WHERE id = 1"""
        ).param("name", versionName).param("code", versionCode).param("fileName", fileName)
            .param("size", (fileSizeMb * 1024 * 1024).toLong()).param("uploadedAt", uploadedAt).update()
    }

    private fun map(rs: ResultSet) = Release(
        rs.getString("version_name"), rs.getInt("version_code"), rs.getString("file_name"),
        rs.getTimestamp("uploaded_at").toInstant(), rs.getLong("file_size")
    )
}
