package com.afyaqueue.app.navigation

import com.afyaqueue.app.ui.patient.PatientRoutes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tabs must never be able to restore a finished booking / reschedule / check-in flow. */
class TransientRoutesTest {
    @Test fun `success screens and booking flows are transient`() {
        listOf(PatientRoutes.BOOK, PatientRoutes.RESCHEDULE, PatientRoutes.CONFIRMED, PatientRoutes.CHECK_IN)
            .forEach { assertTrue(it, it in TransientRoutes) }
    }

    @Test fun `top-level tabs are never transient`() {
        listOf(
            Routes.P_HOME, Routes.P_APPOINTMENTS, Routes.P_CONTACT, Routes.P_QUEUE, Routes.P_PROFILE,
            Routes.S_HOME, Routes.S_PATIENTS, Routes.S_QUEUE, Routes.S_SERVICES, Routes.S_SETTINGS,
        ).forEach { assertFalse(it, it in TransientRoutes) }
    }
}
