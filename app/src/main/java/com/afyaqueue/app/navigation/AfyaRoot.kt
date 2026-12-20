package com.afyaqueue.app.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.AfyaLog
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.ui.theme.Motion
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
    // Which top-level surface is up. Areas carry the membership they were
    // opened with, so an area fading out keeps rendering as itself.
    val screen: RootScreen? = when {
        state.restoring -> null // the system splash stays up (MainActivity)
        state.user == null -> RootScreen.Auth
        state.ready && state.openInvites.isNotEmpty() -> RootScreen.Invites
        else -> when (val d = state.destination) {
            Destination.Loading, is Destination.Gate -> RootScreen.Gate
            Destination.ChooseWorkspace -> RootScreen.Workspaces
            Destination.ChooseHospital -> RootScreen.Hospitals
            Destination.PatientArea -> RootScreen.Patient
            is Destination.StaffArea -> RootScreen.Staff(d.membership)
            is Destination.DoctorArea -> RootScreen.Doctor(d.membership)
        }
    }
    LaunchedEffect(screen?.key) { AfyaLog.d("root", "destination=${screen?.key ?: "splash"}") }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Signing in/out and switching workspace fade through: the old area
        // fades out, then the new one fades in. Alpha only, fixed tweens: no
        // full-screen scale while the new area composes its first frame. The
        // old area (its whole nav graph and ViewModels) is disposed after.
        AnimatedContent(
            targetState = screen,
            contentKey = { it?.key },
            transitionSpec = {
                fadeIn(tween(Motion.BASE, delayMillis = Motion.FAST / 2, easing = Motion.standard)) togetherWith
                    fadeOut(tween(Motion.FAST, easing = Motion.exit))
            },
            label = "root",
        ) { target ->
            when (target) {
                null -> Unit
                RootScreen.Auth -> AuthNav()
                RootScreen.Invites -> InviteGate(state, session)
                RootScreen.Gate -> when (val d = state.destination) {
                    // No hospitals yet (a fresh system): someone can register the first.
                    is Destination.Gate -> AccountGate(
                        d.message, if (d.canRetry) ({ session.retry() }) else null, { session.signOut() },
                        canRegisterHospital = state.ready && state.hospitals.isEmpty(),
                    )
                    else -> AccountGate(null, { session.retry() }, { session.signOut() })
                }
                RootScreen.Workspaces -> WorkspacePicker(state, session)
                RootScreen.Hospitals -> HospitalPickerGate(state, session)
                // Hospital switches update screens in place (each reads the current hospital).
                RootScreen.Patient -> PatientNav()
                is RootScreen.Staff -> StaffNav(target.membership, isAdmin = target.membership.role == MemberRole.Admin)
                is RootScreen.Doctor -> DoctorNav(target.membership)
            }
        }
    }
}

/** Top-level surfaces; [key] decides when a switch animates and rebuilds the area. */
private sealed class RootScreen(val key: String) {
    data object Auth : RootScreen("auth")
    data object Invites : RootScreen("invites")
    data object Gate : RootScreen("gate")
    data object Workspaces : RootScreen("workspaces")
    data object Hospitals : RootScreen("hospitals")
    data object Patient : RootScreen("patient")
    data class Staff(val membership: Membership) : RootScreen("staff:${membership.key}")
    data class Doctor(val membership: Membership) : RootScreen("doctor:${membership.key}")
}
