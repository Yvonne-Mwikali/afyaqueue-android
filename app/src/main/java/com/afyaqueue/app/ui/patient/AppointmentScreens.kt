package com.afyaqueue.app.ui.patient

import com.afyaqueue.app.ui.common.areaViewModel
import com.afyaqueue.app.ui.components.InlineEmpty
import com.afyaqueue.app.ui.components.EmptyState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.PatientQueueEntry
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.serviceIdOfQueue
import com.afyaqueue.app.domain.usecase.BookingRules
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.PatientViews
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.navigation.finishFlow
import com.afyaqueue.app.navigation.toTab
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.Intents
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.appViewModel
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.BreathingHalo
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.components.SegmentedTabs
import com.afyaqueue.app.ui.components.StatusPill
import com.afyaqueue.app.ui.components.TertiaryButton
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.components.reducedMotion
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing
import java.time.Instant
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* ---------- Shared presentation helpers (reference utils/date-format.ts) ---------- */

/** "In 25 min", "In 3 hours", "Tomorrow", "In 4 days" (reference formatTimeUntil). */
private fun timeUntil(at: Instant, now: Instant = Instant.now()): String {
    val minutes = Math.round((at.toEpochMilli() - now.toEpochMilli()) / 60_000.0)
    if (minutes < 60) return if (minutes <= 0) "Now" else "In $minutes min"
    val days = ChronoUnit.DAYS.between(now.atZone(Dates.zone).toLocalDate(), at.atZone(Dates.zone).toLocalDate())
    if (days == 0L) {
        val hours = Math.round(minutes / 60.0)
        return "In $hours ${if (hours == 1L) "hour" else "hours"}"
    }
    if (days == 1L) return "Tomorrow"
    if (days < 14) return "In $days days"
    return "In ${Math.round(days / 7.0)} weeks"
}

/** "Today", "Tomorrow", else the short weekday (reference formatRelativeDay). */
private fun relativeDay(at: Instant, now: Instant = Instant.now()): String {
    val day = at.atZone(Dates.zone).toLocalDate()
    return when (ChronoUnit.DAYS.between(now.atZone(Dates.zone).toLocalDate(), day)) {
        0L -> "Today"
        1L -> "Tomorrow"
        else -> day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    }
}

/** Appointment status in the shared treatment; Booked shows time until it instead (reference StatusLabel). */
@Composable
private fun StatusLabel(a: Appointment) {
    StatusPill(if (a.status == AppointmentStatus.Booked) timeUntil(a.scheduledAt) else a.status.label, a.status.tone())
}

/* ---------- My Appointments ---------- */

/** My Appointments' segments; saved by name, so a restored value is always one of these. */
enum class AppointmentTab { Upcoming, Active, History }

/** My Appointments: every hospital; each uses its own hospital's catalog. */
@Composable
fun AppointmentsScreen(nav: NavHostController, chrome: AreaChrome) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val vm = areaViewModel(PATIENT_DATA) { PatientViewModel(it) }
    val appointments by vm.appointments.collectAsStateWithLifecycle()
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(AppointmentTab.Upcoming) }
    var hospitalFilter by rememberSaveable { mutableStateOf("all") }
    // Every hospital the patient has booked at, not just the active one.
    val all = (appointments as? Load.Ready)?.value.orEmpty()
    val hospitalIds = all.map { it.hospitalId }.distinct()
    LaunchedEffect(hospitalIds.toSet()) { vm.ensureCatalogs(hospitalIds) }
    val list = if (hospitalFilter == "all") all else all.filter { it.hospitalId == hospitalFilter }
    val groups = PatientViews.group(list)
    val card: @Composable (Appointment, Boolean) -> Unit = { item, showDate ->
        val catalog = (catalogs[item.hospitalId] as? Load.Ready)?.value
        AppointmentCard(item, catalog, showDate, state.hospitalName(item.hospitalId).ifBlank { "Hospital" }) {
            nav.navigate(PatientRoutes.appointment(item.id))
        }
    }
    fun counted(label: String, count: Int) = if (count > 0) "$label · $count" else label

    AfyaScreen {
        AppTopBar("My Appointments", chrome.initials, chrome.onBell, chrome.onProfile, large = true)
        when (appointments) {
            Load.Loading -> LoadingState("Loading your appointments")
            is Load.Failed -> Text(
                "We couldn't load your appointments. Check your connection.",
                style = AfyaType.body, color = Afya.colors.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xxl),
            )
            is Load.Ready -> {
                if (hospitalIds.size > 1) {
                    ChoiceChips(
                        listOf("all" to "All hospitals") + hospitalIds.map { it to state.hospitalName(it).ifBlank { "Hospital" } },
                        hospitalFilter, { hospitalFilter = it },
                    )
                }
                SegmentedTabs(
                    listOf(
                        AppointmentTab.Upcoming to counted("Upcoming", groups.today.size + groups.upcoming.size),
                        AppointmentTab.Active to counted("Active", groups.active.size),
                        AppointmentTab.History to "History",
                    ),
                    tab, { tab = it },
                )
                when (tab) {
                    AppointmentTab.Upcoming -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                        if (groups.today.isNotEmpty()) {
                            AppointmentSection("Today's Visit", aside = Dates.longDate(groups.today.first().scheduledAt)) {
                                groups.today.forEach { card(it, false) }
                            }
                        }
                        AppointmentSection("Upcoming") {
                            if (groups.upcoming.isEmpty()) {
                                SectionEmpty("No other upcoming appointments.")
                                TextLink("Book a service", { nav.navigate(PatientRoutes.SERVICES) }, Modifier)
                            }
                            groups.upcoming.forEach { card(it, true) }
                        }
                    }
                    AppointmentTab.Active -> AppointmentSection("In progress today") {
                        if (groups.active.isEmpty()) SectionEmpty("Nothing in progress. Check in when you arrive.")
                        groups.active.forEach { card(it, false) }
                    }
                    AppointmentTab.History -> AppointmentSection("Past appointments") {
                        if (groups.history.isEmpty()) SectionEmpty("No past appointments yet.")
                        groups.history.forEach { card(it, true) }
                    }
                }
            }
        }
    }
}

/** Section title (20 bold) with an optional muted aside, then the cards 8dp apart. */
@Composable
private fun AppointmentSection(title: String, aside: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                title, style = AfyaType.sectionTitle, color = Afya.colors.foreground,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (aside != null) Text(aside, style = AfyaType.supporting, color = Afya.colors.muted, maxLines = 1)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }
    }
}

@Composable
private fun SectionEmpty(text: String) {
    InlineEmpty(Mdi.CalendarBlankOutline, text)
}

/** Compact appointment row (reference AppointmentCard): service tile, service, doctor · hospital, when, status. */
@Composable
private fun AppointmentCard(a: Appointment, catalog: Catalog?, showDate: Boolean, hospitalName: String, onClick: () -> Unit) {
    val c = Afya.colors
    val service = catalog?.service(a.serviceId)
    val doctorName = catalog?.doctor(a.doctorId)?.name ?: "Any available doctor"
    val time = Dates.time(a.scheduledAt)
    val whenText = if (showDate) "${Dates.shortDate(a.scheduledAt)} · $time" else time
    val shape = AfyaShape.card
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(shape, onClick = onClick)
            .alpha(if (a.status == AppointmentStatus.Cancelled) 0.7f else 1f)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .padding(horizontal = Spacing.md, vertical = Spacing.md)
            .semantics(mergeDescendants = true) {
                contentDescription = "${service?.name ?: "Appointment"} with $doctorName at $hospitalName, $whenText. ${a.status.label}."
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconTile(serviceIcon(service?.icon ?: ""), size = Sizes.tileSmall, pink = service?.tint == "pink")
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            // One line each, so every appointment card in a list has the same height.
            Text(service?.name ?: "Appointment", style = AfyaType.cardPrimary, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$doctorName · $hospitalName", style = AfyaType.supporting, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Icon(Mdi.ClockOutline, null, tint = c.muted, modifier = Modifier.size(14.dp))
                    Text(whenText, style = AfyaType.caption, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                StatusLabel(a)
            }
        }
        Icon(Mdi.ChevronRight, null, tint = c.muted, modifier = Modifier.size(IconSize.md))
    }
}

/* ---------- Appointment detail ---------- */

/** Appointment detail. Patients may reschedule or cancel only while booked. */
@Composable
fun AppointmentDetailScreen(nav: NavHostController, appointmentId: String) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val vm = appViewModel { PatientViewModel(it) }
    val appointments by vm.appointments.collectAsStateWithLifecycle()
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var confirmCancel by remember { mutableStateOf(false) }
    var cancelled by rememberSaveable { mutableStateOf(false) }
    val a = (appointments as? Load.Ready)?.value?.firstOrNull { it.id == appointmentId }
    LaunchedEffect(a?.hospitalId) { a?.let { vm.ensureCatalogs(listOf(it.hospitalId)) } }
    val catalogLoad = a?.let { catalogs[it.hospitalId] }
    val catalog = (catalogLoad as? Load.Ready)?.value
    val service = catalog?.service(a?.serviceId)
    val doctor = catalog?.doctor(a?.doctorId)
    val hospitalName = a?.let { state.hospitalName(it.hospitalId) }?.ifBlank { null } ?: "Your hospital"
    val back = { nav.popBackStack(); Unit }

    Box(Modifier.fillMaxSize()) {
        AfyaScreen(header = { ScreenHeader("Appointment", back) }) {
            when {
                appointments is Load.Loading || (a != null && service == null && catalogLoad !is Load.Failed && catalogLoad !is Load.Ready) ->
                    LoadingState("Loading appointment")
                appointments is Load.Failed -> Text(
                    "We couldn't load this appointment. Check your connection.",
                    style = AfyaType.body, color = Afya.colors.muted,
                )
                a == null -> Text("This appointment could not be found.", style = AfyaType.body, color = Afya.colors.muted)
                cancelled -> Box(Modifier.padding(top = Spacing.xl)) {
                    SuccessState("Appointment cancelled", "Your time has been released. You can book again anytime.")
                }
                else -> {
                    val end = a.scheduledAt.plusSeconds((a.durationMinutes ?: service?.durationMinutes ?: 0) * 60L)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        IconTile(serviceIcon(service?.icon ?: ""), size = Sizes.tile, pink = service?.tint == "pink")
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                            Text(service?.name ?: "Appointment", style = AfyaType.sectionTitle, color = Afya.colors.foreground)
                            Text(
                                doctor?.let { "${it.name} · ${it.specialty}" } ?: "Any available doctor",
                                style = AfyaType.supporting, color = Afya.colors.muted,
                            )
                            StatusLabel(a)
                        }
                    }
                    BookingSummary(
                        listOf(
                            Mdi.CalendarClockOutline to "${Dates.longDate(a.scheduledAt)} · ${Dates.time(a.scheduledAt)} – ${Dates.time(end)}",
                            Mdi.MapMarkerOutline to "${a.visitType.label} visit · ${doctor?.facility?.ifBlank { null } ?: hospitalName}",
                        )
                    )
                    if (BookingRules.canCheckIn(a)) {
                        PrimaryButton("Check In", { nav.navigate(PatientRoutes.checkIn(a.id)) }, icon = Mdi.MapMarkerCheckOutline)
                    }
                    if (BookingRules.canModify(a)) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            // Moves this appointment; never books a second one.
                            SecondaryButton("Reschedule", { nav.navigate(PatientRoutes.reschedule(a.id)) })
                            GhostButton("Cancel appointment", { confirmCancel = true }, danger = true, enabled = busy == null)
                        }
                        if (!BookingRules.canCheckIn(a)) {
                            Text(
                                "Check-in opens on the day of your appointment. You join the queue only when you check in.",
                                style = AfyaType.supporting, color = Afya.colors.muted,
                            )
                        }
                    } else {
                        Text(
                            when (a.status) {
                                AppointmentStatus.Delayed -> "The clinic is running late. This won't count as you arriving late; please stay nearby."
                                AppointmentStatus.Cancelled -> "This appointment was cancelled."
                                AppointmentStatus.Completed -> "This visit is complete."
                                AppointmentStatus.NoShow -> "This appointment was missed."
                                else -> "Changes are handled by hospital staff once you've checked in."
                            },
                            style = AfyaType.supporting, color = Afya.colors.muted,
                        )
                        if (a.status == AppointmentStatus.CheckedIn || a.status == AppointmentStatus.Waiting) {
                            SecondaryButton("View live queue", { nav.toTab(Routes.P_QUEUE) }, icon = Mdi.FormatListNumbered)
                        }
                    }
                }
            }
        }
        if (busy == "cancel") BlockingLoading("Cancelling your appointment", icon = Mdi.CalendarRemoveOutline)
    }

    if (confirmCancel && a != null) {
        ConfirmDialog(
            title = "Cancel this appointment?",
            message = service?.let { "${it.name}, ${Dates.longDate(a.scheduledAt)}" }
                ?: "Your time will be released for other patients. This can't be undone.",
            confirmLabel = "Cancel appointment",
            onConfirm = { vm.cancel(a.id) { cancelled = true } },
            onDismiss = { confirmCancel = false },
            dismissLabel = "Keep it",
        )
    }
    error?.let { MessageDialog("Couldn't cancel", it) { vm.clearError() } }
}

/** "When and where" rows in a cream box (reference BookingSummaryCard). */
@Composable
private fun BookingSummary(rows: List<Pair<ImageVector, String>>) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Afya.colors.surfaceSecondary, AfyaShape.tile)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Appointment summary. ${rows.joinToString(". ") { it.second }}"
            },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        rows.forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.sm))
                Text(text, style = AfyaType.supporting, color = Afya.colors.foreground, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Full-screen loading that blocks input while work completes (reference LoadingState fullScreen). */
@Composable
private fun BlockingLoading(title: String, icon: ImageVector, message: String? = null) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Afya.colors.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
            .padding(horizontal = Spacing.xxl),
        contentAlignment = Alignment.Center,
    ) { LoadingState(title, message = message, icon = icon) }
}

/* ---------- Check in ---------- */

/** Check-in: the only way into the queue (rule 9). */
@Composable
fun CheckInScreen(nav: NavHostController, appointmentId: String) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val vm = appViewModel { PatientViewModel(it) }
    val appointments by vm.appointments.collectAsStateWithLifecycle()
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val checkedIn by vm.checkedIn.collectAsStateWithLifecycle()
    val a = (appointments as? Load.Ready)?.value?.firstOrNull { it.id == appointmentId }
    LaunchedEffect(a?.hospitalId) { a?.let { vm.ensureCatalogs(listOf(it.hospitalId)) } }
    val catalogLoad = a?.let { catalogs[it.hospitalId] }
    val catalog = (catalogLoad as? Load.Ready)?.value
    val service = catalog?.service(a?.serviceId)
    val doctor = catalog?.doctor(a?.doctorId)
    val hospitalName = a?.let { state.hospitalName(it.hospitalId) }?.ifBlank { null } ?: "Your hospital"
    val entry = checkedIn
    val header: @Composable () -> Unit = { ScreenHeader("Check In", { nav.popBackStack() }) }

    if (entry != null) {
        // Checked in: terminal, the check-in flow is removed on the way to the queue.
        AfyaScreen(header = header, footer = { PrimaryButton("View Live Queue", { nav.finishFlow(Routes.P_QUEUE) }) }) {
            Box(Modifier.padding(top = Spacing.lg)) {
                SuccessState("You're checked in", "You're now in the queue.") {
                    Column(
                        Modifier.padding(top = Spacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                    ) {
                        QueueWaitingState(entry.queueNumber, "${entry.peopleAhead} ahead · ~${entry.estimatedWaitMinutes} min")
                        Text(
                            if (entry.scheduledPriority) "You arrived on time, so you keep your scheduled place."
                            else "You checked in after your time, so you've joined at the next available place.",
                            style = AfyaType.supporting, color = Afya.colors.muted, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        return
    }

    val checkable = a != null && BookingRules.canCheckIn(a)
    Box(Modifier.fillMaxSize()) {
        AfyaScreen(
            header = header,
            footer = if (checkable && service != null) {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        PrimaryButton("Check In Now", { vm.checkIn(a!!.id) }, icon = Mdi.MapMarkerCheckOutline, enabled = busy == null)
                        // Moves this appointment; never books a second one.
                        GhostButton("Reschedule Appointment", { nav.navigate(PatientRoutes.reschedule(a!!.id)) })
                    }
                }
            } else null,
        ) {
            when {
                appointments is Load.Loading || (a != null && service == null && catalogLoad !is Load.Failed && catalogLoad !is Load.Ready) ->
                    LoadingState("Loading appointment")
                a == null || service == null || !BookingRules.canCheckIn(a) -> {
                    Text("This appointment can't be checked in right now.", style = AfyaType.body, color = Afya.colors.muted)
                    if (a != null) {
                        Text(
                            if (a.status == AppointmentStatus.Booked) "Check-in opens on the day of your appointment."
                            else "This appointment is already ${a.status.label.lowercase()}.",
                            style = AfyaType.supporting, color = Afya.colors.muted,
                        )
                    }
                }
                else -> {
                    val end = a.scheduledAt.plusSeconds((a.durationMinutes ?: service.durationMinutes) * 60L)
                    val onTime = !Instant.now().isAfter(a.scheduledAt)
                    // 1–2. What and where.
                    HeroCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            IconTile(serviceIcon(service.icon), size = Sizes.tileSmall, pink = service.tint == "pink")
                            Column(Modifier.weight(1f)) {
                                Text(service.name, style = AfyaType.sectionTitle, color = Afya.colors.foreground)
                                Text(
                                    doctor?.let { "${it.name} · ${it.specialty}" } ?: "Any available doctor",
                                    style = AfyaType.supporting, color = Afya.colors.muted,
                                )
                            }
                        }
                        BookingSummary(
                            listOf(
                                Mdi.CalendarClockOutline to "${relativeDay(a.scheduledAt)}, ${Dates.shortDate(a.scheduledAt)} · ${Dates.time(a.scheduledAt)} – ${Dates.time(end)}",
                                Mdi.MapMarkerOutline to (doctor?.facility?.ifBlank { null }?.let { "$hospitalName · $it" }
                                    ?: "$hospitalName · the desk will confirm your room"),
                            )
                        )
                    }
                    // 3. What happens after.
                    InfoRow(
                        Mdi.AccountGroupOutline,
                        "Checking in activates your place in the queue.",
                        "You'll see your number and live updates right away.",
                    )
                    InfoRow(
                        Mdi.ClockCheckOutline,
                        if (onTime) "You're on time" else "Your appointment time has passed",
                        if (onTime) "Check in before your appointment time to keep your place."
                        else "You'll take the next available place in the queue.",
                    )
                }
            }
        }
        if (busy == "checkin") {
            BlockingLoading(
                "Checking you in", icon = Mdi.MapMarkerCheckOutline,
                message = "Confirming your arrival and preparing your queue position.",
            )
        }
    }
    error?.let { MessageDialog("Couldn't check in", it) { vm.clearError() } }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, text: String) {
    Row(
        Modifier
            .padding(horizontal = Spacing.xs)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(Sizes.tileSmall).background(Afya.colors.brandSubtle, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.md))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = AfyaType.bodyStrong, color = Afya.colors.foreground)
            Text(text, style = AfyaType.supporting, color = Afya.colors.muted)
        }
    }
}

/* ---------- Success and waiting states (reference feedback/success-state, queue-waiting-state) ---------- */

private const val MARK = 72f

/**
 * Completion mark (~750ms): the orange circle settles in with one small
 * overshoot, the check draws on, then a single soft ring pulses out. Final
 * state immediately when motion is reduced.
 */
@Composable
private fun SuccessMark() {
    val c = Afya.colors
    val reduce = reducedMotion()
    val circle = remember { Animatable(if (reduce) 1f else 0.6f) }
    val check = remember { Animatable(if (reduce) 1f else 0f) }
    val pulse = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) return@LaunchedEffect
        val third = Motion.SUCCESS / 3
        launch { circle.animateTo(1f, Motion.settle()) }
        launch { delay(third.toLong()); check.animateTo(1f, tween(third, easing = Motion.standard)) }
        launch { delay(third.toLong()); pulse.animateTo(1f, tween(third * 2, easing = Motion.standard)) }
    }
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(96.dp).background(c.brandSubtle, CircleShape))
        Box(
            Modifier
                .size(MARK.dp)
                .graphicsLayer {
                    alpha = 0.5f * (1f - pulse.value)
                    val s = 1f + 0.45f * pulse.value
                    scaleX = s; scaleY = s
                }
                .border(2.dp, c.brandVivid.copy(alpha = 0.5f), CircleShape),
        )
        val onAccent = c.onAccent
        Canvas(
            Modifier
                .size(MARK.dp)
                .graphicsLayer {
                    scaleX = circle.value; scaleY = circle.value
                    alpha = (circle.value * 1.6f - 0.6f).coerceIn(0f, 1f)
                }
                .background(Brush.linearGradient(listOf(c.ctaFrom, c.ctaTo)), CircleShape),
        ) {
            val k = size.width / MARK
            val path = Path().apply {
                moveTo(22f * k, 37f * k); lineTo(32f * k, 47f * k); lineTo(51f * k, 27f * k)
            }
            val measure = PathMeasure().apply { setPath(path, false) }
            val drawn = Path()
            measure.getSegment(0f, measure.length * check.value, drawn, true)
            drawPath(drawn, onAccent, style = Stroke(width = 5f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Success/completion: animated mark, title and short text, then the follow-up content. */
@Composable
private fun SuccessState(title: String, message: String? = null, content: (@Composable () -> Unit)? = null) {
    val text = remember { MutableTransitionState(false).apply { targetState = true } }
    val rest = remember { MutableTransitionState(false).apply { targetState = true } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SuccessMark()
        AnimatedVisibility(text, enter = fadeIn(tween(Motion.BASE, delayMillis = Motion.SUCCESS / 2))) {
            Column(
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    title, style = AfyaType.cardTitle, color = Afya.colors.foreground, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                if (message != null) Text(message, style = AfyaType.body, color = Afya.colors.muted, textAlign = TextAlign.Center)
            }
        }
        if (content != null) {
            AnimatedVisibility(rest, enter = fadeIn(tween(Motion.BASE, delayMillis = Motion.SUCCESS))) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
            }
        }
    }
}

/** The patient's live queue number with a calm breathing halo: the position is active and updating. */
@Composable
private fun QueueWaitingState(queueNumber: Int, status: String) {
    val c = Afya.colors
    Column(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Your queue number is $queueNumber. $status"
            liveRegion = LiveRegionMode.Polite
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Box(Modifier.size(144.dp), contentAlignment = Alignment.Center) {
            BreathingHalo(144.dp)
            Box(Modifier.size(112.dp).background(c.surface, CircleShape), contentAlignment = Alignment.Center) {
                Text("#$queueNumber", style = AfyaType.metric, color = c.brandText)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(Spacing.sm).background(c.success, CircleShape))
            Text(status, style = AfyaType.supporting, color = c.muted)
        }
    }
}

/* ---------- Live Queue ---------- */

/**
 * Live Queue: the patient's active entries, with progress from each queue.
 * Queues are hospital-specific: this shows the current hospital's queue
 * only, names the hospital, and points to queues elsewhere instead of
 * mixing them in.
 */
@Composable
fun LiveQueueScreen(nav: NavHostController, chrome: AreaChrome) {
    val session = container().session
    val state by session.state.collectAsStateWithLifecycle()
    val vm = areaViewModel(PATIENT_DATA) { PatientViewModel(it) }
    val queue by vm.queue.collectAsStateWithLifecycle()
    val appointments by vm.appointments.collectAsStateWithLifecycle()
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hospital = state.patientHospital
    val allActive = PatientViews.activeEntries((queue as? Load.Ready)?.value.orEmpty())
    val here = allActive.filter { it.hospitalId == hospital?.id }
    val elsewhere = allActive.firstOrNull { it.hospitalId != hospital?.id }
    val otherHospital = state.hospitals.firstOrNull { it.id == elsewhere?.hospitalId }
    LaunchedEffect(hospital?.id) { hospital?.let { vm.ensureCatalogs(listOf(it.id)) } }
    val catalog = (hospital?.let { catalogs[it.id] } as? Load.Ready)?.value
    val list = (appointments as? Load.Ready)?.value.orEmpty()
    // The patient may pick which of today's queues to look at; defaults to the most relevant.
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val entry = here.firstOrNull { it.id == selectedId } ?: PatientViews.mostRelevant(here)
    val serviceOfEntry = { e: PatientQueueEntry ->
        catalog?.service(list.firstOrNull { it.id == e.appointmentId }?.serviceId ?: serviceIdOfQueue(e.queueId))
    }

    AfyaScreen {
        AppTopBar("Live Queue", chrome.initials, chrome.onBell, chrome.onProfile, subtitle = hospital?.name, large = true)
        if (otherHospital != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Afya.colors.brandSubtle.copy(alpha = 0.5f), AfyaShape.tile)
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Text(
                    "You're also in a queue at ${otherHospital.name}.",
                    style = AfyaType.supporting, color = Afya.colors.foreground, modifier = Modifier.weight(1f),
                )
                SmallSecondaryButton("Switch") { scope.launch { runCatching { session.choosePatientHospital(otherHospital) } } }
            }
        }
        when {
            queue is Load.Loading || appointments is Load.Loading -> LoadingState("Loading your queue")
            queue is Load.Failed -> Note((queue as Load.Failed).message, error = true)
            entry == null -> EmptyState(
                Mdi.AccountGroupOutline, "You're not in a queue yet",
                "Check in when you arrive at the hospital to join the queue.", "View appointments",
            ) { nav.toTab(Routes.P_APPOINTMENTS) }
            else -> {
                val appointment = list.firstOrNull { it.id == entry.appointmentId }
                val service = serviceOfEntry(entry)
                val doctor = catalog?.doctor(appointment?.doctorId)
                // Keyed by entry: switching queues fades the new one in; live updates don't.
                AnimatedContent(
                    entry,
                    contentKey = { it.id },
                    transitionSpec = { fadeIn(tween(Motion.BASE, easing = Motion.standard)) togetherWith ExitTransition.None },
                    label = "live-queue",
                ) { shown ->
                    LiveQueueCard(shown, serviceOfEntry(shown)?.name ?: "Your")
                }
                if (here.size > 1) {
                    // All of today's queues in time order, named by their service.
                    val options = here.sortedBy { e -> list.firstOrNull { it.id == e.appointmentId }?.scheduledAt }
                    QueueSwitcher(options.map { it to (serviceOfEntry(it)?.name ?: "Your") }, entry.id) { selectedId = it }
                }
                // Compact service context, secondary to the queue number.
                if (service != null) {
                    Row(
                        Modifier.padding(horizontal = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        IconTile(serviceIcon(service.icon), size = Sizes.tileSmall, pink = service.tint == "pink")
                        Column(Modifier.weight(1f)) {
                            Text(service.name, style = AfyaType.bodyStrong, color = Afya.colors.foreground)
                            Text(
                                doctor?.let { "${it.name} · ${it.facility}" } ?: "Any available doctor",
                                style = AfyaType.supporting, color = Afya.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (appointment != null) {
                        TertiaryButton("View Appointment", { nav.navigate(PatientRoutes.appointment(appointment.id)) }, Modifier.weight(1f))
                    }
                    val place = doctor?.facility?.ifBlank { null } ?: hospital?.location ?: hospital?.name
                    if (place != null) TertiaryButton("Get Directions", { Intents.directions(context, place) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** HeroUI secondary sm ("Switch"): neutral fill, accent-tinted label, 40dp. */
@Composable
private fun SmallSecondaryButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = Sizes.buttonSmall)
            .pressable(AfyaShape.buttonPill, onClick = onClick)
            .background(Afya.colors.defaultFill)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AfyaType.supporting.copy(fontWeight = FontWeight.Medium), color = Afya.colors.accentSoftForeground)
    }
}

/**
 * The Live Queue's lead composition (reference LiveQueueCard): status, the
 * patient's number with a breathing halo while live, now serving / ahead /
 * wait in one row, a short message, and the queue timeline.
 */
@Composable
private fun LiveQueueCard(entry: PatientQueueEntry, serviceName: String) {
    val c = Afya.colors
    val (label, message) = PatientViews.presentation(entry)
    val live = entry.status != QueueStatus.Completed
    AfyaCard(padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("$serviceName Queue", style = AfyaType.eyebrow, color = c.brandText, modifier = Modifier.weight(1f))
            StatusPill(label, entry.status.tone())
        }
        Column(
            Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = "Your number is ${entry.queueNumber}"
                    liveRegion = LiveRegionMode.Polite
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Your number", style = AfyaType.supporting, color = c.muted)
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                if (live) BreathingHalo(112.dp)
                Text("#${entry.queueNumber}", style = AfyaType.queueNumber, color = c.brandText)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(c.surfaceSecondary, AfyaShape.tile)
                .padding(vertical = Spacing.sm),
        ) {
            QueueStat("Now serving", if (entry.nowServing > 0) "#${entry.nowServing}" else "–")
            Box(Modifier.width(1.dp).fillMaxHeight().background(c.separator))
            QueueStat("People ahead", "${entry.peopleAhead}")
            Box(Modifier.width(1.dp).fillMaxHeight().background(c.separator))
            QueueStat("Est. wait", "~${entry.estimatedWaitMinutes} min")
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                message, style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold),
                color = c.foreground, textAlign = TextAlign.Center,
            )
            if (live) {
                Text(
                    "Stay nearby. We'll update your position automatically.",
                    style = AfyaType.caption, color = c.muted, textAlign = TextAlign.Center,
                )
            }
        }
        QueueTimeline(entry.nowServing, entry.queueNumber)
    }
}

@Composable
private fun RowScope.QueueStat(label: String, value: String) {
    Column(
        Modifier
            .weight(1f)
            .padding(horizontal = Spacing.xs)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = AfyaType.caption, color = Afya.colors.muted, maxLines = 1)
        Text(value, style = AfyaType.bodyStrong.copy(fontWeight = FontWeight.Bold), color = Afya.colors.foreground, maxLines = 1)
    }
}

private enum class NodeState { Done, Current, You, Upcoming }

/**
 * Evenly spaced milestones (reference QueueTimeline): the last patient
 * served, who is being served now, the patient's own number, and the next.
 * Spacing shows order, not distance.
 */
@Composable
private fun QueueTimeline(nowServing: Int, queueNumber: Int) {
    val c = Afya.colors
    val isYou = nowServing >= queueNumber
    val nodes = (
        if (isYou) listOf(
            Triple(nowServing - 1, "Completed", NodeState.Done),
            Triple(queueNumber, "You", NodeState.You),
            Triple(queueNumber + 1, "Upcoming", NodeState.Upcoming),
        ) else listOf(
            Triple(nowServing - 1, "Completed", NodeState.Done),
            Triple(nowServing, "Now serving", NodeState.Current),
            Triple(queueNumber, "Your turn", NodeState.You),
            Triple(queueNumber + 1, "Upcoming", NodeState.Upcoming),
        )
        ).filter { it.first >= 1 }
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "Now serving $nowServing. Your number is $queueNumber." },
        verticalAlignment = Alignment.Top,
    ) {
        nodes.forEachIndexed { index, (number, caption, node) ->
            if (index > 0) {
                Box(
                    Modifier
                        .padding(top = 10.dp)
                        .weight(1f)
                        .height(Spacing.xxs)
                        .background(
                            when (node) {
                                NodeState.Done, NodeState.Current -> c.brandVivid
                                NodeState.You -> c.brandVivid.copy(alpha = 0.4f)
                                NodeState.Upcoming -> c.separator
                            },
                            AfyaShape.pill,
                        ),
                )
            }
            Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                val dot = Modifier.size(22.dp)
                when (node) {
                    NodeState.Done -> Box(dot.background(c.accent, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Mdi.Check, null, tint = c.onAccent, modifier = Modifier.size(12.dp))
                    }
                    NodeState.Current -> Box(dot.background(c.brandVivid.copy(alpha = 0.3f), CircleShape), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(14.dp).background(c.brandVivid, CircleShape))
                    }
                    NodeState.You -> Box(dot.background(c.surface, CircleShape).border(2.dp, c.brandVivid, CircleShape))
                    NodeState.Upcoming -> Box(dot.background(c.surface, CircleShape).border(2.dp, c.separator, CircleShape))
                }
                Text(
                    "#$number", style = AfyaType.caption.copy(fontWeight = FontWeight.Bold),
                    color = if (node == NodeState.Upcoming) c.muted else c.brandText,
                )
                Text(caption, style = AfyaType.micro, color = c.muted.copy(alpha = 0.8f * c.muted.alpha), maxLines = 1)
            }
        }
    }
}

/**
 * Today's queues in one visit (reference QueueSwitcher). Choosing one only
 * changes which queue is shown; the patient can never change their position.
 */
@Composable
private fun QueueSwitcher(options: List<Pair<PatientQueueEntry, String>>, selectedId: String, onSelect: (String) -> Unit) {
    val c = Afya.colors
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            "Your queues today", style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold),
            color = c.muted, modifier = Modifier.padding(horizontal = Spacing.xs),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (e, serviceName) ->
                val selected = e.id == selectedId
                val (label, _) = PatientViews.presentation(e)
                val shape = AfyaShape.tile
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.minTouch)
                        .pressable(shape, role = Role.RadioButton, pressedScale = 0.99f) { onSelect(e.id) }
                        .background(if (selected) c.brandSubtle.copy(alpha = 0.4f) else Color.Transparent)
                        .border(1.dp, if (selected) c.brandVivid.copy(alpha = 0.6f) else c.border, shape)
                        .padding(horizontal = 14.dp, vertical = Spacing.sm)
                        .semantics(mergeDescendants = true) {
                            this.selected = selected
                            contentDescription = "$serviceName queue, number ${e.queueNumber}, $label"
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                        Text(
                            "$serviceName · #${e.queueNumber}",
                            style = AfyaType.supporting.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                            color = if (selected) c.foreground else c.muted,
                        )
                        StatusPill(label, e.status.tone())
                    }
                    Icon(
                        if (selected) Mdi.CheckCircle else Mdi.ChevronRight, null,
                        tint = if (selected) c.brandVivid else c.muted, modifier = Modifier.size(IconSize.md),
                    )
                }
            }
        }
    }
}
