package com.afyaqueue.app.domain

import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.NotificationType
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.Area
import com.afyaqueue.app.domain.usecase.Destination
import com.afyaqueue.app.domain.usecase.DoctorChoice
import com.afyaqueue.app.domain.usecase.InboxScope
import com.afyaqueue.app.domain.usecase.MemberChangePlan
import com.afyaqueue.app.domain.usecase.MemberEdit
import com.afyaqueue.app.domain.usecase.NotificationRules
import com.afyaqueue.app.domain.usecase.TeamRules
import com.afyaqueue.app.domain.usecase.TeamWrite
import com.afyaqueue.app.domain.usecase.Workspace
import com.afyaqueue.app.domain.usecase.WorkspaceRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * Team management: one membership per person per hospital, edited in place.
 * [Store] applies planned writes the way FirestoreAdminRepository does
 * (updates of existing documents only, plus new doctor records) and checks
 * the invariants firestore.rules enforce on every member/doctor write.
 */
class TeamManagementTest {
    private val admin = "u-admin"
    private val h1 = "h1"

    /** In-memory hospitalMembers / doctors / hospitalInvites. */
    private class Store {
        val members = linkedMapOf<String, Member>()
        val doctors = linkedMapOf<String, Doctor>()
        val invites = linkedMapOf<String, Invite>()

        fun apply(plan: MemberChangePlan) {
            for (w in plan.writes) when (w) {
                is TeamWrite.RevokeInvite -> {
                    val i = invites[w.inviteId] ?: error("revoking a missing invite")
                    invites[w.inviteId] = i.copy(status = InviteStatus.Revoked)
                }
                is TeamWrite.CreateDoctor -> {
                    check(w.doctorId !in doctors) { "doctor id reused" }
                    doctors[w.doctorId] = doctor(w.doctorId, w.name, userId = w.userId, specialty = w.specialty, services = w.serviceIds)
                }
                is TeamWrite.LinkDoctor -> doctors[w.doctorId] = doctors.getValue(w.doctorId).copy(userId = w.userId)
                is TeamWrite.UnlinkDoctor -> doctors.getValue(w.doctorId).let { d ->
                    doctors[w.doctorId] = d.copy(userId = null, active = if (w.deactivate) false else d.active)
                }
                is TeamWrite.UpdateMember -> {
                    val m = members[w.memberId] ?: error("update of a membership that doesn't exist (would be a create)")
                    members[w.memberId] = m.copy(role = w.role, active = w.active, doctorId = w.doctorId)
                }
            }
            checkRules()
        }

        /** isAdminMemberUpdate + isValidDoctor, after the batch. */
        fun checkRules() {
            members.values.forEach { m ->
                when (m.role) {
                    MemberRole.Doctor -> {
                        val d = doctors[m.doctorId] ?: error("doctor membership without a record")
                        check(d.hospitalId == m.hospitalId && d.userId == m.userId) { "doctor record not linked to ${m.userId}" }
                    }
                    else -> check(m.doctorId == null) { "${m.role} membership still carries a doctorId" }
                }
            }
            doctors.values.filter { it.userId != null }.forEach { d ->
                val m = members.values.firstOrNull { it.userId == d.userId && it.hospitalId == d.hospitalId }
                check(m?.doctorId == d.id) { "${d.id} linked to a login that doesn't work as it" }
            }
            // One membership per person per hospital (document id = {hospitalId}_{uid}).
            check(members.values.groupBy { it.hospitalId to it.userId }.all { it.value.size == 1 })
        }

        /** The session's memberships query (userId, active == true). */
        fun memberships(uid: String) = members.values.filter { it.userId == uid }.mapNotNull(TeamRules::membershipOf)
    }

    private lateinit var store: Store
    private var ids = 0

    private fun plan(member: Member, edit: MemberEdit) =
        TeamRules.planEdit(member, edit, store.doctors.values.toList(), store.invites.values.toList(), admin) { "doc-new-${++ids}" }

    private fun edit(memberId: String, edit: MemberEdit) = plan(store.members.getValue(memberId), edit).also(store::apply)
    private fun status(memberId: String, active: Boolean) = TeamRules.planStatus(store.members.getValue(memberId), active, admin).also(store::apply)
    private fun m(id: String) = store.members.getValue(id)

    /** Where this account lands at start-up with [saved] remembered. */
    private fun destination(uid: String, saved: String?) =
        WorkspaceRules.destination(WorkspaceRules.resolve(store.memberships(uid), saved), hasPatientHospital = true, hospitalCount = 1)

    @Before fun setUp() {
        store = Store()
        store.members["h1_alice"] = member("h1_alice", "alice", MemberRole.Staff)
        store.members["h1_bob"] = member("h1_bob", "bob", MemberRole.Doctor, doctorId = "doc-bob")
        store.members["h1_$admin"] = member("h1_$admin", admin, MemberRole.Admin)
        store.doctors["doc-bob"] = doctor("doc-bob", "Dr. Bob", userId = "bob")
        store.doctors["doc-free"] = doctor("doc-free", "Dr. Free")
        store.checkRules()
    }

    // 1
    @Test fun `staff active to inactive keeps the role`() {
        val p = status("h1_alice", false)
        assertEquals(listOf(TeamWrite.UpdateMember("h1_alice", MemberRole.Staff, false, null)), p.writes)
        assertEquals(MemberRole.Staff, m("h1_alice").role)
        assertFalse(m("h1_alice").active)
    }

    // 2
    @Test fun `staff inactive to active restores staff`() {
        status("h1_alice", false)
        val p = status("h1_alice", true)
        assertEquals(listOf(TeamWrite.UpdateMember("h1_alice", MemberRole.Staff, true, null)), p.writes)
        assertEquals(MemberRole.Staff, m("h1_alice").role)
        assertTrue(m("h1_alice").active)
        // Activating an active member writes nothing.
        assertFalse(TeamRules.planStatus(m("h1_alice"), true, admin).changed)
    }

    // 3
    @Test fun `staff to doctor links an existing record`() {
        val p = edit("h1_alice", MemberEdit(MemberRole.Doctor, true, DoctorChoice.Existing("doc-free")))
        assertEquals(
            listOf(TeamWrite.LinkDoctor("doc-free", "alice"), TeamWrite.UpdateMember("h1_alice", MemberRole.Doctor, true, "doc-free")),
            p.writes,
        )
        assertEquals(MemberRole.Doctor, m("h1_alice").role)
        assertEquals("doc-free", m("h1_alice").doctorId)
        assertEquals("alice", store.doctors.getValue("doc-free").userId)
        val d = destination("alice", "staff:h1")
        assertTrue(d is Destination.DoctorArea)
        assertEquals("doc-free", (d as Destination.DoctorArea).membership.doctorId)
    }

    // 4
    @Test fun `doctor to staff unlinks the record and restores staff`() {
        val p = edit("h1_bob", MemberEdit(MemberRole.Staff, true))
        assertEquals(
            listOf(TeamWrite.UnlinkDoctor("doc-bob", deactivate = false), TeamWrite.UpdateMember("h1_bob", MemberRole.Staff, true, null)),
            p.writes,
        )
        assertEquals(MemberRole.Staff, m("h1_bob").role)
        assertNull(m("h1_bob").doctorId)
        assertTrue(destination("bob", "doctor:h1") is Destination.StaffArea)
    }

    // 5
    @Test fun `role changes never create a second membership`() {
        val before = store.members.keys.toList()
        edit("h1_alice", MemberEdit(MemberRole.Doctor, true, DoctorChoice.Existing("doc-free")))
        edit("h1_alice", MemberEdit(MemberRole.Admin, true))
        edit("h1_alice", MemberEdit(MemberRole.Staff, false))
        edit("h1_alice", MemberEdit(MemberRole.Doctor, true, DoctorChoice.New("Dr. Alice", "GP", "H1")))
        assertEquals(before, store.members.keys.toList())
        assertEquals(1, store.members.values.count { it.userId == "alice" })
    }

    // 6
    @Test fun `existing members are edited, never invited again`() {
        val plans = listOf(
            edit("h1_alice", MemberEdit(MemberRole.Doctor, true, DoctorChoice.Existing("doc-free"))),
            edit("h1_bob", MemberEdit(MemberRole.Staff, false)),
            status("h1_alice", false),
        )
        // TeamWrite has no "create invitation" or "create membership" write at all;
        // with no pending invitations around, an edit doesn't touch invitations.
        plans.flatMap { it.writes }.forEach { w -> assertFalse("$w touches invitations", w is TeamWrite.RevokeInvite) }
        assertTrue(store.invites.isEmpty())
        // The invite form refuses an existing member, active or not.
        val alice = m("h1_alice").copy(email = "alice@h1.org")
        assertNotNull(TeamRules.inviteProblem(" Alice@H1.org ", listOf(alice)))
        assertNotNull(TeamRules.inviteProblem("alice@h1.org", listOf(alice.copy(active = false))))
        assertNull(TeamRules.inviteProblem("new.person@h1.org", listOf(alice)))
    }

    // 7
    @Test fun `inactive member cannot open the workspace`() {
        status("h1_alice", false)
        assertTrue(store.memberships("alice").isEmpty())
        // Only patient mode remains; they can still sign in.
        assertEquals(Destination.PatientArea, destination("alice", "staff:h1"))
        // With another hospital's workspace, h1 is never restored.
        store.members["h2_alice"] = member("h2_alice", "alice", MemberRole.Staff, hospitalId = "h2")
        assertNull(WorkspaceRules.resolve(store.memberships("alice"), "staff:h1"))
        assertEquals(Workspace.Member(TeamRules.membershipOf(m("h2_alice"))!!), WorkspaceRules.resolve(store.memberships("alice"), "staff:h2"))
        // Other hospitals' roles are untouched by the h1 change.
        assertTrue(m("h2_alice").active)
        // An inactive doctor gets no check-in phone alerts.
        status("h1_bob", false)
        assertFalse(NotificationRules.alertable(checkIn(h1), store.memberships("bob")))
    }

    // 8
    @Test fun `reactivated member regains the same access`() {
        status("h1_alice", false)
        status("h1_alice", true)
        val d = destination("alice", "staff:h1")
        assertTrue(d is Destination.StaffArea)
        assertEquals(MemberRole.Staff, (d as Destination.StaffArea).membership.role)
        status("h1_bob", false)
        status("h1_bob", true)
        assertTrue(destination("bob", "doctor:h1") is Destination.DoctorArea)
        assertTrue(NotificationRules.alertable(checkIn(h1), store.memberships("bob")))
    }

    // 9
    @Test fun `staff to doctor can create the doctor record`() {
        val p = edit("h1_alice", MemberEdit(MemberRole.Doctor, true, DoctorChoice.New(" Dr. Alice ", "Paediatrics", "H1", listOf("svc-1", "svc-1"))))
        val create = p.writes.filterIsInstance<TeamWrite.CreateDoctor>().single()
        assertEquals("Dr. Alice", create.name)
        assertEquals("alice", create.userId)
        assertEquals(listOf("svc-1"), create.serviceIds)
        val record = store.doctors.getValue(create.doctorId)
        assertEquals(h1, record.hospitalId)
        assertTrue(record.active)
        assertEquals("alice", record.userId)
        assertEquals(create.doctorId, m("h1_alice").doctorId)
        assertTrue(destination("alice", "staff:h1") is Destination.DoctorArea)
        // Name and specialty are required.
        assertThrows { plan(m("h1_bob"), MemberEdit(MemberRole.Doctor, true, DoctorChoice.New("", "GP", "H1"))) }
    }

    // 10
    @Test fun `doctor to staff removes doctor access`() {
        edit("h1_bob", MemberEdit(MemberRole.Staff, true, stopOldDoctorBookings = true))
        val record = store.doctors.getValue("doc-bob")
        assertNull(record.userId)
        assertFalse(record.active)
        assertTrue(store.memberships("bob").none { it.role == MemberRole.Doctor })
        // No doctor area, no doctor inbox, no check-in alerts.
        assertFalse(destination("bob", "doctor:h1") is Destination.DoctorArea)
        assertFalse(NotificationRules.alertable(checkIn(h1), store.memberships("bob")))
        assertTrue(NotificationRules.scoped(listOf(checkIn(h1)), InboxScope(Area.Staff, h1)).isEmpty())
        // Without "stop bookings" the record stays bookable, just unlinked.
        setUp()
        edit("h1_bob", MemberEdit(MemberRole.Admin, true))
        assertTrue(store.doctors.getValue("doc-bob").active)
        assertNull(store.doctors.getValue("doc-bob").userId)
    }

    @Test fun `moving a doctor to another record unlinks the old one`() {
        edit("h1_bob", MemberEdit(MemberRole.Doctor, true, DoctorChoice.Existing("doc-free")))
        assertNull(store.doctors.getValue("doc-bob").userId)
        assertTrue(store.doctors.getValue("doc-bob").active)
        assertEquals("bob", store.doctors.getValue("doc-free").userId)
    }

    @Test fun `linking revokes a pending invitation for that record`() {
        store.invites["h1_x@y.org"] = Invite("h1_x@y.org", h1, "x@y.org", MemberRole.Doctor, "doc-free", "Dr. Free", InviteStatus.Pending)
        val p = edit("h1_alice", MemberEdit(MemberRole.Doctor, true, DoctorChoice.Existing("doc-free")))
        assertEquals(TeamWrite.RevokeInvite("h1_x@y.org"), p.writes.first())
        assertEquals(InviteStatus.Revoked, store.invites.getValue("h1_x@y.org").status)
    }

    @Test fun `edits that would break access are refused`() {
        // Your own membership.
        assertThrows { TeamRules.planEdit(m("h1_$admin"), MemberEdit(MemberRole.Staff, true), emptyList(), emptyList(), admin) { "x" } }
        assertThrows { TeamRules.planStatus(m("h1_$admin"), false, admin) }
        // Doctor without a record, or with someone else's.
        assertThrows { plan(m("h1_alice"), MemberEdit(MemberRole.Doctor, true)) }
        assertThrows { plan(m("h1_alice"), MemberEdit(MemberRole.Doctor, true, DoctorChoice.Existing("doc-bob"))) }
        // Another hospital's record.
        store.doctors["doc-h2"] = doctor("doc-h2", "Dr. Elsewhere", hospitalId = "h2")
        assertThrows { plan(m("h1_alice"), MemberEdit(MemberRole.Doctor, true, DoctorChoice.Existing("doc-h2"))) }
        // Linkable records: unlinked ones plus the member's own.
        assertEquals(setOf("doc-bob", "doc-free"), TeamRules.linkableDoctors(m("h1_bob"), store.doctors.values.toList()).map { it.id }.toSet())
        assertEquals(setOf("doc-free"), TeamRules.linkableDoctors(m("h1_alice"), store.doctors.values.toList()).map { it.id }.toSet())
    }

    @Test fun `saving without changes writes nothing`() {
        assertFalse(plan(m("h1_alice"), MemberEdit(MemberRole.Staff, true)).changed)
        assertFalse(plan(m("h1_bob"), MemberEdit(MemberRole.Doctor, true, DoctorChoice.Existing("doc-bob"))).changed)
    }

    @Test fun `role and status change together`() {
        edit("h1_alice", MemberEdit(MemberRole.Admin, false))
        assertEquals(MemberRole.Admin, m("h1_alice").role)
        assertFalse(m("h1_alice").active)
        status("h1_alice", true)
        val d = destination("alice", "staff:h1")
        assertTrue(d is Destination.StaffArea && d.membership.role == MemberRole.Admin)
    }

    private fun assertThrows(block: () -> Unit) {
        try { block(); fail("expected AppException") } catch (_: AppException) {}
    }

    private fun checkIn(hospitalId: String) =
        AppNotification("e1_checkin", NotificationType.PatientCheckedIn, "t", "b", false, null, null, hospitalId = hospitalId)

    private companion object {
        fun member(id: String, uid: String, role: MemberRole, doctorId: String? = null, hospitalId: String = "h1") =
            Member(id, hospitalId, uid, role, doctorId, uid.replaceFirstChar { it.uppercase() }, "$uid@$hospitalId.org", active = true)

        fun doctor(id: String, name: String, userId: String? = null, hospitalId: String = "h1", specialty: String = "GP", services: List<String> = emptyList()) =
            Doctor(id, hospitalId, name, specialty, "H1", "DR", 0.0, 0, active = true, sortOrder = 0, userId = userId, serviceIds = services)
    }
}
