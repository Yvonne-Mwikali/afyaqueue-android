package com.afyaqueue.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.normalizeEmail
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AfyaSheet
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SearchBox
import com.afyaqueue.app.ui.components.SegmentedTabs
import com.afyaqueue.app.ui.components.SheetAction
import com.afyaqueue.app.ui.components.StatusPill
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing

private enum class TeamFilter(val label: String) { All("All"), Staff("Staff"), Doctor("Doctors"), Admin("Admins"), Inactive("Inactive") }

private fun roleTone(role: MemberRole) = when (role) {
    MemberRole.Staff -> Tone.Muted
    MemberRole.Doctor -> Tone.Accent
    MemberRole.Admin -> Tone.Success
}

/** A pending change waiting for confirmation. */
private data class Pending(val title: String, val message: String, val label: String, val destructive: Boolean, val apply: () -> Unit)

/**
 * Members and invitations. Admins invite by email (claimed when that person
 * signs in with the verified address), change roles and (de)activate,
 * never their own membership, so the hospital always keeps an admin.
 */
@Composable
fun TeamScreen(vm: AdminViewModel, onBack: () -> Unit) {
    val me = container().session.state.collectAsStateWithLifecycle().value.user?.id
    val members by vm.members.collectAsStateWithLifecycle()
    val invites by vm.invites.collectAsStateWithLifecycle()
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(TeamFilter.All) }
    var selected by remember { mutableStateOf<Member?>(null) }
    var inviting by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pending?>(null) }

    val needle = query.trim().lowercase()
    val rows = members.value.orEmpty().filter { m ->
        val byFilter = when (filter) {
            TeamFilter.Inactive -> !m.active
            TeamFilter.All -> m.active
            TeamFilter.Staff -> m.active && m.role == MemberRole.Staff
            TeamFilter.Doctor -> m.active && m.role == MemberRole.Doctor
            TeamFilter.Admin -> m.active && m.role == MemberRole.Admin
        }
        byFilter && (needle.isEmpty() || m.displayName.lowercase().contains(needle) || m.email.lowercase().contains(needle))
    }
    val invited = invites.value.orEmpty().filter { it.status == InviteStatus.Pending && (needle.isEmpty() || it.email.contains(needle)) }
    fun name(m: Member) = m.displayName.ifBlank { m.email }
    fun save(m: Member, role: MemberRole = m.role, active: Boolean = m.active) = vm.run { updateMember(m.id, role, active) }

    AfyaScreen(
        header = { ScreenHeader("Team", onBack) },
        footer = {
            PrimaryButton("Invite member", { inviting = true }, icon = Icons.Rounded.PersonAdd)
        },
    ) {
        SearchBox(query, { query = it }, "Search by name or email")
        ChoiceChips(TeamFilter.entries.map { it to it.label }, filter, { filter = it })
        if (invited.isNotEmpty() && filter != TeamFilter.Inactive) {
            Text("Invited", style = MaterialTheme.typography.labelLarge, color = Afya.colors.muted)
            invited.forEach { inv ->
                AfyaCard(onClick = {
                    pending = Pending("Cancel this invitation?", "${inv.email} won't be able to join with it.", "Cancel invitation", true) { vm.run { revokeInvite(inv.id) } }
                }, padding = Spacing.md) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Icon(Icons.Rounded.Email, null, tint = Afya.colors.brandVivid)
                        Column(Modifier.weight(1f)) {
                            Text(inv.email, style = MaterialTheme.typography.titleSmall)
                            Text(if (inv.role == MemberRole.Doctor) "Doctor · ${inv.doctorName}" else inv.role.label, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                        StatusPill("Pending", Tone.Warning)
                    }
                }
            }
        }
        when {
            members.failed -> Note("We couldn't load the team. Check your connection.", error = true)
            members.loading -> LoadingState("Loading team")
            rows.isEmpty() -> EmptyState(
                Icons.Rounded.PersonSearch,
                when { needle.isNotEmpty() -> "No one matches"; filter == TeamFilter.Inactive -> "No inactive members"; else -> "No members yet" },
                if (needle.isNotEmpty()) "Try another name or email." else "Invite staff and admins by email; they join when they sign in.",
                if (needle.isEmpty()) "Invite member" else null,
            ) { inviting = true }
            else -> rows.forEach { m ->
                val self = m.userId == me
                val doctor = doctors.value.orEmpty().firstOrNull { it.id == m.doctorId }
                AfyaCard(onClick = if (self) null else ({ selected = m }), padding = Spacing.md) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Column(Modifier.weight(1f)) {
                            Text("${m.displayName.ifBlank { "(no name)" }}${if (self) " · you" else ""}", style = MaterialTheme.typography.titleSmall, color = if (m.active) MaterialTheme.colorScheme.onSurface else Afya.colors.muted)
                            Text(doctor?.name ?: m.email, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                        if (m.active) StatusPill(m.role.label, roleTone(m.role)) else StatusPill("Inactive", Tone.Muted)
                    }
                }
            }
        }
        Note("Doctor logins are invited from each doctor's page. You can't change your own access, so the hospital always keeps an admin.")
    }

    selected?.let { m ->
        AfyaSheet(name(m), { selected = null }, description = "${m.role.label} · ${if (m.active) "Active" else "Inactive"}") {
            if (m.active && m.role != MemberRole.Doctor) {
                val next = if (m.role == MemberRole.Admin) MemberRole.Staff else MemberRole.Admin
                SheetAction(
                    if (m.role == MemberRole.Admin) "Make staff" else "Make admin",
                    {
                        selected = null
                        pending = Pending("Change ${name(m)} to ${next.label}?", "Takes effect immediately.", "Change role", next == MemberRole.Staff) { save(m, role = next) }
                    },
                    description = if (m.role == MemberRole.Admin) "Keeps queue access, removes admin settings" else "Can manage team, doctors, services and hospital",
                )
            }
            if (m.active) {
                SheetAction("Deactivate", {
                    selected = null
                    pending = Pending("Deactivate ${name(m)}?", "They lose access to this hospital until reactivated.", "Deactivate", true) { save(m, active = false) }
                }, description = "Removes their access to this hospital. History is kept.", destructive = true)
            } else {
                SheetAction("Reactivate", { selected = null; save(m, active = true) }, description = "Restores their previous role")
            }
        }
    }
    pending?.let { p -> ConfirmDialog(p.title, p.message, p.label, p.apply, { pending = null }, destructive = p.destructive) }
    if (inviting) InviteSheet(vm) { inviting = false }
    action.error?.let { MessageDialog("Couldn't update", it) { vm.clearAction() } }
}

/** Email + role (Staff/Admin). Doctors are invited from their doctor page. */
@Composable
private fun InviteSheet(vm: AdminViewModel, onClose: () -> Unit) {
    val invites by vm.invites.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(MemberRole.Staff) }
    var state by remember { mutableStateOf("idle") }
    var error by remember { mutableStateOf<String?>(null) }
    AfyaSheet(
        if (state == "done") "Invitation created" else "Invite member", onClose,
        description = if (state == "done") "Ask them to register (or sign in) to AfyaQueue with ${normalizeEmail(email)}. They'll be asked to verify the email, then join automatically."
        else "They join this hospital when they sign in with this email.",
    ) {
        if (state == "done") PrimaryButton("Done", onClose)
        else {
            FormField("Email", email, { email = it; error = null }, Icons.Rounded.Email, keyboardType = KeyboardType.Email, placeholder = "name@hospital.org", error = error)
            SegmentedTabs(listOf(MemberRole.Staff to "Staff", MemberRole.Admin to "Admin"), role, { role = it })
            PrimaryButton(if (state == "saving") "Inviting…" else "Send invitation", {
                if (state == "saving") return@PrimaryButton
                state = "saving"
                val existing = invites.value.orEmpty().firstOrNull { it.email == normalizeEmail(email) }
                vm.run(then = { state = "done" }) { invite(vm.hospitalId, email, role, null, existing) }
            }, loading = state == "saving")
            GhostButton("Cancel", onClose)
            val action by vm.action.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(action) {
                if (state == "saving" && !action.busy && action.error != null) {
                    error = action.error; state = "idle"; vm.clearAction()
                }
            }
        }
    }
}
