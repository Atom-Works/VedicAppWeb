package com.telugupanchangam.web.admin

import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ModelAttribute

/** The panchang pages are shared by users and the admin, so the page shell must know which menu to show. */
@ControllerAdvice(basePackageClasses = [ViewerAdvice::class])
class ViewerAdvice {
    @ModelAttribute("viewerIsAdmin")
    fun viewerIsAdmin(authentication: Authentication?): Boolean =
        authentication?.authorities.orEmpty().any { it.authority == "ROLE_ADMIN" }
}
