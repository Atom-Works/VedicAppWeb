package com.telugupanchangam.web.admin

import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController

data class BellResponse(val unread: Int, val notifications: List<BellNotification>)

/** Backs the bell icon in the site nav: what the signed-in user can see, and marking it read. */
@RestController
class NotificationApiController(
    private val notifications: NotificationService,
    private val accounts: com.telugupanchangam.web.account.AccountService
) {
    @GetMapping("/notifications")
    @ResponseBody
    fun list(@AuthenticationPrincipal principal: Any?): BellResponse {
        val uid = principal as? String ?: return BellResponse(0, emptyList())
        val items = notifications.forUser(uid)
        return BellResponse(items.count { it.unread }, items)
    }

    @PostMapping("/notifications/seen")
    @ResponseBody
    fun markSeen(@AuthenticationPrincipal principal: Any?): Map<String, Boolean> {
        val uid = principal as? String ?: return mapOf("ok" to false)
        val latest = notifications.forUser(uid).maxOfOrNull { it.id }
        if (latest != null) accounts.markNotificationsSeen(uid, latest)
        return mapOf("ok" to true)
    }

    @PostMapping("/notifications/clear")
    @ResponseBody
    fun clear(@AuthenticationPrincipal principal: Any?): Map<String, Boolean> {
        val uid = principal as? String ?: return mapOf("ok" to false)
        notifications.clearAll(uid)
        return mapOf("ok" to true)
    }
}
