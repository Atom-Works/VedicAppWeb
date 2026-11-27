package com.telugupanchangam.web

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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext
import org.hamcrest.Matchers.containsString

/** Renders the admin Alerts page for real, so a broken template fails here and not on the live server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("dev")
@Transactional
class AdminAlertsPageTests {
    @Autowired lateinit var context: WebApplicationContext

    private fun mvc() = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    private fun admin() = user("admin-uid").roles("ADMIN", "USER")

    @Test
    fun `the Alerts page shows the InApp Notification tab`() {
        mvc().perform(get("/admin/messages").with(admin()))
            .andExpect(status().isOk)
            .andExpect(content().string(containsString("InApp Notification")))
    }

    @Test
    fun `sending from the InApp tab confirms and lists the message in the log`() {
        mvc().perform(
            post("/admin/messages/inapp").with(admin()).with(csrf())
                .param("subject", "Page test notice").param("body", "Hello").param("target", "ALL")
        )
            .andExpect(status().isOk)
            .andExpect(content().string(containsString("in the bell")))
            .andExpect(content().string(containsString("Page test notice")))
    }
}
