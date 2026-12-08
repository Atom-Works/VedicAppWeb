package com.telugupanchangam.web.pages

import com.telugupanchangam.app.core.ui.Fmt
import com.telugupanchangam.engine.core.FestivalRule
import com.telugupanchangam.engine.core.Language
import com.telugupanchangam.engine.core.Names
import com.telugupanchangam.engine.core.Panchangam
import com.telugupanchangam.engine.core.SlotQuality
import com.telugupanchangam.engine.core.Span
import com.telugupanchangam.engine.core.TimeRange
import com.telugupanchangam.engine.core.TimeSlot
import com.telugupanchangam.engine.core.abhijitUsable
import com.telugupanchangam.engine.core.Timings
import java.time.ZonedDateTime

/* Ready-to-print values for the templates. All formatting happens in Kotlin, so the HTML only loops and prints. */

/** [marker] is "good", "bad" or "" and colours the row. */
data class Row(val cells: List<String>, val strong: Boolean = false, val marker: String = "")
data class Table(val title: String, val headers: List<String>, val rows: List<Row>) {
    /** Rows under one label: a row whose first cell is empty continues the row above it. */
    fun groups(): List<Group> = rows.fold(mutableListOf<Group>()) { out, row ->
        if (row.cells[0].isNotEmpty() || out.isEmpty()) out += Group(row.cells[0], row.marker, listOf(row))
        else out[out.lastIndex] = out.last().let { it.copy(rows = it.rows + row) }
        out
    }
}
data class Group(val label: String, val marker: String, val rows: List<Row>)
data class Fact(val label: String, val value: String, val note: String)
data class Hero(val weekday: String, val date: String, val festival: String?, val facts: List<Fact>, val chips: List<String>)
data class NamedNote(val name: String, val note: String)
data class NextDay(val name: String, val date: String, val iso: String, val daysAway: Long)
data class CalendarCell(
    val day: Int, val iso: String, val tithi: String, val nakshatra: String, val festivals: List<String>,
    val isToday: Boolean, val mark: String, val weekday: String
)
data class FestivalRow(val iso: String, val date: String, val weekday: String, val items: List<NamedNote>, val past: Boolean)
data class FestivalMonth(val title: String, val rows: List<FestivalRow>)
data class SlotRow(val name: String, val from: String, val to: String, val quality: String, val qualityLabel: String, val now: Boolean)
data class SlotGroup(val title: String, val day: List<SlotRow>, val night: List<SlotRow>)

/** Turns a [Panchangam] into the same cards the Android app shows (see PanchangamViews.kt there). */
class DayPageBuilder(private val p: Panchangam, private val lang: Language, private val s: Labels) {
    private fun clock(z: ZonedDateTime) = Fmt.compact(z, p.date, lang)

    /** Adds the date when the time falls on another civil day, which is common for a tithi's start or end. */
    private fun at(z: ZonedDateTime) = Fmt.time(z, p.date, lang)

    fun hero(festivals: List<FestivalRule>): Hero {
        val ritu = Names.ritu(p.ritu, lang) + if (lang == Language.TELUGU) " ఋతువు" else " Ritu"
        return Hero(
            Names.vara(p.vara, lang), Fmt.dateLong(p.date, lang), festivals.firstOrNull()?.name(lang),
            listOf(
                Fact(s.tithi, Names.tithi(p.tithiAtSunrise, lang), Fmt.until(at(p.tithis.first().end), lang)),
                Fact(s.nakshatra, Names.nakshatra(p.nakshatraAtSunrise, lang), Fmt.until(at(p.nakshatras.first().end), lang))
            ),
            listOf(
                Names.samvatsara(p.samvatsara, lang), p.monthName(lang), Names.paksha(p.isShuklaPaksha, lang),
                Names.ayana(p.isUttarayana, lang), ritu
            )
        )
    }

    fun skyTimes(): Table {
        fun t(z: ZonedDateTime?) = z?.let(::clock) ?: s.none
        return Table(
            s.skyTimes, listOf(s.element, s.time),
            listOf(s.sunrise to t(p.sunrise), s.sunset to t(p.sunset), s.moonrise to t(p.moonrise), s.moonset to t(p.moonset))
                .map { Row(listOf(it.first, it.second)) }
        )
    }

    fun details(): Table {
        val rows = mutableListOf(
            s.date to Fmt.dateLong(p.date, lang),
            s.vara to Names.vara(p.vara, lang),
            s.samvatsara to "${Names.samvatsara(p.samvatsara, lang)} (${p.sakaYear})",
            s.ayana to Names.ayana(p.isUttarayana, lang),
            s.ritu to Names.ritu(p.ritu, lang),
            s.masa to p.monthName(lang),
            s.paksha to Names.paksha(p.isShuklaPaksha, lang),
            s.suryaRashi to Names.rashi(p.sunRashi, lang).substringBefore(" (")
        )
        p.moonRashis.forEachIndexed { i, r ->
            val v = Names.rashi(r.index, lang).substringBefore(" (")
            rows += (if (i == 0) s.chandraRashi else "") to (if (i == 0) v else "$v (${at(r.start)} ${s.from})")
        }
        return Table(s.dayDetails, listOf(s.element, s.name), rows.map { Row(listOf(it.first, it.second)) })
    }

    fun elements(): Table {
        fun rows(label: String, spans: List<Span>, name: (Int) -> String) = spans.mapIndexed { i, sp ->
            Row(listOf(if (i == 0) label else "", name(sp.index), at(sp.start), at(sp.end)), strong = i == 0)
        }
        return Table(
            s.panchangam, listOf(s.element, s.name, s.starts, s.ends),
            rows(s.tithi, p.tithis) { Names.tithi(it, lang) } +
                rows(s.nakshatra, p.nakshatras) { Names.nakshatra(it, lang) } +
                rows(s.yoga, p.yogas) { Names.yoga(it, lang) } +
                rows(s.karana, p.karanas) { Names.karana(it, lang) }
        )
    }

    fun timings(): Table {
        fun rows(label: String, ranges: List<TimeRange>, marker: String) =
            if (ranges.isEmpty()) listOf(Row(listOf(label, s.none, "–"), marker = marker))
            else ranges.mapIndexed { i, r -> Row(listOf(if (i == 0) label else "", at(r.start), at(r.end)), marker = marker) }
        return Table(
            s.timings, listOf(s.name, s.starts, s.ends),
            rows(s.rahuKalam, listOf(p.rahuKalam), "bad") + rows(s.yamagandam, listOf(p.yamagandam), "bad") +
                rows(s.gulikaKalam, listOf(p.gulikaKalam), "bad") + rows(s.durmuhurtham, p.durmuhurtham, "bad") +
                rows(s.varjyam, p.varjyam, "bad") + rows(s.amrutaKalam, p.amrutaKalam, "good") +
                if (p.abhijitUsable) rows(s.abhijit, listOf(p.abhijitMuhurtham), "good")
                else listOf(Row(listOf(s.abhijit, if (lang == Language.TELUGU) "లేదు (బుధవారం)" else "None (Wednesday)", "–"), marker = "good"))
        )
    }

    /** Gowri, Choghadiya and Hora tables. [now] highlights the running slot. */
    fun slotGroups(now: ZonedDateTime): List<SlotGroup> {
        val te = lang == Language.TELUGU
        fun group(title: String, slots: List<TimeSlot>, names: List<String>): SlotGroup {
            val rows = slots.map {
                val (quality, label) = when (it.quality) {
                    SlotQuality.GOOD -> "good" to s.good
                    SlotQuality.BAD -> "bad" to s.bad
                    SlotQuality.NEUTRAL -> "neutral" to s.neutral
                }
                val running = !now.isBefore(it.start) && now.isBefore(it.end)
                it.night to SlotRow(names[it.name], at(it.start), at(it.end), quality, label, running)
            }
            return SlotGroup(title, rows.filter { !it.first }.map { it.second }, rows.filter { it.first }.map { it.second })
        }
        return listOf(
            group(s.gowri, Timings.gowri(p), if (te) Timings.GOWRI_TE else Timings.GOWRI_EN),
            group(s.choghadiya, Timings.choghadiya(p), if (te) Timings.CHOGHADIYA_TE else Timings.CHOGHADIYA_EN),
            group(s.hora, Timings.hora(p), if (te) Timings.HORA_TE else Timings.HORA_EN)
        )
    }
}
