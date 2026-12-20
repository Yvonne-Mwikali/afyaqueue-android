package com.afyaqueue.app.ui.admin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.usecase.AdminRules
import com.afyaqueue.app.domain.usecase.SetupStep
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.Eyebrow
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.components.pressableIf
import com.afyaqueue.app.ui.components.surfaceShadow
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing

private fun plural(n: Int, one: String, many: String = "${one}s") = "$n ${if (n == 1) one else many}"

private val STEP_ROUTES = mapOf(
    SetupStep.Created to AdminRoutes.HOSPITAL, SetupStep.Service to AdminRoutes.SERVICES,
    SetupStep.Doctor to AdminRoutes.DOCTORS, SetupStep.Hours to AdminRoutes.DOCTORS,
    SetupStep.Team to AdminRoutes.TEAM, SetupStep.Open to AdminRoutes.HOSPITAL,
)

/**
 * Hospital Admin home: setup guidance while a new hospital isn't open to
 * patients, today at a glance, then the management areas.
 */
@Composable
fun AdminHomeScreen(vm: AdminViewModel, onBack: () -> Unit, open: (String) -> Unit) {
    val hospital by vm.hospital.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val invites by vm.invites.collectAsStateWithLifecycle()
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val services by vm.services.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    val scheduled by vm.scheduledDoctors.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    var confirmOpen by remember { mutableStateOf(false) }

    val team = members.value.orEmpty().filter { it.active }
    val pending = invites.value.orEmpty().count { it.status == InviteStatus.Pending }
    val activeDoctors = doctors.value.orEmpty().filter { it.active }
    val withoutServices = activeDoctors.count { d -> links.value.orEmpty().none { it.doctorId == d.id && it.active } }
    val setupReady = listOf(hospital, members, invites, doctors, services, links, scheduled).none { it.loading }
    val h = hospital.value
    val c = Afya.colors

    AfyaScreen(header = { ScreenHeader("Hospital Admin", onBack) }) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Eyebrow("Hospital Admin")
            Text(h?.name ?: " ", style = AfyaType.pageTitle, color = c.foreground)
        }
        if (setupReady && h != null && !h.active) {
            val setup = AdminRules.setupProgress(
                open = h.active, services = services.value.orEmpty(), doctors = doctors.value.orEmpty(),
                links = links.value.orEmpty(), scheduledDoctorIds = scheduled.value.orEmpty(),
                members = members.value.orEmpty(), invites = invites.value.orEmpty(),
            )
            SetupChecklist(
                done = setup.done, doneCount = setup.doneCount, bookable = setup.bookable, opening = action.busy,
                onOpenStep = { open(STEP_ROUTES.getValue(it)) }, onOpenToPatients = { confirmOpen = true },
            )
        }
        TodayStrip(today.value)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
            AdminCard(Mdi.AccountGroupOutline, "Team", "${plural(team.size, "member")}${if (pending > 0) " · $pending invited" else ""}", "Invite people and manage access and roles") { open(AdminRoutes.TEAM) }
            AdminCard(Mdi.Doctor, "Doctors", plural(activeDoctors.size, "active doctor"), "Add doctors, services, accounts and time off") { open(AdminRoutes.DOCTORS) }
            AdminCard(Mdi.MedicalBag, "Services", plural(services.value.orEmpty().count { it.active }, "active service"), "Create services, durations and who provides them") { open(AdminRoutes.SERVICES) }
            AdminCard(
                Mdi.CalendarClockOutline, "Schedules",
                if (withoutServices > 0) "${plural(withoutServices, "doctor")} without services" else "Weekly hours per doctor",
                "Set weekly hours from each doctor's page",
            ) { open(AdminRoutes.DOCTORS) }
            AdminCard(Mdi.HospitalBuilding, "Hospital", h?.location, "Name, location and time zone") { open(AdminRoutes.HOSPITAL) }
            AdminCard(Mdi.History, "Audit", null, "Who called, held, started and completed visits") { open(AdminRoutes.AUDIT) }
        }
    }
    if (confirmOpen) {
        ConfirmDialog(
            "Open to patients?",
            "Patients will be able to find this hospital and book its services. Closing it again is done by AfyaQueue support.",
            "Open", { vm.run { openToPatients(vm.hospitalId) } }, { confirmOpen = false },
            destructive = false, dismissLabel = "Not yet",
        )
    }
    action.error?.let { MessageDialog("Couldn't open", it) { vm.clearAction() } }
}

/** "Set up AfyaQueue" (reference SetupChecklist): hero gradient card with the open steps. */
@Composable
private fun SetupChecklist(
    done: Map<SetupStep, Boolean>,
    doneCount: Int,
    bookable: Boolean,
    opening: Boolean,
    onOpenStep: (SetupStep) -> Unit,
    onOpenToPatients: () -> Unit,
) {
    val c = Afya.colors
    HeroCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text("Set up AfyaQueue", style = AfyaType.sectionTitle, color = c.foreground, modifier = Modifier.semantics { heading() })
            Text("$doneCount of ${done.size} done · patients can't see this hospital yet", style = AfyaType.supporting, color = c.muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            done.filterKeys { it != SetupStep.Open }.forEach { (step, isDone) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.button)
                        .pressableIf(if (isDone) null else ({ onOpenStep(step) }), AfyaShape.tile)
                        .padding(vertical = 6.dp)
                        .semantics(mergeDescendants = true) { contentDescription = if (isDone) "${step.title}, done" else "${step.title}. ${step.hint}" },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Icon(
                        if (isDone) Mdi.CheckCircle else Mdi.CircleOutline, null,
                        tint = if (isDone) c.success else c.muted, modifier = Modifier.size(IconSize.md),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(step.title, style = AfyaType.bodyStrong, color = if (isDone) c.muted else c.foreground)
                        if (!isDone) Text(step.hint, style = AfyaType.caption, color = c.muted)
                    }
                    if (!isDone) Icon(Mdi.ChevronRight, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AdminButton(
                if (opening) "Opening…" else "Open to patients", onOpenToPatients,
                Modifier.fillMaxWidth(), primary = true, enabled = bookable && !opening,
            )
            Text(
                if (bookable) "Patients will be able to find and book this hospital." else "Available once a service has a doctor with weekly hours.",
                style = AfyaType.caption, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Today at a glance: three metrics on the hero gradient (px-2 py-3). */
@Composable
private fun TodayStrip(t: TodayCounts?) {
    val c = Afya.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(c.heroFrom, c.heroTo)), AfyaShape.card)
            .padding(horizontal = Spacing.sm, vertical = Spacing.md),
    ) {
        listOf("Appointments" to t?.appointments, "Waiting" to t?.waiting, "In service" to t?.inService).forEach { (label, value) ->
            Column(
                Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) { contentDescription = "${value ?: 0} $label today" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(value?.toString() ?: "–", style = AfyaType.metric, color = c.foreground)
                Text(label, style = AfyaType.caption, color = c.muted)
            }
        }
    }
}

/* ---------- Admin visual language (reference components/admin/admin-ui.tsx) ---------- */

/** Peach icon tile: md 44dp / 12 corners / 24 glyph, sm 36dp / 9 corners / 20 glyph. */
@Composable
internal fun AdminTile(icon: ImageVector, small: Boolean = false) {
    val c = Afya.colors
    Box(
        Modifier
            .size(if (small) 36.dp else 44.dp)
            .background(c.brandSubtle, if (small) AfyaShape.tileSmall else AfyaShape.tile),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = c.brandVivid, modifier = Modifier.size(if (small) IconSize.md else IconSize.lg))
    }
}

/** Admin status pill: tinted capsule with 12 semibold text (success, warning, muted, accent). */
@Composable
internal fun AdminPill(label: String, tone: Tone) {
    val c = Afya.colors
    val (bg, fg) = when (tone) {
        Tone.Success -> c.success.copy(alpha = 0.12f) to c.success
        Tone.Warning -> c.warning.copy(alpha = 0.15f) to c.foreground
        Tone.Accent -> c.brandSubtle to c.onBrandSubtle
        Tone.Danger -> c.danger.copy(alpha = 0.12f) to c.danger
        Tone.Muted, Tone.Neutral -> c.defaultFill to c.muted
    }
    Box(Modifier.background(bg, AfyaShape.pill).padding(horizontal = 10.dp, vertical = Spacing.xxs)) {
        Text(label, style = AfyaType.caption.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
    }
}

/** Admin home card: tile, title, orange count line, muted description, orange chevron. */
@Composable
private fun AdminCard(icon: ImageVector, title: String, count: String?, description: String, onClick: () -> Unit) {
    val c = Afya.colors
    val shape = AfyaShape.card
    Row(
        Modifier
            .fillMaxWidth()
            .surfaceShadow(shape)
            .pressable(shape, onClick = onClick)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            // One minimum height for the stack, so cards without a count line don't look squat.
            .heightIn(min = 96.dp)
            .padding(horizontal = Spacing.lg, vertical = 14.dp)
            .semantics(mergeDescendants = true) { contentDescription = listOfNotNull(title, count, description).joinToString(". ") },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AdminTile(icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(title, style = AfyaType.itemTitle, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!count.isNullOrBlank()) {
                Text(count, style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold), color = c.brandText)
            }
            Text(description, style = AfyaType.caption, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Mdi.ChevronRight, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
    }
}

/** Compact list row (member, doctor, service, audit): bordered 2xl surface, no shadow; faded when [muted]. */
@Composable
internal fun AdminRow(
    title: String,
    subtitle: String? = null,
    detail: String? = null,
    pill: Pair<String, Tone>? = null,
    icon: ImageVector? = null,
    muted: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val c = Afya.colors
    val shape = AfyaShape.tile
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (muted) 0.6f else 1f)
            .pressableIf(onClick, shape)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .padding(horizontal = 14.dp, vertical = Spacing.md)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (icon != null) AdminTile(icon, small = true)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(title, style = AfyaType.bodyStrong, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = AfyaType.supporting, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!detail.isNullOrBlank()) Text(detail, style = AfyaType.caption, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (pill != null) AdminPill(pill.first, pill.second)
        if (onClick != null) Icon(Mdi.ChevronRight, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
    }
}

/** Titled card section (`rounded-3xl border bg-surface p-4`, no shadow); [actionLabel] sits top-right. */
@Composable
internal fun AdminSection(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Afya.colors
    val shape = AfyaShape.card
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.surface, shape)
            .border(1.dp, c.border, shape)
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AfyaType.itemTitle, color = c.foreground, modifier = Modifier.weight(1f).semantics { heading() })
            if (actionLabel != null && onAction != null) AdminGhostButton(actionLabel, onAction)
        }
        content()
    }
}

/** HeroUI ghost sm button: no fill, orange (or danger) label. */
@Composable
internal fun AdminGhostButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false, small: Boolean = true) {
    val c = Afya.colors
    Box(
        modifier
            .height(if (small) Sizes.buttonSmall else Sizes.button)
            .pressable(AfyaShape.buttonPill, pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = Spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = (if (small) AfyaType.supporting else AfyaType.button).copy(fontWeight = FontWeight.Medium),
            color = if (danger) c.danger else c.brandText,
            maxLines = 1,
        )
    }
}

/**
 * HeroUI solid button: `primary` is the flat accent fill with a white label,
 * otherwise `secondary` (warm neutral fill, accent-tinted label). Used for
 * toggles (services, templates, visit types) where the chosen one is primary.
 */
@Composable
internal fun AdminButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean,
    small: Boolean = false,
    enabled: Boolean = true,
    selectable: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    val c = Afya.colors
    val bg by animateColorAsState(if (primary) c.accent else c.defaultFill, tween(Motion.FAST), label = "admin-button-bg")
    val fg by animateColorAsState(if (primary) c.onAccent else c.accentSoftForeground, tween(Motion.FAST), label = "admin-button-fg")
    Box(
        modifier
            .height(if (small) Sizes.buttonSmall else Sizes.button)
            .alpha(if (enabled) 1f else 0.5f)
            .pressable(AfyaShape.buttonPill, enabled = enabled, role = if (selectable) Role.Checkbox else Role.Button, pressedScale = 0.97f, onClick = onClick)
            .background(bg)
            .padding(horizontal = if (content != null) Spacing.xs else if (small) 14.dp else Spacing.lg)
            .semantics { if (selectable) selected = primary },
        contentAlignment = Alignment.Center,
    ) {
        if (content != null) content()
        else Text(
            label,
            style = (if (small) AfyaType.supporting else AfyaType.button).copy(fontWeight = FontWeight.Medium),
            color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Bold title + caption with a switch (Active rows). [boxed] puts it on the cream inset. */
@Composable
internal fun AdminSwitchRow(title: String, caption: String, checked: Boolean, onChange: (Boolean) -> Unit, boxed: Boolean = false, supportingCaption: Boolean = false) {
    val c = Afya.colors
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (boxed) Modifier.background(c.surfaceSecondary, AfyaShape.tile).padding(horizontal = Spacing.md, vertical = 10.dp) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AfyaType.bodyStrong, color = c.foreground)
            Text(caption, style = if (supportingCaption) AfyaType.supporting else AfyaType.caption, color = c.muted)
        }
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.accent, checkedThumbColor = c.onAccent, checkedBorderColor = c.accent,
                uncheckedTrackColor = c.defaultFill, uncheckedThumbColor = c.surface, uncheckedBorderColor = c.defaultFill,
            ),
        )
    }
}
