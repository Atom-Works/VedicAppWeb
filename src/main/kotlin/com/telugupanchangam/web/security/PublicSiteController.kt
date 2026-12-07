package com.telugupanchangam.web.security

import org.springframework.security.core.Authentication
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping

/** The traditional marketing site (home, about, features, contact) that sits in front of sign-in/download. */
@Controller
class PublicSiteController(private val releases: com.telugupanchangam.web.release.ReleaseService) {
    // Spring Security always has an Authentication, even for a visitor who never signed in: an
    // AnonymousAuthenticationToken whose principal is the string "anonymousUser". A real signed-in
    // user's token is a plain UsernamePasswordAuthenticationToken (see UserSessionController), so the
    // only reliable check is the token's type, not whether a principal is merely present.
    private fun Model.withLoginState(authentication: Authentication?) {
        val loggedIn = authentication != null && authentication !is AnonymousAuthenticationToken && authentication.isAuthenticated
        addAttribute("loggedIn", loggedIn)
        addAttribute("isAdmin", loggedIn && authentication!!.authorities.any { it.authority == "ROLE_ADMIN" })
    }

    @GetMapping("/")
    fun home(authentication: Authentication?, model: Model): String {
        model.addAttribute("activeNav", "home")
        model.addAttribute("release", releases.current())
        model.withLoginState(authentication)
        return "public/home"
    }

    @GetMapping("/about")
    fun about(authentication: Authentication?, model: Model): String {
        model.addAttribute("activeNav", "about")
        model.withLoginState(authentication)
        return "public/about"
    }

    @GetMapping("/features")
    fun features(authentication: Authentication?, model: Model): String {
        model.addAttribute("activeNav", "features")
        model.withLoginState(authentication)
        return "public/features"
    }

    @GetMapping("/contact")
    fun contact(authentication: Authentication?, model: Model): String {
        model.addAttribute("activeNav", "contact")
        model.withLoginState(authentication)
        return "public/contact"
    }
}
