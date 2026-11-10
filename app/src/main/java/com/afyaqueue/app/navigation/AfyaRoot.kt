package com.afyaqueue.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.usecase.Destination
import com.afyaqueue.app.ui.auth.AuthNav
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.root.AccountGate
import com.afyaqueue.app.ui.root.HospitalPickerGate
import com.afyaqueue.app.ui.root.InviteGate
import com.afyaqueue.app.ui.root.WorkspacePicker

/**
 * Exactly one area exists at a time: signed out only auth; signed in,
 * the workspace's area (patients can't reach staff screens and vice versa).
 * Switching rebuilds the area, so nothing from the previous one stays.
 */
@Composable
fun AfyaRoot() {
    val c = container()
    if (!c.firebaseConfigured) {
        AccountGate(
            "Firebase isn't configured for this build. Add app/google-services.json (see README) and rebuild.",
            onRetry = null, onSignOut = {},
        )
        return
    }
    val session = c.session
    val state by session.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            state.restoring -> Unit // the system splash stays up (MainActivity)
            state.user == null -> AuthNav()
            state.ready && state.openInvites.isNotEmpty() -> InviteGate(state, session)
            else -> when (val d = state.destination) {
                Destination.Loading -> AccountGate(null, { session.retry() }, { session.signOut() })
                // No hospitals yet (a fresh system): someone can register the first.
                is Destination.Gate -> AccountGate(
                    d.message, if (d.canRetry) ({ session.retry() }) else null, { session.signOut() },
                    canRegisterHospital = state.ready && state.hospitals.isEmpty(),
                )
                Destination.ChooseWorkspace -> WorkspacePicker(state, session)
                Destination.ChooseHospital -> HospitalPickerGate(state, session)
                // Hospital switches update screens in place (each reads the current hospital).
                Destination.PatientArea -> key("patient") { PatientNav() }
                is Destination.StaffArea -> key("staff:${d.membership.key}") {
                    StaffNav(d.membership, isAdmin = d.membership.role == MemberRole.Admin)
                }
                is Destination.DoctorArea -> key("doctor:${d.membership.key}") { DoctorNav(d.membership) }
            }
        }
    }
}
