package com.telugupanchangam.web.admin

import com.google.auth.oauth2.GoogleCredentials
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreOptions
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.io.FileInputStream

/**
 * The same Firestore project and database the Android app's [com.telugupanchangam.app.data.purohit...]
 * repositories write to — the purohit directory and bookings have no copy in MySQL, Firestore is where
 * they live. "default" (plain text) is the database id actually created in the Firebase console for this
 * project, not the SDK's implicit "(default)" database — see the app's own FirebaseModule for the same note.
 *
 * Nullable on purpose: without a service account configured (the normal case on a fresh checkout or in
 * tests), this bean is simply absent, and [PurohitAdminService] reports "not connected" instead of the
 * whole application failing to start — the same pattern [MessageService] uses for JavaMailSender.
 */
@Configuration
class FirestoreConfig {
    private val log = LoggerFactory.getLogger(FirestoreConfig::class.java)

    @Bean
    fun firestore(
        @Value("\${vedic.firebase.project-id}") projectId: String,
        @Value("\${vedic.firebase.credentials-path:}") credentialsPath: String
    ): Firestore? {
        if (credentialsPath.isBlank()) {
            log.warn("vedic.firebase.credentials-path is not set: the Purohit directory/bookings pages will show as not connected.")
            return null
        }
        return runCatching {
            val credentials = FileInputStream(credentialsPath).use { GoogleCredentials.fromStream(it) }
            FirestoreOptions.newBuilder()
                .setProjectId(projectId)
                .setDatabaseId("default")
                .setCredentials(credentials)
                .build()
                .service
        }.onFailure { log.error("Could not connect to Firestore using $credentialsPath", it) }.getOrNull()
    }
}
