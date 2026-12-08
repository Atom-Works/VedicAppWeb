package com.telugupanchangam.web

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import com.telugupanchangam.web.admin.MessageService
import com.telugupanchangam.web.admin.MessageTarget
import org.hamcrest.Matchers.not
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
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
    @Autowired lateinit var messages: MessageService
    @Autowired lateinit var context: WebApplicationContext
    @Autowired lateinit var accounts: com.telugupanchangam.web.account.AccountService
    @Autowired lateinit var bell: com.telugupanchangam.web.admin.NotificationService

    private fun mvc() = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    private fun admin() = user("admin-uid").roles("ADMIN", "USER")

    @Test
    fun `the Alerts page has one send form with an email choice`() {
        mvc().perform(get("/admin/messages").with(admin()))
            .andExpect(status().isOk)
            .andExpect(content().string(containsString("Also send by email")))
    }

    @Test
    fun `One user, with or without email, reaches only that person's bell`() {
        accounts.touch("chosen-uid", "chosen@example.com")
        accounts.touch("other-uid", "other@example.com")

        listOf("true" to "With email", "false" to "Without email").forEach { (email, text) ->
            mvc().perform(
                post("/admin/messages").with(admin()).with(csrf())
                    .param("body", text).param("email", email).param("target", "ONE").param("targetUid", "chosen-uid")
            ).andExpect(status().isOk)

            assertTrue(bell.forUser("chosen-uid").any { it.body == text })
            assertFalse(bell.forUser("other-uid").any { it.body == text })
        }
        // The log names the person, so the admin can see who a message went to.
        mvc().perform(get("/admin/messages").with(admin()))
            .andExpect(content().string(containsString("Only chosen@example.com")))
    }

    @Test
    fun `sending confirms, lists the message in the log and shows it in the sender's own bell`() {
        accounts.touch("admin-uid", "admin@example.com")
        mvc().perform(
            post("/admin/messages").with(admin()).with(csrf())
                .param("body", "Page test notice").param("target", "ALL")
        )
            .andExpect(status().isOk)
            .andExpect(content().string(containsString("in the bell")))
            .andExpect(content().string(containsString("VedicApp : Page test notice")))
        assertTrue(bell.forUser("admin-uid").any { it.body == "Page test notice" })
    }

    /** The calls the Android bell makes, with a phone user's token. */
    private fun phone(uid: String) = jwt().jwt { it.subject(uid) }

    @Test
    fun `the app's Clear all empties that person's bell and nobody else's`() {
        accounts.touch("phone-uid", "phone@example.com")
        accounts.touch("friend-uid", "friend@example.com")
        messages.sendInApp("VedicApp", "Before clearing", MessageTarget.ALL, null, null)

        mvc().perform(post("/api/v1/notifications/clear").with(phone("phone-uid"))).andExpect(status().isOk)

        mvc().perform(get("/api/v1/notifications").with(phone("phone-uid")))
            .andExpect(content().string(not(containsString("Before clearing"))))
        mvc().perform(get("/api/v1/notifications").with(phone("friend-uid")))
            .andExpect(content().string(containsString("Before clearing")))
    }

    @Test
    fun `clearing a message in the admin log removes it for every user`() {
        accounts.touch("phone-uid", "phone@example.com")
        messages.sendInApp("VedicApp", "Recall me", MessageTarget.ALL, null, null)
        val id = messages.history(1).first().id

        mvc().perform(post("/admin/notification-logs/$id/delete").with(admin()).with(csrf()))
            .andExpect(status().is3xxRedirection)

        mvc().perform(get("/api/v1/notifications").with(phone("phone-uid")))
            .andExpect(content().string(not(containsString("Recall me"))))
    }
}
