package com.telugupanchangam.web.pages

import com.telugupanchangam.engine.core.Language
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

/** The visitor's choice of city and language, and the words that go with it. */
class Ui(val lang: Language, val cityKey: String, val place: Place) {
    val te: Boolean get() = lang == Language.TELUGU
    val s = Labels(lang)
    val city: String get() = if (te) place.nameTe else place.name

    fun say(en: String, telugu: String): String = if (te) telugu else en

    companion object {
        const val CITY_COOKIE = "pc_city"
        const val LANG_COOKIE = "pc_lang"

        /** Kept in the visitor's own browser; anything unknown falls back to Hyderabad and English. */
        fun of(request: HttpServletRequest, cities: CityBook): Ui {
            fun cookie(name: String) = request.cookies?.firstOrNull { it.name == name }?.value
                ?.let { runCatching { URLDecoder.decode(it, Charsets.UTF_8) }.getOrNull() }
            val key = cookie(CITY_COOKIE)?.let(cities::key) ?: cities.defaultKey
            val lang = if (cookie(LANG_COOKIE) == "te") Language.TELUGU else Language.ENGLISH
            return Ui(lang, key, cities.place(key))
        }
    }
}
