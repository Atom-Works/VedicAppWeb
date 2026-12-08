package com.telugupanchangam.web.admin

import com.telugupanchangam.web.pages.CityBook
import com.telugupanchangam.web.pages.Ui
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.net.URI
import java.net.URLEncoder
import java.time.Duration

/** Saves the city and language in the visitor's browser, then goes back to the page they were on. */
@Controller
class PrefsController(private val cities: CityBook) {
    /** Fetched only when someone starts typing a city, so every page does not carry thousands of names. */
    @GetMapping("/panchang/cities")
    @ResponseBody
    fun cityNames(): Collection<String> = cities.names

    @PostMapping("/panchang/prefs")
    fun save(
        @RequestParam(defaultValue = "") city: String, @RequestParam(defaultValue = "en") lang: String,
        request: HttpServletRequest, response: HttpServletResponse, redirect: RedirectAttributes
    ): String {
        fun remember(name: String, value: String) {
            val cookie = ResponseCookie.from(name, URLEncoder.encode(value, Charsets.UTF_8))
                .path("/").maxAge(Duration.ofDays(365)).httpOnly(true).sameSite("Lax").secure(request.isSecure).build()
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString())
        }
        remember(Ui.LANG_COOKIE, if (lang == "te") "te" else "en")
        val key = cities.key(city)
        if (key != null) remember(Ui.CITY_COOKIE, key) else if (city.isNotBlank()) redirect.addFlashAttribute("cityError", true)
        return "redirect:" + back(request.getHeader(HttpHeaders.REFERER))
    }

    /** Only ever a panchang page on this site, whatever the browser says it came from. */
    private fun back(referer: String?): String {
        val from = referer?.let { runCatching { URI(it) }.getOrNull() } ?: return "/panchang/today"
        val path = from.rawPath.orEmpty()
        if (!path.matches(Regex("/panchang/[A-Za-z0-9/_-]+"))) return "/panchang/today"
        return path + (from.rawQuery?.let { "?$it" } ?: "")
    }
}
