package com.telugupanchangam.web.panchang

import com.telugupanchangam.engine.core.AyanamsaSystem
import com.telugupanchangam.engine.core.FestivalCalculator
import com.telugupanchangam.engine.core.FestivalRule
import com.telugupanchangam.engine.core.FestivalRules
import com.telugupanchangam.engine.core.Panchangam
import com.telugupanchangam.engine.core.PanchangamEngine
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** A chosen place, with the same fields as the Android app's Place. */
data class Place(val name: String, val nameTe: String, val latitude: Double, val longitude: Double, val zoneId: String) {
    val zone: ZoneId get() = ZoneId.of(zoneId)

    companion object {
        val Hyderabad = Place("Hyderabad", "హైదరాబాద్", 17.3850, 78.4867, "Asia/Kolkata")
    }
}

/** The two settings that change how a day is worked out. Defaults are the same as in the Android app. */
data class ClockFlags(
    val fixedClockParts: Boolean = true,
    val ayanamsa: AyanamsaSystem = AyanamsaSystem.SURYA_SIDDHANTA
)

typealias FestivalMap = Map<LocalDate, List<FestivalRule>>

/**
 * A small thread-safe cache with a size limit. The limit matters on a public server: visitors choose the keys
 * (place and date), so an unlimited map could be made to fill all memory.
 */
private class LruCache<K : Any, V : Any>(private val maxEntries: Int) {
    private val map = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>) = size > maxEntries
    }

    /** [compute] runs outside the lock, so one slow calculation never blocks other requests. */
    fun getOrPut(key: K, compute: () -> V): V {
        synchronized(map) { map[key] }?.let { return it }
        val value = compute()
        synchronized(map) { map[key] = value }
        return value
    }
}

/** Panchangam days and festival months, worked out by the same engine the phone uses. */
@Service
class PanchangService {
    private data class DayKey(val lat: Double, val lon: Double, val zone: String, val date: LocalDate, val flags: ClockFlags)
    private data class MonthKey(val lat: Double, val lon: Double, val zone: String, val month: YearMonth, val flags: ClockFlags)

    private val days = LruCache<DayKey, Panchangam>(6_000)
    private val festivalMonths = LruCache<MonthKey, FestivalMap>(600)
    private val observanceMonths = LruCache<MonthKey, FestivalMap>(600)

    private val festivalRules: List<FestivalRule> = loadRules("/festivals.json")
    private val observanceRules: List<FestivalRule> =
        loadRules("/observances.json").filter { it.category in OBSERVANCE_CATEGORIES }

    fun day(place: Place, date: LocalDate, flags: ClockFlags): Panchangam =
        days.getOrPut(DayKey(place.latitude, place.longitude, place.zoneId, date, flags)) {
            PanchangamEngine.compute(date, place.latitude, place.longitude, place.zone, flags.fixedClockParts, flags.ayanamsa)
        }

    fun festivals(place: Place, month: YearMonth, flags: ClockFlags): FestivalMap =
        month(festivalMonths, festivalRules, place, month, flags)

    /** Ekadashi, Pournami, Amavasya, Sankashti and Pradosham, on the day each one is observed. */
    fun observances(place: Place, month: YearMonth, flags: ClockFlags): FestivalMap =
        month(observanceMonths, observanceRules, place, month, flags)

    private fun month(
        cache: LruCache<MonthKey, FestivalMap>, rules: List<FestivalRule>, place: Place, month: YearMonth, flags: ClockFlags
    ): FestivalMap = cache.getOrPut(MonthKey(place.latitude, place.longitude, place.zoneId, month, flags)) {
        FestivalCalculator(rules) { day(place, it, flags) }.inRange(month.atDay(1), month.atEndOfMonth())
    }

    private fun loadRules(resource: String): List<FestivalRule> {
        val stream = FestivalRules::class.java.getResourceAsStream(resource) ?: error("$resource missing from the engine resources")
        return stream.bufferedReader(Charsets.UTF_8).use { FestivalRules.parse(it.readText()) }
    }

    companion object {
        val OBSERVANCE_CATEGORIES = listOf("amavasya", "pournami", "ekadashi", "sankashti", "pradosham")

        /** The year range the engine's lunar months were checked against (see the app's README). */
        val SUPPORTED_DATES: ClosedRange<LocalDate> = LocalDate.of(1951, 1, 1)..LocalDate.of(2148, 12, 31)
    }
}
