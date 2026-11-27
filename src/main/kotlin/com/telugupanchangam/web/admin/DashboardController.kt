package com.telugupanchangam.web.admin

import com.telugupanchangam.web.account.AccountService
import com.telugupanchangam.web.release.DownloadLogService
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam

/** Traffic analytics (page views) and the admin push-notification composer — the Android bell icon shows these. */
@Controller
class DashboardController(
    private val pageViews: PageViewService,
    private val accounts: AccountService,
    private val messages: MessageService,
    private val downloadLogs: DownloadLogService
) {
    @GetMapping("/admin/dashboard")
    fun page(model: Model): String {
        model.addAttribute("tab", "dashboard")
        model.addAttribute("dailyViews", pageViews.dailyTotals(14))
        model.addAttribute("topPages", pageViews.topPages(14))
        model.addAttribute("viewsToday", pageViews.totalViews(1))
        model.addAttribute("views7d", pageViews.totalViews(7))
        model.addAttribute("views30d", pageViews.totalViews(30))
        model.addAttribute("downloadsByVersion", downloadLogs.perVersion())
        model.addAttribute("recentDownloads", downloadLogs.recent())
        model.addAttribute("downloads7d", downloadLogs.totalDownloads(7))
        val users = accounts.list(null)
        model.addAttribute("totalUsers", users.size)
        model.addAttribute("premiumUsers", users.count { it.premiumUntil != null && it.premiumUntil > System.currentTimeMillis() })
        model.addAttribute("blockedUsers", users.count { it.blocked })
        return "admin/dashboard"
    }

    @PostMapping("/admin/dashboard/notify")
    fun notify(@RequestParam title: String, @RequestParam body: String, model: Model): String {
        val sent = messages.sendPushOnly(title.trim(), body.trim())
        return "redirect:/admin/dashboard?notified=" + sent
    }
}
