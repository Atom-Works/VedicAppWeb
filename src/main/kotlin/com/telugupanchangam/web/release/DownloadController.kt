package com.telugupanchangam.web.release

import com.telugupanchangam.web.account.AccountService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.io.FileSystemResource
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping

@Controller
class DownloadController(
    private val releases: ReleaseService,
    private val accounts: AccountService,
    private val downloadLogs: DownloadLogService
) {
    @GetMapping("/download")
    fun page(@AuthenticationPrincipal principal: Any?, authentication: Authentication?, model: Model): String {
        val uid = principal as? String ?: return "redirect:/login"
        val status = accounts.status(uid)
        model.addAttribute("blocked", status.blocked)
        model.addAttribute("release", releases.current())
        model.addAttribute("activeNav", "download")
        model.addAttribute("loggedIn", true)
        model.addAttribute("isAdmin", authentication?.authorities?.any { it.authority == "ROLE_ADMIN" } ?: false)
        return "public/download"
    }

    @GetMapping("/download/apk")
    fun apk(@AuthenticationPrincipal principal: Any?, request: HttpServletRequest): ResponseEntity<FileSystemResource> {
        val uid = principal as? String ?: return ResponseEntity.status(401).build()
        if (accounts.status(uid).blocked) return ResponseEntity.status(403).build()
        val file = releases.file() ?: return ResponseEntity.notFound().build()
        val current = releases.current()
        val name = current?.fileName ?: "vedic.apk"
        if (current != null) {
            runCatching { downloadLogs.record(uid, current.versionName, current.versionCode, request.remoteAddr) }
        }
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"$name\"")
            .contentType(MediaType.parseMediaType("application/vnd.android.package-archive"))
            .body(FileSystemResource(file))
    }
}
