package com.afyaqueue.app.domain

import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.NotificationType
import com.afyaqueue.app.domain.usecase.Area
import com.afyaqueue.app.domain.usecase.InboxScope
import com.afyaqueue.app.domain.usecase.NotificationRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** One account, several workspaces: each inbox (and unread badge) shows only what's addressed to it. */
class InboxScopeTest {
    private fun n(id: String, type: NotificationType, hospital: String, read: Boolean = false) =
        AppNotification(id, type, "t", "b", read, null, null, hospitalId = hospital)

    // A patient at h1 and h2 who is also admin/doctor/staff somewhere.
    private val inbox = listOf(
        n("booked-h1", NotificationType.AppointmentBooked, "h1"),
        n("rescheduled-h2", NotificationType.AppointmentRescheduled, "h2", read = true),
        n("affected-h1", NotificationType.AppointmentAffected, "h1"),
        n("called-h1", NotificationType.QueueCalled, "h1"),
        n("held-h2", NotificationType.QueueHeld, "h2"),
        n("checkin-h1", NotificationType.PatientCheckedIn, "h1"),
        n("checkin-h3", NotificationType.PatientCheckedIn, "h3", read = true),
    )
    private val patientIds = setOf("booked-h1", "rescheduled-h2", "affected-h1", "called-h1", "held-h2")

    private fun ids(scope: InboxScope?) = NotificationRules.scoped(inbox, scope).map { it.id }.toSet()
    private fun unread(scope: InboxScope?) = NotificationRules.scoped(inbox, scope).count { !it.read }

    @Test fun `patient workspace shows patient alerts from every hospital only`() {
        assertEquals(patientIds, ids(InboxScope(Area.Patient, "h1")))
        assertEquals(4, unread(InboxScope(Area.Patient, "h1")))
    }

    @Test fun `admin and staff workspaces never show patient alerts`() {
        // Admin is the staff area with admin rights.
        listOf("h1", "h2").forEach { h ->
            assertTrue(ids(InboxScope(Area.Staff, h)).isEmpty())
            assertEquals(0, unread(InboxScope(Area.Staff, h)))
        }
    }

    @Test fun `doctor workspace shows its own hospital's check-ins only`() {
        assertEquals(setOf("checkin-h1"), ids(InboxScope(Area.Doctor, "h1")))
        assertEquals(1, unread(InboxScope(Area.Doctor, "h1")))
        assertEquals(setOf("checkin-h3"), ids(InboxScope(Area.Doctor, "h3")))
        assertEquals(0, unread(InboxScope(Area.Doctor, "h3")))
    }

    @Test fun `switching workspaces back and forth restores each inbox`() {
        val sequence = listOf(
            InboxScope(Area.Patient, "h1"), InboxScope(Area.Staff, "h1"), InboxScope(Area.Doctor, "h1"),
            InboxScope(Area.Staff, "h2"), InboxScope(Area.Patient, "h2"),
        )
        val seen = sequence.map { ids(it) }
        assertEquals(patientIds, seen[0])
        assertTrue(seen[1].isEmpty())
        assertEquals(setOf("checkin-h1"), seen[2])
        assertTrue(seen[3].isEmpty())
        assertEquals(patientIds, seen[4])
    }

    @Test fun `no workspace open shows nothing`() {
        assertTrue(ids(null).isEmpty())
    }

    @Test fun `every type has an audience that some workspace shows`() {
        NotificationType.entries.forEach { type ->
            val shownSomewhere = listOf(Area.Patient, Area.Doctor, Area.Staff).any { area ->
                NotificationRules.visibleIn(n("x", type, "h1"), InboxScope(area, "h1"))
            }
            assertTrue("$type is shown nowhere", shownSomewhere)
        }
    }
}
