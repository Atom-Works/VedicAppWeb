package com.telugupanchangam.web.security

import com.telugupanchangam.web.account.AccountService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.web.context.HttpSessionSecurityContextRepository
import org.springframework.security.web.context.SecurityContextRepository
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

data class IdTokenRequest(val idToken: String)

/**
 * Where the browser's Firebase sign-in (email/password, Google, whichever) turns into a server session:
 * the same [JwtDecoder] the API chain uses to check the Android app's bearer tokens, reused here to
 * check the id token the Firebase Web SDK just handed back — one Firebase project, one validation rule,
 * two different ways of carrying the token (header for the app, session cookie for the browser).
 */
@RestController
class UserSessionController(
    private val jwtDecoder: JwtDecoder,
    private val accounts: AccountService,
    @Value("\${vedic.admin.owner-email:}") private val ownerEmail: String
) {
    private val contextRepository: SecurityContextRepository = HttpSessionSecurityContextRepository()

    @PostMapping("/session/login")
    fun login(@RequestBody body: IdTokenRequest, request: HttpServletRequest, response: HttpServletResponse): ResponseEntity<Unit> {
        val jwt = try {
            jwtDecoder.decode(body.idToken)
        } catch (e: JwtException) {
            return ResponseEntity.status(401).build()
        }
        val uid = jwt.uid
        val email = jwt.claims["email"] as? String
        accounts.touch(uid, email)
        val authorities = mutableListOf(SimpleGrantedAuthority("ROLE_USER"))
        // The one email configured as the site owner also gets ROLE_ADMIN in this same session,
        // so signing in on the public page is enough to reach /admin/** too — no separate
        // admin username/password needed for this account.
        if (ownerEmail.isNotBlank() && email.equals(ownerEmail, ignoreCase = true)) {
            authorities += SimpleGrantedAuthority("ROLE_ADMIN")
        }
        val auth = UsernamePasswordAuthenticationToken(uid, null, authorities)
        val context = SecurityContextHolder.createEmptyContext().also { it.authentication = auth }
        SecurityContextHolder.setContext(context)
        contextRepository.saveContext(context, request, response)
        return ResponseEntity.ok().build()
    }

    @PostMapping("/session/logout")
    fun logout(request: HttpServletRequest): ResponseEntity<Unit> {
        request.session?.invalidate()
        SecurityContextHolder.clearContext()
        return ResponseEntity.ok().build()
    }
}
