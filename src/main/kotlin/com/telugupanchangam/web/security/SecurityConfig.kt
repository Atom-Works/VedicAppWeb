package com.telugupanchangam.web.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimNames
import org.springframework.security.oauth2.jwt.JwtClaimValidator
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint
import org.springframework.security.web.header.writers.ContentSecurityPolicyHeaderWriter

private const val FIREBASE_KEYS = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"
// img-src allows data: so the profile-photo crop modal can preview the picked file (FileReader gives it
// as a data: URL before it's ever uploaded) — default-src alone does not cover that. script-src needs
// 'unsafe-inline' (same as userSecurity's CSP below) because admin templates use inline <script> blocks
// and onchange/onclick/onerror attributes (row-click-to-detail, toggle auto-submit, the profile avatar's
// broken-image fallback, confirm() dialogs) — without it the browser silently drops every one of them,
// with no visible error, which is exactly what made those features look broken rather than fail loudly.
private const val CSP = "default-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'; script-src 'self' 'unsafe-inline'"

/** Spring Security's Jwt#getSubject() is typed String? in Kotlin; [firebaseValidator] already requires a
 *  non-blank "sub" claim before a token is accepted at all, so this is always present in practice. */
val Jwt.uid: String get() = subject ?: error("Signed-in token has no subject claim")

/** What makes a Firebase sign-in token acceptable, besides a valid signature. */
fun firebaseValidator(projectId: String): OAuth2TokenValidator<Jwt> = DelegatingOAuth2TokenValidator(
    // Checks the issuer and that the token has not expired.
    JwtValidators.createDefaultWithIssuer("https://securetoken.google.com/$projectId"),
    // Without this, a token made for someone else's Firebase project would be accepted.
    JwtClaimValidator<List<String>>(JwtClaimNames.AUD) { it != null && projectId in it },
    JwtClaimValidator<String>(JwtClaimNames.SUB) { !it.isNullOrBlank() && it.length <= 128 },
    // The default check allows a token with no expiry time at all; Firebase tokens always have one.
    JwtClaimValidator<Any>(JwtClaimNames.EXP) { it != null }
)

@Configuration
class SecurityConfig {
    // The same Firebase project as the Android app, so one account works in both places. No secret key is needed.
    // A normal user's Firebase token is never accepted on the admin paths — that chain does not look at it at all.
    @Bean
    fun jwtDecoder(@Value("\${vedic.firebase.project-id}") projectId: String): JwtDecoder {
        val decoder = NimbusJwtDecoder.withJwkSetUri(FIREBASE_KEYS).jwsAlgorithm(SignatureAlgorithm.RS256).build()
        decoder.setJwtValidator(firebaseValidator(projectId))
        return decoder
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    /** The API: every call needs a Firebase token. No cookies are used here, so CSRF protection does not apply. */
    @Bean
    @Order(1)
    fun apiSecurity(http: HttpSecurity): SecurityFilterChain {
        http.securityMatcher("/api/**")
            .authorizeHttpRequests {
                // Which premium features are switched on is not account-specific or secret: the app
                // needs to read it before anyone signs in, so a disabled feature is never shown even briefly.
                it.requestMatchers("/api/v1/features").permitAll()
                it.anyRequest().authenticated()
            }
            .oauth2ResourceServer { it.jwt { } }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .csrf { it.disable() }
        return http.build()
    }

    /*
     * The admin dashboard: no login page of its own any more — the only way in is the public site's
     * Firebase sign-in, which grants ROLE_ADMIN in the same session for the one configured owner email
     * (see UserSessionController). Anyone else hitting the admin paths without that role is sent to /login.
     */
    @Bean
    @Order(2)
    fun adminSecurity(http: HttpSecurity): SecurityFilterChain {
        http.securityMatcher("/admin/**")
            .authorizeHttpRequests { it.anyRequest().hasRole("ADMIN") }
            .exceptionHandling { it.authenticationEntryPoint(LoginUrlAuthenticationEntryPoint("/login")) }
            .headers { it.contentSecurityPolicy { csp -> csp.policyDirectives(CSP) } }
        return http.build()
    }

    /**
     * The public user-facing pages: sign in, sign up, forgot password (all open — the Firebase Web SDK does
     * the actual authentication client-side, then posts the resulting id token to the session login endpoint),
     * and the APK download pages (require that session). CSRF is off here: the session login endpoint is
     * verified by a signed Firebase token, not an ambient cookie, and the download pages only read, they never
     * change state. A relaxed CSP (vs the admin/public chains) is needed so the browser can load the Firebase
     * SDK from Google's CDN and talk to Google's auth endpoints and popup.
     */
    @Bean
    @Order(3)
    fun userSecurity(http: HttpSecurity): SecurityFilterChain {
        http.securityMatcher("/login", "/signup", "/forgot-password", "/session/**", "/download/**", "/notifications/**", "/profile/**")
            .authorizeHttpRequests {
                it.requestMatchers("/login", "/signup", "/forgot-password", "/session/**").permitAll()
                it.anyRequest().hasRole("USER")
            }
            // Someone who scanned the download QR code comes back to the download page after signing in.
            .exceptionHandling {
                it.authenticationEntryPoint { request, response, _ ->
                    response.sendRedirect(if (request.requestURI == "/download") "/login?next=download" else "/login")
                }
            }
            .csrf { it.disable() }
            .headers {
                it.contentSecurityPolicy { csp ->
                    csp.policyDirectives(
                        "default-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'; " +
                            "script-src 'self' 'unsafe-inline' https://www.gstatic.com https://accounts.google.com; " +
                            "connect-src 'self' https://www.googleapis.com https://identitytoolkit.googleapis.com https://securetoken.googleapis.com https://firebaseinstallations.googleapis.com https://oauth2.googleapis.com; " +
                            "frame-src https://accounts.google.com https://vedicapp2026.firebaseapp.com"
                    )
                }
            }
        return http.build()
    }

    /** The public web pages (panchangam, calendar, settings): open to everyone. Their forms keep CSRF protection. */
    @Bean
    @Order(4)
    fun pageSecurity(http: HttpSecurity): SecurityFilterChain {
        http.authorizeHttpRequests { it.anyRequest().permitAll() }
            .headers { it.contentSecurityPolicy { csp -> csp.policyDirectives(CSP) } }
        return http.build()
    }
}
