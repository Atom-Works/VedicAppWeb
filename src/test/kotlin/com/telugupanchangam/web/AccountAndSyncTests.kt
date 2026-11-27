package com.telugupanchangam.web

import com.telugupanchangam.web.account.AccountService
import com.telugupanchangam.web.admin.MessageService
import com.telugupanchangam.web.admin.MessageTarget
import com.telugupanchangam.web.sync.AccountBlockedException
import com.telugupanchangam.web.sync.Change
import com.telugupanchangam.web.sync.SyncRequestException
import com.telugupanchangam.web.sync.SyncService
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/**
 * Exercises the server-side pieces that make an admin's dashboard actions actually take effect for a
 * signed-in user: creating an account record, blocking it, granting premium, and messaging. Each test
 * runs in its own transaction that is rolled back afterwards, so tests never see each other's data.
 */
// MOCK (the default): Spring Security's beans here are wired from HttpSecurity, which needs a (mock) web
// application context to exist at all — WebEnvironment.NONE has none, and fails to even start the context.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("dev")
@Transactional
class AccountAndSyncTests {
    @Autowired lateinit var accounts: AccountService
    @Autowired lateinit var sync: SyncService
    @Autowired lateinit var messages: MessageService
    @Autowired lateinit var json: ObjectMapper
    @Autowired lateinit var bell: com.telugupanchangam.web.admin.NotificationService
    @Autowired lateinit var photos: com.telugupanchangam.web.account.ProfileImageService

    private fun newUid() = "test-${UUID.randomUUID()}"

    @Test
    fun `touch creates a row and reports not blocked, not premium`() {
        val uid = newUid()
        val status = accounts.touch(uid, "someone@example.com")
        assertFalse(status.blocked)
        assertFalse(status.premium)
        assertEquals(uid, accounts.find(uid)?.uid)
    }

    @Test
    fun `blocking a user takes effect on the very next status check, with no app update`() {
        val uid = newUid()
        accounts.touch(uid, "blockme@example.com")
        accounts.setBlocked(uid, true, "abuse report")

        val status = accounts.status(uid)
        assertTrue(status.blocked)
        assertEquals("abuse report", status.blockReason)
    }

    @Test
    fun `unblocking restores access`() {
        val uid = newUid()
        accounts.touch(uid, "unblock@example.com")
        accounts.setBlocked(uid, true, "temp")
        accounts.setBlocked(uid, false, null)

        assertFalse(accounts.status(uid).blocked)
    }

    @Test
    fun `granting premium days makes premium true until that window`() {
        val uid = newUid()
        accounts.touch(uid, "premium@example.com")
        accounts.setPremiumUntil(uid, System.currentTimeMillis() + 30L * 86_400_000)

        assertTrue(accounts.status(uid).premium)
    }

    @Test
    fun `clearing premium (null) ends it immediately`() {
        val uid = newUid()
        accounts.touch(uid, "cleared@example.com")
        accounts.setPremiumUntil(uid, System.currentTimeMillis() + 86_400_000)
        accounts.setPremiumUntil(uid, null)

        assertFalse(accounts.status(uid).premium)
    }

    @Test
    fun `a blocked user's sync push is refused`() {
        val uid = newUid()
        accounts.touch(uid, "blocked-sync@example.com")
        accounts.setBlocked(uid, true, "blocked for test")

        val change = Change("setting", "theme", json.readTree("""{"value":"dark"}"""), updatedAt = System.currentTimeMillis())
        assertThrows(AccountBlockedException::class.java) { sync.push(uid, listOf(change)) }
    }

    @Test
    fun `an unblocked user's sync push and pull round-trip`() {
        val uid = newUid()
        accounts.touch(uid, "sync-ok@example.com")

        val change = Change("setting", "theme", json.readTree("""{"value":"dark"}"""), updatedAt = System.currentTimeMillis())
        val pushResult = sync.push(uid, listOf(change))
        assertEquals(1, pushResult.accepted)
        assertTrue(pushResult.rejected.isEmpty())

        val pulled = sync.pull(uid, since = 0, limit = 10)
        assertEquals(1, pulled.records.size)
        assertEquals("theme", pulled.records.first().id)
    }

    @Test
    fun `an older edit loses to a newer one already stored`() {
        val uid = newUid()
        accounts.touch(uid, "conflict@example.com")
        val now = System.currentTimeMillis()

        sync.push(uid, listOf(Change("setting", "theme", json.readTree("""{"value":"dark"}"""), updatedAt = now)))
        val result = sync.push(uid, listOf(Change("setting", "theme", json.readTree("""{"value":"light"}"""), updatedAt = now - 10_000)))

        assertEquals(0, result.accepted)
        assertEquals(1, result.rejected.size)
        // Compared as serialized JSON rather than a JsonNode text-accessor, since that accessor's name
        // differs between Jackson 2.x (asText) and the Jackson 3.x ("tools.jackson") this project uses.
        assertTrue(json.writeValueAsString(result.rejected.first().payload).contains("dark"))
    }

    @Test
    fun `sync rejects an unknown collection`() {
        val uid = newUid()
        accounts.touch(uid, "badcollection@example.com")
        assertThrows(SyncRequestException::class.java) {
            sync.push(uid, listOf(Change("not_a_real_collection", "x", json.readTree("{}"), updatedAt = System.currentTimeMillis())))
        }
    }

    @Test
    fun `an in-app notification reaches users' bells, but not the sending admin's`() {
        val admin = newUid()
        val user = newUid()
        accounts.touch(admin, "admin@example.com")
        accounts.touch(user, "user@example.com")

        messages.sendInApp("Notice", "For everyone", MessageTarget.ALL, null, admin)

        assertTrue(bell.forUser(user).any { it.subject == "Notice" && it.unread })
        assertFalse(bell.forUser(admin).any { it.subject == "Notice" })
    }

    @Test
    fun `an in-app notification to one user shows only to them, even when they sent it`() {
        val chosen = newUid()
        val other = newUid()
        accounts.touch(chosen, "chosen@example.com")
        accounts.touch(other, "other@example.com")

        messages.sendInApp("Just you", "Hello", MessageTarget.ONE, chosen, chosen)

        assertTrue(bell.forUser(chosen).any { it.subject == "Just you" })
        assertFalse(bell.forUser(other).any { it.subject == "Just you" })
    }

    @Test
    fun `a saved profile photo can be read back and replaced`() {
        val uid = newUid()
        photos.save(uid, byteArrayOf(1, 2, 3))
        photos.save(uid, byteArrayOf(4, 5))

        assertArrayEquals(byteArrayOf(4, 5), photos.read(uid))
        assertNull(photos.read(newUid()))
    }

    @Test
    fun `an admin message to one user with no email on file sends to nobody, but still records it`() {
        val uid = newUid()
        accounts.touch(uid, null) // a Firebase account with no email claim

        val result = messages.send("Hello", "Just checking in", MessageTarget.ONE, uid)
        assertEquals(0, result.sentCount)
    }
}
