package com.telugupanchangam.web.admin

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service

/** Backs the admin dashboard's login form with the `admin_user` table (bcrypt password hashes). */
@Service
class AdminUserDetailsService(private val db: JdbcClient) : UserDetailsService {
    override fun loadUserByUsername(username: String): UserDetails {
        val hash = db.sql("SELECT password_hash FROM admin_user WHERE username = :u")
            .param("u", username).query(String::class.java).optional().orElseThrow {
                UsernameNotFoundException("No such admin user")
            }
        return User(username, hash, listOf(SimpleGrantedAuthority("ROLE_ADMIN")))
    }
}
