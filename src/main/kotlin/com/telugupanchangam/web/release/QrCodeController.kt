package com.telugupanchangam.web.release

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The "scan to download" picture. It is drawn from the published release, so every upload gives a new code:
 * the link inside carries that release's build number and upload time. Scanning it opens the download page,
 * which still asks the person to sign in.
 */
@RestController
class QrCodeController(
    private val releases: ReleaseService,
    @Value("\${vedic.site-url:https://vedicapp.co.in}") private val siteUrl: String
) {
    // Not under /download/**: that needs a signed-in session, and this picture is shown to visitors.
    @GetMapping("/app-qr.svg", produces = ["image/svg+xml"])
    fun qr(): ResponseEntity<String> {
        val release = releases.current() ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok().cacheControl(CacheControl.noCache()).body(svg(link(release)))
    }

    fun link(release: Release) = "$siteUrl/download?v=${release.versionCode}-${release.uploadedAt.epochSecond}"

    private fun svg(text: String): String {
        // Asking for size 0 gives one cell per module, including the white border scanners need.
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
        val path = StringBuilder()
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) if (matrix.get(x, y)) path.append("M$x ${y}h1v1h-1z")
        return """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${matrix.width} ${matrix.height}" shape-rendering="crispEdges">""" +
            """<rect width="100%" height="100%" fill="#fff"/><path fill="#000" d="$path"/></svg>"""
    }
}
