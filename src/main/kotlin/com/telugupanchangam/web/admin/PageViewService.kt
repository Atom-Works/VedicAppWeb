package com.telugupanchangam.web.admin

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.filter.OncePerRequestFilter
import java.sql.ResultSet
import java.time.Clock
import java.time.LocalDate

data class PageViewDay(val day: LocalDate, val views: Int)
data class PageViewTotal(val path: String, val views: Int)

/** Coarse page-view counts for the admin Dashboard: one row per (path, day), incremented on every hit. */
@Service
class PageViewService(private val db: JdbcClient) {
    private val clock: Clock = Clock.systemUTC()

    @Transactional
    fun record(path: String) {
        db.sql(
            """INSERT INTO page_view (path, day, views) VALUES (:path, :day, 1)
               ON DUPLICATE KEY UPDATE views = views + 1"""
        ).param("path", path).param("day", LocalDate.now(clock)).update()
    }

    /** Total views per day for the last [days] days (oldest first), summed across every page — for the Dashboard's chart. */
    @Transactional(readOnly = true)
    fun dailyTotals(days: Int): List<PageViewDay> {
        val since = LocalDate.now(clock).minusDays(days - 1L)
        val byDay = db.sql("SELECT day, SUM(views) AS views FROM page_view WHERE day >= :since GROUP BY day")
            .param("since", since)
            .query { rs, _ -> rs.getObject("day", LocalDate::class.java) to rs.getInt("views") }
            .list().toMap()
        return (0 until days).map { since.plusDays(it.toLong()) }.map { PageViewDay(it, byDay[it] ?: 0) }
    }

    @Transactional(readOnly = true)
    fun topPages(days: Int, limit: Int = 10): List<PageViewTotal> {
        val since = LocalDate.now(clock).minusDays(days - 1L)
        return db.sql(
            """SELECT path, SUM(views) AS views FROM page_view WHERE day >= :since
               GROUP BY path ORDER BY views DESC LIMIT :limit"""
        ).param("since", since).param("limit", limit)
            .query { rs, _ -> map(rs) }.list()
    }

    @Transactional(readOnly = true)
    fun totalViews(days: Int): Int {
        val since = LocalDate.now(clock).minusDays(days - 1L)
        return db.sql("SELECT COALESCE(SUM(views), 0) FROM page_view WHERE day >= :since")
            .param("since", since).query(Int::class.java).single()
    }

    private fun map(rs: ResultSet) = PageViewTotal(rs.getString("path"), rs.getInt("views"))
}

/** Counts a hit for every page view on the public site — skips admin, the API, static assets and the APK itself. */
@Component
class PageViewFilter(private val pageViews: PageViewService) : OncePerRequestFilter() {
    private val ignoredPrefixes = listOf("/admin", "/api", "/css", "/img", "/download/apk", "/session")

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        chain.doFilter(request, response)
        val path = request.requestURI
        if (request.method == "GET" && response.status < 400 && ignoredPrefixes.none { path.startsWith(it) }) {
            runCatching { pageViews.record(path) }
        }
    }
}
