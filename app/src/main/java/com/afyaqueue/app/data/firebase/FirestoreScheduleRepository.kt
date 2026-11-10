package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.data.repository.DoctorAvailability
import com.afyaqueue.app.data.repository.ScheduleRepository
import com.afyaqueue.app.domain.model.AbsenceKind
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.TimeOff
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import java.time.Instant

/** Weekly hours (read) and time off (doctors: their own future days; admins: any). */
class FirestoreScheduleRepository : ScheduleRepository {

    override fun watchForDoctor(hospitalId: String, doctorId: String): Flow<DoctorAvailability> {
        val windows = db.collection(Col.schedules).whereEqualTo("hospitalId", hospitalId)
            .whereEqualTo("active", true).whereEqualTo("doctorId", doctorId).flow()
        // Absences that haven't ended (endAt > now), so past leave isn't loaded.
        val absences = db.collection(Col.absences).whereEqualTo("hospitalId", hospitalId)
            .whereEqualTo("doctorId", doctorId).whereGreaterThan("endAt", Timestamp.now()).flow()
        return combine(windows, absences) { w, a ->
            DoctorAvailability(
                w.documents.mapNotNull(Parsers::window).sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes })),
                a.documents.mapNotNull(Parsers::absence).sortedBy { it.startAt },
            )
        }
    }

    override suspend fun addAbsence(hospitalId: String, doctorId: String, startAt: Instant, endAt: Instant, kind: AbsenceKind) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: throw AppException("Please sign in again.")
        val ref = firebaseCall("You can only add future absences for yourself.") {
            db.collection(Col.absences).add(
                mapOf(
                    "hospitalId" to hospitalId, "doctorId" to doctorId, "startAt" to startAt.ts(), "endAt" to endAt.ts(),
                    "kind" to kind.id, "createdBy" to uid, "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        // Best effort: the time off is saved even if a notification can't be.
        runCatching { notifyAffected(hospitalId, doctorId, ref.id, startAt, endAt) }
    }

    /**
     * Tells each patient booked with this doctor during the new time off
     * that their appointment is affected. "{appointmentId}_affected_{absenceId}"
     * is create-only, so it's sent once. Rescheduling stays with the hospital.
     */
    private suspend fun notifyAffected(hospitalId: String, doctorId: String, absenceId: String, startAt: Instant, endAt: Instant): Int =
        coroutineScope {
            val booked = async {
                db.collection(Col.appointments).whereEqualTo("hospitalId", hospitalId).whereEqualTo("doctorId", doctorId)
                    .whereGreaterThanOrEqualTo("scheduledAt", startAt.ts()).whereLessThan("scheduledAt", endAt.ts())
                    .get().await()
            }
            val doctor = async { runCatching { db.collection(Col.doctors).document(doctorId).get().await().str("name") }.getOrNull() }
            val hospital = async { runCatching { db.collection(Col.hospitals).document(hospitalId).get().await().str("name") }.getOrNull() }
            val affected = booked.await().documents.filter { it.get("status") == "booked" && it.str("patientId") != null }
            if (affected.isEmpty()) return@coroutineScope 0
            val batch = db.batch()
            for (a in affected) {
                val at = a.instant("scheduledAt") ?: continue
                batch.set(
                    db.collection(Col.notifications).document("${a.id}_affected_$absenceId"), mapOf(
                        "userId" to a.str("patientId"), "hospitalId" to hospitalId, "type" to "appointment-affected",
                        "title" to "Your appointment may change",
                        "body" to TimeOff.affectedBody(doctor.await(), hospital.await(), at),
                        "read" to false, "createdAt" to FieldValue.serverTimestamp(),
                        "relatedAppointmentId" to a.id, "relatedHospitalId" to hospitalId,
                    )
                )
            }
            batch.commit().await()
            affected.size
        }

    override suspend fun removeAbsence(absenceId: String) = firebaseCall("Only future absences can be removed.") {
        db.collection(Col.absences).document(absenceId).delete().await()
        Unit
    }
}
