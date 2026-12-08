package com.telugupanchangam.web.admin

import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import com.telugupanchangam.web.pages.Ui
import com.telugupanchangam.app.feature.services.vastu.VastuZones
import org.springframework.web.bind.annotation.RequestParam

@Controller
class ReferenceController(private val temples: TempleService, private val vastu: VastuReferenceService) {
    @GetMapping("/panchang/temples")
    fun temples(
        @RequestParam(required = false) lat: Double?, @RequestParam(required = false) lon: Double?,
        @RequestParam(defaultValue = "15") radiusKm: Int,
        @ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model
    ): String {
        // The chosen city, unless a point was typed in.
        val useLat = lat ?: ui.place.latitude
        val useLon = lon ?: ui.place.longitude
        model.addAttribute("tab", "temples")
        model.addAttribute("lat", useLat)
        model.addAttribute("lon", useLon)
        model.addAttribute("radiusKm", radiusKm.coerceIn(1, 50))
        val results = this.temples.nearby(useLat, useLon, radiusKm.coerceIn(1, 50))
        model.addAttribute("results", results)
        model.addAttribute("searchFailed", results == null)
        return "admin/temples"
    }

    @GetMapping("/panchang/vastu")
    fun vastu(@ModelAttribute(name = "ui", binding = false) ui: Ui, model: Model): String {
        model.addAttribute("tab", "vastu")
        // Telugu direction advice is the app's own text.
        val zones = if (!ui.te) vastu.zones.map { it.title to it.text }
        else VastuZones.guidance.values.map { it.titleTe to it.te.replace("\n", " ") }
        model.addAttribute("zones", zones)
        model.addAttribute("rules", vastu.roomRules)
        return "admin/vastu"
    }
}
