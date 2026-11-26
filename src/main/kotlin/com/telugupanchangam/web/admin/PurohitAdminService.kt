package com.telugupanchangam.web.admin

import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.Firestore
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/** One purohit's public profile — mirrors the app's `data.purohit.PurohitRecord` field for field. */
data class PurohitRecord(
    val uid: String = "", val displayName: String = "", val city: String = "", val mobileNumber: String = "",
    val phonePublic: Boolean = false, val experience: String = "", val gothram: String = ""
)

/** One booking request — mirrors the app's `data.purohit.BookingRequest`. */
data class BookingRequest(
    val id: String = "", val purohitUid: String = "", val purohitName: String = "",
    val devoteeUid: String = "", val devoteeName: String = "", val ritual: String = "",
    val date: String = "", val timeSlot: String = "", val venue: String = "", val durationMins: Int = 0,
    val notes: String = "", val status: String = "pending", val createdAt: Long = 0L
)

/**
 * Read-only access to the purohit directory and booking requests, straight from the same Firestore
 * project (and the "default" database) the app itself uses — see [FirestoreConfig] for how the
 * connection is made, and why it can be absent.
 */
@Service
class PurohitAdminService(private val firestore: Firestore?) {
    private val log = LoggerFactory.getLogger(PurohitAdminService::class.java)

    val connected: Boolean get() = firestore != null

    fun listPurohits(): List<PurohitRecord> {
        val db = firestore ?: return emptyList()
        return runCatching {
            db.collection("purohits").get().get().documents.map { doc ->
                doc.toObject(PurohitRecord::class.java).copy(uid = doc.id)
            }
        }.onFailure { log.error("Could not list purohits", it) }.getOrDefault(emptyList())
    }

    fun listBookings(): List<BookingRequest> {
        val db = firestore ?: return emptyList()
        return runCatching {
            db.collection("bookingRequests").get().get().documents
                .map { doc -> doc.toObject(BookingRequest::class.java).copy(id = doc.id) }
                .sortedByDescending { it.createdAt }
        }.onFailure { log.error("Could not list booking requests", it) }.getOrDefault(emptyList())
    }

    /** Removes a purohit's listing (its public profile and private contact sub-document) — a moderation action. */
    fun removePurohit(uid: String) {
        val db = firestore ?: return
        runCatching {
            val profile: DocumentReference = db.collection("purohits").document(uid)
            profile.collection("private").document("contact").delete().get()
            profile.delete().get()
        }.onFailure { log.error("Could not remove purohit $uid", it) }
    }
}
