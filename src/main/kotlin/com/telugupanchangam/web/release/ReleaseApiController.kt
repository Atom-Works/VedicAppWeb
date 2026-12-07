package com.telugupanchangam.web.release

import com.telugupanchangam.web.account.AccountService
import com.telugupanchangam.web.security.uid
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.io.FileSystemResource
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

data class ReleaseInfo(val versionName: String, val versionCode: Int, val fileName: String, val uploadedAtEpochMillis: Long, val downloadUrl: String)

/** What the Android app calls from Settings → "Update app": is there a newer build, and if so, the APK itself. */
@RestController
class ReleaseApiController(
    private val releases: ReleaseService,
    private val accounts: AccountService,
    private val downloadLogs: DownloadLogService
) {
    @GetMapping("/api/v1/releases/latest")
    fun latest(): ReleaseInfo? = releases.current()?.let {
        ReleaseInfo(it.versionName, it.versionCode, it.fileName, it.uploadedAt.toEpochMilli(), "/api/v1/releases/apk")
    }

    /** Same file and same rules as the website's /download/apk, for the app's bearer token instead of a browser session. */
    @GetMapping("/api/v1/releases/apk")
    fun apk(@AuthenticationPrincipal user: Jwt, request: HttpServletRequest): ResponseEntity<FileSystemResource> {
        if (accounts.status(user.uid).blocked) return ResponseEntity.status(403).build()
        val file = releases.file() ?: return ResponseEntity.notFound().build()
        releases.current()?.let { runCatching { downloadLogs.record(user.uid, it.versionName, it.versionCode, request.remoteAddr) } }
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("application/vnd.android.package-archive"))
            .body(FileSystemResource(file))
    }
}
