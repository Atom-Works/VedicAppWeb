package com.telugupanchangam.web

import com.telugupanchangam.web.account.AccountService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext

/** The address the app's "Update app" button downloads from: signed-in, unblocked people only. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("dev")
@Transactional
class ReleaseApiTests {
    @Autowired lateinit var context: WebApplicationContext
    @Autowired lateinit var accounts: AccountService

    private fun mvc() = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()

    @Test
    fun `the APK cannot be downloaded without signing in`() {
        mvc().perform(get("/api/v1/releases/apk")).andExpect(status().isUnauthorized)
    }

    @Test
    fun `a blocked person cannot download the APK`() {
        accounts.touch("blocked-uid", "blocked@example.com")
        accounts.setBlocked("blocked-uid", true, "test")

        mvc().perform(get("/api/v1/releases/apk").with(jwt().jwt { it.subject("blocked-uid") }))
            .andExpect(status().isForbidden)
    }
}
