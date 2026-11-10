package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.data.repository.NoticeContext
import com.afyaqueue.app.data.repository.StaffQueueRepository
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.StaffQueue
import com.afyaqueue.app.domain.model.StaffQueueEntry
import com.afyaqueue.app.domain.model.serviceIdOfQueue
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.CallTarget
import com.afyaqueue.app.domain.usecase.HoldReason
import com.afyaqueue.app.domain.usecase.QueueAction
import com.afyaqueue.app.domain.usecase.QueueRules
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Staff and doctor queue operations (reference: firestore-staff-queue-repository.ts).
 * Each action is one transaction: the entry's next status + stamps, exactly
 * one audit event queueEntries/{id}/events/{n}, the patient's notification
 * "{entryId}_{n}" and, for Complete/No Show, the appointment.
 */
class FirestoreStaffQueueRepository : StaffQueueRepository {
    /** Appointment time, fetched once per entry (staff never read patient profiles). */
    private val scheduledAtCache = ConcurrentHashMap<String, Instant>()

    private fun uid(): String = FirebaseAuth.getInstance().currentUser?.uid ?: throw AppException("Please sign in again.")

    override fun watchVisits(hospitalId: String, date: String, doctorId: String?): Flow<List<Appointment>> {
        var q: Query = db.collection(Col.appointments).whereEqualTo("hospitalId", hospitalId).whereEqualTo("date", date)
        // Doctors may only read appointments assigned to them.
        if (doctorId != null) q = q.whereEqualTo("doctorId", doctorId)
        return q.flow().map { snap ->
            snap.documents.mapNotNull(Parsers::appointment).filter { it.status != AppointmentStatus.Cancelled }
                .sortedBy { it.scheduledAt }
        }
    }

    override fun watchQueues(hospitalId: String, date: String): Flow<List<StaffQueue>> =
        db.collection(Col.queues).whereEqualTo("hospitalId", hospitalId).whereEqualTo("date", date).flow()
            .map { snap ->
                snap.documents.mapNotNull { d ->
                    StaffQueue(
                        d.id, d.str("serviceId") ?: return@mapNotNull null, d.str("date") ?: return@mapNotNull null,
                        d.int("nowServing") ?: 0, d.int("lastNumber") ?: 0,
                    )
                }
            }

    private suspend fun toEntry(d: DocumentSnapshot): StaffQueueEntry? {
        val status = QueueStatus.from(d.get("status")) ?: return null
        val number = d.int("queueNumber") ?: return null
        val appointmentId = d.text("appointmentId")
        val scheduledAt = scheduledAtCache[appointmentId] ?: runCatching {
            db.collection(Col.appointments).document(appointmentId).get().await().instant("scheduledAt")
        }.getOrNull()?.also { scheduledAtCache[appointmentId] = it }
        val queueId = d.text("queueId")
        return StaffQueueEntry(
            id = d.id, appointmentId = appointmentId, hospitalId = d.text("hospitalId"), queueId = queueId,
            queueNumber = number, status = status, scheduledPriority = d.bool("scheduledPriority"),
            checkedInAt = d.instant("checkedInAt"), callCount = d.int("callCount") ?: 0,
            lastCalledAt = d.instant("lastCalledAt"), serviceStartedAt = d.instant("serviceStartedAt"),
            patientId = d.text("patientId"), patientName = d.text("patientName"), patientPhone = d.text("patientPhone"),
            doctorId = d.str("doctorId"), serviceId = serviceIdOfQueue(queueId), scheduledAt = scheduledAt,
        )
    }

    override fun watchEntries(hospitalId: String, queueIds: List<String>): Flow<List<StaffQueueEntry>> {
        if (queueIds.isEmpty()) return flowOf(emptyList())
        // `in` takes up to 30 values: one per service queue today. Rules: own hospital only.
        return db.collection(Col.queueEntries).whereEqualTo("hospitalId", hospitalId)
            .whereIn("queueId", queueIds.take(30)).flow()
            .map { snap -> snap.documents.mapNotNull { toEntry(it) } }
    }

    override fun watchDoctorEntries(hospitalId: String, doctorId: String, since: Instant): Flow<List<StaffQueueEntry>> =
        // Rules only let a doctor read entries assigned to them.
        db.collection(Col.queueEntries).whereEqualTo("hospitalId", hospitalId).whereEqualTo("doctorId", doctorId)
            .whereGreaterThanOrEqualTo("checkedInAt", since.ts()).flow()
            .map { snap -> snap.documents.mapNotNull { toEntry(it) } }

    private fun actionFields(action: QueueAction, uid: String, entry: DocumentSnapshot, hold: HoldReason?): Map<String, Any> {
        val now = FieldValue.serverTimestamp()
        return when (action) {
            QueueAction.Call, QueueAction.CallAgain ->
                mapOf("callCount" to (entry.int("callCount") ?: 0) + 1, "lastCalledAt" to now, "lastCalledBy" to uid)
            QueueAction.Hold -> buildMap {
                put("heldAt", now); put("heldBy", uid); if (hold != null) put("holdReason", hold.id)
            }
            QueueAction.Resume -> mapOf("resumedAt" to now, "resumedBy" to uid)
            QueueAction.Start -> mapOf("serviceStartedAt" to now, "serviceStartedBy" to uid)
            QueueAction.UndoStart -> mapOf("startUndoneAt" to now, "startUndoneBy" to uid)
            QueueAction.Complete -> mapOf("completedAt" to now, "completedBy" to uid)
            QueueAction.NoShow -> mapOf("noShowAt" to now, "noShowBy" to uid)
        }
    }

    private fun writeTransition(
        t: Transaction, entry: DocumentSnapshot, action: QueueAction, uid: String, role: MemberRole,
        context: NoticeContext, hold: HoldReason?,
    ) {
        val eventCount = (entry.int("eventCount") ?: 0) + 1
        t.update(
            entry.reference,
            mapOf("status" to action.to.id, "eventCount" to eventCount, "updatedAt" to FieldValue.serverTimestamp(), "updatedBy" to uid) +
                actionFields(action, uid, entry, hold)
        )
        // Context copied from the entry (rules check it) for the admin audit history.
        t.set(
            entry.reference.collection("events").document(eventCount.toString()), mapOf(
                "action" to action.id, "from" to action.from.id, "to" to action.to.id,
                "at" to FieldValue.serverTimestamp(), "by" to uid, "byRole" to role.id,
                "hospitalId" to entry.get("hospitalId"), "queueId" to entry.get("queueId"),
                "queueNumber" to entry.get("queueNumber"), "patientName" to (entry.str("patientName") ?: ""),
            )
        )
        val patientId = entry.str("patientId")
        val notice = QueueRules.notice(action, entry.int("queueNumber") ?: 0, context.serviceName, context.hospitalName)
        if (notice != null && patientId != null) {
            // "{entryId}_{n}" is create-only, so a repeated write can't duplicate it.
            t.set(
                db.collection(Col.notifications).document("${entry.id}_$eventCount"), mapOf(
                    "userId" to patientId, "hospitalId" to entry.get("hospitalId"), "type" to notice.first,
                    "title" to notice.second, "body" to notice.third, "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(), "relatedAppointmentId" to entry.text("appointmentId"),
                    "relatedQueueEntryId" to entry.id, "relatedHospitalId" to entry.get("hospitalId"),
                )
            )
        }
        if (action == QueueAction.Complete || action == QueueAction.NoShow) {
            val complete = action == QueueAction.Complete
            t.update(
                db.collection(Col.appointments).document(entry.text("appointmentId")), mapOf(
                    "status" to if (complete) "completed" else "no-show",
                    (if (complete) "completedAt" else "noShowAt") to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
    }

    /** One retry when someone else changed the entry first: rules refuse the stale write. */
    private suspend fun <T> retryOnceIfDenied(block: suspend () -> T): T =
        try {
            block()
        } catch (e: Exception) {
            if (!e.isPermissionDenied()) throw e
            block()
        }

    override suspend fun callNext(queueId: String, candidates: List<String>, role: MemberRole, context: NoticeContext): String? =
        firebaseCall("This change isn't allowed. The queue may have changed; it will refresh.") {
            val uid = uid()
            val queueRef = db.collection(Col.queues).document(queueId)
            for (entryId in candidates) {
                val entryRef = db.collection(Col.queueEntries).document(entryId)
                val called = retryOnceIfDenied {
                    db.runTransaction { t ->
                        val queue = t.get(queueRef)
                        val entry = t.get(entryRef)
                        if (!queue.exists() || !entry.exists()) return@runTransaction false
                        if (entry.get("status") != "waiting" || entry.get("queueId") != queueId) return@runTransaction false
                        writeTransition(t, entry, QueueAction.Call, uid, role, context, null)
                        t.update(
                            queueRef, mapOf(
                                "nowServing" to entry.get("queueNumber"), "currentEntryId" to entryId,
                                "callVersion" to (queue.int("callVersion") ?: 0) + 1,
                                "updatedAt" to FieldValue.serverTimestamp(), "updatedBy" to uid,
                            )
                        )
                        true
                    }.await()
                }
                if (called) return@firebaseCall entryId
            }
            null
        }

    override suspend fun perform(entryId: String, action: QueueAction, role: MemberRole, context: NoticeContext, holdReason: HoldReason?) =
        firebaseCall("This change isn't allowed. The queue may have changed; it will refresh.") {
            if (action == QueueAction.Call) throw AppException("Use Call Next to call a patient.")
            val uid = uid()
            val entryRef = db.collection(Col.queueEntries).document(entryId)
            retryOnceIfDenied {
                db.runTransaction { t ->
                    val entry = t.get(entryRef)
                    if (!entry.exists() || entry.get("status") != action.from.id) {
                        throw AppException("This patient's status has already changed.")
                    }
                    if (action == QueueAction.UndoStart) {
                        val started = entry.instant("serviceStartedAt")
                        if (started == null || Instant.now().toEpochMilli() - started.toEpochMilli() >= QueueRules.UNDO_START_WINDOW_MS) {
                            throw AppException("Undo Start is only possible for 2 minutes after starting.")
                        }
                    }
                    writeTransition(t, entry, action, uid, role, context, holdReason)
                    null
                }.await()
            }
            Unit
        }

    override suspend fun logCallAttempt(hospitalId: String, target: CallTarget, role: MemberRole) =
        firebaseCall("This call couldn't be recorded.") {
            // Rules: only someone who can operate this appointment, as themselves, with their real role.
            db.collection(Col.callLogs).add(
                mapOf(
                    "hospitalId" to hospitalId, "appointmentId" to target.appointmentId,
                    "queueEntryId" to target.queueEntryId, "patientId" to target.patientId,
                    "patientName" to target.patientName, "queueNumber" to target.queueNumber,
                    "actorId" to uid(), "actorRole" to role.id, "at" to FieldValue.serverTimestamp(),
                )
            ).await()
            Unit
        }
}
