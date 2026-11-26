package com.telugupanchangam.web.sync

import com.telugupanchangam.web.security.uid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

data class PushRequest(val changes: List<Change>)

/** The sync API used by the Android app (and later by the website's own signed-in pages). */
@RestController
@RequestMapping("/api/v1/sync")
class SyncController(private val sync: SyncService) {
    @GetMapping
    fun pull(
        @AuthenticationPrincipal user: Jwt,
        @RequestParam(defaultValue = "0") since: Long,
        @RequestParam(defaultValue = "500") limit: Int
    ): PullResult = sync.pull(user.uid, since, limit)

    @PostMapping
    fun push(@AuthenticationPrincipal user: Jwt, @RequestBody request: PushRequest): PushResult =
        sync.push(user.uid, request.changes)

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteAll(@AuthenticationPrincipal user: Jwt) = sync.deleteAll(user.uid)

    @ExceptionHandler(SyncRequestException::class)
    fun badRequest(e: SyncRequestException): ResponseEntity<Map<String, String?>> =
        ResponseEntity.badRequest().body(mapOf("error" to e.message))

    @ExceptionHandler(AccountBlockedException::class)
    fun blocked(e: AccountBlockedException): ResponseEntity<Map<String, String?>> =
        ResponseEntity.status(HttpStatus.FORBIDDEN).body(mapOf("error" to "blocked", "reason" to e.reason))
}
