package com.telugupanchangam.web.admin

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.server.ResponseStatusException

@Controller
class PoojaController(private val pooja: PoojaService) {
    @GetMapping("/admin/pooja")
    fun list(model: Model): String {
        model.addAttribute("tab", "pooja")
        model.addAttribute("pujas", pooja.pujas)
        return "admin/pooja-list"
    }

    @GetMapping("/admin/pooja/{id}")
    fun detail(@PathVariable id: String, model: Model): String {
        val puja = pooja.findPuja(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        model.addAttribute("tab", "pooja")
        model.addAttribute("puja", puja)
        return "admin/pooja-detail"
    }

    @GetMapping("/admin/books")
    fun books(model: Model): String {
        model.addAttribute("tab", "pooja")
        model.addAttribute("groups", pooja.bookGroups)
        return "admin/books"
    }
}
