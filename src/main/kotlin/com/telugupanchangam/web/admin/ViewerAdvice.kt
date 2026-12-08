package com.telugupanchangam.web.admin

import com.telugupanchangam.web.pages.CityBook
import com.telugupanchangam.web.pages.Ui
import jakarta.servlet.http.HttpServletRequest
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ModelAttribute

/** What every page's frame needs to know about the person looking at it. */
@ControllerAdvice
class ViewerAdvice(private val cities: CityBook) {
    /** The panchang pages are shared by users and the admin, so the frame must know which menu to show. */
    @ModelAttribute("viewerIsAdmin")
    fun viewerIsAdmin(authentication: Authentication?): Boolean =
        authentication?.authorities.orEmpty().any { it.authority == "ROLE_ADMIN" }

    /** Chosen city and language. */
    @ModelAttribute("ui")
    fun ui(request: HttpServletRequest): Ui = Ui.of(request, cities)

    /** The quick city and language bar belongs to the panchang pages, not to Settings or the policy text. */
    @ModelAttribute("prefsBar")
    fun prefsBar(request: HttpServletRequest): Boolean = request.requestURI.startsWith("/panchang/") &&
        request.requestURI !in setOf("/panchang/settings", "/panchang/privacy", "/panchang/terms")
}
