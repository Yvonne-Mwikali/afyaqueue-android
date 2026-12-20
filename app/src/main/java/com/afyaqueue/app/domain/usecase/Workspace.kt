package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership

/** Which context the account uses right now. Never a permission. */
sealed interface Workspace {
    data object Patient : Workspace
    data class Member(val membership: Membership) : Workspace
}

/** Where a signed-in user goes (reference: features/hospitals/routing.ts). */
sealed interface Destination {
    data object Loading : Destination
    data class Gate(val message: String, val canRetry: Boolean) : Destination
    data object ChooseWorkspace : Destination
    data object ChooseHospital : Destination
    data object PatientArea : Destination
    data class StaffArea(val membership: Membership) : Destination
    data class DoctorArea(val membership: Membership) : Destination
}

object WorkspaceRules {
    const val PATIENT_KEY = "patient"

    /**
     * Saved choice if still valid; patient when there's nothing else; null = ask.
     * [memberships] are active ones only, so a deactivated workspace is never
     * restored. When an admin changed the role at the saved hospital (e.g.
     * Staff → Doctor), the same hospital's membership opens with its new role.
     */
    fun resolve(memberships: List<Membership>, saved: String?): Workspace? {
        if (memberships.isEmpty() || saved == PATIENT_KEY) return Workspace.Patient
        val exact = memberships.firstOrNull { it.key == saved }
        val sameHospital = saved?.substringAfter(':', "")?.takeIf { it.isNotEmpty() }
            ?.let { h -> memberships.singleOrNull { it.hospitalId == h } }
        return (exact ?: sameHospital)?.let { Workspace.Member(it) }
    }

    fun destination(
        workspace: Workspace?,
        hasPatientHospital: Boolean,
        hospitalCount: Int,
    ): Destination = when (workspace) {
        null -> Destination.ChooseWorkspace
        is Workspace.Member -> if (workspace.membership.role == MemberRole.Doctor) {
            Destination.DoctorArea(workspace.membership)
        } else {
            Destination.StaffArea(workspace.membership)
        }
        Workspace.Patient -> when {
            hasPatientHospital -> Destination.PatientArea
            hospitalCount > 0 -> Destination.ChooseHospital
            else -> Destination.Gate("No hospitals are available right now.", canRetry = true)
        }
    }
}
