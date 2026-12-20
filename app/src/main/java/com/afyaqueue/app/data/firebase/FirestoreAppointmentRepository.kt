package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.AfyaLog
import com.afyaqueue.app.data.repository.AppointmentRepository
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.PatientQueueEntry
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.queueIdFor
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.BookingConflictException
import com.afyaqueue.app.domain.usecase.BookingErrors
import com.afyaqueue.app.domain.usecase.BookingRules
import com.afyaqueue.app.domain.usecase.PermissionException
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.NewAppointment
import com.afyaqueue.app.domain.usecase.Reschedule
import com.afyaqueue.app.domain.usecase.SlotLocks
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.time.Instant

private const val DEFAULT_SERVICE_MINUTES = 10
/** Writes wait for the server; offline they would otherwise hang. */
private const val WRITE_TIMEOUT_MS = 15_000L

/**
 * Booking, rescheduling, cancellation and check-in. Each is one batch or
 * transaction whose exact shape firestore.rules verifies (slot locks,
 * queue counters, audit event, notifications), as in the reference app.
 */
class FirestoreAppointmentRepository : AppointmentRepository {

    override fun watchForPatient(patientId: String): Flow<List<Appointment>> =
        db.collection(Col.appointments).whereEqualTo("patientId", patientId).orderBy("scheduledAt").flow()
            .map { snap -> snap.documents.mapNotNull(Parsers::appointment) }

    private suspend fun <T> timed(message: String, block: suspend () -> T): T =
        try {
            withTimeout(WRITE_TIMEOUT_MS) { block() }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            // The write may still reach the server later, so don't invite a duplicate.
            throw AppException(message)
        }

    /**
     * Booking and rescheduling boundary. A refused write is a booking
     * conflict only when a slot lock for this time is actually held by
     * another appointment (re-read from the server); any other refusal stays
     * a non-conflict failure. Pass-through for AppExceptions raised inside.
     */
    private suspend fun <T> bookingCall(
        operation: String, notSaved: String, probe: suspend () -> BookingConflictException?, block: suspend () -> T,
    ): T = try {
        AfyaLog.d("booking", "$operation start")
        block().also { AfyaLog.d("booking", "$operation success") }
    } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        AfyaLog.d("booking", "$operation failure ${AfyaLog.describe(e)}")
        if (e is AppException) throw e
        if (e.isWriteRefusal()) {
            val conflict = try {
                probe()
            } catch (p: Throwable) {
                if (p is kotlinx.coroutines.CancellationException) throw p
                AfyaLog.d("booking", "$operation lock check failed ${AfyaLog.describe(p)}")
                null
            }
            AfyaLog.d("booking", "$operation conflict=${conflict?.kind}")
            throw conflict ?: PermissionException(notSaved)
        }
        throw e.toAppException(notSaved)
    }

    private fun Throwable.isWriteRefusal(): Boolean =
        this is FirebaseFirestoreException && code in setOf(
            FirebaseFirestoreException.Code.PERMISSION_DENIED, FirebaseFirestoreException.Code.ABORTED,
            FirebaseFirestoreException.Code.ALREADY_EXISTS, FirebaseFirestoreException.Code.FAILED_PRECONDITION,
        )

    /** Whether this time's doctor/patient locks belong to an appointment other than [ownId]. */
    private suspend fun heldLocks(
        hospitalId: String, patientId: String, doctorId: String?, start: Instant, durationMinutes: Int?, ownId: String?,
    ): BookingConflictException? {
        val doctorHeld = if (doctorId != null && durationMinutes != null) {
            val blocks = SlotLocks.blockStarts(start, durationMinutes).toSet()
            db.collection(Col.doctorSlots).whereEqualTo("hospitalId", hospitalId).whereEqualTo("doctorId", doctorId)
                .whereGreaterThanOrEqualTo("startAt", blocks.min().tsMillis())
                .whereLessThan("startAt", (blocks.max() + 1).tsMillis())
                .get(Source.SERVER).await().documents
                .any { it.str("appointmentId") != ownId && it.instant("startAt")?.toEpochMilli() in blocks }
        } else false
        val patientHeld = db.collection(Col.patientSlots).whereEqualTo("patientId", patientId)
            .whereEqualTo("startAt", start.ts())
            .get(Source.SERVER).await().documents
            .any { it.str("appointmentId") != ownId }
        return BookingErrors.conflict(doctorSlotHeld = doctorHeld, patientSlotHeld = patientHeld)
    }

    override suspend fun book(appointment: NewAppointment): String {
        val a = appointment
        val ref = db.collection(Col.appointments).document()
        return bookingCall(
            "book", BookingErrors.NOT_SAVED,
            probe = { heldLocks(a.hospitalId, a.patientId, a.doctorId, a.scheduledAt, a.durationMinutes, ref.id) },
        ) {
            if (!SlotLocks.isOnGrid(a.scheduledAt)) throw AppException("Please choose one of the listed times.")
            val startAt = a.scheduledAt.ts()
            // Display name and callback number come from the patient's own profile (rules check them).
            val profile = db.collection(Col.users).document(a.patientId).get().await()
            val batch = db.batch()
            // Logged (AfyaDiag, debug builds) exactly as written, so a refusal can be
            // matched to the rule that saw it. Any-doctor bookings write doctorId = null.
            fun put(doc: com.google.firebase.firestore.DocumentReference, data: Map<String, Any?>) {
                AfyaLog.d("booking", WriteDiag.describe(doc.path, data))
                batch.set(doc, data)
            }
            put(
                ref, mapOf(
                    "hospitalId" to a.hospitalId, "patientId" to a.patientId,
                    "patientName" to (profile.str("fullName") ?: ""), "patientPhone" to (profile.str("phone") ?: ""),
                    "visitId" to Dates.visitId(a.patientId, a.scheduledAt), "serviceId" to a.serviceId,
                    "doctorId" to a.doctorId, "scheduledAt" to startAt, "date" to Dates.dateKey(a.scheduledAt),
                    "durationMinutes" to a.durationMinutes, "visitType" to a.visitType.id, "status" to "booked",
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            put(
                db.collection(Col.patientSlots).document(SlotLocks.patientLockId(a.patientId, a.scheduledAt.toEpochMilli())),
                mapOf("hospitalId" to a.hospitalId, "patientId" to a.patientId, "startAt" to startAt, "appointmentId" to ref.id)
            )
            if (a.doctorId != null) {
                // One lock per started 15-minute block (20 min = 2); rules: blockCount().
                for (block in SlotLocks.blockStarts(a.scheduledAt, a.durationMinutes)) {
                    put(
                        db.collection(Col.doctorSlots).document(SlotLocks.doctorLockId(a.doctorId, block)),
                        mapOf("hospitalId" to a.hospitalId, "doctorId" to a.doctorId, "startAt" to block.tsMillis(), "appointmentId" to ref.id)
                    )
                }
            }
            put(
                db.collection(Col.notifications).document("${ref.id}_booked"), mapOf(
                    "userId" to a.patientId, "hospitalId" to a.hospitalId, "type" to "appointment-booked",
                    "title" to a.noticeTitle, "body" to a.noticeBody, "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(), "relatedAppointmentId" to ref.id,
                    "relatedHospitalId" to a.hospitalId,
                )
            )
            timed("We couldn't confirm your booking. Check My Appointments before trying again.") { batch.commit().await() }
            ref.id
        }
    }

    override suspend fun reschedule(change: Reschedule) =
        bookingCall(
            "reschedule", BookingErrors.NOT_MOVED,
            probe = { heldLocks(change.hospitalId, change.patientId, change.doctorId, change.to, change.durationMinutes, change.appointmentId) },
        ) {
            val c = change
            if (!SlotLocks.isOnGrid(c.to)) throw AppException("Please choose one of the listed times.")
            val ref = db.collection(Col.appointments).document(c.appointmentId)
            timed("We couldn't confirm the new time. Check My Appointments before trying again.") {
                db.runTransaction { t ->
                    // Re-read inside the transaction: a second tap, another device or a check-in
                    // in between makes this one fail instead of doubling up.
                    val snap = t.get(ref)
                    val current = if (snap.exists()) Parsers.appointment(snap) else null
                    if (current == null || current.status != AppointmentStatus.Booked) {
                        throw AppException("This appointment can no longer be rescheduled in the app.")
                    }
                    if (current.scheduledAt != c.from) {
                        throw AppException("This appointment was just changed. Check it before trying again.")
                    }
                    val count = (snap.int("rescheduleCount") ?: 0) + 1
                    val hospitalId = snap.text("hospitalId")
                    val startAt = c.to.ts()
                    // Same document: id, hospital, service, doctor and duration never change.
                    t.update(
                        ref, mapOf(
                            "scheduledAt" to startAt, "date" to Dates.dateKey(c.to),
                            "visitId" to Dates.visitId(c.patientId, c.to), "rescheduleCount" to count,
                            "rescheduledAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    // Locks move with it; rules refuse new ones someone else holds.
                    t.delete(db.collection(Col.patientSlots).document(SlotLocks.patientLockId(c.patientId, c.from.toEpochMilli())))
                    t.set(
                        db.collection(Col.patientSlots).document(SlotLocks.patientLockId(c.patientId, c.to.toEpochMilli())),
                        mapOf("hospitalId" to hospitalId, "patientId" to c.patientId, "startAt" to startAt, "appointmentId" to c.appointmentId)
                    )
                    if (c.doctorId != null) {
                        val (release, acquire) = SlotLocks.doctorBlockChanges(c.from, c.to, c.durationMinutes)
                        release.forEach { t.delete(db.collection(Col.doctorSlots).document(SlotLocks.doctorLockId(c.doctorId, it))) }
                        acquire.forEach {
                            t.set(
                                db.collection(Col.doctorSlots).document(SlotLocks.doctorLockId(c.doctorId, it)),
                                mapOf("hospitalId" to hospitalId, "doctorId" to c.doctorId, "startAt" to it.tsMillis(), "appointmentId" to c.appointmentId)
                            )
                        }
                    }
                    // Audit: appointments/{id}/events/{n} (Admin → Audit lists it).
                    t.set(
                        ref.collection("events").document(count.toString()), mapOf(
                            "action" to "appointment-rescheduled", "at" to FieldValue.serverTimestamp(),
                            "by" to c.patientId, "byRole" to "patient", "hospitalId" to hospitalId,
                            "patientName" to snap.text("patientName"), "serviceId" to current.serviceId,
                            "doctorId" to c.doctorId, "fromScheduledAt" to c.from.ts(), "toScheduledAt" to startAt,
                        )
                    )
                    t.set(
                        db.collection(Col.notifications).document("${c.appointmentId}_rescheduled_$count"), mapOf(
                            "userId" to c.patientId, "hospitalId" to hospitalId, "type" to "appointment-rescheduled",
                            "title" to c.noticeTitle, "body" to c.noticeBody, "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(), "relatedAppointmentId" to c.appointmentId,
                            "relatedHospitalId" to hospitalId,
                        )
                    )
                    null
                }.await()
            }
            Unit
        }

    override suspend fun cancel(appointmentId: String) =
        firebaseCall("This appointment can no longer be cancelled in the app.") {
            val ref = db.collection(Col.appointments).document(appointmentId)
            val snap = ref.get().await()
            val a = (if (snap.exists()) Parsers.appointment(snap) else null)
                ?: throw AppException("This appointment could not be found.")
            val batch = db.batch()
            batch.update(
                ref, mapOf(
                    "status" to "cancelled", "cancelledAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // Release the time so others can book it (rules require this in the same write).
            batch.delete(db.collection(Col.patientSlots).document(SlotLocks.patientLockId(a.patientId, a.scheduledAt.toEpochMilli())))
            if (a.doctorId != null && a.durationMinutes != null) {
                SlotLocks.blockStarts(a.scheduledAt, a.durationMinutes).forEach {
                    batch.delete(db.collection(Col.doctorSlots).document(SlotLocks.doctorLockId(a.doctorId, it)))
                }
            }
            timed("We couldn't confirm the cancellation. Check My Appointments before trying again.") { batch.commit().await() }
            Unit
        }

    override suspend fun checkIn(appointmentId: String, patientId: String): PatientQueueEntry =
        firebaseCall("This appointment can't be checked in right now.") {
            val appointmentRef = db.collection(Col.appointments).document(appointmentId)
            db.runTransaction { t ->
                val snap = t.get(appointmentRef)
                val a = (if (snap.exists()) Parsers.appointment(snap) else null)
                if (a == null || a.patientId != patientId) throw AppException("This appointment could not be found.")
                if (!BookingRules.canCheckIn(a)) throw AppException("This appointment can't be checked in right now.")
                val queueId = queueIdFor(a.serviceId, a.date)
                val queueRef = db.collection(Col.queues).document(queueId)
                val queue = t.get(queueRef)
                // A deactivated doctor isn't readable by patients; check-in still works,
                // only the doctor's notification is skipped.
                val doctorUserId = a.doctorId?.let { id ->
                    runCatching { t.get(db.collection(Col.doctors).document(id)).str("userId") }.getOrNull()
                }
                val queueNumber = (if (queue.exists()) queue.int("lastNumber") ?: 0 else 0) + 1
                // Rules re-derive this from server time (rules 10–11).
                val scheduledPriority = !Instant.now().isAfter(a.scheduledAt)
                t.update(
                    appointmentRef, mapOf(
                        "status" to "checked-in", "checkedInAt" to FieldValue.serverTimestamp(),
                        "scheduledPriority" to scheduledPriority, "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (queue.exists()) {
                    t.update(queueRef, mapOf("lastNumber" to queueNumber, "lastEntryId" to appointmentId, "updatedAt" to FieldValue.serverTimestamp()))
                } else {
                    t.set(
                        queueRef, mapOf(
                            "hospitalId" to a.hospitalId, "serviceId" to a.serviceId, "date" to a.date,
                            "lastNumber" to queueNumber, "lastEntryId" to appointmentId, "nowServing" to 0,
                            "status" to "open", "estimatedServiceMinutes" to (a.durationMinutes ?: DEFAULT_SERVICE_MINUTES),
                            "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                // Entry id = appointment id: one entry per appointment, ever (rule 9).
                t.set(
                    db.collection(Col.queueEntries).document(appointmentId), mapOf(
                        "hospitalId" to a.hospitalId, "doctorId" to a.doctorId, "queueId" to queueId,
                        "appointmentId" to appointmentId, "visitId" to a.visitId, "patientId" to patientId,
                        "patientName" to snap.text("patientName"), "patientPhone" to snap.text("patientPhone"),
                        "queueNumber" to queueNumber, "status" to "waiting", "scheduledPriority" to scheduledPriority,
                        "checkedInAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (doctorUserId != null) {
                    val name = snap.text("patientName").ifBlank { "A patient" }
                    t.set(
                        db.collection(Col.notifications).document("${appointmentId}_checkin"), mapOf(
                            "userId" to doctorUserId, "hospitalId" to a.hospitalId, "type" to "patient-checked-in",
                            "title" to "Patient checked in", "body" to "$name is in your queue as #$queueNumber.",
                            "read" to false, "createdAt" to FieldValue.serverTimestamp(),
                            "relatedAppointmentId" to appointmentId, "relatedQueueEntryId" to appointmentId,
                            "relatedHospitalId" to a.hospitalId,
                        )
                    )
                }
                PatientQueueEntry(
                    id = appointmentId, hospitalId = a.hospitalId, appointmentId = appointmentId, queueId = queueId,
                    queueNumber = queueNumber, status = QueueStatus.Waiting, scheduledPriority = scheduledPriority,
                    nowServing = if (queue.exists()) queue.int("nowServing") ?: 0 else 0,
                    serviceMinutes = if (queue.exists()) queue.int("estimatedServiceMinutes") ?: DEFAULT_SERVICE_MINUTES
                    else a.durationMinutes ?: DEFAULT_SERVICE_MINUTES,
                )
            }.await()
        }

    /** The patient's entries, each joined live with its queue ("now serving"). */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun watchPatientQueue(patientId: String): Flow<List<PatientQueueEntry>> =
        db.collection(Col.queueEntries).whereEqualTo("patientId", patientId).flow().flatMapLatest { snap ->
            val entries = snap.documents.filter { QueueStatus.from(it.get("status")) != null && it.int("queueNumber") != null }
            val queueIds = entries.map { it.text("queueId") }.distinct()
            if (queueIds.isEmpty()) return@flatMapLatest flowOf(emptyList())
            combine(queueIds.map { id -> db.collection(Col.queues).document(id).flow().map { id to it } }) { queues ->
                val byId = queues.toMap()
                entries.map { e ->
                    val q = byId[e.text("queueId")]
                    PatientQueueEntry(
                        id = e.id, hospitalId = e.text("hospitalId"), appointmentId = e.text("appointmentId"),
                        queueId = e.text("queueId"), queueNumber = e.int("queueNumber")!!,
                        status = QueueStatus.from(e.get("status"))!!, scheduledPriority = e.bool("scheduledPriority"),
                        nowServing = q?.int("nowServing") ?: 0,
                        serviceMinutes = q?.int("estimatedServiceMinutes") ?: DEFAULT_SERVICE_MINUTES,
                        callCount = e.int("callCount") ?: 0,
                    )
                }
            }
        }
}
