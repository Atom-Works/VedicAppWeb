package com.telugupanchangam.web.admin

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

data class FeatureFlag(val key: String, val label: String, val description: String)

/** One row per premium feature: name, description and server key — matches the Android app's
 *  `com.telugupanchangam.app.data.premium.PremiumFeature` enum, feature for feature. */
val PREMIUM_FEATURES = listOf(
    FeatureFlag("KUNDLI_REPORT", "Kundli matching", "Ashta Kuta compatibility report for a couple."),
    FeatureFlag("MATCHING", "Horoscope matching", "Compatibility checks between two birth charts."),
    FeatureFlag("VASTU", "Vastu", "Property compass, room assessment and floor plans."),
    FeatureFlag("GOOD_TIME_CHECK", "Good time check", "Gowri Panchangam / Choghadiya / Hora lookups."),
    FeatureFlag("MUHURTHAM_FINDER", "Muhurtham finder", "Finds auspicious times for an activity."),
    FeatureFlag("BABY_NAMES", "Baby names", "Nakshatra-based baby name suggestions."),
    FeatureFlag("FAMILY_REMINDERS_OVER_LIMIT", "Extra family reminders", "Family members beyond the free limit.")
)

/**
 * A kill switch per premium feature, kept apart from any one user's own premium status: turning a
 * feature off here takes it away from every subscriber at once, until it is turned back on. Everything
 * the app and the admin dashboard read comes from this one table, so there's no second copy to fall
 * out of sync.
 */
@Service
class FeatureFlagService(private val db: JdbcClient) {
    private val clock: Clock = Clock.systemUTC()

    /** Every known feature's current on/off state. A feature never given a row yet reads as on. */
    @Transactional(readOnly = true)
    fun all(): Map<String, Boolean> {
        val stored = db.sql("SELECT feature_key, enabled FROM feature_flag")
            .query { rs, _ -> rs.getString("feature_key") to rs.getBoolean("enabled") }
            .list().toMap()
        return PREMIUM_FEATURES.associate { it.key to (stored[it.key] ?: true) }
    }

    @Transactional
    fun setEnabled(key: String, enabled: Boolean) {
        require(PREMIUM_FEATURES.any { it.key == key }) { "Unknown feature: $key" }
        db.sql(
            """INSERT INTO feature_flag (feature_key, enabled, updated_at) VALUES (:key, :enabled, :now)
               ON DUPLICATE KEY UPDATE enabled = :enabled, updated_at = :now"""
        ).param("key", key).param("enabled", enabled).param("now", clock.millis()).update()
    }
}
