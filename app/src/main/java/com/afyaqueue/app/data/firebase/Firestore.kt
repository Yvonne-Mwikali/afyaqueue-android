package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.domain.usecase.AppException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.Instant

/** Collection names: the existing schema (docs/firebase-data-model.md in the reference repo). */
object Col {
    const val users = "users"
    const val hospitals = "hospitals"
    const val members = "hospitalMembers"
    const val invites = "hospitalInvites"
    const val hospitalPatients = "hospitalPatients"
    const val services = "services"
    const val doctors = "doctors"
    const val doctorServices = "doctorServices"
    const val schedules = "doctorSchedules"
    const val absences = "doctorAbsences"
    const val appointments = "appointments"
    const val doctorSlots = "doctorSlots"
    const val patientSlots = "patientSlots"
    const val queues = "queues"
    const val queueEntries = "queueEntries"
    const val notifications = "notifications"
    const val callLogs = "callLogs"
}

val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

/** Live query results as a Flow (listener removed when collection stops). */
fun Query.flow(): Flow<QuerySnapshot> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) close(error) else if (snapshot != null) trySend(snapshot)
    }
    awaitClose { registration.remove() }
}

fun DocumentReference.flow(): Flow<DocumentSnapshot> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) close(error) else if (snapshot != null) trySend(snapshot)
    }
    awaitClose { registration.remove() }
}

fun DocumentSnapshot.str(field: String): String? = (get(field) as? String)
fun DocumentSnapshot.text(field: String): String = str(field)?.trim().orEmpty()
fun DocumentSnapshot.int(field: String): Int? = (get(field) as? Number)?.toInt()
fun DocumentSnapshot.bool(field: String): Boolean = get(field) == true
fun DocumentSnapshot.instant(field: String): Instant? = (get(field) as? Timestamp)?.toDate()?.toInstant()

fun Instant.ts(): Timestamp = Timestamp(java.util.Date.from(this))
fun Long.tsMillis(): Timestamp = Timestamp(java.util.Date(this))

fun Throwable.isPermissionDenied(): Boolean =
    this is FirebaseFirestoreException && code == FirebaseFirestoreException.Code.PERMISSION_DENIED

/** Maps Firebase errors to patient-facing wording; AppExceptions pass through. */
fun Throwable.toAppException(denied: String = "This change isn't allowed."): AppException = when {
    this is AppException -> this
    isPermissionDenied() -> AppException(denied)
    this is FirebaseFirestoreException && code == FirebaseFirestoreException.Code.UNAVAILABLE ->
        AppException("No connection. Check your internet and try again.")
    this is FirebaseNetworkException -> AppException("No connection. Check your internet and try again.")
    this is FirebaseAuthException -> AppException(authMessage(errorCode))
    else -> AppException("Something went wrong. Please try again.")
}

private fun authMessage(code: String): String = when (code) {
    "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" -> "Email or password is incorrect."
    "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
    "ERROR_USER_DISABLED" -> "This account has been disabled. Please contact the hospital."
    "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists. Sign in instead."
    "ERROR_WEAK_PASSWORD" -> "Choose a stronger password."
    "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
    else -> "Something went wrong. Please try again."
}

/** Runs a Firebase call, rethrowing as AppException with `denied` for permission errors. */
suspend fun <T> firebaseCall(denied: String = "This change isn't allowed.", block: suspend () -> T): T =
    try {
        block()
    } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        throw e.toAppException(denied)
    }
