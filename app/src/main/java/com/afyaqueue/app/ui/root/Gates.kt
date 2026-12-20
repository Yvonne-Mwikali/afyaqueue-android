package com.afyaqueue.app.ui.root

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.session.AppSession
import com.afyaqueue.app.session.SessionState
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.BrandWordmark
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.SearchBox
import com.afyaqueue.app.ui.components.TertiaryButton
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.shared.RegisterHospitalScreen
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Sizes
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
    Column(
        Modifier
            .fillMaxSize()
            .background(Afya.colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = Spacing.gutter, vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandWordmark()
        if (message == null && !waitedLong) {
            LoadingState("Setting up your account")
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                Text(
                    message ?: "We couldn't find your account details yet. Try again in a moment.",
                    style = AfyaType.body, color = Afya.colors.muted, textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (onRetry != null) GateSecondaryButton("Try again", onRetry)
                    GateGhostButton("Log out", onSignOut)
                }
                if (canRegisterHospital) GateSecondaryButton("Register a hospital or clinic", { registering = true })
            }
        }
    }
}

/** HeroUI secondary button, sized to its label: warm neutral fill, accent-tinted label. */
@Composable
private fun GateSecondaryButton(label: String, onClick: () -> Unit, small: Boolean = false, enabled: Boolean = true) {
    val c = Afya.colors
    Box(
        Modifier
            .height(if (small) Sizes.buttonSmall else Sizes.button)
            .pressable(AfyaShape.buttonPill, enabled = enabled, onClick = onClick)
            .background(c.defaultFill)
            .padding(horizontal = if (small) 14.dp else Spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = (if (small) AfyaType.supporting else AfyaType.button).copy(fontWeight = FontWeight.Medium),
            color = if (enabled) c.accentSoftForeground else c.muted, maxLines = 1,
        )
    }
}

/** HeroUI ghost button sized to its label (orange by default, or [color]). */
@Composable
private fun GateGhostButton(label: String, onClick: () -> Unit, color: Color = Afya.colors.brandText, small: Boolean = false) {
    Box(
        Modifier
            .height(if (small) Sizes.buttonSmall else Sizes.button)
            .pressable(AfyaShape.buttonPill, pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = if (small) Spacing.md else Spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = (if (small) AfyaType.supporting else AfyaType.button).copy(fontWeight = FontWeight.Medium), color = color, maxLines = 1)
    }
}

/** Centred row of ghost actions under a picker ("Cancel" / "Switch workspace" orange, "Log out" muted). */
@Composable
private fun GateFooter(primaryLabel: String?, onPrimary: () -> Unit, onSignOut: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally)) {
        if (primaryLabel != null) GateGhostButton(primaryLabel, onPrimary)
        GateGhostButton("Log out", onSignOut, color = Afya.colors.muted)
    }
}

/**
 * Full-screen frame for the pickers shown before entering a workspace
 * (reference PickerFrame): scrolling, wordmark, 24 title and muted line, 24dp rhythm.
 */
@Composable
private fun PickerFrame(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Afya.colors.background)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.gutter, vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        BrandWordmark()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(title, style = AfyaType.pageTitle, color = Afya.colors.foreground, modifier = Modifier.semantics { heading() })
            Text(subtitle, style = AfyaType.supporting, color = Afya.colors.muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg), content = content)
    }
}

/** One option in a picker: peach tile, title, subtitle, then "Opening…", a tick or a chevron. */
@Composable
private fun OptionRow(icon: ImageVector, title: String, subtitle: String?, selected: Boolean = false, busy: Boolean = false, onClick: () -> Unit) {
    val c = Afya.colors
    val shape = AfyaShape.tile
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressable(shape, role = Role.RadioButton, onClick = onClick)
            .background(if (selected) c.brandSubtle.copy(alpha = 0.4f) else c.surface)
            .border(1.dp, if (selected) c.brandVivid.copy(alpha = 0.6f) else c.border, shape)
            .padding(horizontal = 14.dp, vertical = Spacing.md)
            .semantics(mergeDescendants = true) { this.selected = selected },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(Sizes.tileSmall).background(c.brandSubtle, AfyaShape.tileSmall), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(title, style = AfyaType.bodyStrong, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = AfyaType.supporting, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            busy -> Text("Opening…", style = AfyaType.caption, color = c.muted)
            selected -> Icon(Mdi.CheckCircle, "Selected", tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
            else -> Icon(Mdi.ChevronRight, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
        }
    }
}

/** "Run a hospital or clinic?": opens hospital registration (never required). */
@Composable
private fun RegisterHospitalLink(onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Afya.colors.surfaceSecondary, AfyaShape.tile)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text("Run a hospital or clinic?", style = AfyaType.supporting, color = Afya.colors.muted, textAlign = TextAlign.Center)
        GateGhostButton("Register a hospital or clinic", onClick, small = true)
    }
}

private fun roleIcon(role: MemberRole) = when (role) {
    MemberRole.Staff -> Mdi.ClipboardAccountOutline
    MemberRole.Doctor -> Mdi.Doctor
    MemberRole.Admin -> Mdi.ShieldAccountOutline
}

/** Patient + every active membership. Switching never changes roles. */
@Composable
fun WorkspacePicker(state: SessionState, session: AppSession) {
    var registering by remember { mutableStateOf(false) }
    if (registering) {
        RegisterHospitalScreen(onCancel = { registering = false })
        return
    }
    PickerFrame(
        if (state.switching) "Switch workspace" else "Choose a workspace",
        "One account, several roles. You can switch any time from Profile or Settings.",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OptionRow(
                Mdi.AccountHeartOutline, "Patient",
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
        GateFooter(if (state.switching) "Cancel" else null, { session.cancelSwitch() }, { session.signOut() })
    }
}

/** Searchable list of active hospitals with Recent first and the current one ticked. */
@Composable
fun HospitalList(state: SessionState, session: AppSession, onChosen: () -> Unit = {}) {
    val c = Afya.colors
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
            Mdi.HospitalBuilding, h.name, h.location ?: h.shortName,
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
    val label: @Composable (String) -> Unit = { text ->
        Text(text, style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold), color = c.muted, modifier = Modifier.padding(horizontal = Spacing.xs))
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        if (state.hospitals.size > 1) SearchBox(query, { query = it }, "Search hospitals")
        if (recent.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                label("Recent")
                recent.forEach { row(it) }
            }
        }
        if (others.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (recent.isNotEmpty()) label("All hospitals")
                others.forEach { row(it) }
            }
        }
        if (recent.isEmpty() && others.isEmpty()) {
            Text(
                "No hospitals match “${query.trim()}”.", style = AfyaType.supporting, color = c.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xl),
            )
        }
        error?.let { Text(it, style = AfyaType.supporting, color = c.danger) }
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
    PickerFrame(
        "Choose your hospital",
        "Services, doctors, booking and queues follow this hospital. Your appointments everywhere stay in My Appointments.",
    ) {
        HospitalList(state, session)
        RegisterHospitalLink { registering = true }
        GateFooter(if (state.memberships.isNotEmpty()) "Switch workspace" else null, { session.switchWorkspace() }, { session.signOut() })
    }
}

/**
 * Pending invitations, offered before anything else ("Not now" skips).
 * Claiming needs a verified email (rules): send the link, then "I've verified".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InviteGate(state: SessionState, session: AppSession) {
    val c = Afya.colors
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
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.gutter, vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        BrandWordmark()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("You've been invited", style = AfyaType.pageTitle, color = c.foreground, modifier = Modifier.semantics { heading() })
            Text("Accept to join your hospital's AfyaQueue workspace as ${state.user?.email}.", style = AfyaType.supporting, color = c.muted)
        }
        if (!verified) {
            HeroCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Icon(Mdi.EmailCheckOutline, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.lg))
                    Text("Verify your email first", style = AfyaType.itemTitle, color = c.foreground)
                }
                Text(
                    "We'll email a link to ${state.user?.email}. Tap it, then come back and tap “I've verified”.",
                    style = AfyaType.supporting, color = c.muted,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    GateSecondaryButton(if (busy == "send") "Sending…" else "Send verification email", {
                        run("send", "Couldn't send the link") {
                            session.sendEmailVerification()
                            dialog = "Link sent" to "Check ${state.user?.email ?: "your inbox"} (and spam)."
                        }
                    }, small = true, enabled = busy == null)
                    TertiaryButton(if (busy == "verify") "Checking…" else "I've verified", {
                        run("verify", "Couldn't check") { session.refreshUser() }
                    }, enabled = busy == null)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            state.openInvites.forEach { invite ->
                AfyaCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Box(Modifier.size(44.dp).background(c.brandSubtle, AfyaShape.tile), contentAlignment = Alignment.Center) {
                            Icon(
                                if (invite.role == MemberRole.Doctor) Mdi.Doctor else Mdi.HospitalBuilding, null,
                                tint = c.brandVivid, modifier = Modifier.size(IconSize.lg),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(state.hospitalName(invite.hospitalId).ifBlank { "A hospital" }, style = AfyaType.itemTitle, color = c.foreground)
                            Text(
                                invite.role.label + if (invite.role == MemberRole.Doctor && invite.doctorName.isNotBlank()) " · ${invite.doctorName}" else "",
                                style = AfyaType.supporting, color = c.muted,
                            )
                        }
                    }
                    PrimaryButton(
                        if (busy == invite.id) "Joining…" else "Accept invitation",
                        { run(invite.id, "Couldn't accept the invitation") { session.acceptInvite(invite) } },
                        modifier = if (verified) Modifier else Modifier.semantics { contentDescription = "Accept invitation. Verify your email first" },
                        enabled = verified, loading = busy == invite.id,
                    )
                }
            }
        }
        GateFooter("Not now", { session.dismissInvites() }, { session.signOut() })
    }
    dialog?.let { (t, m) -> MessageDialog(t, m) { dialog = null } }
}
