package com.telugupanchangam.web.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping

@Controller
class PublicAuthController(
    @Value("\${vedic.firebase.web-api-key:}") rawWebApiKey: String,
    @Value("\${vedic.firebase.auth-domain:}") rawAuthDomain: String,
    @Value("\${vedic.firebase.app-id:}") rawAppId: String,
    @Value("\${vedic.firebase.google-web-client-id:}") rawGoogleWebClientId: String,
    @Value("\${vedic.firebase.project-id}") private val projectId: String
) {
    // docker-compose always sets these as real (if empty) environment variables, even when left
    // blank in .env — so Spring's own "${VAR:default}" placeholder never falls back to its
    // default, since the variable is present, just empty. Falling back here instead, on the
    // actual value, is what makes the default take effect.
    private val webApiKey = rawWebApiKey.ifBlank { "AIzaSyAP50197fVFKz_Pv5_Umy1vKXSJwn0HeoI" }
    private val authDomain = rawAuthDomain.ifBlank { "vedicapp2026.firebaseapp.com" }
    private val appId = rawAppId.ifBlank { "1:874307184206:web:11c4c6eed56537112c851f" }
    private val googleWebClientId = rawGoogleWebClientId.ifBlank { "874307184206-s3qug2ohs4da855vpop4lobfccge7n2o.apps.googleusercontent.com" }
    private fun Model.withFirebaseConfig() {
        addAttribute("webApiKey", webApiKey)
        addAttribute("authDomain", authDomain)
        addAttribute("appId", appId)
        addAttribute("googleWebClientId", googleWebClientId)
        addAttribute("projectId", projectId)
    }

    @GetMapping("/login")
    fun login(model: Model): String {
        model.withFirebaseConfig()
        model.addAttribute("activeTab", "login")
        return "public/auth"
    }

    @GetMapping("/signup")
    fun signup(model: Model): String {
        model.withFirebaseConfig()
        model.addAttribute("activeTab", "signup")
        return "public/auth"
    }

    @GetMapping("/forgot-password")
    fun forgotPassword(model: Model): String {
        model.withFirebaseConfig()
        return "public/forgot-password"
    }
}
