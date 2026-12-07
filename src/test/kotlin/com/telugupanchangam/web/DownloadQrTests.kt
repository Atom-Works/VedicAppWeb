package com.telugupanchangam.web

import com.telugupanchangam.web.release.QrCodeController
import com.telugupanchangam.web.release.ReleaseService
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext
import java.time.LocalDate

/** The "scan to download" QR code: shown to visitors, and different for every release. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("dev")
@Transactional
class DownloadQrTests {
    @Autowired lateinit var context: WebApplicationContext
    @Autowired lateinit var releases: ReleaseService
    @Autowired lateinit var qr: QrCodeController
    @Autowired lateinit var db: org.springframework.jdbc.core.simple.JdbcClient

    private fun mvc() = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()

    /** A release row without touching any APK file on disk. */
    private fun release(code: Int) {
        db.sql("DELETE FROM app_release").update()
        db.sql("INSERT INTO app_release (id, version_name, version_code, file_name, file_size, uploaded_at) VALUES (1, 'x', 1, 'a.apk', 1, CURRENT_TIMESTAMP)").update()
        releases.updateMetadata("1.$code", code, "a.apk", 1.0, LocalDate.of(2026, 12, 1))
    }

    @Test
    fun `visitors see the QR code on the home page, and it changes with the release`() {
        release(8)
        val first = qr.link(releases.current()!!)
        mvc().perform(get("/")).andExpect(content().string(containsString("/app-qr.svg")))
        mvc().perform(get("/app-qr.svg")).andExpect(status().isOk).andExpect(content().string(containsString("<svg")))

        release(9)
        assertNotEquals(first, qr.link(releases.current()!!))
    }

    @Test
    fun `the admin release page and the download page show the QR code`() {
        release(8)
        val admin = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("admin-uid").roles("ADMIN", "USER")
        mvc().perform(get("/admin/releases").with(admin)).andExpect(content().string(containsString("/app-qr.svg")))
        val signedIn = org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
            "someone-uid", null, listOf(org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER"))
        )
        val asUser = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication(signedIn)
        mvc().perform(get("/download").with(asUser)).andExpect(content().string(containsString("/app-qr.svg")))
    }

    @Test
    fun `scanning while signed out leads to sign-in and back to the download page`() {
        mvc().perform(get("/download?v=8-1")).andExpect(redirectedUrl("/login?next=download"))
    }
}
