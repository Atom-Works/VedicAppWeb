package com.telugupanchangam.web.account

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.io.File

/**
 * One profile photo per user, stored as a plain JPEG file named by uid — no DB row needed, since the
 * upload modal (see site.js) always exports a small cropped/rotated JPEG client-side, already under 1 MB.
 */
@Service
class ProfileImageService(@Value("\${vedic.profiles.path:./profiles}") path: String) {
    private val dir = File(path).apply { mkdirs() }

    fun file(uid: String): File? = File(dir, fileName(uid)).takeIf { it.exists() }

    /** Server-side backstop: the client already keeps this small, but never trust that alone. */
    fun save(uid: String, bytes: ByteArray) {
        require(bytes.isNotEmpty() && bytes.size <= 1_000_000) { "Image must be under 1 MB." }
        File(dir, fileName(uid)).writeBytes(bytes)
    }

    // Firebase uids are already alphanumeric, but this keeps a bad/forged principal from ever becoming a path.
    private fun fileName(uid: String) = uid.filter { it.isLetterOrDigit() }.take(128).ifEmpty { "unknown" } + ".jpg"
}
