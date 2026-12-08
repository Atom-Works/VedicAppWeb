package com.telugupanchangam.web.pages

import com.telugupanchangam.engine.core.AyanamsaSystem
import com.telugupanchangam.engine.core.Language
import com.telugupanchangam.web.panchang.ClockFlags
import com.telugupanchangam.web.panchang.Place
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Service
import java.net.URLDecoder

/** The app's city list. A city is written "Name, CC"; the file lists the biggest first, so the first of a name wins. */
@Service
class CityBook {
    private val cities: Map<String, Place> by lazy {
        val stream = javaClass.getResourceAsStream("/shared/cities.tsv") ?: error("cities.tsv missing from the build")
        val found = LinkedHashMap<String, Place>()
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { it.split('\t') }.filter { it.size >= 5 }.forEach { c ->
                val nameTe = c.getOrNull(5)?.trim().orEmpty().ifEmpty { c[0] }
                found.putIfAbsent("${c[0]}, ${c[1]}", Place(c[0], nameTe, c[2].toDouble(), c[3].toDouble(), c[4]))
            }
        }
        found
    }

    val names: Collection<String> get() = cities.keys
    val defaultKey = "${Place.Hyderabad.name}, IN"

    /** The full "Name, CC" for what a person typed (with or without the country, or in Telugu), or null. */
    fun key(typed: String): String? {
        val wanted = typed.trim()
        if (wanted.isEmpty()) return null
        if (wanted in cities) return wanted
        return cities.entries.firstOrNull { (key, place) ->
            key.equals(wanted, true) || place.name.equals(wanted, true) || place.nameTe == wanted
        }?.key
    }

    fun place(key: String): Place = cities[key] ?: Place.Hyderabad
}

/** The visitor's settings (the same ones the phone app has, where a website can use them) and the words that go with them. */
class Ui(
    val lang: Language, val cityKey: String, val place: Place,
    /** "light", "dark" or "system". */
    val theme: String = "light",
    /** Text size, 85 to 150 percent. */
    val fontPercent: Int = 100,
    val ayanamsa: AyanamsaSystem = AyanamsaSystem.SURYA_SIDDHANTA,
    /** Rahu Kalam, Yamagandam and Gulika on the fixed 6 AM to 6 PM clock, as printed calendars do. */
    val fixedClock: Boolean = true,
    /** With Telugu chosen, keep the menu and page titles in English. */
    val englishTitles: Boolean = false,
    /** Birth star (0..26) and rashi (0..11) for Tarabalam and Chandrabalam; -1 when not set. */
    val janmaNakshatra: Int = -1,
    val janmaRashi: Int = -1
) {
    val flags: ClockFlags get() = ClockFlags(fixedClock, ayanamsa)
    val method: String get() = when (ayanamsa) {
        AyanamsaSystem.SURYA_SIDDHANTA -> say("Surya Siddhanta", "సూర్య సిద్ధాంతం")
        AyanamsaSystem.RAMAN -> s.raman
        else -> s.lahiri
    }

    /** A menu entry or page title. */
    fun heading(en: String, telugu: String): String = if (te && !englishTitles) telugu else en

    val te: Boolean get() = lang == Language.TELUGU
    val s = Labels(lang)
    val city: String get() = if (te) place.nameTe else place.name

    fun say(en: String, telugu: String): String = if (te) telugu else en

    companion object {
        const val CITY_COOKIE = "pc_city"
        const val LANG_COOKIE = "pc_lang"
        const val THEME_COOKIE = "pc_theme"
        const val FONT_COOKIE = "pc_font"
        const val METHOD_COOKIE = "pc_method"
        const val CLOCK_COOKIE = "pc_clock"
        const val TITLES_COOKIE = "pc_titles"
        const val STAR_COOKIE = "pc_nak"
        const val RASHI_COOKIE = "pc_rashi"
        val THEMES = listOf("light", "dark", "system")
        val FONT_RANGE = 85..150
        val ALL_COOKIES = listOf(
            CITY_COOKIE, LANG_COOKIE, THEME_COOKIE, FONT_COOKIE, METHOD_COOKIE, CLOCK_COOKIE, TITLES_COOKIE, STAR_COOKIE, RASHI_COOKIE
        )

        /** Kept in the visitor's own browser; anything missing or unknown falls back to the default. */
        fun of(request: HttpServletRequest, cities: CityBook): Ui {
            fun cookie(name: String) = request.cookies?.firstOrNull { it.name == name }?.value
                ?.let { runCatching { URLDecoder.decode(it, Charsets.UTF_8) }.getOrNull() }
            val key = cookie(CITY_COOKIE)?.let(cities::key) ?: cities.defaultKey
            val lang = if (cookie(LANG_COOKIE) == "te") Language.TELUGU else Language.ENGLISH
            fun number(name: String, range: IntRange, other: Int) = cookie(name)?.toIntOrNull()?.takeIf { it in range } ?: other
            return Ui(
                lang, key, cities.place(key),
                theme = cookie(THEME_COOKIE)?.takeIf { it in THEMES } ?: "light",
                fontPercent = number(FONT_COOKIE, FONT_RANGE, 100),
                ayanamsa = AyanamsaSystem.entries.firstOrNull { it.name == cookie(METHOD_COOKIE) } ?: AyanamsaSystem.SURYA_SIDDHANTA,
                fixedClock = cookie(CLOCK_COOKIE) != "sunrise",
                englishTitles = cookie(TITLES_COOKIE) == "en",
                janmaNakshatra = number(STAR_COOKIE, 0..26, -1),
                janmaRashi = number(RASHI_COOKIE, 0..11, -1)
            )
        }
    }
}
