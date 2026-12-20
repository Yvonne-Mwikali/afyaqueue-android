package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.AuthErrors
import com.afyaqueue.app.domain.usecase.AuthenticationException
import com.afyaqueue.app.domain.usecase.BookingConflictException
import com.afyaqueue.app.domain.usecase.BookingErrors
import com.afyaqueue.app.domain.usecase.ErrorText
import com.afyaqueue.app.domain.usecase.NetworkException
import com.afyaqueue.app.domain.usecase.PermissionException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regression: sign-in showed "That time was just booked. Please choose
 * another time." Booking conflicts must come only from a checked slot lock;
 * auth and generic Firestore errors must never map to one.
 */
class ErrorDomainTest {
    private val conflictText = BookingConflictException.Kind.SlotTaken.message
    private val writeRefusals = listOf(Code.PERMISSION_DENIED, Code.ABORTED, Code.ALREADY_EXISTS, Code.FAILED_PRECONDITION)

    private fun firestore(code: Code) = FirebaseFirestoreException("rules", code)

    @Test fun `auth failures map to auth wording, never a booking conflict`() {
        listOf("ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_LOGIN_CREDENTIALS", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND").forEach { code ->
            val e = FirebaseAuthException(code, "x").toAuthException()
            assertTrue(e is AuthenticationException)
            assertEquals(AuthErrors.INCORRECT, e.message)
        }
        assertEquals("This account has been disabled. Please contact the hospital.",
            FirebaseAuthException("ERROR_USER_DISABLED", "x").toAuthException().message)
        assertTrue(FirebaseNetworkException("offline").toAuthException() is NetworkException)
    }

    @Test fun `firestore errors during sign-in stay authentication errors`() {
        (writeRefusals + Code.INTERNAL + Code.UNKNOWN).forEach { code ->
            val e = firestore(code).toAuthException(AuthErrors.ACCOUNT_LOAD)
            assertTrue("$code", e is AuthenticationException)
            assertFalse("$code", e is BookingConflictException)
            assertEquals(AuthErrors.ACCOUNT_LOAD, e.message)
        }
        assertTrue(firestore(Code.UNAVAILABLE).toAuthException() is NetworkException)
    }

    @Test fun `generic firestore refusals never become a booking conflict`() {
        writeRefusals.forEach { code ->
            val e = firestore(code).toAppException()
            assertFalse("$code", e is BookingConflictException)
            assertFalse("$code", e.message == conflictText)
        }
        assertTrue(firestore(Code.PERMISSION_DENIED).toAppException("Not yours.") is PermissionException)
        assertEquals("Not yours.", firestore(Code.PERMISSION_DENIED).toAppException("Not yours.").message)
    }

    @Test fun `auth screen never shows another feature's message`() {
        assertEquals(ErrorText.GENERIC, AuthErrors.message(BookingConflictException(BookingConflictException.Kind.SlotTaken)))
        assertEquals(ErrorText.GENERIC, AuthErrors.message(PermissionException("This change isn't allowed.")))
        assertEquals(ErrorText.GENERIC, AuthErrors.message(AppException("Admin wording")))
        assertEquals(ErrorText.GENERIC, AuthErrors.message(IllegalStateException("boom")))
        assertEquals(AuthErrors.INCORRECT, AuthErrors.message(AuthenticationException(AuthErrors.INCORRECT)))
        assertEquals(ErrorText.NO_CONNECTION, AuthErrors.message(NetworkException()))
    }

    @Test fun `only a held slot lock is a booking conflict`() {
        assertNull(BookingErrors.conflict(doctorSlotHeld = false, patientSlotHeld = false))
        assertEquals(conflictText, BookingErrors.conflict(doctorSlotHeld = true, patientSlotHeld = false)?.message)
        assertEquals("That time was just booked. Please choose another time.", conflictText)
        assertEquals(BookingConflictException.Kind.PatientDoubleBooked, BookingErrors.conflict(false, true)?.kind)
        assertFalse(BookingErrors.NOT_SAVED == conflictText)
    }

    @Test fun `the conflict wording exists only in the booking error type`() {
        val hits = File("src/main/java").walkTopDown().filter { it.extension == "kt" }
            .filter { "just booked" in it.readText() }.map { it.name }.toList()
        assertEquals(listOf("Errors.kt"), hits)
    }
}
