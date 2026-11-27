package com.telugupanchangam.web.release

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/** One FCM token per device, so a targeted admin message (Premium/Free/One user) can be pushed straight
 *  to that user's phone(s) instead of only the "everyone" topic broadcast. The Android app registers its
 *  token here right after sign-in (see /api/v1/notifications/register-token). */
@Service
class DeviceTokenService(private val db: JdbcClient) {
    private val clock: Clock = Clock.systemUTC()

    @Transactional
    fun register(uid: String, token: String) {
        db.sql(
            """INSERT INTO device_token (token, user_uid, updated_at) VALUES (:token, :uid, :now)
               ON DUPLICATE KEY UPDATE user_uid = :uid, updated_at = :now"""
        ).param("token", token).param("uid", uid).param("now", clock.millis()).update()
    }

    @Transactional(readOnly = true)
    fun tokensFor(uids: List<String>): List<String> {
        if (uids.isEmpty()) return emptyList()
        return db.sql("SELECT token FROM device_token WHERE user_uid IN (:uids)")
            .param("uids", uids).query(String::class.java).list().filterNotNull()
    }
}
