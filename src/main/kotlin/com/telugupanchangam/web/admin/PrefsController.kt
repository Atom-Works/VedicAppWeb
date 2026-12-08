package com.telugupanchangam.web.admin

import com.telugupanchangam.engine.core.AyanamsaSystem
import com.telugupanchangam.engine.core.Names
import com.telugupanchangam.web.account.AccountService
import com.telugupanchangam.web.pages.CityBook
import com.telugupanchangam.web.pages.Ui
import com.telugupanchangam.web.release.ReleaseService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.security.core.Authentication
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.net.URI
import java.net.URLEncoder
import java.time.Duration

/** Saves the visitor's settings in their browser: the quick city and language bar, and the Settings page. */
@Controller
class PrefsController(private val cities: CityBook, private val accounts: AccountService, private val releases: ReleaseService) {
    /** Fetched only when someone starts typing a city, so every page does not carry thousands of names. */
    @GetMapping("/panchang/cities")
    @ResponseBody
    fun cityNames(): Collection<String> = cities.names

    @PostMapping("/panchang/prefs")
    fun quick(
        @RequestParam(defaultValue = "") city: String, @RequestParam(defaultValue = "en") lang: String,
        request: HttpServletRequest, response: HttpServletResponse, redirect: RedirectAttributes
    ): String {
        saveCityAndLanguage(city, lang, request, response, redirect)
        return "redirect:" + back(request.getHeader(HttpHeaders.REFERER))
    }

    @GetMapping("/panchang/settings")
    fun page(@ModelAttribute(name = "ui", binding = false) ui: Ui, authentication: Authentication, model: Model): String {
        model.addAttribute("tab", "settings")
        model.addAttribute("email", accounts.find(authentication.name)?.email)
        model.addAttribute("release", releases.current())
        model.addAttribute("nakshatras", (0..26).map { it to Names.nakshatra(it, ui.lang) })
        model.addAttribute("rashis", (0..11).map { it to Names.rashi(it, ui.lang).substringBefore(" (") })
        return "admin/settings"
    }

    @PostMapping("/panchang/settings")
    fun save(
        @RequestParam(defaultValue = "") city: String, @RequestParam(defaultValue = "en") lang: String,
        @RequestParam(defaultValue = "false") englishTitles: Boolean, @RequestParam(defaultValue = "light") theme: String,
        @RequestParam(defaultValue = "100") font: Int, @RequestParam(defaultValue = "SURYA_SIDDHANTA") method: String,
        @RequestParam(defaultValue = "false") fixedClock: Boolean, @RequestParam(defaultValue = "-1") star: Int,
        @RequestParam(defaultValue = "-1") rashi: Int,
        request: HttpServletRequest, response: HttpServletResponse, redirect: RedirectAttributes
    ): String {
        saveCityAndLanguage(city, lang, request, response, redirect)
        fun remember(name: String, value: String) = cookie(name, value, Duration.ofDays(365), request, response)
        remember(Ui.TITLES_COOKIE, if (englishTitles) "en" else "te")
        remember(Ui.THEME_COOKIE, theme.takeIf { it in Ui.THEMES } ?: "light")
        remember(Ui.FONT_COOKIE, font.coerceIn(Ui.FONT_RANGE.first, Ui.FONT_RANGE.last).toString())
        remember(Ui.METHOD_COOKIE, (AyanamsaSystem.entries.firstOrNull { it.name == method } ?: AyanamsaSystem.SURYA_SIDDHANTA).name)
        remember(Ui.CLOCK_COOKIE, if (fixedClock) "fixed" else "sunrise")
        remember(Ui.STAR_COOKIE, star.toString())
        remember(Ui.RASHI_COOKIE, rashi.toString())
        redirect.addFlashAttribute("saved", true)
        return "redirect:/panchang/settings"
    }

    /** Back to how a new visitor sees the site. */
    @PostMapping("/panchang/settings/reset")
    fun reset(request: HttpServletRequest, response: HttpServletResponse, redirect: RedirectAttributes): String {
        Ui.ALL_COOKIES.forEach { cookie(it, "", Duration.ZERO, request, response) }
        redirect.addFlashAttribute("saved", true)
        return "redirect:/panchang/settings"
    }

    private fun saveCityAndLanguage(
        city: String, lang: String, request: HttpServletRequest, response: HttpServletResponse, redirect: RedirectAttributes
    ) {
        cookie(Ui.LANG_COOKIE, if (lang == "te") "te" else "en", Duration.ofDays(365), request, response)
        val key = cities.key(city)
        if (key != null) cookie(Ui.CITY_COOKIE, key, Duration.ofDays(365), request, response)
        else if (city.isNotBlank()) redirect.addFlashAttribute("cityError", true)
    }

    private fun cookie(name: String, value: String, age: Duration, request: HttpServletRequest, response: HttpServletResponse) {
        val cookie = ResponseCookie.from(name, URLEncoder.encode(value, Charsets.UTF_8))
            .path("/").maxAge(age).httpOnly(true).sameSite("Lax").secure(request.isSecure).build()
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString())
    }

    /** Only ever a panchang page on this site, whatever the browser says it came from. */
    private fun back(referer: String?): String {
        val from = referer?.let { runCatching { URI(it) }.getOrNull() } ?: return "/panchang/today"
        val path = from.rawPath.orEmpty()
        if (!path.matches(Regex("/panchang/[A-Za-z0-9/_-]+"))) return "/panchang/today"
        return path + (from.rawQuery?.let { "?$it" } ?: "")
    }
}
