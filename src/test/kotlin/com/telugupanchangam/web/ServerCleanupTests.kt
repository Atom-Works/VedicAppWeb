package com.telugupanchangam.web

import com.telugupanchangam.web.admin.ServerCleanupService
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext

/** The dashboard's "Clean server junk" button only records a request, and only for the admin. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("dev")
@Transactional
class ServerCleanupTests {
    @Autowired lateinit var context: WebApplicationContext
    @Autowired lateinit var cleanup: ServerCleanupService

    private fun mvc() = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()

    @Test
    fun `the admin sees the button and pressing it leaves a request`() {
        val admin = user("admin-uid").roles("ADMIN", "USER")
        mvc().perform(get("/admin/dashboard").with(admin)).andExpect(content().string(containsString("Clean server junk")))
            .andExpect(content().string(containsString("Disk free"))).andExpect(content().string(containsString("AWS credits left")))
        assertFalse(cleanup.status().pending)

        mvc().perform(post("/admin/dashboard/clean").with(admin).with(csrf()))

        assertTrue(cleanup.status().pending)
    }

    @Test
    fun `someone who is not the admin cannot ask for a clean-up`() {
        mvc().perform(post("/admin/dashboard/clean").with(user("someone").roles("USER")).with(csrf()))

        assertFalse(cleanup.status().pending)
    }
}
