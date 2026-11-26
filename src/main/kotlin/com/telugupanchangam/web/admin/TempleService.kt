package com.telugupanchangam.web.admin

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.springframework.stereotype.Service
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Temple(val name: String, val latitude: Double, val longitude: Double, val distanceKm: Double, val deity: String)

@Serializable private data class OverpassCenter(val lat: Double? = null, val lon: Double? = null)
@Serializable private data class OverpassElement(val lat: Double? = null, val lon: Double? = null, val center: OverpassCenter? = null, val tags: Map<String, String> = emptyMap())
@Serializable private data class OverpassResponse(val elements: List<OverpassElement> = emptyList())

/**
 * Hindu temples around a point from OpenStreetMap through the public Overpass API — the same source
 * and query the app's own `TempleRepository` uses (no account, no key; only the search point is sent).
 */
@Service
class TempleService {
    private val json = Json { ignoreUnknownKeys = true }
    private val log = org.slf4j.LoggerFactory.getLogger(TempleService::class.java)

    /** Null on a network or server error; an empty list when nothing is mapped nearby. */
    fun nearby(lat: Double, lon: Double, radiusKm: Int): List<Temple>? = runCatching {
        val q = "[out:json][timeout:25];nwr[\"amenity\"=\"place_of_worship\"][\"religion\"=\"hindu\"](around:${radiusKm * 1000},$lat,$lon);out center 200;"
        val conn = URL("https://overpass-api.de/api/interpreter").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 10_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", "Vedic-Admin-Web")
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.outputStream.use { it.write(("data=" + URLEncoder.encode(q, "UTF-8")).toByteArray()) }
            val code = conn.responseCode
            if (code != 200) {
                log.warn("Overpass returned HTTP $code: ${conn.errorStream?.bufferedReader()?.use { it.readText() }}")
                return@runCatching null
            }
            parse(conn.inputStream.bufferedReader().use { it.readText() }, lat, lon)
        } finally {
            conn.disconnect()
        }
    }.onFailure { log.error("Temple search failed", it) }.getOrNull()

    private fun parse(body: String, originLat: Double, originLon: Double, limit: Int = 50): List<Temple>? {
        val response = runCatching { json.decodeFromString(OverpassResponse.serializer(), body) }.getOrNull() ?: return null
        return response.elements.mapNotNull { e ->
            val lat = e.lat ?: e.center?.lat ?: return@mapNotNull null
            val lon = e.lon ?: e.center?.lon ?: return@mapNotNull null
            val name = e.tags["name"] ?: e.tags["name:en"] ?: return@mapNotNull null
            Temple(name, lat, lon, distanceKm(originLat, originLon, lat, lon), e.tags["deity"].orEmpty())
        }.distinctBy { it.name to (it.latitude * 1000).toInt() to (it.longitude * 1000).toInt() }
            .sortedBy { it.distanceKm }.take(limit)
    }

    private fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0088
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * asin(sqrt(a))
    }
}
