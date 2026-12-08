package com.telugupanchangam.web.admin

import com.telugupanchangam.app.core.ui.Fmt
import com.telugupanchangam.engine.core.AshtaKuta
import com.telugupanchangam.engine.core.KundliMatch
import com.telugupanchangam.engine.core.Language
import com.telugupanchangam.engine.core.MuhurthamFinder
import com.telugupanchangam.engine.core.MuhurthamRules
import com.telugupanchangam.engine.core.Names
import com.telugupanchangam.engine.core.Numerology
import com.telugupanchangam.engine.core.NumerologyReport
import com.telugupanchangam.engine.core.tier
import com.telugupanchangam.web.panchang.ClockFlags
import com.telugupanchangam.web.panchang.PanchangService
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import com.telugupanchangam.web.pages.Ui
import org.springframework.web.bind.annotation.RequestParam
import java.time.LocalDate

/** The dropdown choices every nakshatra/rashi picker on these pages shares. */
private fun nakshatras(lang: Language) = (0..26).map { it to Names.nakshatra(it, lang) }
private fun rashis(lang: Language) = (0..11).map { it to Names.rashi(it, lang).substringBefore(" (") }

/**
 * The app's three calculators (Numerology, Kundli matching, Muhurtham finder), ported to the dashboard
 * from the engine's own logic — the same numbers the app shows. Forms use GET: nothing here is saved,
 * so a shareable, bookmarkable URL is more useful than CSRF protection a read-only lookup doesn't need.
 */
@Controller
class CalculatorController(private val panchang: PanchangService) {
    private val muhurthamRules: MuhurthamRules by lazy {
        val stream = MuhurthamRules::class.java.getResourceAsStream("/muhurtham.json") ?: error("muhurtham.json missing from the engine resources")
        stream.bufferedReader(Charsets.UTF_8).use { MuhurthamRules.parse(it.readText()) }
    }

    @GetMapping("/panchang/numerology")
    fun numerology(
        @RequestParam(required = false) name: String?, @RequestParam(required = false) dob: String?,
        @ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model
    ): String {
        model.addAttribute("tab", "numerology")
        model.addAttribute("name", name.orEmpty())
        model.addAttribute("dob", dob.orEmpty())
        if (!name.isNullOrBlank() && !dob.isNullOrBlank()) {
            val date = runCatching { LocalDate.parse(dob) }.getOrNull()
            if (date != null) {
                val report: NumerologyReport = Numerology.report(name, date.year, date.monthValue, date.dayOfMonth)
                model.addAttribute("report", report)
            } else {
                model.addAttribute("error", ui.say("Enter a valid date of birth.", "సరైన పుట్టిన తేదీ ఇవ్వండి."))
            }
        }
        return "admin/numerology"
    }

    @GetMapping("/panchang/kundli")
    fun kundli(
        @RequestParam(required = false) gn: Int?, @RequestParam(required = false) gr: Int?,
        @RequestParam(required = false) bn: Int?, @RequestParam(required = false) br: Int?,
        @ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model
    ): String {
        model.addAttribute("tab", "kundli")
        model.addAttribute("nakshatras", nakshatras(ui.lang))
        model.addAttribute("rashis", rashis(ui.lang))
        model.addAttribute("gn", gn); model.addAttribute("gr", gr); model.addAttribute("bn", bn); model.addAttribute("br", br)
        if (gn != null && gr != null && bn != null && br != null) {
            val match: KundliMatch = AshtaKuta.match(gn, gr, bn, br)
            model.addAttribute("match", match)
            model.addAttribute("tier", match.tier)
        }
        return "admin/kundli"
    }

    @GetMapping("/panchang/muhurtham")
    fun muhurtham(
        @RequestParam(required = false) purpose: String?, @RequestParam(defaultValue = "30") days: Int,
        @ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model
    ): String {
        val place = ui.place
        val flags = ClockFlags()
        model.addAttribute("tab", "muhurtham")
        model.addAttribute("purposes", muhurthamRules.purposes)
        model.addAttribute("purpose", purpose.orEmpty())
        model.addAttribute("days", days.coerceIn(1, 90))
        val chosen = muhurthamRules.purposes.firstOrNull { it.id == purpose }
        if (chosen != null) {
            val from = LocalDate.now(place.zone)
            val to = from.plusDays(days.coerceIn(1, 90).toLong())
            val finder = MuhurthamFinder(chosen, muhurthamRules.minWindowMinutes) { panchang.day(place, it, flags) }
            val results = finder.find(from, to).map { day ->
                mapOf(
                    "date" to Fmt.dateLong(day.date, ui.lang),
                    "windows" to day.windows.map { w ->
                        Fmt.range(w.range.start, w.range.end, day.date, ui.lang) +
                            if (w.coversAbhijit) ui.say(" (includes Abhijit)", " (అభిజిత్ సహా)") else ""
                    }
                )
            }
            model.addAttribute("results", results)
        }
        return "admin/muhurtham"
    }
}
