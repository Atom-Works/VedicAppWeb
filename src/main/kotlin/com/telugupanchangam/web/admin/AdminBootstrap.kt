package com.telugupanchangam.web.admin

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

/**
 * Creates the first admin login from environment variables, only while the `admin_user` table is empty.
 * Set ADMIN_BOOTSTRAP_USERNAME and ADMIN_BOOTSTRAP_PASSWORD once, start the server, then remove them —
 * from then on the password hash in the database is the only copy, and it can be changed with ALTER TABLE
 * or a future "change my password" admin page.
 */
@Component
class AdminBootstrap(
    private val db: JdbcClient,
    private val passwordEncoder: PasswordEncoder,
    @Value("\${vedic.admin.bootstrap-username:}") private val username: String,
    @Value("\${vedic.admin.bootstrap-password:}") private val password: String
) : ApplicationRunner {
    private val log = LoggerFactory.getLogger(AdminBootstrap::class.java)

    override fun run(args: ApplicationArguments) {
        val existing = db.sql("SELECT COUNT(*) FROM admin_user").query(Long::class.java).single()
        if (existing > 0) return
        if (username.isBlank() || password.isBlank()) {
            log.warn("No admin_user exists yet and ADMIN_BOOTSTRAP_USERNAME/ADMIN_BOOTSTRAP_PASSWORD are not set. The /admin dashboard has no login until one is created.")
            return
        }
        db.sql("INSERT INTO admin_user (username, password_hash) VALUES (:u, :p)")
            .param("u", username).param("p", passwordEncoder.encode(password)).update()
        log.warn("Created the first admin login for '$username'. Remove ADMIN_BOOTSTRAP_PASSWORD from the environment now.")
    }
}
