package com.telugupanchangam.web.admin

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Service

/** A long mantra or stotram; [text] keeps its line breaks. Mirrors the app's `data.pooja.Mantra`. */
@Serializable
data class Mantra(val titleTe: String, val titleEn: String = "", val text: String) {
    val title: String get() = titleEn.ifBlank { titleTe }
}

/** One puja vidhanam guide, from the app's `assets/pujas.json` (one shared source of truth). */
@Serializable
data class Puja(
    val id: String,
    val nameTe: String, val nameEn: String,
    val whenTe: String, val whenEn: String,
    val weekday: Int = -1,
    val mantra: String, val mantraNote: String = "", val mantraNoteEn: String = "",
    val itemsTe: List<String>, val itemsEn: List<String>,
    val stepsTe: List<String>, val stepsEn: List<String>,
    val mantras: List<Mantra> = emptyList()
) {
    val name: String get() = nameEn.ifBlank { nameTe }
    val whenText: String get() = whenEn.ifBlank { whenTe }
    val items: List<String> get() = itemsEn.ifEmpty { itemsTe }
    val steps: List<String> get() = stepsEn.ifEmpty { stepsTe }
}

data class BookGroup(val name: String, val nameTe: String, val books: List<BookEntry>)
@Serializable private data class RawBookGroup(val group: String, val te: String = "", val books: List<BookEntry>)
@Serializable data class BookEntry(val id: String, val en: String, val te: String)

/** The app's puja guides and devotional book list (assets/pujas.json, assets/books.json) — read-only reference content. */
@Service
class PoojaService {
    private val json = Json { ignoreUnknownKeys = true }

    private val log = org.slf4j.LoggerFactory.getLogger(PoojaService::class.java)

    val pujas: List<Puja> by lazy {
        runCatching {
            json.decodeFromString<List<Puja>>(ClassPathResource("shared/pujas.json").inputStream.bufferedReader(Charsets.UTF_8).readText())
        }.onFailure { log.error("Could not load shared/pujas.json", it) }.getOrDefault(emptyList())
    }

    val bookGroups: List<BookGroup> by lazy {
        runCatching {
            json.decodeFromString<List<RawBookGroup>>(ClassPathResource("shared/books.json").inputStream.bufferedReader(Charsets.UTF_8).readText())
                .map { BookGroup(it.group, it.te.ifBlank { it.group }, it.books) }
        }.onFailure { log.error("Could not load shared/books.json", it) }.getOrDefault(emptyList())
    }

    fun findPuja(id: String): Puja? = pujas.firstOrNull { it.id == id }
}
