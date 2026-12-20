package com.afyaqueue.app.domain

import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.ServiceMode
import com.afyaqueue.app.domain.usecase.PatientViews
import com.afyaqueue.app.ui.patient.AppointmentTab
import com.afyaqueue.app.ui.theme.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** My Appointments tabs: every status lands safely; switching and live updates can't break grouping. */
class AppointmentTabsTest {
    private val zone = ZoneId.of("Africa/Nairobi")
    private val now = Instant.parse("2026-11-13T09:00:00Z") // 12:00 in Nairobi

    private fun appt(id: String, status: AppointmentStatus, hoursFromNow: Long) = Appointment(
        id = id, hospitalId = "h1", patientId = "p1", patientName = "P", visitId = "v-$id", serviceId = "s1",
        doctorId = "d1", scheduledAt = now.plus(hoursFromNow, ChronoUnit.HOURS), date = "2026-11-13",
        durationMinutes = 15, visitType = ServiceMode.InClinic, status = status,
    )

    private fun groups(list: List<Appointment>) = PatientViews.group(list, now, zone)

    /** Ids shown per tab, as the screen renders them (Upcoming = Today's Visit + Upcoming). */
    private fun shown(list: List<Appointment>): Map<AppointmentTab, List<String>> {
        val g = groups(list)
        return mapOf(
            AppointmentTab.Upcoming to (g.today + g.upcoming).map { it.id },
            AppointmentTab.Active to g.active.map { it.id },
            AppointmentTab.History to g.history.map { it.id },
        )
    }

    @Test fun `empty list gives three empty tabs`() {
        shown(emptyList()).values.forEach { assertTrue(it.isEmpty()) }
    }

    @Test fun `each status lands in the expected tab`() {
        val list = listOf(
            appt("booked-later", AppointmentStatus.Booked, 48),
            appt("booked-today", AppointmentStatus.Booked, 2),
            appt("checked-in", AppointmentStatus.CheckedIn, 1),
            appt("waiting", AppointmentStatus.Waiting, 1),
            appt("delayed", AppointmentStatus.Delayed, 1),
            appt("completed", AppointmentStatus.Completed, -48),
            appt("cancelled", AppointmentStatus.Cancelled, 24),
            appt("no-show", AppointmentStatus.NoShow, -24),
        )
        val tabs = shown(list)
        assertTrue("booked-later" in tabs.getValue(AppointmentTab.Upcoming))
        assertTrue("booked-today" in tabs.getValue(AppointmentTab.Upcoming))
        assertEquals(setOf("checked-in", "waiting", "delayed"), tabs.getValue(AppointmentTab.Active).toSet())
        assertEquals(setOf("completed", "cancelled", "no-show"), tabs.getValue(AppointmentTab.History).toSet())
    }

    @Test fun `one item and many items`() {
        assertEquals(listOf("a"), shown(listOf(appt("a", AppointmentStatus.Booked, 30))).getValue(AppointmentTab.Upcoming))
        val many = (1..200).map { i -> appt("x$i", AppointmentStatus.entries[i % AppointmentStatus.entries.size], (i - 100).toLong()) }
        val tabs = shown(many)
        // Nothing appears twice within a tab, and History is newest first.
        tabs.values.forEach { assertEquals(it.size, it.toSet().size) }
        val history = groups(many).history.map { it.scheduledAt }
        assertEquals(history.sortedDescending(), history)
    }

    @Test fun `rescheduled appointments are booked ones and stay in Upcoming`() {
        val moved = appt("moved", AppointmentStatus.Booked, 72).copy(rescheduleCount = 2)
        assertEquals(listOf("moved"), shown(listOf(moved)).getValue(AppointmentTab.Upcoming))
    }

    @Test fun `unknown or legacy statuses are not parsed (dropped, never crash)`() {
        listOf("missed", "rescheduled", "", null, 42).forEach { assertNull(AppointmentStatus.from(it)) }
        assertEquals(AppointmentStatus.NoShow, AppointmentStatus.from("no-show"))
    }

    @Test fun `switching tabs repeatedly while the live list changes stays consistent`() {
        var list = listOf(appt("a", AppointmentStatus.Booked, 30), appt("b", AppointmentStatus.CheckedIn, 1))
        repeat(50) { round ->
            val tab = AppointmentTab.entries[round % AppointmentTab.entries.size]
            // A live update between switches: statuses move on, items come and go.
            list = when (round % 4) {
                0 -> list.map { if (it.id == "b") it.copy(status = AppointmentStatus.Completed) else it }
                1 -> list + appt("n$round", AppointmentStatus.Booked, 40L + round)
                2 -> list.drop(1)
                else -> list.map { if (it.status == AppointmentStatus.Booked) it.copy(status = AppointmentStatus.Cancelled) else it }
            }
            val tabs = shown(list)
            assertTrue(tab in tabs)
            // Every shown id is in the current list (no stale references).
            val ids = list.map { it.id }.toSet()
            tabs.values.flatten().forEach { assertTrue(it in ids) }
        }
    }

    @Test fun `saved tab names always restore to a valid tab`() {
        AppointmentTab.entries.forEach { assertEquals(it, AppointmentTab.valueOf(it.name)) }
    }

    @Test fun `segment highlight easing never leaves its range (no overshoot)`() {
        // The highlight's position is (segment width + gap) × eased progress; a
        // value below 0 or above 1 put it past the first/last segment.
        (0..1000).map { it / 1000f }.forEach { p ->
            val v = Motion.standard.transform(p)
            assertTrue("p=$p v=$v", v >= -1e-4f && v <= 1f + 1e-4f)
        }
    }
}
