package com.afyaqueue.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import com.afyaqueue.app.domain.usecase.PatientViews
import com.afyaqueue.app.navigation.toTab
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.Intents
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.SectionHeader
import com.afyaqueue.app.ui.components.SegmentedTabs
import com.afyaqueue.app.ui.components.TextLink
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.serviceIdOfQueue
import com.afyaqueue.app.domain.usecase.BookingRules
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.session.SessionState
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.appViewModel
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.Eyebrow
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.components.StatusPill
import com.afyaqueue.app.ui.components.SummaryBox
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import java.time.Instant

private fun isUpcoming(a: Appointment, now: Instant = Instant.now()) =
    !a.status.finished && (a.status != AppointmentStatus.Booked || a.scheduledAt.plusSeconds(24 * 3600L).isAfter(now))

/** My Appointments: every hospital; each uses its own hospital's catalog. */
@Composable
fun AppointmentsScreen(nav: NavHostController, chrome: AreaChrome) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val vm = appViewModel { PatientViewModel(it) }
    val appointments by vm.appointments.collectAsStateWithLifecycle()
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf("upcoming") }
    var hospitalFilter by rememberSaveable { mutableStateOf("all") }
    // Every hospital the patient has booked at, not just the active one.
    val all = (appointments as? Load.Ready)?.value.orEmpty()
    val hospitalIds = all.map { it.hospitalId }.distinct()
    LaunchedEffect(hospitalIds.toSet()) { vm.ensureCatalogs(hospitalIds) }
    val list = if (hospitalFilter == "all") all else all.filter { it.hospitalId == hospitalFilter }
    val groups = PatientViews.group(list)
    val card: @Composable (Appointment) -> Unit = { item ->
        AppointmentCard(item, state, (catalogs[item.hospitalId] as? Load.Ready)?.value) { nav.navigate(PatientRoutes.appointment(item.id)) }
    }

    AfyaScreen {
        AppTopBar("My Appointments", chrome.initials, chrome.onBell, chrome.onProfile, large = true)
        when (val a = appointments) {
            Load.Loading -> LoadingState("Loading your appointments")
            is Load.Failed -> Note("We couldn't load your appointments. Check your connection.", error = true)
            is Load.Ready -> {
                if (hospitalIds.size > 1) {
                    ChoiceChips(
                        listOf("all" to "All hospitals") + hospitalIds.map { it to state.hospitalName(it).ifBlank { "Hospital" } },
                        hospitalFilter, { hospitalFilter = it },
                    )
                }
                SegmentedTabs(
                    listOf(
                        "upcoming" to "Upcoming · ${groups.today.size + groups.upcoming.size}",
                        "active" to "Active · ${groups.active.size}",
                        "history" to "History",
                    ),
                    tab, { tab = it },
                )
                when (tab) {
                    "upcoming" -> {
                        if (groups.today.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Today's Visit", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(Dates.longDate(groups.today.first().scheduledAt), style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                            }
                            groups.today.forEach { card(it) }
                        }
                        SectionHeader("Upcoming")
                        if (groups.upcoming.isEmpty()) {
                            EmptyState(Icons.Rounded.EventNote, "No other upcoming appointments.", null, "Book a service") { nav.navigate(PatientRoutes.SERVICES) }
                        }
                        groups.upcoming.forEach { card(it) }
                    }
                    "active" -> {
                        SectionHeader("In progress today")
                        if (groups.active.isEmpty()) Note("Nothing in progress. Check in when you arrive.")
                        groups.active.forEach { card(it) }
                    }
                    else -> {
                        SectionHeader("Past appointments")
                        if (groups.history.isEmpty()) Note("No past appointments yet.")
                        groups.history.forEach { card(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppointmentCard(a: Appointment, state: SessionState, catalog: Catalog?, onClick: () -> Unit) {
    val service = catalog?.service(a.serviceId)
    AfyaCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            IconTile(serviceIcon(service?.icon ?: ""), pink = service?.tint == "pink")
            Column(Modifier.weight(1f)) {
                Text(service?.name ?: "Appointment", style = MaterialTheme.typography.titleSmall)
                Text(catalog?.doctor(a.doctorId)?.name ?: "Any available doctor", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
            }
            StatusPill(a.status.label, a.status.tone())
        }
        Note("${Dates.shortDate(a.scheduledAt)} · ${Dates.time(a.scheduledAt)} · ${state.hospitalName(a.hospitalId).ifBlank { "Hospital" }}")
    }
}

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
    val a = (appointments as? Load.Ready)?.value?.firstOrNull { it.id == appointmentId }
    LaunchedEffect(a?.hospitalId) { a?.let { vm.ensureCatalogs(listOf(it.hospitalId)) } }
    val catalog = (a?.let { catalogs[it.hospitalId] } as? Load.Ready)?.value
    val service = catalog?.service(a?.serviceId)

    AfyaScreen(
        header = { ScreenHeader("Appointment", { nav.popBackStack() }) },
        footer = if (a != null && BookingRules.canModify(a)) {
            {
                if (BookingRules.canCheckIn(a)) {
                    PrimaryButton("Check In", { nav.navigate(PatientRoutes.checkIn(a.id)) }, icon = Icons.Rounded.CheckCircle)
                    SecondaryButton("Reschedule", { nav.navigate(PatientRoutes.reschedule(a.id)) }, icon = Icons.Rounded.EventRepeat)
                } else {
                    PrimaryButton("Reschedule", { nav.navigate(PatientRoutes.reschedule(a.id)) }, icon = Icons.Rounded.EventRepeat)
                }
                GhostButton("Cancel appointment", { confirmCancel = true }, danger = true, enabled = busy == null)
            }
        } else null,
    ) {
        when {
            appointments is Load.Loading -> LoadingState("Loading appointment")
            appointments is Load.Failed -> Note((appointments as Load.Failed).message, error = true)
            a == null -> EmptyState(Icons.Rounded.EventNote, "This appointment can't be found.", "It may have been removed. Check My Appointments.")
            else -> {
                HeroCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        IconTile(serviceIcon(service?.icon ?: ""), size = 52.dp, pink = service?.tint == "pink")
                        Column(Modifier.weight(1f)) {
                            Text(service?.name ?: "Appointment", style = MaterialTheme.typography.titleLarge)
                            Text(state.hospitalName(a.hospitalId).ifBlank { "Your hospital" }, style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted)
                        }
                    }
                    StatusPill(a.status.label, a.status.tone())
                }
                SummaryBox(
                    listOf(
                        Icons.Rounded.CalendarMonth to "${Dates.longDate(a.scheduledAt)} · ${Dates.time(a.scheduledAt)}",
                        Icons.Rounded.Timer to "${a.durationMinutes ?: service?.durationMinutes ?: 0} min",
                        Icons.Rounded.Person to (catalog?.doctor(a.doctorId)?.let { "${it.name} · ${it.specialty}" } ?: "Any available doctor"),
                        Icons.Rounded.LocationOn to "${a.visitType.label} visit",
                    )
                )
                if (!BookingRules.canModify(a)) {
                    Note(
                        when (a.status) {
                            AppointmentStatus.Delayed -> "The clinic is running late. This won't count as you arriving late; please stay nearby."
                            AppointmentStatus.Cancelled -> "This appointment was cancelled."
                            AppointmentStatus.Completed -> "This visit is complete."
                            AppointmentStatus.NoShow -> "This appointment was missed."
                            else -> "Changes are handled by hospital staff once you've checked in."
                        }
                    )
                    if (a.status == AppointmentStatus.CheckedIn || a.status == AppointmentStatus.Waiting) {
                        SecondaryButton("View live queue", { nav.toTab(Routes.P_QUEUE) }, icon = Icons.Rounded.FormatListNumbered)
                    }
                } else if (!BookingRules.canCheckIn(a)) {
                    Note("Check-in opens on the day of your appointment. You join the queue only when you check in.")
                }
                error?.let { Note(it, error = true) }
                if (busy == "cancel") LoadingState("Cancelling your appointment")
            }
        }
    }

    if (confirmCancel && a != null) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("Cancel this appointment?") },
            text = { Text("Your time will be released for other patients. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmCancel = false; vm.cancel(a.id) }) { Text("Cancel appointment", color = Afya.colors.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Keep it") } },
        )
    }
}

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
    val catalog = (a?.let { catalogs[it.hospitalId] } as? Load.Ready)?.value
    val service = catalog?.service(a?.serviceId)
    val entry = checkedIn

    AfyaScreen(
        header = { ScreenHeader("Check In", { nav.popBackStack() }) },
        footer = {
            when {
                entry != null -> PrimaryButton("View Live Queue", { nav.toTab(Routes.P_QUEUE) }, icon = Icons.Rounded.FormatListNumbered)
                a != null && BookingRules.canCheckIn(a) -> {
                    PrimaryButton("Check In Now", { vm.checkIn(a.id) }, icon = Icons.Rounded.CheckCircle, loading = busy == "checkin", enabled = busy == null)
                    GhostButton("Reschedule Appointment", { nav.navigate(PatientRoutes.reschedule(a.id)) })
                }
                else -> {}
            }
        },
    ) {
        if (entry != null) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Afya.colors.success, modifier = Modifier.size(72.dp))
                Text("You're checked in", style = MaterialTheme.typography.headlineSmall)
                Eyebrow("Your queue number")
                Text("#${entry.queueNumber}", style = MaterialTheme.typography.displaySmall, color = Afya.colors.brandVivid)
                Text(
                    if (entry.scheduledPriority) "You arrived on time, so you keep your scheduled place."
                    else "You checked in after your time, so you've joined at the next available place.",
                    style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted, textAlign = TextAlign.Center,
                )
                Note("${entry.peopleAhead} ahead · about ${entry.estimatedWaitMinutes} min")
            }
            return@AfyaScreen
        }
        when {
            appointments is Load.Loading -> LoadingState("Loading appointment")
            a == null -> EmptyState(Icons.Rounded.EventNote, "This appointment can't be found.")
            else -> {
                HeroCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        IconTile(serviceIcon(service?.icon ?: ""), pink = service?.tint == "pink")
                        Column(Modifier.weight(1f)) {
                            Text(service?.name ?: "Appointment", style = MaterialTheme.typography.titleMedium)
                            Text(catalog?.doctor(a.doctorId)?.name ?: "Any available doctor", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                    }
                    SummaryBox(
                        listOf(
                            Icons.Rounded.CalendarMonth to "Today · ${Dates.time(a.scheduledAt)}",
                            Icons.Rounded.LocalHospital to state.hospitalName(a.hospitalId).ifBlank { "Your hospital" },
                        )
                    )
                }
                if (!BookingRules.canCheckIn(a)) {
                    Note(
                        if (a.status == AppointmentStatus.Booked) "Check-in opens on the day of your appointment."
                        else "This appointment is already ${a.status.label.lowercase()}."
                    )
                } else {
                    Note("Check in when you arrive. Arriving by ${Dates.time(a.scheduledAt)} keeps your scheduled priority.")
                }
                error?.let { Note(it, error = true) }
            }
        }
    }
}

/** Live Queue: the patient's active entries, with progress from each queue. */
/**
 * Queues are hospital-specific: this shows the current hospital's queue
 * only, names the hospital, and points to queues elsewhere instead of
 * mixing them in.
 */
@Composable
fun LiveQueueScreen(nav: NavHostController, chrome: AreaChrome) {
    val session = container().session
    val state by session.state.collectAsStateWithLifecycle()
    val vm = appViewModel { PatientViewModel(it) }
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

    AfyaScreen {
        AppTopBar("Live Queue", chrome.initials, chrome.onBell, chrome.onProfile, subtitle = hospital?.name, large = true)
        if (otherHospital != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Afya.colors.brandSubtle.copy(alpha = 0.5f))
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Text("You're also in a queue at ${otherHospital.name}.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextLink("Switch") { scope.launch { runCatching { session.choosePatientHospital(otherHospital) } } }
            }
        }
        when {
            queue is Load.Loading || appointments is Load.Loading -> LoadingState("Loading your queue")
            queue is Load.Failed -> Note((queue as Load.Failed).message, error = true)
            entry == null -> EmptyState(
                Icons.Rounded.FormatListNumbered, "You're not in a queue yet",
                "Check in when you arrive at the hospital to join the queue.", "View appointments",
            ) { nav.toTab(Routes.P_APPOINTMENTS) }
            else -> {
                val appointment = list.firstOrNull { it.id == entry.appointmentId }
                val service = catalog?.service(appointment?.serviceId ?: serviceIdOfQueue(entry.queueId))
                val doctor = catalog?.doctor(appointment?.doctorId)
                val (label, message) = PatientViews.presentation(entry)
                HeroCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("${service?.name ?: "Your"} queue")
                            Text("#${entry.queueNumber}", style = MaterialTheme.typography.displaySmall, color = Afya.colors.brandText)
                            Text("Your number", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                        StatusPill(label, entry.status.tone())
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Metric(if (entry.nowServing > 0) "#${entry.nowServing}" else "–", "Now serving")
                        Metric("${entry.peopleAhead}", "Ahead")
                        Metric("~${entry.estimatedWaitMinutes} min", "Wait")
                    }
                    Note(message)
                }
                if (here.size > 1) {
                    // All of today's queues in time order, named by their service.
                    val options = here.sortedBy { e -> list.firstOrNull { it.id == e.appointmentId }?.scheduledAt }
                    ChoiceChips(
                        options.map { e ->
                            val svc = catalog?.service(list.firstOrNull { it.id == e.appointmentId }?.serviceId ?: serviceIdOfQueue(e.queueId))
                            e.id to "${svc?.name ?: "Your"} · #${e.queueNumber}"
                        },
                        entry.id, { selectedId = it },
                    )
                }
                if (service != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        IconTile(serviceIcon(service.icon), size = 40.dp, pink = service.tint == "pink")
                        Column(Modifier.weight(1f)) {
                            Text(service.name, style = MaterialTheme.typography.titleSmall)
                            Text(doctor?.let { "${it.name} · ${it.facility}" } ?: "Any available doctor", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted, maxLines = 1)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (appointment != null) SecondaryButton("View Appointment", { nav.navigate(PatientRoutes.appointment(appointment.id)) }, Modifier.weight(1f))
                    val place = doctor?.facility?.ifBlank { null } ?: hospital?.location ?: hospital?.name
                    if (place != null) SecondaryButton("Get Directions", { Intents.directions(context, place) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Metric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
    }
}

