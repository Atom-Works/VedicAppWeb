package com.telugupanchangam.web

import com.telugupanchangam.web.admin.TempleService
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext

/** Every page of the dashboard's Panchang section draws without an error. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("dev")
class PanchangPagesTests {
    @Autowired lateinit var context: WebApplicationContext

    /** The temple search asks a public server on the internet; tests do not. */
    @MockitoBean lateinit var temples: TempleService

    @Test
    fun `all panchang pages open`() {
        val mvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
        val admin = user("admin-uid").roles("ADMIN", "USER")
        val pages = listOf(
            "/admin/today", "/admin/day/2026-11-08", "/admin/calendar", "/admin/calendar?month=2026-11",
            "/admin/festivals", "/admin/timings", "/admin/timings?date=2026-11-08", "/admin/purohits", "/admin/bookings",
            "/admin/pooja", "/admin/books", "/admin/numerology?name=Rama&dob=1990-01-01",
            "/admin/kundli?gn=0&gr=0&bn=3&br=1", "/admin/muhurtham", "/admin/temples", "/admin/vastu"
        )
        pages.forEach { page ->
            mvc.perform(get(page).with(admin)).andExpect(status().isOk).andExpect(content().string(containsString("class=\"pc\"")))
        }
        mvc.perform(get("/admin/today").with(admin))
            .andExpect(content().string(containsString("Times to avoid")))
            .andExpect(content().string(containsString("Rahu Kalam")))
        mvc.perform(get("/admin/timings").with(admin)).andExpect(content().string(containsString("pc-tag")))
        // The page frame has its own "title", so the month heading must not use that name.
        mvc.perform(get("/admin/calendar?month=2026-11").with(admin)).andExpect(content().string(containsString("<h1>November 2026</h1>")))
    }
}
