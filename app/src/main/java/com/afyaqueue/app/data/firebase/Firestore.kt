package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.AuthErrors
import com.afyaqueue.app.domain.usecase.AuthenticationException
import com.afyaqueue.app.domain.usecase.ErrorText
import com.afyaqueue.app.domain.usecase.NetworkException
import com.afyaqueue.app.domain.usecase.PermissionException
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

private fun Throwable.isNetwork(): Boolean =
    this is FirebaseNetworkException ||
        (this is FirebaseFirestoreException && code == FirebaseFirestoreException.Code.UNAVAILABLE)

/**
 * Generic mapping used by every non-auth feature. Permission errors get the
 * caller's own wording; nothing here ever produces a booking conflict (only
 * the appointment repository does, after checking the slot locks).
 */
fun Throwable.toAppException(denied: String = ErrorText.DENIED): AppException = when {
    this is AppException -> this
    isPermissionDenied() -> PermissionException(denied)
    isNetwork() -> NetworkException()
    this is FirebaseAuthException -> AuthenticationException(AuthErrors.forCode(errorCode))
    else -> AppException(ErrorText.GENERIC)
}

/**
 * Mapping at the authentication boundary: always an AuthenticationException
 * or NetworkException. A Firestore error during sign-in (e.g. reading the
 * profile) is reported as an account problem, never as another feature's text.
 */
fun Throwable.toAuthException(fallback: String = ErrorText.GENERIC): AppException = when {
    this is AuthenticationException || this is NetworkException -> this
    isNetwork() -> NetworkException()
    this is FirebaseAuthException -> AuthenticationException(AuthErrors.forCode(errorCode))
    else -> AuthenticationException(fallback)
}

/** Runs a Firebase call, rethrowing as AppException with `denied` for permission errors. */
suspend fun <T> firebaseCall(denied: String = ErrorText.DENIED, block: suspend () -> T): T =
    try {
        block()
    } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        throw e.toAppException(denied)
    }

/** Runs an authentication call; failures are always auth- or network-specific. */
suspend fun <T> authCall(fallback: String = ErrorText.GENERIC, block: suspend () -> T): T =
    try {
        block()
    } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        throw e.toAuthException(fallback)
    }
