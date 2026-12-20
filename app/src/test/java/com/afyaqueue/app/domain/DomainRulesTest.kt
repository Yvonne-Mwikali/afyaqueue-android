package com.afyaqueue.app.domain

import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.ServiceCategory
import com.afyaqueue.app.domain.model.ServiceMode
import com.afyaqueue.app.domain.model.StaffQueueEntry
import com.afyaqueue.app.domain.usecase.Weekdays
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.Availability
import com.afyaqueue.app.domain.usecase.BookingRules
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.Destination
import com.afyaqueue.app.domain.usecase.QueueAction
import com.afyaqueue.app.domain.usecase.QueueRules
import com.afyaqueue.app.domain.usecase.SlotLocks
import com.afyaqueue.app.domain.usecase.Workspace
import com.afyaqueue.app.domain.usecase.WorkspaceRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Instant
import java.time.temporal.ChronoUnit

class DomainRulesTest {
    private val now: Instant = Instant.now().truncatedTo(ChronoUnit.HOURS)
    private val service = Service(
        "svc", "h1", "General", null, "", ServiceCategory.Primary, "stethoscope", null, "Doctor",
        45, listOf(ServiceMode.InClinic), true, 1,
    )
    private val doctor = Doctor("doc", "h1", "Dr A", "GP", "H", "DA", 0.0, 0, true, 0, null, listOf("svc"))

    private fun appointment(id: String, at: Instant, status: AppointmentStatus = AppointmentStatus.Booked, doctorId: String? = "doc") =
        Appointment(id, "h1", "p1", "P", "v", "svc", doctorId, at, Dates.dateKey(at), 45, ServiceMode.InClinic, status)

    private fun expectError(block: () -> Unit) {
        try { block(); fail("expected AppException") } catch (_: AppException) {}
    }

    @Test fun slotBlocksCoverDurationAndRescheduleKeepsSharedBlocks() {
        val start = now.plus(1, ChronoUnit.DAYS)
        assertEquals(3, SlotLocks.blockStarts(start, 45).size)
        val (release, acquire) = SlotLocks.doctorBlockChanges(start, start.plus(15, ChronoUnit.MINUTES), 45)
        assertEquals(listOf(start.toEpochMilli()), release)
        assertEquals(listOf(start.plus(45, ChronoUnit.MINUTES).toEpochMilli()), acquire)
        assertTrue(SlotLocks.isOnGrid(start))
        assertFalse(SlotLocks.isOnGrid(start.plusSeconds(60)))
    }

    @Test fun anyAvailableDoctorKeepsNullDoctor() {
        val booking = BookingRules.prepareBooking("h1", "p1", service, null, now.plus(2, ChronoUnit.DAYS), "H", emptyList(), emptyList(), now)
        assertNull(booking.doctorId)
    }

    @Test fun bookingRejectsPastClashAndUnlinkedDoctor() {
        expectError { BookingRules.prepareBooking("h1", "p1", service, null, now.minusSeconds(60), "", emptyList(), emptyList(), now) }
        val at = now.plus(2, ChronoUnit.DAYS)
        expectError { BookingRules.prepareBooking("h1", "p1", service, null, at, "", listOf(appointment("a", at)), emptyList(), now) }
        expectError { BookingRules.prepareBooking("h1", "p1", service, "other-doc", at, "", emptyList(), listOf(doctor), now) }
    }

    @Test fun rescheduleMovesSameAppointmentAndIgnoresItselfForClashes() {
        val at = now.plus(2, ChronoUnit.DAYS)
        val a = appointment("a", at)
        val change = BookingRules.prepareReschedule(a, service, at.plus(30, ChronoUnit.MINUTES), "p1", listOf(a), listOf(doctor), now)
        assertEquals("a", change.appointmentId)
        assertEquals("doc", change.doctorId)
        expectError { BookingRules.prepareReschedule(a, service, at, "p1", listOf(a), listOf(doctor), now) }
        expectError { BookingRules.prepareReschedule(a.copy(status = AppointmentStatus.CheckedIn), service, at.plusSeconds(3600), "p1", emptyList(), listOf(doctor), now) }
    }

    private fun entry(id: String, number: Int, status: QueueStatus, priority: Boolean, scheduled: Instant?, checkedIn: Instant?) =
        StaffQueueEntry(id, id, "h1", "svc_2026-01-01", number, status, priority, checkedIn, 0, null, null, "p", "", "", null, "svc", scheduled)

    @Test fun queueTransitionsMatchTheReferenceApp() {
        assertEquals(QueueStatus.Called, QueueAction.Call.to)
        assertEquals(QueueStatus.Held, QueueAction.Hold.to)
        assertEquals(QueueStatus.Waiting, QueueAction.Resume.to)
        assertEquals(QueueStatus.Called, QueueAction.NoShow.from)
        val (primary, secondary) = QueueRules.actionsFor(entry("e", 1, QueueStatus.Called, true, now, now))
        assertEquals(QueueAction.Start, primary)
        assertEquals(listOf(QueueAction.CallAgain, QueueAction.Hold, QueueAction.NoShow), secondary)
        assertNull(QueueRules.actionsFor(entry("e", 1, QueueStatus.Completed, true, now, now)).first)
    }

    @Test fun onTimePatientsKeepScheduledPriority() {
        val late = entry("late", 1, QueueStatus.Waiting, false, now.minusSeconds(3600), now.plusSeconds(600))
        val onTime = entry("ontime", 2, QueueStatus.Waiting, true, now.plusSeconds(300), now)
        assertEquals(listOf("ontime", "late"), QueueRules.callOrder(listOf(late, onTime)).map { it.id })
    }

    @Test fun schedulesOfferHalfHourStartsThatFit() {
        val day = Dates.today().plusDays(3)
        val w = ScheduleWindow("w", "doc", Weekdays.of(day), 8 * 60, 10 * 60)
        assertEquals(listOf(480, 510, 540), Availability.scheduledStarts(listOf(w), "doc", day, 45))
    }

    @Test fun workspaceRestoresOnlyValidChoices() {
        val m = Membership("h1", "u", MemberRole.Doctor, "doc")
        assertEquals(Workspace.Patient, WorkspaceRules.resolve(emptyList(), null))
        assertEquals(Workspace.Member(m), WorkspaceRules.resolve(listOf(m), "doctor:h1"))
        // The admin changed this account's role at h1 (admin → doctor): same hospital, new role.
        assertEquals(Workspace.Member(m), WorkspaceRules.resolve(listOf(m), "admin:h1"))
        assertNull(WorkspaceRules.resolve(listOf(m, Membership("h2", "u", MemberRole.Staff, null)), "admin:h3"))
        assertTrue(WorkspaceRules.destination(Workspace.Member(m), false, 0) is Destination.DoctorArea)
        assertEquals(Destination.ChooseHospital, WorkspaceRules.destination(Workspace.Patient, false, 2))
    }
}
