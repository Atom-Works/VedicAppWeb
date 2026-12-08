package com.telugupanchangam.web.admin

import com.telugupanchangam.web.panchang.Place
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam

@Controller
class ReferenceController(private val temples: TempleService, private val vastu: VastuReferenceService) {
    @GetMapping("/panchang/temples")
    fun temples(
        @RequestParam(required = false) lat: Double?, @RequestParam(required = false) lon: Double?,
        @RequestParam(defaultValue = "15") radiusKm: Int, model: Model
    ): String {
        // Hyderabad by default, same as every other reference page on this dashboard.
        val useLat = lat ?: Place.Hyderabad.latitude
        val useLon = lon ?: Place.Hyderabad.longitude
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
    fun vastu(model: Model): String {
        model.addAttribute("tab", "vastu")
        model.addAttribute("zones", vastu.zones)
        model.addAttribute("rules", vastu.roomRules)
        return "admin/vastu"
    }
}
