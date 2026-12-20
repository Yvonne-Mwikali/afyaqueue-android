package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.data.repository.AdminRepository
import com.afyaqueue.app.data.repository.DoctorInput
import com.afyaqueue.app.data.repository.HospitalInput
import com.afyaqueue.app.data.repository.NewDoctorInput
import com.afyaqueue.app.domain.usecase.AuditEvent
import com.afyaqueue.app.domain.usecase.MemberChangePlan
import com.afyaqueue.app.domain.usecase.TeamRules
import com.afyaqueue.app.domain.usecase.TeamWrite
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.flow.combine
import java.time.Instant
import com.afyaqueue.app.data.repository.ServiceInput
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.DoctorServiceLink
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.inviteId
import com.afyaqueue.app.domain.model.normalizeEmail
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.Dates
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/** Hospital admin configuration; every write stays inside one hospital (rules: isAdminWrite). */
class FirestoreAdminRepository : AdminRepository {
    private val denied = "Only this hospital's admins can change that."
    private fun uid() = FirebaseAuth.getInstance().currentUser?.uid ?: throw AppException("Please sign in again.")

    private fun byHospital(collection: String, hospitalId: String) =
        db.collection(collection).whereEqualTo("hospitalId", hospitalId).flow()

    /** URL-safe id from a name plus a short random suffix (ids are global). */
    private fun newId(name: String): String {
        val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(30)
        val suffix = (1..5).map { "abcdefghijklmnopqrstuvwxyz0123456789"[Random.nextInt(36)] }.joinToString("")
        return "${slug.ifEmpty { "item" }}-$suffix"
    }

    override fun watchServices(hospitalId: String): Flow<List<Service>> =
        byHospital(Col.services, hospitalId).map { s -> s.documents.mapNotNull(Parsers::service).sortedBy { it.sortOrder } }

    override suspend fun saveService(hospitalId: String, serviceId: String?, input: ServiceInput): String = firebaseCall(denied) {
        if (input.durationMinutes !in 5..45) throw AppException("Duration must be between 5 and 45 minutes.")
        if (input.modes.isEmpty()) throw AppException("Choose at least one visit type.")
        val id = serviceId ?: newId(input.name)
        val data = mutableMapOf<String, Any>(
            "name" to input.name, "description" to input.description, "category" to input.category,
            "icon" to input.icon, "providerTitle" to input.providerTitle, "durationMinutes" to input.durationMinutes,
            "modes" to input.modes, "active" to input.active, "sortOrder" to input.sortOrder,
            "hospitalId" to hospitalId, "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (serviceId == null) data["createdAt"] = FieldValue.serverTimestamp()
        db.batch().set(db.collection(Col.services).document(id), data, SetOptions.merge()).commit().await()
        id
    }

    override fun watchDoctors(hospitalId: String): Flow<List<Doctor>> =
        byHospital(Col.doctors, hospitalId).map { s -> s.documents.mapNotNull { Parsers.doctor(it, emptyList()) }.sortedBy { it.name } }

    override fun watchLinks(hospitalId: String): Flow<List<DoctorServiceLink>> =
        byHospital(Col.doctorServices, hospitalId).map { s ->
            s.documents.mapNotNull { d ->
                DoctorServiceLink(d.str("doctorId") ?: return@mapNotNull null, d.str("serviceId") ?: return@mapNotNull null, d.bool("active"))
            }
        }

    override suspend fun saveDoctor(hospitalId: String, doctorId: String?, input: DoctorInput): String = firebaseCall(denied) {
        val id = doctorId ?: newId(input.name)
        val data = mutableMapOf<String, Any>(
            "name" to input.name, "specialty" to input.specialty, "hospital" to input.facility,
            "active" to input.active, "hospitalId" to hospitalId, "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (doctorId == null) { data["createdAt"] = FieldValue.serverTimestamp(); data["sortOrder"] = 1000 }
        db.batch().set(db.collection(Col.doctors).document(id), data, SetOptions.merge()).commit().await()
        id
    }

    override suspend fun setLink(hospitalId: String, doctorId: String, serviceId: String, active: Boolean) = firebaseCall(denied) {
        db.batch().set(
            db.collection(Col.doctorServices).document("${doctorId}_$serviceId"),
            mapOf("hospitalId" to hospitalId, "doctorId" to doctorId, "serviceId" to serviceId, "active" to active, "updatedAt" to FieldValue.serverTimestamp()),
            SetOptions.merge(),
        ).commit().await()
        Unit
    }

    override fun watchSchedule(hospitalId: String, doctorId: String): Flow<List<ScheduleWindow>> =
        db.collection(Col.schedules).whereEqualTo("hospitalId", hospitalId).whereEqualTo("doctorId", doctorId).flow()
            .map { s -> s.documents.mapNotNull(Parsers::window).sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes })) }

    /** Replaces the doctor's weekly windows with exactly these (removed ones are deleted). */
    override suspend fun saveSchedule(hospitalId: String, doctorId: String, windows: List<ScheduleWindow>) = firebaseCall(denied) {
        val existing = db.collection(Col.schedules).whereEqualTo("hospitalId", hospitalId).whereEqualTo("doctorId", doctorId).get().await()
        val batch = db.batch()
        val keep = mutableSetOf<String>()
        for (w in windows) {
            val start = Dates.minutesLabel(w.startMinutes)
            val id = "${doctorId}_${w.dayOfWeek}_${start.replace(":", "")}"
            keep += id
            batch.set(
                db.collection(Col.schedules).document(id), mapOf(
                    "hospitalId" to hospitalId, "doctorId" to doctorId, "dayOfWeek" to w.dayOfWeek,
                    "startTime" to start, "endTime" to Dates.minutesLabel(w.endMinutes), "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        existing.documents.filterNot { it.id in keep }.forEach { batch.delete(it.reference) }
        batch.commit().await()
        Unit
    }

    override fun watchHospital(hospitalId: String): Flow<Hospital?> =
        db.collection(Col.hospitals).document(hospitalId).flow().map { if (it.exists()) Parsers.hospital(it) else null }

    override suspend fun updateHospital(hospitalId: String, input: HospitalInput) = firebaseCall(denied) {
        db.batch().update(
            db.collection(Col.hospitals).document(hospitalId), mapOf(
                "name" to input.name, "shortName" to input.shortName, "location" to input.location,
                "timeZone" to input.timeZone, "phone" to input.phone, "supportPhone" to input.supportPhone,
                "emergencyPhone" to input.emergencyPhone, "email" to input.email,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).commit().await()
        Unit
    }

    override fun watchMembers(hospitalId: String): Flow<List<Member>> =
        byHospital(Col.members, hospitalId).map { s -> s.documents.mapNotNull(Parsers::member).sortedBy { it.displayName } }

    override fun newRecordId(name: String): String = newId(name)

    /**
     * Executes a planned Team edit. Every write is an update of documents that
     * already exist (or a new doctor record), so a role change can never
     * create a second membership or an invitation. Pending invites that name
     * the doctor record being linked are revoked first: the rules only accept
     * a revoke while that record is still unlinked. The rest is one batch, so
     * membership and doctor link change together (rules: isAdminMemberUpdate
     * checks the linked record with getAfter).
     */
    override suspend fun applyMemberChange(hospitalId: String, plan: MemberChangePlan) = firebaseCall(denied) {
        if (!plan.changed) return@firebaseCall
        if (plan.member.hospitalId != hospitalId) throw AppException("This team member isn't part of this hospital.")
        val me = uid()
        if (plan.member.userId == me) throw AppException("You can't change your own access, so the hospital always keeps an admin.")
        val ref = db.collection(Col.members).document(plan.member.id)
        val current = Parsers.member(ref.get().await()) ?: throw AppException("This team member could not be found.")
        if (current.hospitalId != hospitalId || current.userId != plan.member.userId) throw AppException("This team member could not be found.")
        // Someone else changed this person meanwhile: re-plan on fresh data rather than overwrite.
        if (current.role != plan.member.role || current.active != plan.member.active || current.doctorId != plan.member.doctorId) {
            throw AppException("This team member was just changed by someone else. Check their details and try again.")
        }

        val revokes = plan.writes.filterIsInstance<TeamWrite.RevokeInvite>()
        if (revokes.isNotEmpty()) {
            val batch = db.batch()
            revokes.forEach { batch.update(db.collection(Col.invites).document(it.inviteId), mapOf("status" to "revoked", "updatedAt" to FieldValue.serverTimestamp())) }
            batch.commit().await()
        }
        val batch = db.batch()
        for (w in plan.writes) when (w) {
            is TeamWrite.RevokeInvite -> Unit
            is TeamWrite.CreateDoctor -> {
                batch.set(
                    db.collection(Col.doctors).document(w.doctorId), mapOf(
                        "hospitalId" to hospitalId, "name" to w.name, "specialty" to w.specialty, "hospital" to w.facility,
                        "active" to true, "sortOrder" to 1000, "userId" to w.userId,
                        "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                for (serviceId in w.serviceIds) {
                    batch.set(
                        db.collection(Col.doctorServices).document("${w.doctorId}_$serviceId"), mapOf(
                            "hospitalId" to hospitalId, "doctorId" to w.doctorId, "serviceId" to serviceId, "active" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            is TeamWrite.LinkDoctor -> batch.update(
                db.collection(Col.doctors).document(w.doctorId), mapOf("userId" to w.userId, "updatedAt" to FieldValue.serverTimestamp()),
            )
            is TeamWrite.UnlinkDoctor -> batch.update(
                db.collection(Col.doctors).document(w.doctorId),
                buildMap<String, Any?> {
                    put("userId", null); put("updatedAt", FieldValue.serverTimestamp())
                    if (w.deactivate) put("active", false)
                },
            )
            is TeamWrite.UpdateMember -> batch.update(
                ref, mapOf(
                    "role" to w.role.id, "active" to w.active, "doctorId" to w.doctorId,
                    "updatedAt" to FieldValue.serverTimestamp(), "updatedBy" to me,
                ),
            )
        }
        batch.commit().await()
        Unit
    }

    /** Invitations bring in someone new; an existing member (active or not) is edited instead. */
    private suspend fun ensureNotMember(hospitalId: String, email: String) {
        val normalized = normalizeEmail(email)
        val existing = db.collection(Col.members).whereEqualTo("hospitalId", hospitalId).whereEqualTo("email", normalized).get().await()
            .documents.mapNotNull(Parsers::member)
        TeamRules.inviteProblem(normalized, existing)?.let { throw AppException(it) }
    }

    override fun watchInvites(hospitalId: String): Flow<List<Invite>> =
        byHospital(Col.invites, hospitalId).map { s -> s.documents.mapNotNull(Parsers::invite) }

    /** Adds the invite write (new or re-issued) to a batch. */
    private fun writeInvite(batch: WriteBatch, hospitalId: String, email: String, role: MemberRole, doctor: Pair<String, String>?, existing: Invite?) {
        val normalized = normalizeEmail(email)
        if (!Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(normalized)) throw AppException("Enter a valid email address.")
        if (existing?.status == InviteStatus.Accepted) throw AppException("This person already joined this hospital. Use Edit on the Team screen to change their role or status.")
        if (role == MemberRole.Doctor && doctor == null) throw AppException("Choose the doctor record this person will use.")
        val ref = db.collection(Col.invites).document(inviteId(hospitalId, normalized))
        val details = mapOf(
            "role" to role.id, "doctorId" to doctor?.first, "doctorName" to (doctor?.second ?: ""),
            "status" to "pending", "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (existing != null) batch.update(ref, details)
        else batch.set(ref, details + mapOf("hospitalId" to hospitalId, "email" to normalized, "createdBy" to uid(), "createdAt" to FieldValue.serverTimestamp()))
    }

    override suspend fun invite(hospitalId: String, email: String, role: MemberRole, doctor: Doctor?, existing: Invite?) = firebaseCall(denied) {
        ensureNotMember(hospitalId, email)
        val batch = db.batch()
        writeInvite(batch, hospitalId, email, role, doctor?.let { it.id to it.name }, existing)
        batch.commit().await()
        Unit
    }

    override suspend fun revokeInvite(inviteId: String) = firebaseCall(denied) {
        db.batch().update(db.collection(Col.invites).document(inviteId), mapOf("status" to "revoked", "updatedAt" to FieldValue.serverTimestamp()))
            .commit().await()
        Unit
    }

    override suspend fun createDoctor(hospitalId: String, input: NewDoctorInput, existingInvites: List<Invite>): String = firebaseCall(denied) {
        if (input.inviteEmail.isNotBlank()) ensureNotMember(hospitalId, input.inviteEmail)
        val id = newId(input.name)
        val batch = db.batch()
        batch.set(
            db.collection(Col.doctors).document(id), mapOf(
                "hospitalId" to hospitalId, "name" to input.name, "specialty" to input.specialty, "hospital" to input.facility,
                "active" to input.active, "sortOrder" to 1000,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        for (serviceId in input.serviceIds) {
            batch.set(
                db.collection(Col.doctorServices).document("${id}_$serviceId"), mapOf(
                    "hospitalId" to hospitalId, "doctorId" to id, "serviceId" to serviceId, "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        for (w in input.windows) {
            val start = Dates.minutesLabel(w.startMinutes)
            batch.set(
                db.collection(Col.schedules).document("${id}_${w.dayOfWeek}_${start.replace(":", "")}"), mapOf(
                    "hospitalId" to hospitalId, "doctorId" to id, "dayOfWeek" to w.dayOfWeek,
                    "startTime" to start, "endTime" to Dates.minutesLabel(w.endMinutes), "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        if (input.inviteEmail.isNotBlank()) {
            val email = normalizeEmail(input.inviteEmail)
            writeInvite(batch, hospitalId, email, MemberRole.Doctor, id to input.name, existingInvites.firstOrNull { it.email == email })
        }
        batch.commit().await()
        id
    }

    override suspend fun openToPatients(hospitalId: String) = firebaseCall(denied) {
        db.batch().update(
            db.collection(Col.hospitals).document(hospitalId),
            mapOf("active" to true, "updatedAt" to FieldValue.serverTimestamp()),
        ).commit().await()
        Unit
    }

    override fun watchScheduledDoctors(hospitalId: String): Flow<Set<String>> =
        byHospital(Col.schedules, hospitalId).map { s -> s.documents.filter { it.bool("active") }.mapNotNull { it.str("doctorId") }.toSet() }

    override fun watchAudit(hospitalId: String, since: Instant): Flow<List<AuditEvent>> {
        // Queue entries' events and appointments' (reschedules) alike: admins only (rules).
        val events = db.collectionGroup("events").whereEqualTo("hospitalId", hospitalId)
            .whereGreaterThanOrEqualTo("at", since.ts()).orderBy("at", Query.Direction.DESCENDING).flow()
            .map { snap ->
                snap.documents.map { d ->
                    if (d.get("action") == AuditEvent.RESCHEDULED) {
                        AuditEvent(
                            id = d.reference.path, action = AuditEvent.RESCHEDULED, from = "", to = "", at = d.instant("at"),
                            by = d.text("by"), byRole = "patient", serviceId = d.text("serviceId"), queueId = "", queueNumber = 0,
                            patientName = d.text("patientName"), fromAt = d.instant("fromScheduledAt"), toAt = d.instant("toScheduledAt"),
                        )
                    } else {
                        val queueId = d.text("queueId")
                        AuditEvent(
                            id = d.reference.path, action = d.text("action"), from = d.text("from"), to = d.text("to"),
                            at = d.instant("at"), by = d.text("by"), byRole = d.text("byRole"),
                            serviceId = com.afyaqueue.app.domain.model.serviceIdOfQueue(queueId), queueId = queueId,
                            queueNumber = d.int("queueNumber") ?: 0, patientName = d.text("patientName"),
                        )
                    }
                }
            }
        // "Call patient": the dialer opened; whether the call connected isn't known.
        val calls = db.collection(Col.callLogs).whereEqualTo("hospitalId", hospitalId)
            .whereGreaterThanOrEqualTo("at", since.ts()).orderBy("at", Query.Direction.DESCENDING).flow()
            .map { snap ->
                snap.documents.map { d ->
                    AuditEvent(
                        id = d.reference.path, action = AuditEvent.PHONE_CALL, from = "", to = "", at = d.instant("at"),
                        by = d.text("actorId"), byRole = d.text("actorRole"), serviceId = "", queueId = "",
                        queueNumber = d.int("queueNumber") ?: 0, patientName = d.text("patientName"),
                    )
                }
            }
        return combine(events, calls) { e, c -> (e + c).sortedByDescending { it.at?.toEpochMilli() ?: 0L } }
    }
}
