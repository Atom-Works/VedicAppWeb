package com.telugupanchangam.web.account

import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.io.File

/**
 * One profile photo per user, a small JPEG stored in the database (the upload modal, see site.js, always exports
 * a cropped/rotated JPEG under 1 MB). Photos saved as files by earlier versions are still read from [path].
 */
@Service
class ProfileImageService(
    private val db: JdbcClient,
    @Value("\${vedic.profiles.path:./profiles}") path: String
) {
    private val legacyDir = File(path)

    @Transactional(readOnly = true)
    fun read(uid: String): ByteArray? =
        db.sql("SELECT image FROM profile_image WHERE uid = :uid").param("uid", uid)
            .query { rs, _ -> rs.getBytes("image") }.list().firstOrNull()
            ?: File(legacyDir, legacyFileName(uid)).takeIf { it.isFile }?.readBytes()

    /** Server-side backstop: the client already keeps this small, but never trust that alone. */
    @Transactional
    fun save(uid: String, bytes: ByteArray) {
        require(bytes.isNotEmpty() && bytes.size <= 1_000_000) { "Image must be under 1 MB." }
        db.sql(
            """INSERT INTO profile_image (uid, image, updated_at) VALUES (:uid, :image, :now)
               ON DUPLICATE KEY UPDATE image = :image, updated_at = :now"""
        ).param("uid", uid).param("image", bytes).param("now", System.currentTimeMillis()).update()
    }

    // Letters and digits only, so a bad or forged id can never become a path.
    private fun legacyFileName(uid: String) = uid.filter { it.isLetterOrDigit() }.take(128).ifEmpty { "unknown" } + ".jpg"
}
