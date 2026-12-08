package com.telugupanchangam.web.admin

import com.telugupanchangam.engine.astro.Varga
import com.telugupanchangam.engine.core.BirthChart
import com.telugupanchangam.engine.core.BirthChartCalculator
import com.telugupanchangam.engine.core.Language
import com.telugupanchangam.engine.core.LifeReport
import com.telugupanchangam.engine.core.LifeText
import com.telugupanchangam.engine.core.LifeTopic
import com.telugupanchangam.engine.core.Location
import com.telugupanchangam.engine.core.Names
import com.telugupanchangam.engine.core.Outlook
import com.telugupanchangam.engine.core.PlanetPosition
import com.telugupanchangam.engine.core.parseAstroRules
import com.telugupanchangam.web.panchang.Place
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TopicLine(val name: String, val outlook: String, val tag: String, val line: String)
data class SubRow(val name: String, val dates: String, val ages: String, val summary: String, val now: Boolean)
data class PeriodRow(
    val name: String, val dates: String, val ages: String, val now: Boolean,
    val topics: List<TopicLine>, val classical: List<String>, val subs: List<SubRow>
)
data class PlanetRow(val name: String, val sign: String, val star: String)
data class LifeResult(
    val heading: String, val note: String, val needTime: String?, val lagna: String, val rashi: String, val star: String,
    val planets: List<PlanetRow>, val periods: List<PeriodRow>, val wheels: String
)

/**
 * Birth chart (3D chakram) and the life report from birth to 100 years, worked out by the same engine as the app.
 * The form is sent by POST so a person's birth details never appear in a web address or server access log,
 * and nothing is saved.
 */
@Controller
class LifeReportController {
    private val rules by lazy {
        val stream = javaClass.getResourceAsStream("/shared/astro_rules.txt") ?: error("astro_rules.txt missing from the build")
        stream.bufferedReader(Charsets.UTF_8).useLines { parseAstroRules(it) }
    }

    /** "City, CC" to where it is. The file lists the biggest cities first, so the first of a repeated name wins. */
    private val cities: Map<String, Location> by lazy {
        val stream = javaClass.getResourceAsStream("/shared/cities.tsv") ?: error("cities.tsv missing from the build")
        val found = LinkedHashMap<String, Location>()
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { it.split('\t') }.filter { it.size >= 5 }.forEach { c ->
                found.putIfAbsent("${c[0]}, ${c[1]}", Location(c[2].toDouble(), c[3].toDouble(), ZoneId.of(c[4])))
            }
        }
        found
    }

    private val defaultCity = "${Place.Hyderabad.name}, IN"

    @GetMapping("/panchang/life-report")
    fun form(model: Model): String = page(model, "", "", "", defaultCity, "en")

    @PostMapping("/panchang/life-report")
    fun report(
        @RequestParam(defaultValue = "") name: String, @RequestParam(defaultValue = "") date: String,
        @RequestParam(defaultValue = "") time: String, @RequestParam(defaultValue = "") city: String,
        @RequestParam(defaultValue = "en") lang: String, model: Model
    ): String {
        val view = page(model, name, date, time, city, lang)
        val day = runCatching { LocalDate.parse(date) }.getOrNull()
        val clock = if (time.isBlank()) null else runCatching { LocalTime.parse(time) }.getOrNull()
        val location = find(city)
        val error = when {
            day == null || day.year < 1900 || day.isAfter(LocalDate.now()) -> "Enter a date of birth between 1900 and today."
            time.isNotBlank() && clock == null -> "Enter the birth time like 14:30, or leave it empty."
            location == null -> "City not found. Pick one from the list."
            else -> null
        }
        if (error != null) {
            model.addAttribute("error", error)
            return view
        }
        val (instant, timeKnown) = BirthChartCalculator.instantFor(day!!, clock, location!!)
        val chart = BirthChartCalculator.compute(instant, location, timeKnown)
        model.addAttribute("result", result(chart, name.trim(), if (lang == "te") Language.TELUGU else Language.ENGLISH))
        return view
    }

    private fun page(model: Model, name: String, date: String, time: String, city: String, lang: String): String {
        model.addAttribute("tab", "life")
        model.addAttribute("name", name)
        model.addAttribute("date", date)
        model.addAttribute("time", time)
        model.addAttribute("city", city)
        model.addAttribute("lang", lang)
        model.addAttribute("cities", cities.keys)
        model.addAttribute("today", LocalDate.now().toString())
        return "admin/life-report"
    }

    private fun find(city: String): Location? {
        val wanted = city.trim()
        if (wanted.isEmpty()) return null
        return cities[wanted]
            ?: cities.entries.firstOrNull { it.key.equals(wanted, true) || it.key.substringBefore(',').equals(wanted, true) }?.value
    }

    private fun result(chart: BirthChart, name: String, lang: Language): LifeResult {
        val te = lang == Language.TELUGU
        val zone = chart.location.zone
        val format = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
        val now = Instant.now()
        fun dates(from: Instant, to: Instant) = "${from.atZone(zone).format(format)} – ${to.atZone(zone).format(format)}"
        fun ages(from: Int, to: Int) = if (te) "వయసు $from–$to" else "age $from–$to"
        fun running(from: Instant, to: Instant) = !now.isBefore(from) && now.isBefore(to)
        fun sign(i: Int) = Names.rashi(i, lang).substringBefore(" (")
        fun star(p: PlanetPosition) = "${Names.nakshatra(p.nakshatraIndex, lang)} – ${p.pada}"

        val periods = LifeReport.of(chart, rules).map { p ->
            PeriodRow(
                Names.graha(p.planet, lang), dates(p.start, p.end), ages(p.fromAge, p.toAge), running(p.start, p.end),
                topics = p.outlook.map { (topic, outlook) ->
                    TopicLine(
                        LifeText.topic(topic, p.studyYears, lang), LifeText.outlook(outlook, lang), tag(outlook),
                        LifeText.line(topic, outlook, p.studyYears, lang)
                    )
                },
                classical = p.classical.map { "${it.text(te)} (${it.ref})" },
                subs = p.subs.map { s ->
                    SubRow(
                        Names.graha(s.planet, lang), dates(s.start, s.end), ages(s.fromAge, s.toAge),
                        summary(s.outlook, p.studyYears, lang), running(s.start, s.end)
                    )
                }
            )
        }
        val moon = chart.planets.first { it.name == "Moon" }
        return LifeResult(
            heading = if (name.isEmpty()) LifeText.title(lang) else "$name · ${LifeText.title(lang)}",
            note = LifeText.note(lang),
            needTime = if (chart.timeKnown) null else LifeText.needTime(lang),
            lagna = sign(chart.ascendantSign), rashi = sign(moon.signIndex), star = star(moon),
            planets = chart.planets.map { PlanetRow(Names.graha(it.name, lang), sign(it.signIndex), star(it)) },
            periods = periods,
            wheels = wheels(chart, lang)
        )
    }

    private fun tag(outlook: Outlook) = when (outlook) {
        Outlook.GOOD -> "good"
        Outlook.CARE -> "bad"
        Outlook.STEADY -> "plain"
    }

    private fun summary(outlook: Map<LifeTopic, Outlook>, study: Boolean, lang: Language): String {
        if (outlook.isEmpty()) return ""
        return listOf(Outlook.GOOD, Outlook.CARE).mapNotNull { level ->
            val topics = outlook.filterValues { it == level }.keys
            if (topics.isEmpty()) null
            else "${LifeText.outlook(level, lang)}: ${topics.joinToString { LifeText.topic(it, study, lang) }}"
        }.joinToString(" · ").ifEmpty { LifeText.outlook(Outlook.STEADY, lang) }
    }

    /** What /js/chakra.js needs to draw each of the five charts. */
    private fun wheels(chart: BirthChart, lang: Language): String {
        val te = lang == Language.TELUGU
        val short = if (te) SHORT_TE else SHORT_EN
        val moon = chart.planets.first { it.name == "Moon" }
        val sun = chart.planets.first { it.name == "Sun" }
        fun wheel(title: String, asc: Int, label: String, skip: String?, signOf: (PlanetPosition) -> Int) = mapOf(
            "title" to title, "asc" to asc, "label" to label,
            "marks" to (0..11).map { s ->
                chart.planets.filter { it.name != skip && signOf(it) == s }.map { p ->
                    val back = p.retrograde && p.name != "Rahu" && p.name != "Ketu"
                    short.getValue(p.name) + if (back) "*" else ""
                }
            }
        )
        val lagna = if (te) "ల" else "Lg"
        val charts = listOf(
            wheel("Lagna", chart.ascendantSign, lagna, null) { it.signIndex },
            wheel("Chandra (Moon)", moon.signIndex, short.getValue("Moon"), "Moon") { it.signIndex },
            wheel("Surya (Sun)", sun.signIndex, short.getValue("Sun"), "Sun") { it.signIndex },
            wheel("Navamsa (D9)", chart.ascendantNavamsaSign, lagna, null) { it.navamsaSign },
            wheel("Dasamsa (D10)", Varga.dasamsaSign(chart.ascendantSidereal), lagna, null) { Varga.dasamsaSign(it.siderealLon) }
        )
        val signs = (0..11).map { Names.rashi(it, lang).substringBefore(" (") }
        return ObjectMapper().writeValueAsString(mapOf("signs" to signs, "charts" to charts))
    }

    private companion object {
        val SHORT_EN = mapOf(
            "Sun" to "Su", "Moon" to "Mo", "Mercury" to "Me", "Venus" to "Ve", "Mars" to "Ma",
            "Jupiter" to "Ju", "Saturn" to "Sa", "Rahu" to "Ra", "Ketu" to "Ke"
        )
        val SHORT_TE = mapOf(
            "Sun" to "సూ", "Moon" to "చం", "Mercury" to "బు", "Venus" to "శు", "Mars" to "కు",
            "Jupiter" to "గు", "Saturn" to "శ", "Rahu" to "రా", "Ketu" to "కే"
        )
    }
}
