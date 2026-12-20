package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.normalizeEmail

/** Which doctor record a member works as after an edit to the Doctor role. */
sealed interface DoctorChoice {
    /** An existing record of this hospital (unlinked, or already this member's). */
    data class Existing(val doctorId: String) : DoctorChoice

    /** A new record created with the change (services and hours are set on its doctor page). */
    data class New(val name: String, val specialty: String, val facility: String, val serviceIds: List<String> = emptyList()) : DoctorChoice
}

/**
 * What the admin asked for in Team → Edit. One membership per person per
 * hospital (hospitalMembers/{hospitalId}_{uid}): role and status are
 * replaced in place, never added as a second membership or invitation.
 */
data class MemberEdit(
    val role: MemberRole,
    val active: Boolean,
    /** Required when [role] is Doctor. */
    val doctor: DoctorChoice? = null,
    /** Leaving Doctor: also hide the old doctor record from booking. */
    val stopOldDoctorBookings: Boolean = false,
)

/** One Firestore write of a member change, in the order it's applied. */
sealed interface TeamWrite {
    /** hospitalMembers/{memberId}: update only (the document already exists). */
    data class UpdateMember(val memberId: String, val role: MemberRole, val active: Boolean, val doctorId: String?) : TeamWrite

    /** doctors/{id}.userId = the member's account. */
    data class LinkDoctor(val doctorId: String, val userId: String) : TeamWrite

    /** doctors/{id}.userId = null; optionally inactive (hidden from booking). */
    data class UnlinkDoctor(val doctorId: String, val deactivate: Boolean) : TeamWrite

    /** A new doctors/{id} record already linked to the member's account. */
    data class CreateDoctor(
        val doctorId: String, val name: String, val specialty: String, val facility: String,
        val userId: String, val serviceIds: List<String>,
    ) : TeamWrite

    /** A pending invitation that would otherwise claim the same doctor record. Applied first. */
    data class RevokeInvite(val inviteId: String) : TeamWrite
}

data class MemberChangePlan(val member: Member, val role: MemberRole, val active: Boolean, val doctorId: String?, val writes: List<TeamWrite>) {
    val changed: Boolean get() = writes.isNotEmpty()
    val roleChanged: Boolean get() = role != member.role || doctorId != member.doctorId
    val statusChanged: Boolean get() = active != member.active
}

/** Team management (role/status edits, invitation guard, access). */
object TeamRules {
    /** Roles an admin can pick in Team → Edit, in display order. */
    val EDITABLE_ROLES = listOf(MemberRole.Staff, MemberRole.Doctor, MemberRole.Admin)

    /**
     * The writes that turn [member] into [edit]: one update of the existing
     * membership, plus the doctor record link/unlink/create the role needs.
     * Never creates a membership or an invitation. Throws [AppException]
     * when the edit isn't allowed.
     */
    fun planEdit(
        member: Member,
        edit: MemberEdit,
        doctors: List<Doctor>,
        invites: List<Invite>,
        actingUserId: String?,
        newDoctorId: (String) -> String,
    ): MemberChangePlan {
        if (member.userId == actingUserId) throw AppException("You can't change your own access, so the hospital always keeps an admin.")
        val writes = mutableListOf<TeamWrite>()
        val oldDoctorId = member.doctorId.takeIf { member.role == MemberRole.Doctor }
        var doctorId: String? = null

        if (edit.role == MemberRole.Doctor) {
            when (val choice = edit.doctor ?: throw AppException("Choose the doctor record this person will work as.")) {
                is DoctorChoice.Existing -> {
                    val doctor = doctors.firstOrNull { it.id == choice.doctorId && it.hospitalId == member.hospitalId }
                        ?: throw AppException("That doctor isn't part of this hospital.")
                    if (doctor.userId != null && doctor.userId != member.userId) throw AppException("${doctor.name} is already linked to another login.")
                    doctorId = doctor.id
                    if (doctor.userId != member.userId) {
                        invites.filter { it.doctorId == doctor.id && it.status == InviteStatus.Pending }
                            .forEach { writes += TeamWrite.RevokeInvite(it.id) }
                        writes += TeamWrite.LinkDoctor(doctor.id, member.userId)
                    }
                }
                is DoctorChoice.New -> {
                    val name = choice.name.trim()
                    val specialty = choice.specialty.trim()
                    if (name.isEmpty() || specialty.isEmpty()) throw AppException("Enter the doctor's name and specialty.")
                    doctorId = newDoctorId(name)
                    writes += TeamWrite.CreateDoctor(doctorId, name, specialty, choice.facility.trim(), member.userId, choice.serviceIds.distinct())
                }
            }
        }
        // Leaving Doctor, or moving to another record: the old record loses this login.
        if (oldDoctorId != null && oldDoctorId != doctorId) {
            writes += TeamWrite.UnlinkDoctor(oldDoctorId, edit.stopOldDoctorBookings && edit.role != MemberRole.Doctor)
        }
        val memberChanged = edit.role != member.role || edit.active != member.active || doctorId != member.doctorId
        if (memberChanged || writes.isNotEmpty()) writes += TeamWrite.UpdateMember(member.id, edit.role, edit.active, doctorId)
        return MemberChangePlan(member, edit.role, edit.active, doctorId, writes)
    }

    /** Activate / Deactivate: role (and doctor record) stay as they are. */
    fun planStatus(member: Member, active: Boolean, actingUserId: String?): MemberChangePlan {
        if (member.userId == actingUserId) throw AppException("You can't change your own access, so the hospital always keeps an admin.")
        val doctorId = member.doctorId.takeIf { member.role == MemberRole.Doctor }
        val writes = if (active == member.active) emptyList()
        else listOf(TeamWrite.UpdateMember(member.id, member.role, active, doctorId))
        return MemberChangePlan(member, member.role, active, doctorId, writes)
    }

    /** Doctor records a member can be linked to: unlinked ones, or the one they already use. */
    fun linkableDoctors(member: Member, doctors: List<Doctor>): List<Doctor> =
        doctors.filter { it.hospitalId == member.hospitalId && (it.userId == null || it.userId == member.userId) }

    /**
     * Invitations are only for bringing someone new into the hospital. An
     * existing member (active or not) is managed with Edit; null = fine.
     */
    fun inviteProblem(email: String, members: List<Member>): String? {
        val normalized = normalizeEmail(email)
        val member = members.firstOrNull { normalizeEmail(it.email) == normalized } ?: return null
        val who = member.displayName.ifBlank { member.email }
        return "$who is already on this team (${member.role.label}, ${if (member.active) "active" else "inactive"}). Use Edit on the Team screen to change their role or status."
    }

    /**
     * The workspaces a member record grants: an active membership only.
     * Mirrors the rules' hasMembership() and the session's active==true query.
     */
    fun membershipOf(member: Member): Membership? =
        if (member.active) Membership(member.hospitalId, member.userId, member.role, member.doctorId.takeIf { member.role == MemberRole.Doctor }) else null
}
