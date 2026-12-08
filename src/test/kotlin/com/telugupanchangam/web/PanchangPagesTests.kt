package com.telugupanchangam.web

import com.telugupanchangam.web.admin.PoojaService
import com.telugupanchangam.web.admin.TempleService
import jakarta.servlet.http.Cookie
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext

/** Every page of the dashboard's Panchang section draws without an error. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("dev")
class PanchangPagesTests {
    @Autowired lateinit var context: WebApplicationContext
    @Autowired lateinit var pooja: PoojaService

    /** The temple search asks a public server on the internet; tests do not. */
    @MockitoBean lateinit var temples: TempleService

    @Test
    fun `all panchang pages open`() {
        val mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
        val admin = user("admin-uid").roles("ADMIN", "USER")
        val pages = listOf(
            "/panchang/today", "/panchang/day/2026-11-08", "/panchang/calendar", "/panchang/calendar?month=2026-11",
            "/panchang/festivals", "/panchang/timings", "/panchang/timings?date=2026-11-08", "/admin/purohits", "/admin/bookings",
            "/panchang/pooja", "/panchang/books", "/panchang/numerology?name=Rama&dob=1990-01-01",
            "/panchang/kundli?gn=0&gr=0&bn=3&br=1", "/panchang/muhurtham", "/panchang/temples", "/panchang/vastu", "/panchang/life-report"
        )
        pages.forEach { page ->
            mvc.perform(get(page).with(admin)).andExpect(status().isOk).andExpect(content().string(containsString("class=\"pc\"")))
        }
        mvc.perform(get("/panchang/today").with(admin))
            .andExpect(content().string(containsString("Times to avoid")))
            .andExpect(content().string(containsString("Rahu Kalam")))
        mvc.perform(get("/panchang/timings").with(admin)).andExpect(content().string(containsString("pc-tag")))
        // Birth details go by POST (never in the address), with the usual form token.
        fun life(time: String, city: String) = mvc.perform(
            post("/panchang/life-report").with(admin).with(csrf())
                .param("name", "Rama").param("date", "1990-01-01").param("time", time).param("city", city)
        ).andExpect(status().isOk)
        life("06:30", "Hyderabad, IN")
            .andExpect(content().string(containsString("data-chakra")))
            .andExpect(content().string(containsString("What the old book says")))
            .andExpect(content().string(containsString("Smaller periods")))
        life("", "hyderabad").andExpect(content().string(containsString("data-chakra")))
        life("06:30", "Nowhere").andExpect(content().string(containsString("City not found")))
        // The page frame has its own "title", so the month heading must not use that name.
        mvc.perform(get("/panchang/calendar?month=2026-11").with(admin)).andExpect(content().string(containsString("<h1>November 2026</h1>")))
    }

    @Test
    fun `a signed-in user gets the panchang pages but not the admin ones`() {
        val mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
        val person = user("some-uid").roles("USER")
        listOf("/panchang/today", "/panchang/calendar", "/panchang/festivals", "/panchang/vastu", "/panchang/life-report").forEach { page ->
            mvc.perform(get(page).with(person)).andExpect(status().isOk)
                .andExpect(content().string(containsString("href=\"/panchang/muhurtham\"")))
                .andExpect(content().string(not(containsString("href=\"/admin/"))))
        }
        mvc.perform(get("/").with(person)).andExpect(content().string(containsString("href=\"/panchang/today\"")))
        mvc.perform(get("/admin/purohits").with(person)).andExpect(status().isForbidden)
        // A visitor who has not signed in sees no menu and is sent to sign in.
        mvc.perform(get("/")).andExpect(content().string(not(containsString("/panchang/"))))
        mvc.perform(get("/panchang/today")).andExpect(redirectedUrl("/login"))
    }

    @Test
    fun `a person can choose a city and Telugu`() {
        val mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
        val person = user("some-uid").roles("USER")
        val saved = mvc.perform(
            post("/panchang/prefs").with(person).with(csrf()).param("city", "delhi").param("lang", "te")
                .header("Referer", "https://vedicapp.co.in/panchang/calendar?month=2026-11")
        ).andExpect(redirectedUrl("/panchang/calendar?month=2026-11")).andReturn().response
        val chosen = saved.getHeaders("Set-Cookie").map { Cookie(it.substringBefore('='), it.substringAfter('=').substringBefore(';')) }
        assertEquals(setOf("pc_city", "pc_lang"), chosen.map { it.name }.toSet())

        // Every page draws in Telugu, for the chosen city.
        listOf(
            "/panchang/today", "/panchang/day/2026-11-08", "/panchang/calendar", "/panchang/festivals", "/panchang/timings",
            "/panchang/pooja", "/panchang/pooja/${pooja.pujas.first().id}", "/panchang/books",
            "/panchang/numerology?name=Rama&dob=1990-01-01", "/panchang/kundli?gn=0&gr=0&bn=3&br=1",
            "/panchang/muhurtham?purpose=general", "/panchang/temples", "/panchang/vastu", "/panchang/life-report"
        ).forEach { page ->
            mvc.perform(get(page).with(person).cookie(*chosen.toTypedArray())).andExpect(status().isOk)
                .andExpect(content().string(containsString("lang=\"te\"")))
                .andExpect(content().string(containsString("value=\"Delhi, IN\"")))
                .andExpect(content().string(containsString("పంచాంగం")))
        }
        mvc.perform(get("/panchang/today").with(person).cookie(*chosen.toTypedArray()))
            .andExpect(content().string(containsString("ఢిల్లీ")))
            .andExpect(content().string(containsString("రాహుకాలం")))
        mvc.perform(get("/panchang/vastu").with(person).cookie(*chosen.toTypedArray()))
            .andExpect(content().string(containsString("వంటగది")))
        mvc.perform(get("/panchang/cities").with(person)).andExpect(content().string(containsString("\"Delhi, IN\"")))

        // A made-up city keeps the old one, and the way back is never another website.
        mvc.perform(
            post("/panchang/prefs").with(person).with(csrf()).param("city", "Nowhere").header("Referer", "https://evil.example/x")
        ).andExpect(redirectedUrl("/panchang/today")).andExpect(flash().attribute("cityError", true))
    }

    @Test
    fun `the settings page saves every choice and the pages follow it`() {
        val mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
        val person = user("some-uid").roles("USER")
        mvc.perform(get("/panchang/settings").with(person)).andExpect(status().isOk)
            .andExpect(content().string(containsString("Birth star (janma nakshatra)")))
        mvc.perform(get("/").with(person)).andExpect(content().string(containsString("href=\"/panchang/settings\"")))

        val saved = mvc.perform(
            post("/panchang/settings").with(person).with(csrf()).param("city", "Hyderabad, IN").param("lang", "te")
                .param("englishTitles", "true").param("theme", "dark").param("font", "999").param("method", "LAHIRI")
                .param("star", "3").param("rashi", "1")
        ).andExpect(redirectedUrl("/panchang/settings")).andReturn().response
        val chosen = saved.getHeaders("Set-Cookie")
            .map { Cookie(it.substringBefore('='), it.substringAfter('=').substringBefore(';')) }.toTypedArray()

        mvc.perform(get("/panchang/today").with(person).cookie(*chosen))
            .andExpect(content().string(containsString("theme-dark")))
            .andExpect(content().string(containsString("font-size:150%")))
            .andExpect(content().string(containsString("దృక్ – లాహిరి")))
            .andExpect(content().string(containsString(">Today</h1>")))
            .andExpect(content().string(containsString("తారాబలం")))
        mvc.perform(get("/panchang/settings").with(person).cookie(*chosen)).andExpect(status().isOk)
        listOf("/panchang/privacy", "/panchang/terms").forEach { mvc.perform(get(it).with(person)).andExpect(status().isOk) }
        // Wednesday: Abhijit is Durmuhurtham, so it is not offered as a good time.
        mvc.perform(get("/panchang/day/2026-12-09").with(person)).andExpect(content().string(containsString("None (Wednesday)")))

        mvc.perform(post("/panchang/settings/reset").with(person).with(csrf()).cookie(*chosen))
            .andExpect(redirectedUrl("/panchang/settings"))
    }
}
