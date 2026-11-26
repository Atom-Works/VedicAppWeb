package com.telugupanchangam.web.admin

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/**
 * Read-only and public on purpose: which premium features are on is not a secret, and the app needs it
 * before anyone signs in (so a turned-off feature never flashes on screen for a moment first).
 */
@RestController
class FeatureFlagController(private val flags: FeatureFlagService) {
    @GetMapping("/api/v1/features")
    fun features(): Map<String, Boolean> = flags.all()
}
