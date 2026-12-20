package com.afyaqueue.app.domain

import com.afyaqueue.app.domain.model.AbsenceKind
import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.DoctorAbsence
import com.afyaqueue.app.domain.model.DoctorServiceLink
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.NotificationType
import com.afyaqueue.app.domain.model.PatientQueueEntry
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.ServiceCategory
import com.afyaqueue.app.domain.model.ServiceMode
import com.afyaqueue.app.domain.model.StaffQueue
import com.afyaqueue.app.domain.model.StaffQueueEntry
import com.afyaqueue.app.domain.model.inviteId
import com.afyaqueue.app.domain.model.normalizeEmail
import com.afyaqueue.app.domain.model.queueIdFor
import com.afyaqueue.app.domain.model.serviceIdOfQueue
import com.afyaqueue.app.domain.usecase.Weekdays
import com.afyaqueue.app.domain.usecase.AccountStatus
import com.afyaqueue.app.domain.usecase.AdminRules
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.Area
import com.afyaqueue.app.domain.usecase.AuthValidation
import com.afyaqueue.app.domain.usecase.Availability
import com.afyaqueue.app.domain.usecase.BookingRules
import com.afyaqueue.app.domain.usecase.CallRules
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.Destination
import com.afyaqueue.app.domain.usecase.HospitalContact
import com.afyaqueue.app.domain.usecase.HospitalRegistration
import com.afyaqueue.app.domain.usecase.HospitalRules
import com.afyaqueue.app.domain.usecase.NotificationRules
import com.afyaqueue.app.domain.usecase.NotificationTarget
import com.afyaqueue.app.domain.usecase.PatientViews
import com.afyaqueue.app.domain.usecase.QueueAction
import com.afyaqueue.app.domain.usecase.QueueRules
import com.afyaqueue.app.domain.usecase.Reminders
import com.afyaqueue.app.domain.usecase.RosterFilter
import com.afyaqueue.app.domain.usecase.SetupStep
import com.afyaqueue.app.domain.usecase.SlotLocks
import com.afyaqueue.app.domain.usecase.StaffViews
import com.afyaqueue.app.domain.usecase.TimeOff
import com.afyaqueue.app.domain.usecase.Workspace
import com.afyaqueue.app.domain.usecase.WorkspaceRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/** Rules ported from the reference app, one group per feature. */
class ParityRulesTest {
    private val zone: ZoneId = Dates.zone
    private val now: Instant = Instant.now().truncatedTo(ChronoUnit.HOURS)
    private val service = Service("svc", "h1", "General", null, "", ServiceCategory.Primary, "stethoscope", null, "Doctor", 30, listOf(ServiceMode.InClinic), true, 1)
    private val doctor = Doctor("doc", "h1", "Dr A", "GP", "H", "DA", 0.0, 0, true, 0, null, listOf("svc"))

    private fun appt(id: String, at: Instant, status: AppointmentStatus = AppointmentStatus.Booked, doctorId: String? = "doc", hospital: String = "h1", minutes: Int = 30) =
        Appointment(id, hospital, "p1", "Pat", "p1_${Dates.dateKey(at)}", "svc", doctorId, at, Dates.dateKey(at), minutes, ServiceMode.InClinic, status)

    private fun entry(id: String, number: Int, status: QueueStatus, queueId: String = "svc_2026-01-01", priority: Boolean = true, scheduled: Instant? = now, checkedIn: Instant? = now, phone: String = "") =
        StaffQueueEntry(id, id, "h1", queueId, number, status, priority, checkedIn, 0, null, null, "p-$id", "Pat $id", phone, null, serviceIdOfQueue(queueId), scheduled)

    private fun expectError(message: String? = null, block: () -> Unit) {
        try { block(); fail("expected AppException") } catch (e: AppException) {
            if (message != null) assertEquals(message, e.message)
        }
    }

    // ---- booking validation ------------------------------------------------

    @Test fun bookingNeedsSignInHospitalServiceAndTime() {
        val at = now.plus(2, ChronoUnit.DAYS)
        expectError("Please sign in again to book.") { BookingRules.prepareBooking("h1", null, service, null, at, "", emptyList(), emptyList()) }
        expectError("Choose your hospital before booking.") { BookingRules.prepareBooking(null, "p1", service, null, at, "", emptyList(), emptyList()) }
        expectError("This service is no longer available.") { BookingRules.prepareBooking("h1", "p1", null, null, at, "", emptyList(), emptyList()) }
        expectError("Choose a date and time first.") { BookingRules.prepareBooking("h1", "p1", service, null, null, "", emptyList(), emptyList()) }
    }

    @Test fun bookingRejectsVisitTypeTheServiceDoesNotOffer() {
        val onlineOnly = service.copy(modes = listOf(ServiceMode.Online))
        expectError("This service isn't available for that kind of visit.") {
            BookingRules.prepareBooking("h1", "p1", onlineOnly, null, now.plus(1, ChronoUnit.DAYS), "", emptyList(), emptyList())
        }
    }

    @Test fun bookingNoticeNamesServiceAndHospital() {
        val b = BookingRules.prepareBooking("h1", "p1", service, "doc", now.plus(1, ChronoUnit.DAYS), "AfyaCare", emptyList(), listOf(doctor))
        assertEquals("Appointment booked", b.noticeTitle)
        assertTrue(b.noticeBody.startsWith("Your General appointment at AfyaCare is confirmed for"))
        assertEquals(30, b.durationMinutes)
    }

    @Test fun overlappingButNotIdenticalAppointmentsClash() {
        val first = now.plus(1, ChronoUnit.DAYS)
        val existing = listOf(appt("a", first))
        expectError("You already have an appointment at this time.") {
            BookingRules.prepareBooking("h1", "p1", service, null, first.plus(15, ChronoUnit.MINUTES), "", existing, emptyList())
        }
        // A cancelled one doesn't count; back-to-back is fine.
        BookingRules.prepareBooking("h1", "p1", service, null, first, "", listOf(appt("a", first, AppointmentStatus.Cancelled)), emptyList())
        BookingRules.prepareBooking("h1", "p1", service, null, first.plus(30, ChronoUnit.MINUTES), "", existing, emptyList())
    }

    @Test fun clashCheckSpansHospitals() {
        val at = now.plus(1, ChronoUnit.DAYS)
        // A patient can't be in two places at once.
        expectError { BookingRules.prepareBooking("h1", "p1", service, null, at, "", listOf(appt("a", at, hospital = "h2")), emptyList()) }
    }

    // ---- rescheduling -----------------------------------------------------

    @Test fun rescheduleKeepsHospitalServiceDoctorAndDuration() {
        val from = now.plus(1, ChronoUnit.DAYS)
        val a = appt("a", from, minutes = 45)
        val r = BookingRules.prepareReschedule(a, service, from.plus(2, ChronoUnit.HOURS), "p1", listOf(a), listOf(doctor))
        assertEquals("a", r.appointmentId)
        assertEquals("h1", r.hospitalId)
        assertEquals("doc", r.doctorId)
        assertEquals(45, r.durationMinutes)
        assertEquals(from, r.from)
        assertTrue(r.noticeBody.contains("(was "))
    }

    @Test fun rescheduleRefusesSameTimeCheckedInAndUnlinkedDoctor() {
        val from = now.plus(1, ChronoUnit.DAYS)
        expectError("That's already your appointment time. Choose a different time.") {
            BookingRules.prepareReschedule(appt("a", from), service, from, "p1", emptyList(), listOf(doctor))
        }
        expectError("This appointment can no longer be rescheduled in the app.") {
            BookingRules.prepareReschedule(appt("a", from, AppointmentStatus.CheckedIn), service, from.plus(1, ChronoUnit.HOURS), "p1", emptyList(), listOf(doctor))
        }
        expectError {
            BookingRules.prepareReschedule(appt("a", from), service, from.plus(1, ChronoUnit.HOURS), "p1", emptyList(), listOf(doctor.copy(serviceIds = emptyList())))
        }
    }

    @Test fun anyDoctorRescheduleNeedsNoDoctorRecord() {
        val from = now.plus(1, ChronoUnit.DAYS)
        val r = BookingRules.prepareReschedule(appt("a", from, doctorId = null), service, from.plus(1, ChronoUnit.HOURS), "p1", emptyList(), emptyList())
        assertNull(r.doctorId)
    }

    // ---- slot locks ---------------------------------------------------------

    @Test fun slotLockIdsAndGrid() {
        val at = Instant.parse("2026-11-12T07:30:00Z")
        assertTrue(SlotLocks.isOnGrid(at))
        assertFalse(SlotLocks.isOnGrid(at.plusSeconds(60)))
        assertEquals("doc_${at.toEpochMilli()}", SlotLocks.doctorLockId("doc", at.toEpochMilli()))
        assertEquals("p1_${at.toEpochMilli()}", SlotLocks.patientLockId("p1", at.toEpochMilli()))
        assertEquals(1, SlotLocks.blockStarts(at, 10).size)
        assertEquals(2, SlotLocks.blockStarts(at, 20).size)
        assertEquals(3, SlotLocks.blockStarts(at, 45).size)
    }

    @Test fun rescheduleFarAwayReleasesAllAndAcquiresAll() {
        val from = Instant.parse("2026-11-12T07:00:00Z")
        val (release, acquire) = SlotLocks.doctorBlockChanges(from, from.plus(1, ChronoUnit.DAYS), 30)
        assertEquals(2, release.size)
        assertEquals(2, acquire.size)
        assertTrue(release.none { it in acquire })
    }

    // ---- availability (schedules, absences, locks) ---------------------------

    @Test fun absenceHidesDayButOtherDoctorCoversAnyAvailable() {
        val tomorrow = Dates.today().plusDays(1)
        val dow = Weekdays.of(tomorrow)
        val windows = listOf(ScheduleWindow("w1", "doc", dow, 9 * 60, 12 * 60), ScheduleWindow("w2", "doc2", dow, 9 * 60, 10 * 60))
        val (start, end) = TimeOff.range(tomorrow, 1)
        val absences = listOf(DoctorAbsence("x", "doc", start, end, AbsenceKind.Leave, "u"))
        val specific = Availability.days("doc", listOf("doc", "doc2"), 30, windows, absences, emptySet(), emptyList())
        assertTrue(specific.first { it.date == tomorrow }.slots.isEmpty())
        val any = Availability.days(null, listOf("doc", "doc2"), 30, windows, absences, emptySet(), emptyList())
        assertEquals(listOf(540, 570), any.first { it.date == tomorrow }.slots.map { it.start })
    }

    @Test fun lockedBlocksAndOwnAppointmentsAreUnavailable() {
        val tomorrow = Dates.today().plusDays(1)
        val dow = Weekdays.of(tomorrow)
        val windows = listOf(ScheduleWindow("w1", "doc", dow, 9 * 60, 11 * 60))
        val nine = Dates.at(tomorrow, 540)
        val tenThirty = Dates.at(tomorrow, 630)
        val days = Availability.days("doc", listOf("doc"), 30, windows, emptyList(), setOf(nine.toEpochMilli()), listOf(appt("mine", tenThirty, hospital = "h2")))
        val slots = days.first { it.date == tomorrow }.slots.associate { it.start to it.available }
        assertEquals(false, slots[540])
        assertEquals(true, slots[570])
        assertEquals(false, slots[630])
    }

    @Test fun nothingWithinTheNextHour() {
        val today = Dates.today()
        val windows = (0..6).map { ScheduleWindow("w$it", "doc", it, 0, 24 * 60 - 1) }
        val day = Availability.days("doc", listOf("doc"), 30, windows, emptyList(), emptySet(), emptyList(), now = Instant.now()).first { it.date == today }
        val earliest = Instant.now().plusSeconds(3600)
        assertTrue(day.slots.all { !Dates.at(today, it.start).isBefore(earliest) })
    }

    @Test fun parseTimeRejectsMalformed() {
        assertEquals(510, Availability.parseTime("08:30"))
        assertNull(Availability.parseTime("8:30"))
        assertNull(Availability.parseTime("24:00"))
        assertNull(Availability.parseTime(830))
    }

    // ---- queue transitions and order ----------------------------------------

    @Test fun everyActionHasTheReferenceTransition() {
        val expected = mapOf(
            QueueAction.Call to (QueueStatus.Waiting to QueueStatus.Called),
            QueueAction.CallAgain to (QueueStatus.Called to QueueStatus.Called),
            QueueAction.Hold to (QueueStatus.Called to QueueStatus.Held),
            QueueAction.Resume to (QueueStatus.Held to QueueStatus.Waiting),
            QueueAction.Start to (QueueStatus.Called to QueueStatus.InService),
            QueueAction.UndoStart to (QueueStatus.InService to QueueStatus.Called),
            QueueAction.Complete to (QueueStatus.InService to QueueStatus.Completed),
            QueueAction.NoShow to (QueueStatus.Called to QueueStatus.NoShow),
        )
        expected.forEach { (action, t) -> assertEquals(action.name, t, action.from to action.to) }
        assertEquals(listOf("call", "call-again", "hold", "resume", "start", "undo-start", "complete", "no-show"), QueueAction.entries.map { it.id })
    }

    @Test fun undoStartOnlyWithinTwoMinutes() {
        val started = Instant.now()
        val fresh = entry("e", 1, QueueStatus.InService).copy(serviceStartedAt = started)
        assertEquals(listOf(QueueAction.UndoStart), QueueRules.actionsFor(fresh, started.plusSeconds(119)).second)
        assertTrue(QueueRules.actionsFor(fresh, started.plusSeconds(120)).second.isEmpty())
        assertEquals(QueueAction.Complete, QueueRules.actionsFor(fresh).first)
    }

    @Test fun terminalStatesHaveNoActions() {
        listOf(QueueStatus.Completed, QueueStatus.NoShow).forEach {
            assertEquals(null to emptyList<QueueAction>(), QueueRules.actionsFor(entry("e", 1, it)))
        }
        assertEquals(QueueAction.Resume, QueueRules.actionsFor(entry("e", 1, QueueStatus.Held)).first)
    }

    @Test fun lateArrivalsQueueByCheckInTimeAndTiesByNumber() {
        val t = now
        val onTime = entry("a", 3, QueueStatus.Waiting, scheduled = t.plusSeconds(600))
        val late = entry("b", 1, QueueStatus.Waiting, priority = false, scheduled = t.minusSeconds(3600), checkedIn = t.plusSeconds(300))
        val tie = entry("c", 2, QueueStatus.Waiting, scheduled = t.plusSeconds(600))
        assertEquals(listOf("b", "c", "a"), QueueRules.callOrder(listOf(onTime, late, tie)).map { it.id })
        assertEquals(listOf("a"), QueueRules.callOrder(listOf(onTime, entry("d", 4, QueueStatus.Called))).map { it.id })
    }

    @Test fun queueNoticesOnlyForCallCallAgainHoldResume() {
        assertEquals("queue-called", QueueRules.notice(QueueAction.Call, 4, "Dental", null)?.first)
        assertEquals("AfyaCare has called you again. Please head to Dental (Queue #4).", QueueRules.notice(QueueAction.CallAgain, 4, "Dental", "AfyaCare")?.third)
        assertEquals("queue-held", QueueRules.notice(QueueAction.Hold, 4, null, null)?.first)
        assertEquals("You're back in the your service queue as #4. We'll let you know when it's your turn.", QueueRules.notice(QueueAction.Resume, 4, null, null)?.third)
        listOf(QueueAction.Start, QueueAction.UndoStart, QueueAction.Complete, QueueAction.NoShow).forEach { assertNull(QueueRules.notice(it, 1, null, null)) }
    }

    @Test fun queueIdsAreServicePlusDay() {
        assertEquals("dental-care_2026-11-12", queueIdFor("dental-care", "2026-11-12"))
        assertEquals("dental-care", serviceIdOfQueue("dental-care_2026-11-12"))
    }

    // ---- workspace routing and hospital switching -------------------------------

    private val staffA = Membership("A", "u", MemberRole.Staff, null)
    private val doctorB = Membership("B", "u", MemberRole.Doctor, "dr-b")
    private val doctorC = Membership("C", "u", MemberRole.Doctor, "dr-c")
    private val adminD = Membership("D", "u", MemberRole.Admin, null)

    @Test fun oneAccountManyWorkspaces() {
        val all = listOf(staffA, doctorB, doctorC, adminD)
        assertEquals(Workspace.Member(doctorC), WorkspaceRules.resolve(all, "doctor:C"))
        assertEquals(Workspace.Patient, WorkspaceRules.resolve(all, "patient"))
        // Nothing saved with several options: ask.
        assertNull(WorkspaceRules.resolve(all, null))
        // A deactivated membership (no longer listed) falls back to the picker.
        assertNull(WorkspaceRules.resolve(listOf(staffA), "doctor:B"))
        // No memberships: always patient.
        assertEquals(Workspace.Patient, WorkspaceRules.resolve(emptyList(), "admin:D"))
    }

    @Test fun destinationsPerWorkspace() {
        assertEquals(Destination.DoctorArea(doctorB), WorkspaceRules.destination(Workspace.Member(doctorB), false, 0))
        // Admins use the staff workspace (plus Hospital Admin).
        assertEquals(Destination.StaffArea(adminD), WorkspaceRules.destination(Workspace.Member(adminD), false, 0))
        assertEquals(Destination.PatientArea, WorkspaceRules.destination(Workspace.Patient, true, 3))
        assertEquals(Destination.ChooseHospital, WorkspaceRules.destination(Workspace.Patient, false, 3))
        assertTrue(WorkspaceRules.destination(Workspace.Patient, false, 0) is Destination.Gate)
        assertEquals(Destination.ChooseWorkspace, WorkspaceRules.destination(null, false, 3))
    }

    @Test fun savedKeysUseTheReferenceFormat() {
        assertEquals("doctor:B", doctorB.key)
        assertEquals("admin:D", adminD.key)
    }

    // ---- invitations ----------------------------------------------------------

    @Test fun inviteIdsAreHospitalPlusNormalizedEmail() {
        assertEquals("jane@x.org", normalizeEmail("  Jane@X.org "))
        assertEquals("h1_jane@x.org", inviteId("h1", " JANE@x.org"))
    }

    @Test fun doctorAccountStatus() {
        val pending = Invite("h1_a@b.c", "h1", "a@b.c", MemberRole.Doctor, "doc", "Dr A", InviteStatus.Pending)
        assertEquals(AccountStatus.None, AdminRules.accountStatus(doctor, emptyList()))
        assertEquals(AccountStatus.Pending(pending), AdminRules.accountStatus(doctor, listOf(pending)))
        assertEquals(AccountStatus.None, AdminRules.accountStatus(doctor, listOf(pending.copy(status = InviteStatus.Revoked))))
        assertEquals(AccountStatus.Linked, AdminRules.accountStatus(doctor.copy(userId = "u1"), listOf(pending)))
    }

    // ---- hospital bootstrap ------------------------------------------------

    @Test fun newHospitalIdsMatchTheRulesPattern() {
        val id = HospitalRules.newHospitalId("Riverside Clinic & Co.", Random(1))
        assertTrue(id, HospitalRules.HOSPITAL_ID.matches(id))
        assertTrue(id.startsWith("riverside-clinic-co-"))
        assertTrue(HospitalRules.newHospitalId("X", Random(2)).startsWith("hospital-"))
        assertTrue(HospitalRules.HOSPITAL_ID.matches(HospitalRules.newHospitalId("Ünïcödé Médical", Random(3))))
    }

    @Test fun registrationValidation() {
        val ok = HospitalRegistration(name = "Riverside Clinic", location = "Ngong Rd", phone = "+254 20 123 4567", timeZone = "Africa/Nairobi")
        assertTrue(HospitalRules.registrationProblems(ok).isEmpty())
        val bad = HospitalRegistration(name = "Ab", location = "", phone = "12", email = "nope", timeZone = "Nairobi")
        assertEquals(setOf("name", "location", "phone", "email", "timeZone"), HospitalRules.registrationProblems(bad).keys)
        assertEquals("riverside clinic".length, HospitalRules.clean(ok.copy(name = "  Riverside   Clinic ")).name.length)
    }

    @Test fun contactValidationMatchesRules() {
        assertTrue(HospitalRules.contactProblems(HospitalContact()).isEmpty())
        assertEquals(setOf("phone", "emergencyPhone", "email"), HospitalRules.contactProblems(HospitalContact(phone = "abc", emergencyPhone = "123", email = "x@")).keys)
    }

    @Test fun setupChecklistAndBookable() {
        val svc = service
        val members = listOf(Member("m", "h1", "u", MemberRole.Admin, null, "Me", "me@x", true))
        val empty = AdminRules.setupProgress(false, emptyList(), emptyList(), emptyList(), emptyList(), members, emptyList())
        assertEquals(1, empty.doneCount)
        assertFalse(empty.bookable)
        val links = listOf(DoctorServiceLink("doc", "svc", true))
        val noHours = AdminRules.setupProgress(false, listOf(svc), listOf(doctor), links, emptyList(), members, emptyList())
        assertFalse(noHours.bookable)
        val ready = AdminRules.setupProgress(false, listOf(svc), listOf(doctor), links, setOf("doc"), members, emptyList())
        assertTrue(ready.bookable)
        assertEquals(true, ready.done[SetupStep.Hours])
        assertEquals(false, ready.done[SetupStep.Team])
    }

    @Test fun scheduleWindowsCantOverlap() {
        assertNull(AdminRules.scheduleProblem(listOf(ScheduleWindow("", "d", 1, 480, 720), ScheduleWindow("", "d", 1, 780, 960))))
        assertEquals("Windows on the same day can't overlap.", AdminRules.scheduleProblem(listOf(ScheduleWindow("", "d", 1, 480, 720), ScheduleWindow("", "d", 1, 700, 960))))
        assertEquals("Each window must end after it starts.", AdminRules.scheduleProblem(listOf(ScheduleWindow("", "d", 1, 720, 720))))
        assertEquals("Use 24-hour times like 08:00.", AdminRules.scheduleProblem(listOf(ScheduleWindow("", "d", 1, -1, 720))))
        assertEquals(10, AdminRules.TEMPLATES.first { it.id == "weekdays" }.windows.size)
    }

    // ---- notifications ------------------------------------------------------

    private fun note(id: String, type: NotificationType, at: Instant?, read: Boolean = false, appointment: String? = "a1") =
        AppNotification(id, type, "t", "b", read, at, appointment)

    @Test fun notificationTapTargetsPerArea() {
        assertEquals(NotificationTarget.PatientQueue, NotificationRules.target(NotificationType.QueueHeld, "a1", Area.Patient))
        assertEquals(NotificationTarget.PatientAppointment("a1"), NotificationRules.target(NotificationType.AppointmentAffected, "a1", Area.Patient))
        assertNull(NotificationRules.target(NotificationType.AppointmentBooked, null, Area.Patient))
        assertEquals(NotificationTarget.DoctorQueue, NotificationRules.target(NotificationType.PatientCheckedIn, "a1", Area.Doctor))
        assertNull(NotificationRules.target(NotificationType.QueueCalled, "a1", Area.Staff))
    }

    @Test fun notificationsGroupTodayAndEarlier() {
        val today = LocalDate.now(zone).atTime(9, 0).atZone(zone).toInstant()
        val groups = NotificationRules.groupByDay(listOf(note("1", NotificationType.QueueCalled, today), note("2", NotificationType.AppointmentBooked, today.minus(2, ChronoUnit.DAYS)), note("3", NotificationType.QueueHeld, null)), today.plusSeconds(60))
        assertEquals(listOf("Today", "Earlier"), groups.map { it.first })
        assertEquals(listOf("1", "3"), groups[0].second.map { it.id })
    }

    @Test fun badgeAndAlertsAndTypes() {
        assertEquals("9+", NotificationRules.badge(12))
        assertEquals("3", NotificationRules.badge(3))
        val doctorHere = listOf(Membership("", "u", MemberRole.Doctor, "d1"))
        assertTrue(NotificationRules.alertable(note("1", NotificationType.QueueCalledAgain, now), emptyList()))
        assertTrue(NotificationRules.alertable(note("1", NotificationType.PatientCheckedIn, now), doctorHere))
        assertFalse(NotificationRules.alertable(note("1", NotificationType.PatientCheckedIn, now), emptyList()))
        assertFalse(NotificationRules.alertable(note("1", NotificationType.AppointmentBooked, now), doctorHere))
        assertFalse(NotificationRules.alertable(note("1", NotificationType.QueueCalled, now, read = true), emptyList()))
        assertNull(NotificationType.from("something-new"))
        assertEquals("Just now", NotificationRules.timeLabel(now, now.plusSeconds(20)))
        assertEquals("5 min ago", NotificationRules.timeLabel(now, now.plusSeconds(300)))
    }

    // ---- reminders ----------------------------------------------------------

    @Test fun remindersAre24hAnd1hForBookedOnly() {
        val at = now.plus(3, ChronoUnit.DAYS)
        val plan = Reminders.plan(listOf(appt("a", at), appt("b", at.plusSeconds(3600), AppointmentStatus.Cancelled)), { "Dental" }, { "AfyaCare" }, now)
        assertEquals(listOf("appt-a-24h-${at.toEpochMilli()}", "appt-a-1h-${at.toEpochMilli()}"), plan.map { it.id })
        assertEquals(at.minus(24, ChronoUnit.HOURS), plan[0].at)
        assertEquals("Dental appointment at AfyaCare tomorrow at ${Dates.time(at)}.", plan[0].body)
        // Booking 30 minutes ahead gets no reminder.
        assertTrue(Reminders.plan(listOf(appt("c", now.plus(30, ChronoUnit.MINUTES))), { null }, { null }, now).isEmpty())
    }

    @Test fun rescheduleReplacesRemindersAndCancelRemovesThem() {
        val at = now.plus(3, ChronoUnit.DAYS)
        val before = Reminders.plan(listOf(appt("a", at)), { null }, { null }, now)
        val moved = Reminders.plan(listOf(appt("a", at.plus(1, ChronoUnit.DAYS))), { null }, { null }, now)
        val (cancel, add) = Reminders.changes(before.map { it.id } + "other-alert", moved)
        assertEquals(before.map { it.id }, cancel)
        assertEquals(moved, add)
        val (cancelAll, none) = Reminders.changes(before.map { it.id }, Reminders.plan(listOf(appt("a", at, AppointmentStatus.Cancelled)), { null }, { null }, now))
        assertEquals(2, cancelAll.size)
        assertTrue(none.isEmpty())
    }

    // ---- phone privacy / call patient ---------------------------------------

    @Test fun dialNumbersNeedSevenToFifteenDigits() {
        assertEquals("+254700000000", CallRules.dialNumber(" +254 700 000 000 "))
        assertEquals("0207654321", CallRules.dialNumber("(020) 765-4321"))
        assertNull(CallRules.dialNumber(""))
        assertNull(CallRules.dialNumber("12345"))
        assertNull(CallRules.dialNumber("1234567890123456"))
    }

    @Test fun rosterCallTargetPrefersCheckInNumberAndNeverChangesQueue() {
        val visit = appt("a1", now).copy(patientPhone = "0700 000 001")
        val withEntry = StaffViews.roster(listOf(visit), listOf(entry("a1", 5, QueueStatus.Called, phone = "0700 000 002")))
        val target = withEntry.single().callTarget()
        assertEquals("0700 000 002", target.patientPhone)
        assertEquals("a1", target.queueEntryId)
        assertEquals(5, target.queueNumber)
        val notCheckedIn = StaffViews.roster(listOf(visit), emptyList()).single().callTarget()
        assertEquals("0700 000 001", notCheckedIn.patientPhone)
        assertNull(notCheckedIn.queueEntryId)
    }

    // ---- staff roster and service status ---------------------------------------

    @Test fun rosterJoinsVisitsAndEntriesAndFilters() {
        val visits = listOf(
            appt("a", now.plusSeconds(3600)), appt("b", now), appt("c", now.plusSeconds(60), AppointmentStatus.Completed),
            appt("x", now, AppointmentStatus.Cancelled),
        )
        val rows = StaffViews.roster(visits, listOf(entry("b", 1, QueueStatus.Waiting)))
        assertEquals(listOf("b", "c", "a"), rows.map { it.appointmentId })
        assertNull(rows.last().status)
        assertEquals(QueueStatus.Completed, rows[1].status)
        assertEquals(listOf("b"), StaffViews.filter(rows, RosterFilter.Waiting, "").map { it.appointmentId })
        assertEquals(3, StaffViews.filter(rows, RosterFilter.All, "pat").size)
        assertTrue(StaffViews.filter(rows, RosterFilter.All, "zzz").isEmpty())
    }

    @Test fun serviceStatusCountsOneDaysQueue() {
        val queues = listOf(StaffQueue("svc_2026-01-01", "svc", "2026-01-01", 3, 5))
        val entries = listOf(entry("1", 1, QueueStatus.Completed), entry("2", 2, QueueStatus.InService), entry("3", 3, QueueStatus.Called), entry("4", 4, QueueStatus.Waiting), entry("o", 1, QueueStatus.Waiting, queueId = "other_2026-01-01"))
        val s = StaffViews.serviceStatus("svc", queues, entries)
        assertEquals(listOf(1, 1, 1, 1), listOf(s.waiting, s.called, s.inService, s.completed))
        assertEquals(3, s.nowServing)
        assertNull(StaffViews.serviceStatus("none", queues, entries).queueId)
        assertEquals(2, StaffViews.counts(entries).inQueue - 1)
    }

    // ---- schedule / absence calculations ---------------------------------------

    @Test fun timeOffRangesAndRemovalRights() {
        val day = LocalDate.of(2026, 11, 20)
        val (start, end) = TimeOff.range(day, 2, zone)
        assertEquals(day.atStartOfDay(zone).toInstant(), start)
        assertEquals(day.plusDays(2).atStartOfDay(zone).toInstant(), end)
        val future = DoctorAbsence("x", "doc", Instant.now().plusSeconds(3600), Instant.now().plusSeconds(90000), AbsenceKind.Leave, "u")
        val started = future.copy(startAt = Instant.now().minusSeconds(60))
        assertTrue(TimeOff.doctorCanRemove(future))
        assertFalse(TimeOff.doctorCanRemove(started))
        assertEquals(21, TimeOff.choosableDays(day, TimeOff.DOCTOR_DAYS_AHEAD).size)
        assertEquals(day.plusDays(1), TimeOff.choosableDays(day, 3).first())
        assertTrue(TimeOff.affectedBody("Dr A", "AfyaCare", start).contains("AfyaCare will contact you."))
    }

    // ---- patient views ------------------------------------------------------

    @Test fun appointmentGroupsAndNext() {
        val today = LocalDate.now(zone).atTime(23, 0).atZone(zone).toInstant()
        val list = listOf(
            appt("today", today), appt("later", today.plus(3, ChronoUnit.DAYS)),
            appt("active", today, AppointmentStatus.CheckedIn), appt("old", today.minus(5, ChronoUnit.DAYS), AppointmentStatus.Completed),
        )
        val g = PatientViews.group(list, today.minusSeconds(3600))
        assertEquals(setOf("today", "active"), g.today.map { it.id }.toSet())
        assertEquals(listOf("later"), g.upcoming.map { it.id })
        assertEquals(listOf("active"), g.active.map { it.id })
        assertEquals(listOf("old"), g.history.map { it.id })
        assertNotNull(PatientViews.next(list, today.minusSeconds(3600)))
    }

    @Test fun mostRelevantQueueEntryAndWording() {
        fun pe(id: String, status: QueueStatus, calls: Int = 0) = PatientQueueEntry(id, "h1", id, "svc_d", 4, status, true, 1, 10, calls)
        assertEquals("c", PatientViews.mostRelevant(listOf(pe("w", QueueStatus.Waiting), pe("c", QueueStatus.Called)))?.id)
        assertEquals("Called 2 times", PatientViews.presentation(pe("c", QueueStatus.Called, 2)).first)
        assertEquals("There are 2 patients ahead of you.", PatientViews.presentation(pe("w", QueueStatus.Waiting)).second)
        assertEquals(1, PatientViews.activeEntries(listOf(pe("a", QueueStatus.Completed), pe("b", QueueStatus.Held))).size)
    }

    // ---- auth validation ----------------------------------------------------

    @Test fun authValidatorsMatchTheReferenceMessages() {
        assertEquals("Enter your first and last name.", AuthValidation.fullName("Jane"))
        assertNull(AuthValidation.fullName("Jane Doe"))
        assertEquals("Enter a valid phone number.", AuthValidation.phone("12345"))
        assertNull(AuthValidation.phone("+254 (700) 000-000"))
        assertEquals("Use at least 8 characters.", AuthValidation.newPassword("short"))
        assertEquals("Passwords do not match.", AuthValidation.passwordMatch("abcdefgh", "abcdefgx"))
        assertEquals("Enter a valid email address.", AuthValidation.email("a@b"))
    }
}
