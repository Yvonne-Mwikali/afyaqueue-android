package com.afyaqueue.app.session

import com.afyaqueue.app.data.repository.AppointmentRepository
import com.afyaqueue.app.ui.auth.AuthViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Login and session start-up (authenticate → profile → memberships →
 * workspace/hospital restore → route) must never create or move an
 * appointment. Neither component can even reach the appointment repository.
 */
class LoginNeverBooksTest {
    private fun dependsOnAppointments(type: Class<*>) =
        type.declaredConstructors.flatMap { it.parameterTypes.toList() }.any { AppointmentRepository::class.java.isAssignableFrom(it) } ||
            type.declaredFields.any { AppointmentRepository::class.java.isAssignableFrom(it.type) }

    @Test fun `session and sign-in have no appointment repository`() {
        assertFalse(dependsOnAppointments(AppSession::class.java))
        assertFalse(dependsOnAppointments(AuthViewModel::class.java))
    }

    @Test fun `login path sources never call booking writes`() {
        val files = listOf(
            "src/main/java/com/afyaqueue/app/session/AppSession.kt",
            "src/main/java/com/afyaqueue/app/ui/auth/AuthViewModel.kt",
            "src/main/java/com/afyaqueue/app/ui/auth/AuthScreens.kt",
            "src/main/java/com/afyaqueue/app/navigation/AfyaRoot.kt",
            "src/main/java/com/afyaqueue/app/ui/root/Gates.kt",
        )
        val forbidden = Regex("""appointments\.(book|reschedule|cancel|checkIn)\(|\.(book|reschedule|checkIn)\(|patientSlots|doctorSlots|Col\.appointments""")
        files.forEach { path ->
            val text = File(path).readText()
            assertTrue("missing $path", text.isNotEmpty())
            assertFalse("$path calls a booking write", forbidden.containsMatchIn(text))
        }
    }
}
