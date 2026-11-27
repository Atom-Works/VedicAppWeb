package com.telugupanchangam.web.release

import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.multipart.MultipartFile
import java.time.LocalDate

@Controller
class AdminReleaseController(private val releases: ReleaseService, private val notifier: ReleaseNotifier) {
    @GetMapping("/admin/releases")
    fun page(model: Model): String {
        model.addAttribute("tab", "releases")
        model.addAttribute("current", releases.current())
        return "admin/releases"
    }

    @PostMapping("/admin/releases/upload")
    fun upload(
        @RequestParam versionName: String,
        @RequestParam versionCode: Int,
        @RequestParam file: MultipartFile,
        model: Model
    ): String {
        releases.publish(versionName.trim(), versionCode, file.originalFilename ?: "app.apk", file)
        notifier.notifyNewRelease(versionName.trim(), versionCode)
        return "redirect:/admin/releases"
    }

    @PostMapping("/admin/releases/edit")
    fun edit(
        @RequestParam versionName: String,
        @RequestParam versionCode: Int,
        @RequestParam fileName: String,
        @RequestParam fileSizeMb: Double,
        @RequestParam releaseDate: LocalDate,
        model: Model
    ): String {
        releases.updateMetadata(versionName.trim(), versionCode, fileName.trim(), fileSizeMb, releaseDate)
        return "redirect:/admin/releases"
    }
}
