package com.telugupanchangam.web.admin

import com.telugupanchangam.web.account.AccountService
import com.telugupanchangam.web.release.DownloadLogService
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam

/** Traffic analytics (page views), the account overview, and the admin push-notification composer — merged
 *  into one page since they were three thin pages of the same "how's the product doing" information. */
@Controller
class DashboardController(
    private val pageViews: PageViewService,
    private val accounts: AccountService,
    private val messages: MessageService,
    private val downloadLogs: DownloadLogService,
    private val cleanup: ServerCleanupService,
    private val releases: com.telugupanchangam.web.release.ReleaseService
) {
    @PostMapping("/admin/dashboard/clean")
    fun clean(): String {
        cleanup.request()
        return "redirect:/admin/dashboard#server"
    }

    @GetMapping("/admin/dashboard")
    fun page(model: Model): String {
        model.addAttribute("tab", "dashboard")
        val daily = pageViews.dailyTotals(14)
        model.addAttribute("dailyViews", daily)
        // The tallest bar fills the chart; never zero, so the template can divide by it.
        model.addAttribute("maxViews", maxOf(1, daily.maxOfOrNull { it.views }?.toInt() ?: 1))
        model.addAttribute("release", releases.current())
        model.addAttribute("today", java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))
            .format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.ENGLISH)))
        model.addAttribute("topPages", pageViews.topPages(14))
        model.addAttribute("viewsToday", pageViews.totalViews(1))
        model.addAttribute("views7d", pageViews.totalViews(7))
        model.addAttribute("views30d", pageViews.totalViews(30))
        model.addAttribute("recentDownloads", downloadLogs.recent())
        model.addAttribute("downloads7d", downloadLogs.totalDownloads(7))
        val users = accounts.list(null)
        // Recent downloads only stores the Firebase uid; show the email people actually recognise instead.
        model.addAttribute("uidToEmail", users.associate { it.uid to (it.email ?: it.uid) })
        model.addAttribute("totalUsers", users.size)
        model.addAttribute("blockedUsers", users.count { it.blocked })
        model.addAttribute("recentUsers", users.take(8))
        model.addAttribute("recentMessages", messages.history(5))
        val downloadsByVersion = downloadLogs.perVersion()
        model.addAttribute("downloadsByVersion", downloadsByVersion)
        model.addAttribute("maxVersionDownloads", downloadsByVersion.maxOfOrNull { it.downloads } ?: 1)
        model.addAttribute("server", cleanup.status())
        return "admin/dashboard"
    }

    @PostMapping("/admin/dashboard/notify")
    fun notify(@RequestParam body: String, model: Model): String {
        val sent = messages.sendPushOnly(APP_NAME, body.trim())
        return "redirect:/admin/dashboard?notified=" + sent
    }
}
