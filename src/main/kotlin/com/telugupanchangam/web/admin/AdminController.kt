package com.telugupanchangam.web.admin

import com.telugupanchangam.app.core.special.DaySpecials
import com.telugupanchangam.app.core.ui.Fmt
import com.telugupanchangam.engine.core.Names
import com.telugupanchangam.web.account.AccountService
import com.telugupanchangam.web.account.ProfileImageService
import com.telugupanchangam.web.pages.CalendarCell
import com.telugupanchangam.web.pages.DayPageBuilder
import com.telugupanchangam.web.pages.FestivalMonth
import com.telugupanchangam.web.pages.FestivalRow
import com.telugupanchangam.web.pages.NamedNote
import com.telugupanchangam.web.panchang.PanchangService
import com.telugupanchangam.web.panchang.Place
import com.telugupanchangam.web.release.DownloadLogService
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import com.telugupanchangam.web.pages.Ui
import com.telugupanchangam.engine.core.DayInsights
import com.telugupanchangam.engine.core.TimeRange
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException

/**
 * The whole admin dashboard: user management, messaging, and every panchangam view
 * (Today, Calendar, Festivals, Good Times) that used to be public pages. There is no public site any
 * more — this is the only place any of it is shown, reachable only after the login
 * [com.telugupanchangam.web.security.SecurityConfig] puts in front of every admin path.
 *
 * The panchangam views (under /panchang) follow the visitor's chosen city and language, see [Ui].
 */
@Controller
class AdminController(
    private val accounts: AccountService,
    private val messages: MessageService,
    private val panchang: PanchangService,
    private val profileImages: ProfileImageService,
    private val downloadLogs: DownloadLogService
) {
    private fun today(place: Place): LocalDate = LocalDate.now(place.zone)

    // Overview used to be its own thin page; it's now a section of Dashboard, which is where everything
    // it showed (user counts, recently seen, recent messages) already lives or has been added.
    @GetMapping("/admin")
    fun overview(): String = "redirect:/admin/dashboard"

    @GetMapping("/admin/users")
    fun users(@RequestParam(required = false) q: String?, model: Model): String {
        model.addAttribute("tab", "users")
        model.addAttribute("q", q.orEmpty())
        model.addAttribute("users", accounts.list(q))
        return "admin/users"
    }

    @GetMapping("/admin/users/{uid}/photo")
    fun userPhoto(@PathVariable uid: String): ResponseEntity<ByteArray> {
        val image = profileImages.read(uid) ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").contentType(MediaType.IMAGE_JPEG).body(image)
    }

    @GetMapping("/admin/users/{uid}")
    fun userDetail(@PathVariable uid: String, model: Model): String {
        val user = accounts.find(uid) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        model.addAttribute("tab", "users")
        model.addAttribute("u", user)
        model.addAttribute("downloads", downloadLogs.forUser(uid))
        return "admin/user-detail"
    }

    @PostMapping("/admin/users/{uid}/block")
    fun block(@PathVariable uid: String, @RequestParam reason: String?): String {
        accounts.setBlocked(uid, true, reason)
        return "redirect:/admin/users"
    }

    @PostMapping("/admin/users/{uid}/unblock")
    fun unblock(@PathVariable uid: String): String {
        accounts.setBlocked(uid, false, null)
        return "redirect:/admin/users"
    }

    @GetMapping("/admin/messages")
    fun messagesPage(model: Model): String {
        model.addAttribute("tab", "messages")
        model.addAttribute("history", messages.history(200))
        addRecipients(model)
        return "admin/messages"
    }

    /**
     * One send for everything: the message always goes to the bells (website and app, including the sender's own)
     * and pops up on phones; ticking "email" also mails it.
     */
    @PostMapping("/admin/messages")
    fun send(
        @RequestParam body: String, @RequestParam target: MessageTarget,
        @RequestParam(required = false) targetUid: String?, @RequestParam(required = false) subject: String?,
        @RequestParam(defaultValue = "false") email: Boolean, model: Model
    ): String {
        val title = subject?.trim().orEmpty().ifEmpty { APP_NAME }
        if (email) {
            runCatching { messages.send(title, body.trim(), target, targetUid) }
                .onSuccess { model.addAttribute("result", it) }
                .onFailure { model.addAttribute("error", it.message) }
        } else {
            runCatching { messages.sendInApp(title, body.trim(), target, targetUid, null) }
                .onSuccess { model.addAttribute("pushed", it) }
                .onFailure { model.addAttribute("error", it.message) }
        }
        model.addAttribute("tab", "messages")
        model.addAttribute("history", messages.history(200))
        addRecipients(model)
        return "admin/messages"
    }

    /** The people who can be picked as "One user", and their emails for naming them in the log. */
    private fun addRecipients(model: Model) {
        val users = accounts.list(null)
        model.addAttribute("users", users)
        model.addAttribute("emails", users.associate { it.uid to (it.email ?: it.uid) })
    }

    // Notification Logs used to be its own page; it's now the log section of Messages.
    @GetMapping("/admin/notification-logs")
    fun notificationLogs(): String = "redirect:/admin/messages"

    @PostMapping("/admin/notification-logs/{id}/delete")
    fun deleteNotificationLog(@PathVariable id: Long): String {
        messages.delete(id)
        return "redirect:/admin/messages"
    }

    @PostMapping("/admin/notification-logs/delete-bulk")
    fun deleteNotificationLogsBulk(@RequestParam(required = false) ids: List<Long>?): String {
        messages.deleteMany(ids.orEmpty())
        return "redirect:/admin/messages"
    }

    // ---- panchangam views, moved in from the old public site --------------------------------------

    @GetMapping("/panchang/today")
    fun todayPage(@ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model) = dayPage(today(ui.place), ui, model)

    @GetMapping("/panchang/day/{date}")
    fun dayPage(@PathVariable date: String, @ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model) = dayPage(parseDate(date), ui, model)

    private fun dayPage(date: LocalDate, ui: Ui, model: Model): String {
        val place = ui.place
        val flags = ui.flags
        val lang = ui.lang
        val p = panchang.day(place, date, flags)
        val festivals = panchang.festivals(place, YearMonth.from(date), flags)[date].orEmpty()
        val builder = DayPageBuilder(p, lang, ui.s)
        val isToday = date == today(place)
        model.addAttribute("tab", "today")
        // Only for someone who has told us their birth star and rashi.
        if (ui.janmaNakshatra >= 0 && ui.janmaRashi >= 0) {
            fun row(title: String, range: TimeRange, good: Boolean) =
                BalamRow(title, Fmt.range(range.start, range.end, date, lang), good, if (good) ui.s.good else ui.s.bad)
            model.addAttribute("taraRows", DayInsights.taraSlots(p, ui.janmaNakshatra).map {
                row("${Names.nakshatra(it.nakshatra, lang)} · ${it.tara.label(lang)}", it.range, it.tara.good)
            })
            model.addAttribute("chandraRows", DayInsights.chandraSlots(p, ui.janmaRashi).map {
                row("${Names.rashi(it.moonRashi, lang).substringBefore(" (")} · ${it.house}", it.range, it.good)
            })
        }
        model.addAttribute("isToday", isToday)
        model.addAttribute("hero", builder.hero(festivals))
        model.addAttribute("polar", p.polarFallback)
        model.addAttribute("sky", builder.skyTimes())
        model.addAttribute("detailGroups", builder.details().groups())
        model.addAttribute("elementGroups", builder.elements().groups())
        val (good, avoid) = builder.timings().groups().partition { it.marker == "good" }
        model.addAttribute("goodTimes", good)
        model.addAttribute("avoidTimes", avoid)
        model.addAttribute("iso", date.toString())
        model.addAttribute("minDate", PanchangService.SUPPORTED_DATES.start.toString())
        model.addAttribute("maxDate", PanchangService.SUPPORTED_DATES.endInclusive.toString())
        model.addAttribute("special", DaySpecials.of(p, lang))
        model.addAttribute("festivals", festivals.map { NamedNote(it.name(lang), if (ui.te && it.noteTe.isNotBlank()) it.noteTe else it.noteEn) })
        model.addAttribute("nextDays", if (isToday) nextSpecialDays(date, ui) else emptyList<com.telugupanchangam.web.pages.NextDay>())
        model.addAttribute("prevIso", neighbour(date.minusDays(1)))
        model.addAttribute("nextIso", neighbour(date.plusDays(1)))
        return "admin/day"
    }

    /** The next Amavasya, Pournami, Ekadashi, Sankashti and Pradosham. Three months always hold one of each. */
    private fun nextSpecialDays(from: LocalDate, ui: Ui): List<com.telugupanchangam.web.pages.NextDay> {
        val place = ui.place
        val flags = ui.flags
        val lang = ui.lang
        val ahead = (0L..2L).flatMap { panchang.observances(place, YearMonth.from(from).plusMonths(it), flags).entries }
            .filter { !it.key.isBefore(from) }
            .sortedBy { it.key }
        return PanchangService.OBSERVANCE_CATEGORIES.mapNotNull { category ->
            ahead.firstNotNullOfOrNull { (date, rules) -> rules.firstOrNull { it.category == category }?.let { date to it } }
        }.sortedBy { it.first }.map { (date, rule) ->
            com.telugupanchangam.web.pages.NextDay(rule.name(lang), Fmt.dateLong(date, lang), date.toString(), java.time.temporal.ChronoUnit.DAYS.between(from, date))
        }
    }

    @GetMapping("/panchang/calendar")
    fun calendar(@RequestParam(required = false) month: String?, @ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model): String {
        val place = ui.place
        val flags = ui.flags
        val lang = ui.lang
        val now = today(place)
        val ym = month?.let(::parseMonth) ?: YearMonth.from(now)
        val festivals = panchang.festivals(place, ym, flags)
        val observances = panchang.observances(place, ym, flags)
        val cells = (1..ym.lengthOfMonth()).map { d ->
            val date = ym.atDay(d)
            val p = panchang.day(place, date, flags)
            val categories = observances[date].orEmpty().map { it.category }
            CalendarCell(
                d, date.toString(), Names.tithi(p.tithiAtSunrise, lang), Names.nakshatra(p.nakshatraAtSunrise, lang),
                festivals[date].orEmpty().map { it.name(lang) }, date == now,
                listOf("pournami", "amavasya", "ekadashi").firstOrNull { it in categories }.orEmpty(),
                ui.s.weekdaysShort[date.dayOfWeek.value % 7]
            )
        }
        model.addAttribute("tab", "calendar")
        model.addAttribute("heading", Fmt.monthYear(ym, lang))
        model.addAttribute("month", ym.toString())
        model.addAttribute("weekdays", ui.s.weekdaysShort)
        model.addAttribute("cells", cells)
        // Empty boxes before the 1st, in a week that starts on Sunday.
        model.addAttribute("blanks", (1..ym.atDay(1).dayOfWeek.value % 7).toList())
        model.addAttribute("prevMonth", ym.minusMonths(1).takeIf { it.atDay(1) in PanchangService.SUPPORTED_DATES }?.toString())
        model.addAttribute("nextMonth", ym.plusMonths(1).takeIf { it.atDay(1) in PanchangService.SUPPORTED_DATES }?.toString())
        return "admin/calendar"
    }

    @GetMapping("/panchang/festivals")
    fun festivals(@RequestParam(required = false) year: Int?, @ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model): String {
        val place = ui.place
        val flags = ui.flags
        val lang = ui.lang
        val now = today(place)
        val y = year ?: now.year
        if (y !in SUPPORTED_YEARS) notFound()
        val months = (1..12).map { m ->
            val ym = YearMonth.of(y, m)
            FestivalMonth(
                Fmt.monthYear(ym, lang),
                panchang.festivals(place, ym, flags).map { (date, rules) ->
                    FestivalRow(
                        date.toString(), Fmt.dateShort(date, lang), Names.vara(date.dayOfWeek.value % 7, lang),
                        rules.map { NamedNote(it.name(lang), if (ui.te && it.noteTe.isNotBlank()) it.noteTe else it.noteEn) },
                        date.isBefore(now)
                    )
                }
            )
        }.filter { it.rows.isNotEmpty() }
        model.addAttribute("tab", "festivals")
        model.addAttribute("year", y)
        model.addAttribute("prevYear", (y - 1).takeIf { it in SUPPORTED_YEARS })
        model.addAttribute("nextYear", (y + 1).takeIf { it in SUPPORTED_YEARS })
        model.addAttribute("months", months)
        return "admin/festivals"
    }

    @GetMapping("/panchang/timings")
    fun timings(@RequestParam(required = false) date: String?, @ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model): String {
        val place = ui.place
        val flags = ui.flags
        val lang = ui.lang
        val now = ZonedDateTime.now(place.zone)
        val d = date?.takeIf { it.isNotBlank() }?.let(::parseDate) ?: now.toLocalDate()
        val p = panchang.day(place, d, flags)
        model.addAttribute("tab", "timings")
        model.addAttribute("heading", Fmt.dateLong(d, lang))
        model.addAttribute("iso", d.toString())
        model.addAttribute("groups", DayPageBuilder(p, lang, ui.s).slotGroups(now))
        return "admin/timings"
    }

    private fun neighbour(date: LocalDate): String? = date.takeIf { it in PanchangService.SUPPORTED_DATES }?.toString()

    private fun parseDate(text: String): LocalDate {
        val date = try { LocalDate.parse(text) } catch (e: DateTimeParseException) { notFound() }
        return if (date in PanchangService.SUPPORTED_DATES) date else notFound()
    }

    private fun parseMonth(text: String): YearMonth {
        val month = try { YearMonth.parse(text) } catch (e: DateTimeParseException) { notFound() }
        return if (month.atDay(1) in PanchangService.SUPPORTED_DATES) month else notFound()
    }

    private fun notFound(): Nothing = throw ResponseStatusException(HttpStatus.NOT_FOUND)

    private companion object {
        val SUPPORTED_YEARS = PanchangService.SUPPORTED_DATES.start.year..PanchangService.SUPPORTED_DATES.endInclusive.year
    }
}

data class BalamRow(val title: String, val time: String, val good: Boolean, val label: String)

/** Formats an epoch-millis field for the dashboard templates; a small helper bean, since Thymeleaf calls
 *  static Kotlin functions awkwardly. */
@org.springframework.stereotype.Component("adminFmt")
class AdminFmt {
    fun date(epochMillis: Long?): String =
        epochMillis?.let { LocalDate.ofInstant(Instant.ofEpochMilli(it), ZoneOffset.UTC).toString() } ?: "–"

    fun dateTime(epochMillis: Long): String =
        java.time.LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)
            .format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm")) + " UTC"
}
