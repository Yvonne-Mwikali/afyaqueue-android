package com.afyaqueue.app.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.QueueRules
import com.afyaqueue.app.domain.usecase.RosterFilter
import com.afyaqueue.app.domain.usecase.StaffViews
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.accountIdentity
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.Eyebrow
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.InitialsAvatar
import com.afyaqueue.app.ui.components.ListRow
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SearchBox
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.components.SectionHeader
import com.afyaqueue.app.ui.components.SummaryBox
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.flow.catch

private const val ALL = "all"
/** Rows in "Today's Queue" before "View all". */
private const val PREVIEW_ROWS = 6
/** Rows of "Up next" on a service before pointing to the Queue tab. */
private const val UP_NEXT = 3

/** Snackbar for a ViewModel's one-off message. */
@Composable
fun MessageHost(message: String?, onShown: () -> Unit, content: @Composable () -> Unit) {
    val host = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        if (message != null) {
            host.showSnackbar(message)
            onShown()
        }
    }
    Box(Modifier.fillMaxSize()) {
        content()
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(Spacing.gutter))
    }
}

@Composable
fun StatCard(icon: ImageVector, value: Int, label: String, modifier: Modifier = Modifier) {
    AfyaCard(modifier.semantics(mergeDescendants = true) { contentDescription = "$value $label" }, padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Icon(icon, null, tint = Afya.colors.brandVivid, modifier = Modifier.padding(2.dp))
            Column {
                Text("$value", style = MaterialTheme.typography.headlineSmall)
                Text(label, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
            }
        }
    }
}

@Composable
fun TodayCard() {
    AfyaCard(padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = Afya.colors.brandVivid)
            Column {
                Text("Today", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                Text(Dates.longDate(Dates.today()), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** Admins of a hospital that isn't open to patients yet: a way into setup. */
@Composable
private fun FinishSetupCard(hospitalId: String, onOpenAdmin: () -> Unit) {
    val c = container()
    val hospital by remember(hospitalId) { c.hospitals.watchHospital(hospitalId).catch { } }.collectAsState(null)
    val h = hospital ?: return
    if (h.active) return
    HeroCard(onClick = onOpenAdmin) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            IconTile(Icons.Rounded.Checklist, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text("Set up ${h.name}", style = MaterialTheme.typography.titleSmall)
                Text("Add services, doctors and your team, then open to patients.", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Afya.colors.brandVivid)
        }
    }
}

@Composable
fun StaffOverviewScreen(vm: QueueBoardViewModel, chrome: AreaChrome, onOpenQueue: (String?) -> Unit, onOpenAdmin: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(ALL) }
    val name = accountIdentity().first.trim().substringBefore(" ")
    val active = QueueRules.active(s.entries)
    val scoped = if (filter == ALL) s.entries else s.entries.filter { it.queueId == filter }
    val shown = QueueRules.inOrder(if (filter == ALL) active else active.filter { it.queueId == filter })
    val counts = StaffViews.counts(scoped)

    AfyaScreen {
        AppTopBar(
            if (name.isNotBlank()) "${Dates.greeting()}, $name" else Dates.greeting(),
            chrome.initials, chrome.onBell, chrome.onProfile, subtitle = "Here's what's happening today.",
        )
        if (vm.membership.role == MemberRole.Admin) FinishSetupCard(vm.membership.hospitalId, onOpenAdmin)
        TodayCard()
        when {
            s.loading -> LoadingState("Loading today's queues")
            s.error != null -> Note("We couldn't load today's queues. Check your connection.", error = true)
            else -> {
                if (s.queues.isNotEmpty()) {
                    ChoiceChips(
                        listOf(ALL to "All Services · ${active.size}") + s.queues.map { q ->
                            q.id to "${s.serviceName(q.serviceId)} · ${active.count { it.queueId == q.id }}"
                        },
                        filter, { filter = it },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    StatCard(Icons.Rounded.Groups, counts.inQueue, "Total in Queue", Modifier.weight(1f))
                    StatCard(Icons.Rounded.Schedule, counts.inService, "Currently in Service", Modifier.weight(1f))
                }
                SectionHeader("Today's Queue", "View all") { onOpenQueue(filter.takeIf { it != ALL }) }
                if (shown.isEmpty()) {
                    Note("No patients are checked in yet.")
                    TextLink("Open queues") { onOpenQueue(null) }
                } else {
                    shown.take(PREVIEW_ROWS).forEach {
                        StaffRow(it.queueNumber, it.patientName, s.context(it), rowTime(it.scheduledAt), it.status)
                    }
                }
            }
        }
    }
}

/** Today's patients: an operational roster, not a directory (no profile reads). */
@Composable
fun StaffPatientsScreen(vm: QueueBoardViewModel, chrome: AreaChrome, onOpenVisit: (String) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(RosterFilter.All) }
    val roster = StaffViews.roster(s.visits, s.entries)
    val rows = StaffViews.filter(roster, filter, query)

    AfyaScreen {
        AppTopBar("Patients", chrome.initials, chrome.onBell, chrome.onProfile, subtitle = "Everyone with an appointment today.", large = true)
        SearchBox(query, { query = it }, "Search today's patients by name")
        ChoiceChips(
            RosterFilter.entries.map { f -> f to "${f.label} · ${roster.count { StaffViews.matches(it, f) }}" },
            filter, { filter = it },
        )
        when {
            !s.visitsLoaded && !s.visitsFailed || s.loading -> LoadingState("Loading today's patients")
            s.visitsFailed || s.error != null -> Note("We couldn't load today's patients. Check your connection.", error = true)
            roster.isEmpty() -> EmptyState(Icons.Rounded.Person, "No patients have appointments today.")
            rows.isEmpty() -> EmptyState(
                Icons.Rounded.Search,
                if (query.isNotBlank()) "No patients match your search." else "No patients with this status.",
            )
            else -> rows.forEach { row ->
                StaffRow(
                    row.queueNumber, row.patientName,
                    rowContext(s.serviceName(row.visit.serviceId), s.doctorName(row.visit.doctorId)),
                    rowTime(row.visit.scheduledAt), row.status, onClick = { onOpenVisit(row.appointmentId) },
                )
            }
        }
    }
}

/** One patient's visit today: this appointment only, with the next operational step. */
@Composable
fun StaffVisitScreen(vm: QueueBoardViewModel, appointmentId: String, onBack: () -> Unit, onOpenQueue: (String) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val controls = rememberQueueControls(vm.membership) { e, a, h -> vm.act(e, a, h) }
    val caller = rememberCallPatient(vm.membership)
    val row = StaffViews.roster(s.visits, s.entries).firstOrNull { it.appointmentId == appointmentId }
    val entry = row?.entry
    // Waiting patients are called in order from the Queue tab, not from here.
    val step = if (entry != null && entry.status != QueueStatus.Waiting) QueueRules.actionsFor(entry).first else null

    MessageHost(s.message, vm::consumeMessage) {
        AfyaScreen(
            header = { ScreenHeader("Today's Visit", onBack) },
            footer = when {
                entry != null && step != null -> { { PrimaryButton(if (s.busy == entry.id) "Saving…" else step.label, { controls.run(entry, step) }, loading = s.busy == entry.id) } }
                entry?.status == QueueStatus.Waiting -> { { PrimaryButton("Open Queue", { onOpenQueue(entry.queueId) }, icon = Icons.Rounded.FormatListNumbered) } }
                else -> null
            },
        ) {
            when {
                !s.visitsLoaded && !s.visitsFailed -> LoadingState("Loading visit")
                row == null -> Note(if (s.visitsFailed) "We couldn't load this visit. Check your connection." else "This visit isn't on today's list.")
                else -> {
                    val service = s.services.firstOrNull { it.id == row.visit.serviceId }
                    val doctor = s.doctors.firstOrNull { it.id == row.visit.doctorId }
                    StaffRow(
                        row.queueNumber, row.patientName, rowContext(service?.name ?: "Service", doctor?.name),
                        rowTime(row.visit.scheduledAt), row.status, note = entry?.let { callNote(it) },
                        onMore = entry?.let { { controls.openMenu(it) } },
                    )
                    SummaryBox(
                        listOf(
                            Icons.Rounded.CalendarMonth to "Today · ${Dates.time(row.visit.scheduledAt)}",
                            Icons.Rounded.MedicalServices to (service?.name ?: "Service"),
                            Icons.Rounded.Person to (doctor?.let { "${it.name} · ${it.specialty}" } ?: "Any available doctor"),
                        )
                    )
                    val phone = row.callTarget().patientPhone
                    // A phone call only: the queue doesn't change.
                    SecondaryButton(
                        if (phone.isNotBlank()) "Call patient · $phone" else "Call patient · no phone number",
                        { caller.call(row.callTarget()) },
                    )
                    when (row.status) {
                        null -> Note("Not checked in yet. The patient joins the queue when they check in.")
                        QueueStatus.Waiting -> Note("Waiting in the queue. Call patients in order from the Queue tab.")
                        QueueStatus.Completed -> Note("This visit is complete.")
                        else -> Unit
                    }
                    if (entry != null) GhostButton("View ${service?.name ?: "service"} queue", { onOpenQueue(entry.queueId) })
                }
            }
        }
    }
    caller.dialog()
    controls.overlays()
}

@Composable
fun StaffQueueScreen(vm: QueueBoardViewModel, chrome: AreaChrome, initialQueueId: String?) {
    val s by vm.state.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(initialQueueId) }
    // A new "View all" request replaces the saved choice.
    LaunchedEffect(initialQueueId) { if (initialQueueId != null) selected = initialQueueId }
    val controls = rememberQueueControls(vm.membership) { e, a, h -> vm.act(e, a, h) }
    val queueId = selected?.takeIf { id -> s.queues.any { it.id == id } } ?: s.queues.firstOrNull()?.id
    val queue = s.queues.firstOrNull { it.id == queueId }
    val own = s.entries.filter { it.queueId == queueId }
    val entries = QueueRules.inOrder(QueueRules.active(own))
    val counts = StaffViews.counts(own)
    val waiting = QueueRules.callOrder(own)

    MessageHost(s.message, vm::consumeMessage) {
        AfyaScreen(
            footer = if (queue != null) {
                {
                    PrimaryButton(
                        if (s.busy == "next:${queue.id}") "Calling…" else "Call Next", { vm.callNext(queue.id) }, icon = Icons.Rounded.Campaign,
                        enabled = waiting.isNotEmpty() && s.busy == null, loading = s.busy == "next:${queue.id}",
                    )
                    if (waiting.isEmpty()) Note("Nobody is waiting", Modifier.fillMaxWidth())
                }
            } else null,
        ) {
            AppTopBar("Queue", chrome.initials, chrome.onBell, chrome.onProfile, large = true)
            when {
                s.loading -> LoadingState("Loading today's queues")
                s.error != null -> Note("We couldn't load today's queues. Check your connection.", error = true)
                queue == null -> EmptyState(
                    Icons.Rounded.FormatListNumbered, "No queues yet today",
                    "A queue opens when the first patient checks in.",
                )
                else -> {
                    if (s.queues.size > 1) ChoiceChips(s.queues.map { it.id to s.serviceName(it.serviceId) }, queueId, { selected = it })
                    HeroCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Eyebrow(s.serviceName(queue.serviceId))
                                Text(if (queue.nowServing > 0) "Now serving #${queue.nowServing}" else "Not started", style = MaterialTheme.typography.titleLarge)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${counts.waiting} waiting", style = MaterialTheme.typography.titleSmall)
                                Text("${counts.inService} in service · ${counts.completed} done", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                            }
                        }
                    }
                    if (entries.isEmpty()) {
                        Note("Nobody is waiting in this queue right now.")
                    } else {
                        entries.forEach { e -> OperableQueueRow(e, s.context(e), controls, busy = s.busy == e.id, enabled = s.busy == null) }
                    }
                }
            }
        }
    }
    controls.overlays()
}

/** Today's state per service (read-only: configuration is in Hospital Admin). */
@Composable
fun StaffServicesScreen(vm: QueueBoardViewModel, chrome: AreaChrome, onOpenService: (String) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    AfyaScreen {
        AppTopBar(
            "Services", chrome.initials, chrome.onBell, chrome.onProfile, large = true,
            subtitle = if (s.queues.isNotEmpty()) "Today's activity by service." else "No check-ins yet today.",
        )
        when {
            s.loading || !s.servicesLoaded -> LoadingState("Loading services")
            s.error != null -> Note("We couldn't load today's services. Check your connection.", error = true)
            s.services.isEmpty() -> EmptyState(Icons.Rounded.MedicalServices, "No active services.")
            else -> s.services.forEach { service ->
                val status = StaffViews.serviceStatus(service.id, s.queues, s.entries)
                val doctorCount = s.doctors.count { service.id in it.serviceIds }
                AfyaCard(
                    Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "${service.name}. " + if (status.active) "${status.waiting} waiting, ${status.called} called, ${status.inService} in service, ${status.completed} completed" else "No activity today"
                    },
                    onClick = { onOpenService(service.id) }, padding = 14.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        IconTile(serviceIcon(service.icon), size = 40.dp, pink = service.tint == "pink")
                        Column(Modifier.weight(1f)) {
                            Text(service.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text(if (doctorCount == 1) "1 doctor" else "$doctorCount doctors", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                        Text(
                            status.nowServing?.let { "Now #$it" } ?: if (status.active) "Not started" else "Quiet",
                            style = MaterialTheme.typography.labelLarge, color = Afya.colors.brandText,
                        )
                    }
                    if (status.active) {
                        Row(Modifier.fillMaxWidth()) {
                            listOf(status.waiting to "Waiting", status.called to "Called", status.inService to "In service", status.completed to "Done").forEach { (v, l) ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$v", style = MaterialTheme.typography.titleMedium)
                                    Text(l, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                                }
                            }
                        }
                    } else {
                        Note("No activity today")
                    }
                }
            }
        }
    }
}

/** One service today: doctors, queue summary and who's next. Opens the Queue to act. */
@Composable
fun StaffServiceDetailScreen(vm: QueueBoardViewModel, serviceId: String, onBack: () -> Unit, onOpenQueue: (String) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val service = s.services.firstOrNull { it.id == serviceId }
    val status = StaffViews.serviceStatus(serviceId, s.queues, s.entries)
    val own = s.entries.filter { it.queueId == status.queueId }
    AfyaScreen(
        header = { ScreenHeader(service?.name ?: "Service", onBack) },
        footer = {
            PrimaryButton("Open Queue", { status.queueId?.let(onOpenQueue) }, icon = Icons.Rounded.FormatListNumbered, enabled = status.queueId != null)
            if (status.queueId == null) Note("No patients have checked in today", Modifier.fillMaxWidth())
        },
    ) {
        when {
            s.loading || !s.servicesLoaded -> LoadingState("Loading service")
            service == null -> Note("This service isn't active.")
            else -> {
                HeroCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        IconTile(serviceIcon(service.icon), pink = service.tint == "pink")
                        Column(Modifier.weight(1f)) {
                            Text(status.nowServing?.let { "Now serving #$it" } ?: "Not started", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${status.waiting} waiting · ${status.called + status.inService} being seen · ${status.completed} done",
                                style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted,
                            )
                        }
                    }
                }
                if (status.queueId == null) {
                    Note("No patients have checked in for ${service.name} today.")
                } else {
                    SectionHeader("Currently serving")
                    val serving = QueueRules.inOrder(own.filter { it.status == QueueStatus.Called || it.status == QueueStatus.InService })
                    if (serving.isEmpty()) Note("Nobody is being seen right now.")
                    serving.forEach { StaffRow(it.queueNumber, it.patientName, s.context(it), rowTime(it.scheduledAt), it.status) }
                    SectionHeader("Up next")
                    val next = QueueRules.callOrder(own).take(UP_NEXT)
                    if (next.isEmpty()) Note("Nobody is waiting.")
                    next.forEach { StaffRow(it.queueNumber, it.patientName, s.context(it), rowTime(it.scheduledAt), it.status) }
                }
                SectionHeader("Doctors")
                val linked = s.doctors.filter { service.id in it.serviceIds }
                if (linked.isEmpty()) Note("No doctors are linked to this service yet.")
                linked.forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        InitialsAvatar(d.initials, size = 36.dp)
                        Column {
                            Text(d.name, style = MaterialTheme.typography.bodyLarge)
                            if (d.specialty.isNotBlank()) Text(d.specialty, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StaffSettingsScreen(membership: Membership, isAdmin: Boolean, chrome: AreaChrome, onOpenAdmin: () -> Unit) {
    val s by container().session.state.collectAsStateWithLifecycle()
    val (name, email, initials) = accountIdentity()
    val role = if (membership.role == MemberRole.Admin) "Admin" else "Staff"
    val hospital = s.hospitalName(membership.hospitalId)
    val label = listOf(role, hospital).filter { it.isNotBlank() }.joinToString(" · ")
    AfyaScreen {
        AppTopBar("Settings", chrome.initials, chrome.onBell, null, large = true)
        AccountSummary(initials, name, email, label)
        AccountSection(label, logoutMessage = "You'll need to sign in again to manage queues.") {
            if (isAdmin) {
                ListRow(
                    "Hospital Admin", subtitle = "Team, doctors, services, schedules and audit",
                    icon = Icons.Rounded.AdminPanelSettings, onClick = onOpenAdmin,
                )
                HorizontalDivider(color = Afya.colors.separator)
            }
        }
    }
}

/** Centered muted paragraph (empty lists). */
@Composable
fun CenteredNote(text: String) = Text(
    text, style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted,
    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xl),
)
