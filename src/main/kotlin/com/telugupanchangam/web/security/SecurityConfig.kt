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
import org.springframework.security.web.header.writers.ContentSecurityPolicyHeaderWriter

private const val FIREBASE_KEYS = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"
private const val CSP = "default-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'"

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
     * The admin dashboard: a username/password login kept entirely apart from Firebase and from every
     * normal user. Only someone with a row in `admin_user` (see [com.telugupanchangam.web.admin.AdminBootstrap])
     * can reach it; the login page itself is the one admin path open to a visitor who is not signed in yet.
     */
    @Bean
    @Order(2)
    fun adminSecurity(http: HttpSecurity): SecurityFilterChain {
        http.securityMatcher("/admin/**")
            .authorizeHttpRequests {
                it.requestMatchers("/admin/login").permitAll()
                it.anyRequest().hasRole("ADMIN")
            }
            .formLogin { it.loginPage("/admin/login").defaultSuccessUrl("/admin", true).permitAll(true) }
            .logout { it.logoutUrl("/admin/logout").logoutSuccessUrl("/admin/login") }
            .headers { it.contentSecurityPolicy { csp -> csp.policyDirectives(CSP) } }
        return http.build()
    }

    /** The public web pages (panchangam, calendar, settings): open to everyone. Their forms keep CSRF protection. */
    @Bean
    @Order(3)
    fun pageSecurity(http: HttpSecurity): SecurityFilterChain {
        http.authorizeHttpRequests { it.anyRequest().permitAll() }
            .headers { it.contentSecurityPolicy { csp -> csp.policyDirectives(CSP) } }
        return http.build()
    }
}
