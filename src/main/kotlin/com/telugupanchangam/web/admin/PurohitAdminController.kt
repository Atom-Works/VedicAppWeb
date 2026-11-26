package com.telugupanchangam.web.admin

import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping

@Controller
class PurohitAdminController(private val purohits: PurohitAdminService) {
    @GetMapping("/admin/purohits")
    fun list(model: Model): String {
        model.addAttribute("tab", "purohits")
        model.addAttribute("connected", purohits.connected)
        model.addAttribute("purohits", purohits.listPurohits())
        return "admin/purohits"
    }

    @PostMapping("/admin/purohits/{uid}/remove")
    fun remove(@PathVariable uid: String): String {
        purohits.removePurohit(uid)
        return "redirect:/admin/purohits"
    }

    @GetMapping("/admin/bookings")
    fun bookings(model: Model): String {
        model.addAttribute("tab", "bookings")
        model.addAttribute("connected", purohits.connected)
        model.addAttribute("bookings", purohits.listBookings())
        return "admin/bookings"
    }
}
