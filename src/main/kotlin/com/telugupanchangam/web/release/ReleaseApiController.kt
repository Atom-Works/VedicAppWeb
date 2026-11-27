package com.telugupanchangam.web.release

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

data class ReleaseInfo(val versionName: String, val versionCode: Int, val fileName: String, val uploadedAtEpochMillis: Long, val downloadUrl: String)

/** What the Android app's bell icon polls on launch to know whether a newer build exists. */
@RestController
class ReleaseApiController(private val releases: ReleaseService) {
    @GetMapping("/api/v1/releases/latest")
    fun latest(): ReleaseInfo? = releases.current()?.let {
        ReleaseInfo(it.versionName, it.versionCode, it.fileName, it.uploadedAt.toEpochMilli(), "/download/apk")
    }
}
