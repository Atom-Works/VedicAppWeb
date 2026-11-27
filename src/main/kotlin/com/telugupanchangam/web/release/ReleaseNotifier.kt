package com.telugupanchangam.web.release

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.Message
import com.google.firebase.messaging.MulticastMessage
import com.google.firebase.messaging.Notification
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Service
import java.io.FileInputStream

/** Every signed-in Android client subscribes itself to this FCM topic; nobody else needs to know about it. */
const val RELEASE_TOPIC = "release_updates"

/**
 * A separate [FirebaseApp] instance (name "messaging"), because [com.telugupanchangam.web.admin.FirestoreConfig]
 * already builds its own Firestore client straight from [GoogleCredentials] without going through FirebaseApp at
 * all — initializing the default FirebaseApp here as well would be redundant and risks a "already exists" clash
 * if both configs ever raced on startup.
 */
@Configuration
class FirebaseMessagingConfig {
    private val log = LoggerFactory.getLogger(FirebaseMessagingConfig::class.java)

    @Bean
    fun firebaseMessaging(@Value("\${vedic.firebase.credentials-path:}") credentialsPath: String): FirebaseMessaging? {
        if (credentialsPath.isBlank()) {
            log.warn("vedic.firebase.credentials-path is not set: new-release push notifications are disabled.")
            return null
        }
        return runCatching {
            val credentials = FileInputStream(credentialsPath).use { GoogleCredentials.fromStream(it) }
            val options = FirebaseOptions.builder().setCredentials(credentials).build()
            val app = FirebaseApp.getApps().firstOrNull { it.name == "messaging" } ?: FirebaseApp.initializeApp(options, "messaging")
            FirebaseMessaging.getInstance(app)
        }.onFailure { log.warn("Could not initialize Firebase Messaging: ${it.message}") }.getOrNull()
    }
}

/** Pushes a notification to every signed-in Android user when the admin publishes a new APK. */
@Service
class ReleaseNotifier(private val messaging: FirebaseMessaging?) {
    private val log = LoggerFactory.getLogger(ReleaseNotifier::class.java)

    fun notifyNewRelease(versionName: String, versionCode: Int) {
        val sender = messaging
        if (sender == null) {
            log.warn("Firebase Messaging is not configured: skipping new-release notification for $versionName.")
            return
        }
        val message = Message.builder()
            .setTopic(RELEASE_TOPIC)
            .setNotification(
                Notification.builder()
                    .setTitle("New update available")
                    .setBody("AtomWorks uploaded version $versionName. Tap to download.")
                    .build()
            )
            .putData("type", "new_release")
            .putData("versionName", versionName)
            .putData("versionCode", versionCode.toString())
            .build()
        runCatching { sender.send(message) }
            .onSuccess { log.info("Sent new-release notification for $versionName ($it).") }
            .onFailure { log.warn("Could not send new-release notification: ${it.message}") }
    }

    /** An admin-composed announcement — same topic and bell icon as a new release, any title/body. */
    fun notifyCustom(title: String, body: String): Boolean {
        val sender = messaging
        if (sender == null) {
            log.warn("Firebase Messaging is not configured: skipping admin notification \"$title\".")
            return false
        }
        val message = Message.builder()
            .setTopic(RELEASE_TOPIC)
            .setNotification(Notification.builder().setTitle(title).setBody(body).build())
            .putData("type", "admin_broadcast")
            .build()
        return runCatching { sender.send(message) }
            .onSuccess { log.info("Sent admin notification \"$title\" ($it).") }
            .onFailure { log.warn("Could not send admin notification: ${it.message}") }
            .isSuccess
    }

    /** A targeted admin announcement (Premium/Free/One user) — pushed straight to those devices'
     *  registered tokens, rather than the "everyone" topic. Silently does nothing if none of the
     *  recipients have a registered device (e.g. they've never opened the Android app). */
    fun notifyTokens(tokens: List<String>, title: String, body: String) {
        val sender = messaging
        if (sender == null || tokens.isEmpty()) return
        val message = MulticastMessage.builder()
            .addAllTokens(tokens)
            .setNotification(Notification.builder().setTitle(title).setBody(body).build())
            .putData("type", "admin_broadcast")
            .build()
        runCatching { sender.sendEachForMulticast(message) }
            .onSuccess { log.info("Sent targeted notification \"$title\" to ${tokens.size} device(s): ${it.successCount} succeeded, ${it.failureCount} failed.") }
            .onFailure { log.warn("Could not send targeted notification: ${it.message}") }
    }
}
