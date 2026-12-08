package com.telugupanchangam.web.admin

import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping

/** The app's Privacy Policy and Terms of Use, rendered from the same markdown files it ships
 *  (assets/privacy_policy.md, assets/terms_of_use.md) — one wording, kept in one place. */
@Controller
class PolicyController {
    private val parser = Parser.builder().build()
    private val renderer = HtmlRenderer.builder().build()

    private fun render(resource: String, supportEmail: String = "support@chatx.co.in"): String {
        val markdown = ClassPathResource(resource).inputStream.bufferedReader(Charsets.UTF_8).readText()
            .replace("{{SUPPORT_EMAIL}}", supportEmail)
        return renderer.render(parser.parse(markdown))
    }

    @GetMapping("/admin/privacy", "/panchang/privacy")
    fun privacy(model: Model): String {
        model.addAttribute("tab", "privacy")
        model.addAttribute("pageTitle", "Privacy Policy")
        model.addAttribute("html", render("shared/privacy_policy.md"))
        return "admin/policy"
    }

    @GetMapping("/admin/terms", "/panchang/terms")
    fun terms(model: Model): String {
        model.addAttribute("tab", "terms")
        model.addAttribute("pageTitle", "Terms of Use")
        model.addAttribute("html", render("shared/terms_of_use.md"))
        return "admin/policy"
    }
}
