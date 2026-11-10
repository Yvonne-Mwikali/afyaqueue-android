package com.afyaqueue.app.ui.root

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.session.AppSession
import com.afyaqueue.app.session.SessionState
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.BrandWordmark
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.SearchBox
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.shared.RegisterHospitalScreen
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long "setting up" may show before offering a way out (registration writes the profile). */
private const val SETUP_GRACE_MS = 8000L

/**
 * Signed in but not yet placed, or a dead end with a way out. With no
 * hospitals at all, someone can register the first one here.
 */
@Composable
fun AccountGate(message: String?, onRetry: (() -> Unit)?, onSignOut: () -> Unit, canRegisterHospital: Boolean = false) {
    var registering by remember { mutableStateOf(false) }
    var waitedLong by remember { mutableStateOf(false) }
    LaunchedEffect(message) { if (message == null) { delay(SETUP_GRACE_MS); waitedLong = true } }
    if (registering) {
        RegisterHospitalScreen(onCancel = { registering = false })
        return
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(Spacing.gutter), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            BrandWordmark()
            if (message == null && !waitedLong) {
                LoadingState("Setting up your account")
            } else {
                Text(
                    message ?: "We couldn't find your account details yet. Try again in a moment.",
                    style = MaterialTheme.typography.bodyLarge, color = Afya.colors.muted, textAlign = TextAlign.Center,
                )
                if (onRetry != null) SecondaryButton("Try again", onRetry)
                GhostButton("Log out", onSignOut)
                if (canRegisterHospital) SecondaryButton("Register a hospital or clinic", { registering = true }, icon = Icons.Rounded.AddBusiness)
            }
        }
    }
}

/** One option in a picker: icon tile, title, subtitle, chevron, tick or spinner. */
@Composable
private fun OptionRow(icon: ImageVector, title: String, subtitle: String?, selected: Boolean = false, busy: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(if (selected) Afya.colors.brandSubtle.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface)
            .border(BorderStroke(1.dp, if (selected) Afya.colors.brandVivid.copy(alpha = 0.6f) else Afya.colors.border), shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconTile(icon, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
        }
        when {
            busy -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Afya.colors.brandVivid)
            selected -> Icon(Icons.Rounded.CheckCircle, "Selected", tint = Afya.colors.brandVivid)
            else -> Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Afya.colors.brandVivid)
        }
    }
}

/** "Register a Hospital / Clinic" entry point used by the pickers. */
@Composable
private fun RegisterHospitalLink(onClick: () -> Unit) {
    OptionRow(Icons.Rounded.AddBusiness, "Register a Hospital / Clinic", "Set up your facility and become its first admin", onClick = onClick)
}

private fun roleIcon(role: MemberRole) = when (role) {
    MemberRole.Staff -> Icons.Rounded.Badge
    MemberRole.Doctor -> Icons.Rounded.MedicalServices
    MemberRole.Admin -> Icons.Rounded.AdminPanelSettings
}

/** Patient + every active membership. Switching never changes roles. */
@Composable
fun WorkspacePicker(state: SessionState, session: AppSession) {
    var registering by remember { mutableStateOf(false) }
    if (registering) {
        RegisterHospitalScreen(onCancel = { registering = false })
        return
    }
    AfyaScreen {
        BrandWordmark()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(if (state.switching) "Switch workspace" else "Choose a workspace", style = MaterialTheme.typography.headlineSmall)
            Note("One account, several roles. You can switch any time from Profile or Settings.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OptionRow(
                Icons.Rounded.Favorite, "Patient",
                state.patientHospital?.let { "Book and track care · ${it.name}" } ?: "Book and track your own care",
            ) { session.choosePatientMode() }
            state.memberships.forEach { m ->
                OptionRow(
                    roleIcon(m.role), "${m.role.label} · ${state.hospitalName(m.hospitalId).ifBlank { m.hospitalId }}",
                    if (m.role == MemberRole.Admin) "Queues plus hospital admin" else null,
                ) { session.chooseWorkspace(m) }
            }
        }
        RegisterHospitalLink { registering = true }
        if (state.switching) GhostButton("Cancel", { session.cancelSwitch() })
        GhostButton("Log out", { session.signOut() })
    }
}

/** Searchable list of active hospitals with Recent first and the current one ticked. */
@Composable
fun HospitalList(state: SessionState, session: AppSession, onChosen: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val needle = query.trim().lowercase()
    val matches = { h: Hospital -> needle.isEmpty() || listOfNotNull(h.name, h.shortName, h.location).any { it.lowercase().contains(needle) } }
    val recent = state.recentHospitalIds.mapNotNull { id -> state.hospitals.firstOrNull { it.id == id } }.filter(matches)
    val others = state.hospitals.filter { h -> matches(h) && recent.none { it.id == h.id } }
    val row: @Composable (Hospital) -> Unit = { h ->
        OptionRow(
            Icons.Rounded.LocalHospital, h.name, h.location ?: h.shortName,
            selected = state.patientHospital?.id == h.id, busy = busy == h.id,
        ) {
            if (busy == null) {
                busy = h.id
                scope.launch {
                    try {
                        session.choosePatientHospital(h); onChosen()
                    } catch (e: Exception) {
                        error = (e as? AppException)?.message ?: "We couldn't open this hospital. Try again."
                    } finally {
                        busy = null
                    }
                }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (state.hospitals.size > 1) SearchBox(query, { query = it }, "Search hospitals")
        if (recent.isNotEmpty()) {
            Text("Recent", style = MaterialTheme.typography.labelLarge, color = Afya.colors.muted)
            recent.forEach { row(it) }
        }
        if (others.isNotEmpty()) {
            if (recent.isNotEmpty()) Text("All hospitals", style = MaterialTheme.typography.labelLarge, color = Afya.colors.muted)
            others.forEach { row(it) }
        }
        if (recent.isEmpty() && others.isEmpty()) Note("No hospitals match “${query.trim()}”.")
        error?.let { Note(it, error = true) }
    }
}

/** First-time hospital choice in Patient mode (several hospitals, none chosen yet). */
@Composable
fun HospitalPickerGate(state: SessionState, session: AppSession) {
    var registering by remember { mutableStateOf(false) }
    if (registering) {
        RegisterHospitalScreen(onCancel = { registering = false })
        return
    }
    AfyaScreen {
        BrandWordmark()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("Choose your hospital", style = MaterialTheme.typography.headlineSmall)
            Note("Services, doctors, booking and queues follow this hospital. Your appointments everywhere stay in My Appointments.")
        }
        HospitalList(state, session)
        RegisterHospitalLink { registering = true }
        if (state.memberships.isNotEmpty()) GhostButton("Switch workspace", { session.switchWorkspace() })
        GhostButton("Log out", { session.signOut() })
    }
}

/**
 * Pending invitations, offered before anything else ("Not now" skips).
 * Claiming needs a verified email (rules): send the link, then "I've verified".
 */
@Composable
fun InviteGate(state: SessionState, session: AppSession) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var dialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    val verified = state.user?.emailVerified == true
    fun run(key: String, failTitle: String, work: suspend () -> Unit) {
        if (busy != null) return
        busy = key
        scope.launch {
            try { work() } catch (e: Exception) {
                dialog = failTitle to ((e as? AppException)?.message ?: "Something went wrong. Please try again.")
            } finally { busy = null }
        }
    }
    AfyaScreen {
        BrandWordmark()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("You've been invited", style = MaterialTheme.typography.headlineSmall)
            Note("Accept to join your hospital's AfyaQueue workspace as ${state.user?.email}.")
        }
        if (!verified) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Afya.colors.brandSubtle.copy(alpha = 0.4f)).padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Icon(Icons.Rounded.MarkEmailRead, null, tint = Afya.colors.brandVivid)
                    Text("Verify your email first", style = MaterialTheme.typography.titleSmall)
                }
                Note("We'll email a link to ${state.user?.email}. Tap it, then come back and tap “I've verified”.")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SecondaryButton(if (busy == "send") "Sending…" else "Send verification email", {
                        run("send", "Couldn't send the link") {
                            session.sendEmailVerification()
                            dialog = "Link sent" to "Check ${state.user?.email ?: "your inbox"} (and spam)."
                        }
                    }, Modifier.weight(1f), enabled = busy == null)
                    SecondaryButton(if (busy == "verify") "Checking…" else "I've verified", {
                        run("verify", "Couldn't check") { session.refreshUser() }
                    }, Modifier.weight(1f), enabled = busy == null)
                }
            }
        }
        state.openInvites.forEach { invite ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(BorderStroke(1.dp, Afya.colors.border), RoundedCornerShape(20.dp))
                    .padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    IconTile(if (invite.role == MemberRole.Doctor) Icons.Rounded.MedicalServices else Icons.Rounded.MarkEmailUnread, size = 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text(state.hospitalName(invite.hospitalId).ifBlank { "A hospital" }, style = MaterialTheme.typography.titleSmall)
                        Note(invite.role.label + if (invite.role == MemberRole.Doctor && invite.doctorName.isNotBlank()) " · ${invite.doctorName}" else "")
                    }
                }
                PrimaryButton(
                    if (busy == invite.id) "Joining…" else "Accept invitation",
                    { run(invite.id, "Couldn't accept the invitation") { session.acceptInvite(invite) } },
                    enabled = verified, loading = busy == invite.id,
                )
                if (!verified) Note("Verify your email first")
            }
        }
        GhostButton("Not now", { session.dismissInvites() })
        GhostButton("Log out", { session.signOut() })
    }
    dialog?.let { (t, m) -> MessageDialog(t, m) { dialog = null } }
}
