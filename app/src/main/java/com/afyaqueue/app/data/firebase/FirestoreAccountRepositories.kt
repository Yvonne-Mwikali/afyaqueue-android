package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.AfyaLog
import com.afyaqueue.app.data.repository.AuthRepository
import com.afyaqueue.app.data.repository.CatalogRepository
import com.afyaqueue.app.data.repository.HospitalRepository
import com.afyaqueue.app.data.repository.NotificationRepository
import com.afyaqueue.app.data.repository.ProfileRepository
import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.AuthUser
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.DoctorAbsence
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.UserProfile
import com.afyaqueue.app.domain.model.normalizeEmail
import com.afyaqueue.app.domain.model.NotificationType
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.AuthenticationException
import com.afyaqueue.app.domain.usecase.HospitalRegistration
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.Instant

private fun FirebaseUser.toAuthUser() = AuthUser(uid, email.orEmpty(), displayName.orEmpty(), isEmailVerified)

class FirebaseAuthRepository : AuthRepository {
    private val auth get() = FirebaseAuth.getInstance()

    override val user: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.toAuthUser()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /** users/{uid}: rules only allow creating your own, as a patient. */
    private suspend fun createProfile(uid: String, fullName: String, phone: String, email: String) {
        db.collection(Col.users).document(uid).set(
            mapOf(
                "fullName" to fullName, "phone" to phone, "email" to email, "role" to "patient",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    override suspend fun signIn(email: String, password: String) = authCall {
        AfyaLog.d("auth", "signIn start")
        val user = try {
            auth.signInWithEmailAndPassword(email.trim(), password).await().user
        } catch (e: Throwable) {
            AfyaLog.d("auth", "signIn failure ${AfyaLog.describe(e)}")
            throw e
        } ?: throw AuthenticationException("Something went wrong. Please try again.")
        AfyaLog.d("auth", "signIn success uid=${user.uid}")
        // Repairs an account whose profile write failed at registration. Best effort.
        runCatching {
            val ref = db.collection(Col.users).document(user.uid)
            if (!ref.get().await().exists()) createProfile(user.uid, user.displayName.orEmpty(), "", user.email.orEmpty())
        }.onFailure { AfyaLog.d("auth", "profile repair skipped ${AfyaLog.describe(it)}") }
        Unit
    }

    override suspend fun register(fullName: String, phone: String, email: String, password: String) =
        authCall("Your account was created, but your profile couldn't be saved. Sign in again later to finish.") {
            val user = auth.createUserWithEmailAndPassword(email.trim(), password).await().user
                ?: throw AppException("Something went wrong. Please try again.")
            user.updateProfile(userProfileChangeRequest { displayName = fullName }).await()
            createProfile(user.uid, fullName, phone, email.trim())
        }

    override suspend fun sendPasswordReset(email: String) {
        try {
            auth.sendPasswordResetEmail(email.trim()).await()
        } catch (e: FirebaseAuthInvalidUserException) {
            // Never reveal whether an account exists for this email.
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw e.toAuthException()
        }
    }

    override suspend fun refresh(): AuthUser? = authCall {
        val user = auth.currentUser ?: return@authCall null
        user.reload().await()
        user.getIdToken(true).await() // rules see email_verified
        auth.currentUser?.toAuthUser()
    }

    override suspend fun sendEmailVerification() = authCall {
        (auth.currentUser ?: throw AuthenticationException("Please sign in again.")).sendEmailVerification().await()
        Unit
    }

    override fun signOut() = auth.signOut()
}

class FirestoreProfileRepository : ProfileRepository {
    override fun watch(uid: String): Flow<UserProfile?> =
        db.collection(Col.users).document(uid).flow().map { d ->
            if (!d.exists()) null else UserProfile(uid, d.text("fullName"), d.text("phone"), d.text("email"))
        }

    override suspend fun update(uid: String, fullName: String, phone: String) = firebaseCall {
        db.collection(Col.users).document(uid).update(
            mapOf("fullName" to fullName, "phone" to phone, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Unit
    }
}

class FirestoreHospitalRepository : HospitalRepository {
    override suspend fun listActive(): List<Hospital> = firebaseCall {
        db.collection(Col.hospitals).whereEqualTo("active", true).get().await()
            .documents.mapNotNull(Parsers::hospital).sortedBy { it.name }
    }

    override suspend fun listByIds(ids: List<String>): List<Hospital> = coroutineScope {
        ids.map { id ->
            async { runCatching { Parsers.hospital(db.collection(Col.hospitals).document(id).get().await()) }.getOrNull() }
        }.awaitAll().filterNotNull()
    }

    override fun watchHospital(hospitalId: String): Flow<Hospital?> =
        db.collection(Col.hospitals).document(hospitalId).flow().map { if (it.exists()) Parsers.hospital(it) else null }

    override fun watchMemberships(uid: String): Flow<List<Membership>> =
        db.collection(Col.members).whereEqualTo("userId", uid).whereEqualTo("active", true).flow()
            .map { snap -> snap.documents.mapNotNull(Parsers::membership) }

    override suspend fun joinAsPatient(hospitalId: String, uid: String) = firebaseCall {
        val ref = db.collection(Col.hospitalPatients).document("${hospitalId}_$uid")
        // Create once; rules don't allow overwriting.
        if (!ref.get().await().exists()) {
            ref.set(mapOf("hospitalId" to hospitalId, "userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
        }
    }

    override fun watchMyInvites(email: String): Flow<List<Invite>> =
        db.collection(Col.invites).whereEqualTo("email", normalizeEmail(email)).whereEqualTo("status", "pending").flow()
            .map { snap -> snap.documents.mapNotNull(Parsers::invite).filter { it.status == InviteStatus.Pending } }

    override suspend fun claimInvite(invite: Invite, user: AuthUser) =
        firebaseCall("This invitation can't be accepted. Make sure your email is verified, or ask your hospital admin to check it.") {
            val batch = db.batch()
            batch.update(
                db.collection(Col.invites).document(invite.id),
                mapOf(
                    "status" to "accepted", "acceptedAt" to FieldValue.serverTimestamp(),
                    "acceptedBy" to user.id, "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection(Col.members).document("${invite.hospitalId}_${user.id}"),
                mapOf(
                    "hospitalId" to invite.hospitalId, "userId" to user.id, "role" to invite.role.id,
                    "doctorId" to invite.doctorId, "active" to true, "displayName" to user.displayName,
                    "email" to normalizeEmail(user.email),
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (invite.role == MemberRole.Doctor && invite.doctorId != null) {
                batch.update(
                    db.collection(Col.doctors).document(invite.doctorId),
                    mapOf("userId" to user.id, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Unit
        }

    override suspend fun registerHospital(hospitalId: String, registration: HospitalRegistration, user: AuthUser) {
        val r = registration
        val hospitalRef = db.collection(Col.hospitals).document(hospitalId)
        val batch = db.batch()
        // Closed to patients until its admin opens it (Admin → Open to patients).
        batch.set(
            hospitalRef, mapOf(
                "name" to r.name, "shortName" to r.shortName, "facilityType" to r.facilityType.id,
                "location" to r.location, "timeZone" to r.timeZone, "phone" to r.phone, "email" to r.email,
                "active" to false, "createdBy" to user.id,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        // The creator is simply the first admin; everyone else joins by invitation.
        batch.set(
            db.collection(Col.members).document("${hospitalId}_${user.id}"), mapOf(
                "hospitalId" to hospitalId, "userId" to user.id, "role" to "admin", "doctorId" to null,
                "active" to true, "displayName" to user.displayName, "email" to normalizeEmail(user.email),
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        try {
            batch.commit().await()
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            if (e.isPermissionDenied()) {
                // A repeated submission: the first one already created it for us.
                val existing = runCatching { hospitalRef.get().await() }.getOrNull()
                if (existing?.exists() == true && existing.str("createdBy") == user.id) return
                throw AppException("We couldn't register this hospital. Please try again.")
            }
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                throw AppException("No connection. Check your internet and try again.")
            }
            throw AppException("Something went wrong. Please try again.")
        }
    }
}

class FirestoreCatalogRepository : CatalogRepository {
    override suspend fun services(hospitalId: String): List<Service> = firebaseCall {
        db.collection(Col.services).whereEqualTo("hospitalId", hospitalId).whereEqualTo("active", true)
            .orderBy("sortOrder").get().await().documents.mapNotNull(Parsers::service)
    }

    override suspend fun doctors(hospitalId: String): List<Doctor> = firebaseCall {
        coroutineScope {
            // Rules only return active documents to patients, so both queries filter on it.
            val doctors = async {
                db.collection(Col.doctors).whereEqualTo("hospitalId", hospitalId).whereEqualTo("active", true).get().await()
            }
            val links = async {
                db.collection(Col.doctorServices).whereEqualTo("hospitalId", hospitalId).whereEqualTo("active", true).get().await()
            }
            val byDoctor = links.await().documents.groupBy({ it.text("doctorId") }, { it.text("serviceId") })
            doctors.await().documents.mapNotNull { Parsers.doctor(it, byDoctor[it.id].orEmpty()) }.sortedBy { it.sortOrder }
        }
    }

    override suspend fun schedules(hospitalId: String, doctorId: String?): List<ScheduleWindow> = firebaseCall {
        var q: Query = db.collection(Col.schedules).whereEqualTo("hospitalId", hospitalId).whereEqualTo("active", true)
        if (doctorId != null) q = q.whereEqualTo("doctorId", doctorId)
        q.get().await().documents.mapNotNull(Parsers::window)
    }

    override suspend fun absences(hospitalId: String, doctorId: String?): List<DoctorAbsence> = firebaseCall {
        var q: Query = db.collection(Col.absences).whereEqualTo("hospitalId", hospitalId)
        if (doctorId != null) q = q.whereEqualTo("doctorId", doctorId)
        q.whereGreaterThan("endAt", Timestamp.now()).get().await().documents.mapNotNull(Parsers::absence)
    }

    override suspend fun takenDoctorBlocks(
        hospitalId: String, doctorId: String, from: Instant, to: Instant, ignoreAppointmentId: String?,
    ): Set<Long> = firebaseCall {
        db.collection(Col.doctorSlots).whereEqualTo("hospitalId", hospitalId).whereEqualTo("doctorId", doctorId)
            .whereGreaterThanOrEqualTo("startAt", from.ts()).whereLessThan("startAt", to.ts())
            .get().await().documents
            // Moving an appointment frees its own blocks.
            .filter { ignoreAppointmentId == null || it.str("appointmentId") != ignoreAppointmentId }
            .mapNotNull { it.instant("startAt")?.toEpochMilli() }.toSet()
    }
}

class FirestoreNotificationRepository : NotificationRepository {
    override fun watchMine(uid: String): Flow<List<AppNotification>> =
        db.collection(Col.notifications).whereEqualTo("userId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(50).flow()
            .map { snap ->
                snap.documents.mapNotNull {
                    // Unknown types or malformed documents are skipped (never break the inbox).
                    val type = NotificationType.from(it.get("type")) ?: return@mapNotNull null
                    val title = it.str("title") ?: return@mapNotNull null
                    val body = it.str("body") ?: return@mapNotNull null
                    AppNotification(
                        id = it.id, type = type, title = title, body = body, read = it.bool("read"),
                        createdAt = it.instant("createdAt"), relatedAppointmentId = it.str("relatedAppointmentId"),
                        hospitalId = it.text("hospitalId"), relatedQueueEntryId = it.str("relatedQueueEntryId"),
                        relatedHospitalId = it.str("relatedHospitalId"),
                    )
                }
            }

    override suspend fun markRead(id: String) = firebaseCall {
        db.collection(Col.notifications).document(id).update("read", true).await()
        Unit
    }

    override suspend fun markAllRead(ids: List<String>) = firebaseCall {
        // Batches take up to 500 writes; the center shows at most 50.
        ids.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.update(db.collection(Col.notifications).document(it), "read", true) }
            batch.commit().await()
        }
    }
}
