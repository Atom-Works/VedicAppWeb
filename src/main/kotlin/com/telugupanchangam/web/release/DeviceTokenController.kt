package com.telugupanchangam.web.release

import com.telugupanchangam.web.security.uid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

data class RegisterTokenRequest(val token: String)

/** The Android app calls this once, right after sign-in (and again whenever FCM hands it a refreshed
 *  token) — nothing else about push depends on the app, it's pure bookkeeping for targeted sends. */
@RestController
@RequestMapping("/api/v1/notifications")
class DeviceTokenController(private val tokens: DeviceTokenService) {
    @PostMapping("/register-token")
    fun register(@AuthenticationPrincipal user: Jwt, @RequestBody body: RegisterTokenRequest) {
        tokens.register(user.uid, body.token)
    }
}
