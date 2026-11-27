package com.telugupanchangam.web.account

import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

/** The profile avatar in the site nav: upload (from the crop modal in site.js) and serve-back-to-self. */
@RestController
class ProfileController(private val images: ProfileImageService) {

    @GetMapping("/profile/image/me")
    fun myImage(@AuthenticationPrincipal principal: Any?): ResponseEntity<ByteArray> {
        val uid = principal as? String ?: return ResponseEntity.notFound().build()
        val file = images.file(uid) ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok()
            // Always re-fetch: the uid-keyed file can change at any time, and the URL never changes to tell the
            // browser that (the modal only appends ?t=... on its own <img>, not on a fresh page load).
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .contentType(MediaType.IMAGE_JPEG)
            .body(file.readBytes())
    }

    @PostMapping("/profile/image")
    @ResponseBody
    fun upload(@AuthenticationPrincipal principal: Any?, @RequestParam file: MultipartFile): ResponseEntity<Map<String, Boolean>> {
        val uid = principal as? String ?: return ResponseEntity.status(401).body(mapOf("ok" to false))
        val result = runCatching { images.save(uid, file.bytes) }
        return result.fold(
            onSuccess = { ResponseEntity.ok(mapOf("ok" to true)) },
            onFailure = { ResponseEntity.badRequest().body(mapOf("ok" to false)) }
        )
    }
}
