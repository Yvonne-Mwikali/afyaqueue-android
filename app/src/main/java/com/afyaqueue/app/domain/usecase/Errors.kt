package com.afyaqueue.app.domain.usecase

/**
 * A user-facing failure, already worded for the feature that raised it
 * (shown as-is). Subtypes keep domains apart: an auth screen never shows a
 * booking conflict, and a booking conflict is only raised when a slot lock
 * is actually held by someone else.
 */
open class AppException(message: String) : Exception(message)

/** Sign in, registration, password reset, token refresh. */
class AuthenticationException(message: String) : AppException(message)

/** Rules refused the request; the message is chosen by the feature that asked. */
class PermissionException(message: String) : AppException(message)

class NetworkException(message: String = ErrorText.NO_CONNECTION) : AppException(message)

/** Raised only after the slot locks were checked and found taken. */
class BookingConflictException(val kind: Kind) : AppException(kind.message) {
    enum class Kind(val message: String) {
        /** The doctor's time (doctorSlots lock) belongs to another appointment. */
        SlotTaken("That time was just booked. Please choose another time."),
        /** The patient already holds this time (patientSlots lock) with another appointment. */
        PatientDoubleBooked("You already have an appointment at this time."),
    }
}

object ErrorText {
    const val NO_CONNECTION = "No connection. Check your internet and try again."
    const val GENERIC = "Something went wrong. Please try again."
    const val DENIED = "This change isn't allowed."
}

/** Wording at the authentication boundary: only auth or network failures reach the user. */
object AuthErrors {
    const val INCORRECT = "Email or password is incorrect."
    const val ACCOUNT_LOAD = "We couldn't load your account. Please try again."

    fun message(e: Throwable): String = when (e) {
        is AuthenticationException, is NetworkException -> e.message ?: ErrorText.GENERIC
        // Anything from another feature (booking, admin, rules) is not an auth explanation.
        is AppException -> ErrorText.GENERIC
        else -> ErrorText.GENERIC
    }

    /** Firebase Auth error code → message. */
    fun forCode(code: String): String = when (code) {
        "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_LOGIN_CREDENTIALS", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" -> INCORRECT
        "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
        "ERROR_USER_DISABLED" -> "This account has been disabled. Please contact the hospital."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists. Sign in instead."
        "ERROR_WEAK_PASSWORD" -> "Choose a stronger password."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
        "ERROR_NETWORK_REQUEST_FAILED" -> ErrorText.NO_CONNECTION
        "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN", "ERROR_REQUIRES_RECENT_LOGIN" -> "Please sign in again."
        else -> ErrorText.GENERIC
    }
}

/** Booking/rescheduling outcome after a refused write. */
object BookingErrors {
    const val NOT_SAVED = "We couldn't book this time. Please try again."
    const val NOT_MOVED = "We couldn't move your appointment. Please try again."

    /**
     * A conflict only when a lock is actually held by another appointment;
     * otherwise null (the caller reports a non-conflict failure).
     */
    fun conflict(doctorSlotHeld: Boolean, patientSlotHeld: Boolean): BookingConflictException? = when {
        doctorSlotHeld -> BookingConflictException(BookingConflictException.Kind.SlotTaken)
        patientSlotHeld -> BookingConflictException(BookingConflictException.Kind.PatientDoubleBooked)
        else -> null
    }
}
