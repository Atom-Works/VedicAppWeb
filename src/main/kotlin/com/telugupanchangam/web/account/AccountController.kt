package com.telugupanchangam.web.account

import com.telugupanchangam.web.security.uid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * What the APK and the website's signed-in pages call right after sign-in, and again now and then
 * (e.g. once a day, or on app start). A blocked account or an expired subscription takes effect the
 * next time this is called — there is nothing on the device that can keep the old answer valid.
 */
@RestController
@RequestMapping("/api/v1/account")
class AccountController(private val accounts: AccountService) {
    @GetMapping("/status")
    fun status(@AuthenticationPrincipal user: Jwt): AccountStatus =
        accounts.touch(user.uid, user.getClaimAsString("email"))
}
