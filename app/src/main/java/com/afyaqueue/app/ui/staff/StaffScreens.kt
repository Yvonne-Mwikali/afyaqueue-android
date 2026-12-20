package com.afyaqueue.app.ui.staff

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import com.afyaqueue.app.ui.components.InlineEmpty
import com.afyaqueue.app.ui.components.EmptyState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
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
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.ListRow
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.RowDivider
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SearchBox
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.components.SectionHeader
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.components.surfaceShadow
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Sizes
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

/** Reference `Typography.Paragraph color="muted"`: 16/28 muted running text. */
@Composable
fun MutedParagraph(text: String, modifier: Modifier = Modifier) =
    Text(text, style = AfyaType.body, color = Afya.colors.muted, modifier = modifier)

/** Centered muted paragraph for empty lists (reference `align="center" className="py-8"`). */
@Composable
fun CenteredNote(text: String) = Text(
    text, style = AfyaType.body, color = Afya.colors.muted,
    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xxl),
)

/** A list of staff rows (`gap-2`). */
@Composable
fun RowStack(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }
}

/** `rounded-2xl border border-border bg-surface px-4 py-3`, optionally with shadow-surface. */
@Composable
private fun Modifier.compactCard(shadow: Boolean = false): Modifier {
    val shape = AfyaShape.tile
    return this
        .then(if (shadow) Modifier.surfaceShadow(shape) else Modifier)
        .background(Afya.colors.surface, shape)
        .border(1.dp, Afya.colors.border, shape)
        .padding(horizontal = Spacing.lg, vertical = Spacing.md)
}

/** The hero gradient strip (`rounded-3xl bg-linear-to-r from-hero-from to-hero-to`). */
@Composable
private fun heroBrush() = Brush.horizontalGradient(listOf(Afya.colors.heroFrom, Afya.colors.heroTo))

@Composable
fun StatCard(icon: ImageVector, value: Int, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .compactCard(shadow = true)
            .semantics(mergeDescendants = true) { contentDescription = "$value $label" },
        // Top-aligned so the numbers of side-by-side cards share a line.
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(icon, null, tint = Afya.colors.brandVivid, modifier = Modifier.padding(top = Spacing.xs).size(IconSize.lg))
        Column(Modifier.weight(1f)) {
            Text("$value", style = AfyaType.metric, color = Afya.colors.foreground, maxLines = 1)
            Text(label, style = AfyaType.caption, color = Afya.colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun TodayCard() {
    Row(
        Modifier.fillMaxWidth().compactCard(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(Mdi.CalendarMonthOutline, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.lg))
        Column {
            Text("Today", style = AfyaType.caption, color = Afya.colors.muted)
            Text(Dates.longDate(Dates.today()), style = AfyaType.bodyStrong, color = Afya.colors.foreground)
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
    val description = "Add services, doctors and your team, then open to patients."
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(AfyaShape.card, onClick = onOpenAdmin)
            .background(heroBrush())
            .padding(horizontal = Spacing.lg, vertical = Spacing.md + Spacing.xxs)
            .semantics(mergeDescendants = true) { contentDescription = "Set up ${h.name}. $description" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(
            Modifier.size(Sizes.tileSmall).background(Afya.colors.brandSubtle, AfyaShape.tileSmall),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Mdi.ClipboardCheckOutline, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.md))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text("Set up ${h.name}", style = AfyaType.bodyStrong, color = Afya.colors.foreground)
            Text(description, style = AfyaType.caption, color = Afya.colors.muted)
        }
        Icon(Mdi.ChevronRight, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.md))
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
            if (name.isNotBlank()) "${Dates.greeting()}, $name 👋" else "${Dates.greeting()} 👋",
            chrome.initials, chrome.onBell, chrome.onProfile, subtitle = "Here's what's happening today.",
        )
        if (vm.membership.role == MemberRole.Admin) FinishSetupCard(vm.membership.hospitalId, onOpenAdmin)
        TodayCard()
        when {
            s.loading -> LoadingState("Loading today's queues")
            s.error != null -> MutedParagraph("We couldn't load today's queues. Check your connection.")
            else -> {
                if (s.queues.isNotEmpty()) {
                    ChoiceChips(
                        listOf(ALL to "All Services · ${active.size}") + s.queues.map { q ->
                            q.id to "${s.serviceName(q.serviceId)} · ${active.count { it.queueId == q.id }}"
                        },
                        filter, { filter = it },
                    )
                }
                // Equal halves, equal height: the taller card (a wrapped label) sets both.
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    StatCard(Mdi.AccountGroupOutline, counts.inQueue, "Total in Queue", Modifier.weight(1f).fillMaxHeight())
                    StatCard(Mdi.ClockOutline, counts.inService, "Currently in Service", Modifier.weight(1f).fillMaxHeight())
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    SectionHeader("Today's Queue", "View all") { onOpenQueue(filter.takeIf { it != ALL }) }
                    if (shown.isEmpty()) {
                        EmptyState(
                            Mdi.AccountClockOutline, "No patients checked in yet",
                            "Patients appear here as they check in today.", "Open queues",
                        ) { onOpenQueue(null) }
                    } else {
                        RowStack {
                            shown.take(PREVIEW_ROWS).forEach {
                                StaffRow(it.queueNumber, it.patientName, s.context(it), rowTime(it.scheduledAt), it.status)
                            }
                        }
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
            s.visitsFailed || s.error != null -> CenteredNote("We couldn't load today's patients. Check your connection.")
            roster.isEmpty() -> EmptyState(Mdi.AccountMultipleOutline, "No patients today", "Patients with appointments today will be listed here.")
            rows.isEmpty() -> if (query.isNotBlank()) {
                EmptyState(Mdi.AccountSearchOutline, "No matching patients", "Try a different name.", "Clear search") { query = "" }
            } else {
                EmptyState(Mdi.AccountSearchOutline, "No patients with this status", "Choose another filter to see more patients.")
            }
            else -> RowStack {
                rows.forEach { row ->
                    StaffRow(
                        row.queueNumber, row.patientName,
                        rowContext(s.serviceName(row.visit.serviceId), s.doctorName(row.visit.doctorId)),
                        rowTime(row.visit.scheduledAt), row.status, onClick = { onOpenVisit(row.appointmentId) },
                    )
                }
            }
        }
    }
}

/** Reference BookingSummaryCard: `gap-1 rounded-2xl bg-surface-secondary px-3.5 py-2.5`, 16dp icons, 14 text. */
@Composable
private fun VisitSummary(rows: List<Pair<ImageVector, String>>) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Afya.colors.surfaceSecondary, AfyaShape.tile)
            .padding(horizontal = Spacing.md + Spacing.xxs, vertical = Spacing.itemGap)
            .semantics(mergeDescendants = true) { contentDescription = "Appointment summary. " + rows.joinToString(". ") { it.second } },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        rows.forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
                Icon(icon, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.sm))
                Text(text, style = AfyaType.supporting, color = Afya.colors.foreground, modifier = Modifier.weight(1f))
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
                entry?.status == QueueStatus.Waiting -> { { PrimaryButton("Open Queue", { onOpenQueue(entry.queueId) }) } }
                else -> null
            },
        ) {
            when {
                !s.visitsLoaded && !s.visitsFailed -> LoadingState("Loading visit")
                row == null -> MutedParagraph(if (s.visitsFailed) "We couldn't load this visit. Check your connection." else "This visit isn't on today's list.")
                else -> {
                    val service = s.services.firstOrNull { it.id == row.visit.serviceId }
                    val doctor = s.doctors.firstOrNull { it.id == row.visit.doctorId }
                    StaffRow(
                        row.queueNumber, row.patientName, rowContext(service?.name ?: "Service", doctor?.name),
                        rowTime(row.visit.scheduledAt), row.status, note = entry?.let { callNote(it) },
                        onMore = entry?.let { { controls.openMenu(it) } },
                    )
                    VisitSummary(
                        listOf(
                            Mdi.CalendarClockOutline to "Today · ${Dates.time(row.visit.scheduledAt)}",
                            Mdi.Stethoscope to (service?.name ?: "Service"),
                            Mdi.AccountOutline to (doctor?.let { "${it.name} · ${it.specialty}" } ?: "Any available doctor"),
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

/** "Call Next" footer; the reason it's disabled is an accessibility hint, as in the reference. */
@Composable
fun CallNextButton(calling: Boolean, enabled: Boolean, nobodyHint: String, onClick: () -> Unit, waitingCount: Int) {
    PrimaryButton(
        if (calling) "Calling…" else "Call Next", onClick, icon = Mdi.BullhornOutline,
        enabled = enabled, loading = calling,
        modifier = if (waitingCount == 0) Modifier.semantics { stateDescription = nobodyHint } else Modifier,
    )
}

/** Queue header strip: service eyebrow, "Now serving #n" (metric) and today's counts. */
@Composable
private fun QueueHero(serviceName: String, nowServing: Int, waiting: Int, inService: Int, completed: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(heroBrush(), AfyaShape.card)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            .semantics(mergeDescendants = true) {
                contentDescription = "$serviceName. Now serving ${if (nowServing > 0) "$nowServing" else "nobody yet"}. $waiting waiting, $inService in service."
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f, fill = false)) {
            Text(serviceName, style = AfyaType.eyebrow, color = Afya.colors.brandText)
            Text(if (nowServing > 0) "Now serving #$nowServing" else "Not started", style = AfyaType.metric, color = Afya.colors.foreground)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("$waiting waiting", style = AfyaType.bodyStrong, color = Afya.colors.foreground)
            Text("$inService in service · $completed done", style = AfyaType.supporting, color = Afya.colors.muted)
        }
    }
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
                    CallNextButton(
                        calling = s.busy == "next:${queue.id}", enabled = waiting.isNotEmpty() && s.busy == null,
                        nobodyHint = "Nobody is waiting", onClick = { vm.callNext(queue.id) }, waitingCount = waiting.size,
                    )
                }
            } else null,
        ) {
            AppTopBar("Queue", chrome.initials, chrome.onBell, chrome.onProfile, large = true)
            when {
                s.loading -> LoadingState("Loading today's queues")
                s.error != null -> MutedParagraph("We couldn't load today's queues. Check your connection.")
                queue == null -> EmptyState(
                    Mdi.FormatListNumbered, "No patients in queue",
                    "Patients will appear here after they check in. A queue opens with the first check-in of the day.",
                )
                else -> {
                    if (s.queues.size > 1) ChoiceChips(s.queues.map { it.id to s.serviceName(it.serviceId) }, queueId, { selected = it })
                    QueueHero(s.serviceName(queue.serviceId), queue.nowServing, counts.waiting, counts.inService, counts.completed)
                    if (entries.isEmpty()) {
                        InlineEmpty(Mdi.AccountClockOutline, "Nobody is waiting in this queue right now.")
                    } else {
                        RowStack {
                            entries.forEach { e -> OperableQueueRow(e, s.context(e), controls, busy = s.busy == e.id, enabled = s.busy == null) }
                        }
                    }
                }
            }
        }
    }
    controls.overlays()
}

@Composable
private fun ServiceCount(value: Int, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = AfyaType.cardPrimary.copy(fontWeight = FontWeight.Bold), color = Afya.colors.foreground, maxLines = 1)
        Text(label, style = AfyaType.caption, color = Afya.colors.muted, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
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
            s.error != null -> CenteredNote("We couldn't load today's services. Check your connection.")
            s.services.isEmpty() -> EmptyState(Mdi.MedicalBag, "No active services", "Services your hospital offers will appear here once an admin adds them.")
            else -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
                s.services.forEach { service ->
                    val status = StaffViews.serviceStatus(service.id, s.queues, s.entries)
                    val doctorCount = s.doctors.count { service.id in it.serviceIds }
                    val shape = AfyaShape.card
                    // `gap-3 rounded-3xl border bg-surface p-3.5`, no shadow.
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .pressable(shape, onClick = { onOpenService(service.id) })
                            .background(Afya.colors.surface)
                            .border(1.dp, Afya.colors.border, shape)
                            .padding(Spacing.md + Spacing.xxs)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${service.name}. " + if (status.active) "${status.waiting} waiting, ${status.called} called, ${status.inService} in service, ${status.completed} completed" else "No activity today"
                            },
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            IconTile(serviceIcon(service.icon), size = Sizes.tileSmall, pink = service.tint == "pink")
                            Column(Modifier.weight(1f)) {
                                Text(service.name, style = AfyaType.itemTitle, color = Afya.colors.foreground, maxLines = 1)
                                Text(if (doctorCount == 1) "1 doctor" else "$doctorCount doctors", style = AfyaType.supporting, color = Afya.colors.muted)
                            }
                            Text(
                                status.nowServing?.let { "Now #$it" } ?: if (status.active) "Not started" else "Quiet",
                                style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold),
                                color = Afya.colors.brandText,
                            )
                        }
                        if (status.active) {
                            Row(Modifier.fillMaxWidth()) {
                                ServiceCount(status.waiting, "Waiting", Modifier.weight(1f))
                                ServiceCount(status.called, "Called", Modifier.weight(1f))
                                ServiceCount(status.inService, "In service", Modifier.weight(1f))
                                ServiceCount(status.completed, "Done", Modifier.weight(1f))
                            }
                        } else {
                            Note("No activity today")
                        }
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
            PrimaryButton(
                "Open Queue", { status.queueId?.let(onOpenQueue) }, icon = Mdi.FormatListNumbered, enabled = status.queueId != null,
                modifier = if (status.queueId == null) Modifier.semantics { stateDescription = "No patients have checked in today" } else Modifier,
            )
        },
    ) {
        when {
            s.loading || !s.servicesLoaded -> LoadingState("Loading service")
            service == null -> MutedParagraph("This service isn't active.")
            else -> {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(heroBrush(), AfyaShape.card)
                        .padding(Spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    IconTile(serviceIcon(service.icon), size = Sizes.tile, pink = service.tint == "pink")
                    Column(Modifier.weight(1f)) {
                        Text(status.nowServing?.let { "Now serving #$it" } ?: "Not started", style = AfyaType.metric, color = Afya.colors.foreground)
                        Text(
                            "${status.waiting} waiting · ${status.called + status.inService} being seen · ${status.completed} done",
                            style = AfyaType.supporting, color = Afya.colors.muted,
                        )
                    }
                }
                if (status.queueId == null) {
                    Note("No patients have checked in for ${service.name} today.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SectionHeader("Currently serving")
                        val serving = QueueRules.inOrder(own.filter { it.status == QueueStatus.Called || it.status == QueueStatus.InService })
                        if (serving.isEmpty()) Note("Nobody is being seen right now.")
                        serving.forEach { StaffRow(it.queueNumber, it.patientName, s.context(it), rowTime(it.scheduledAt), it.status) }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SectionHeader("Up next")
                        val next = QueueRules.callOrder(own).take(UP_NEXT)
                        if (next.isEmpty()) Note("Nobody is waiting.")
                        next.forEach { StaffRow(it.queueNumber, it.patientName, s.context(it), rowTime(it.scheduledAt), it.status) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionHeader("Doctors")
                    val linked = s.doctors.filter { service.id in it.serviceIds }
                    if (linked.isEmpty()) Note("No doctors are linked to this service yet.")
                    linked.forEach { d ->
                        // Name, then the title inline in muted supporting text.
                        Text(
                            buildAnnotatedString {
                                append(d.name)
                                if (d.specialty.isNotBlank()) {
                                    withStyle(SpanStyle(fontSize = AfyaType.supporting.fontSize, color = Afya.colors.muted)) { append("  ${d.specialty}") }
                                }
                            },
                            style = AfyaType.body, color = Afya.colors.foreground,
                        )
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
                    icon = Mdi.ShieldAccountOutline, onClick = onOpenAdmin,
                )
                RowDivider()
            }
        }
    }
}
