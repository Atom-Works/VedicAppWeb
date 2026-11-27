package com.telugupanchangam.web.admin

import com.telugupanchangam.web.account.AccountService
import com.telugupanchangam.web.security.uid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** The Android bell icon: same data as the website bell ([NotificationApiController]), just reached with
 *  the app's bearer token instead of a session cookie. */
@RestController
@RequestMapping("/api/v1/notifications")
class NotificationRestController(private val notifications: NotificationService, private val accounts: AccountService) {
    @GetMapping
    fun list(@AuthenticationPrincipal user: Jwt): BellResponse {
        val items = notifications.forUser(user.uid)
        return BellResponse(items.count { it.unread }, items)
    }

    @PostMapping("/seen")
    fun markSeen(@AuthenticationPrincipal user: Jwt): Map<String, Boolean> {
        val latest = notifications.forUser(user.uid).maxOfOrNull { it.id }
        if (latest != null) accounts.markNotificationsSeen(user.uid, latest)
        return mapOf("ok" to true)
    }

    @PostMapping("/clear")
    fun clear(@AuthenticationPrincipal user: Jwt): Map<String, Boolean> {
        notifications.clearAll(user.uid)
        return mapOf("ok" to true)
    }
}
