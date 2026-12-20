package com.afyaqueue.app.ui.doctor

import com.afyaqueue.app.ui.components.EmptyState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.AbsenceKind
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.initialsFrom
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.Weekdays
import com.afyaqueue.app.domain.usecase.QueueRules
import com.afyaqueue.app.domain.usecase.StaffViews
import com.afyaqueue.app.domain.usecase.TimeOff
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.components.SectionHeader
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.staff.AccountSection
import com.afyaqueue.app.ui.staff.AccountSummary
import com.afyaqueue.app.ui.staff.CallNextButton
import com.afyaqueue.app.ui.staff.CenteredNote
import com.afyaqueue.app.ui.staff.MessageHost
import com.afyaqueue.app.ui.staff.MutedParagraph
import com.afyaqueue.app.ui.staff.OperableQueueRow
import com.afyaqueue.app.ui.staff.QueueBoardViewModel
import com.afyaqueue.app.ui.staff.RowStack
import com.afyaqueue.app.ui.staff.StaffRow
import com.afyaqueue.app.ui.staff.rememberQueueControls
import com.afyaqueue.app.ui.staff.rowContext
import com.afyaqueue.app.ui.staff.rowTime
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing


/** "Dr. Njeri Mwangi" -> "Njeri Mwangi" for initials (reference: name.replace(/^Dr\.?\s+/, "")). */
private fun withoutTitle(name: String) = name.replace(Regex("^Dr\\.?\\s+"), "")

/** `rounded-2xl border border-border bg-surface`, no shadow. */
@Composable
private fun Modifier.outlinedTile(): Modifier = this
    .fillMaxWidth()
    .background(Afya.colors.surface, AfyaShape.tile)
    .border(1.dp, Afya.colors.border, AfyaShape.tile)

/** The doctor's appointments today (theirs only), with live queue status. */
@Composable
fun DoctorTodayScreen(vm: QueueBoardViewModel, chrome: AreaChrome, onOpenQueue: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val doctor = s.doctors.firstOrNull { it.id == vm.membership.doctorId }
    val name = doctor?.name ?: "Doctor"
    val rows = StaffViews.roster(s.visits, s.entries)
    val counts = StaffViews.counts(s.entries)
    AfyaScreen {
        AppTopBar("${Dates.greeting()}, $name 👋", chrome.initials, chrome.onBell, chrome.onProfile, subtitle = doctor?.specialty ?: "Your appointments today.")
        when {
            vm.membership.doctorId == null -> MutedParagraph("This account isn't linked to a doctor record yet. Please contact your hospital admin.")
            s.loading || (!s.visitsLoaded && !s.visitsFailed) -> LoadingState("Loading your day")
            s.error != null || s.visitsFailed -> MutedParagraph("We couldn't load your appointments. Check your connection.")
            rows.isEmpty() -> EmptyState(Mdi.CalendarCheckOutline, "No appointments today", "Appointments assigned to you will appear here, and in My Queue once patients check in.")
            else -> {
                if (counts.inQueue + counts.held > 0) {
                    // Shortcut to My Queue, styled as the reference QueueSummaryCard.
                    val shape = AfyaShape.card
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .pressable(shape, onClick = onOpenQueue)
                            .background(Afya.colors.surface)
                            .border(1.dp, Afya.colors.border, shape)
                            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Icon(Mdi.AccountGroup, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.lg))
                        Column(Modifier.weight(1f)) {
                            Text("My Queue", style = AfyaType.eyebrow, color = Afya.colors.brandText)
                            Text("${counts.waiting} waiting · ${counts.called} called · ${counts.held} held", style = AfyaType.supporting, color = Afya.colors.muted)
                        }
                        Icon(Mdi.ChevronRight, null, tint = Afya.colors.muted, modifier = Modifier.size(IconSize.md))
                    }
                }
                RowStack {
                    rows.forEach { row ->
                        StaffRow(
                            row.queueNumber, row.patientName, rowContext(s.serviceName(row.visit.serviceId), doctor?.name),
                            rowTime(row.visit.scheduledAt), row.status,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Patients checked in for this doctor today, in queue order, with the same
 * actions as staff, but only on entries assigned to this doctor (rules
 * enforce it). "Any available doctor" patients stay with staff.
 */
@Composable
fun DoctorQueueScreen(vm: QueueBoardViewModel, chrome: AreaChrome) {
    val s by vm.state.collectAsStateWithLifecycle()
    val active = QueueRules.inOrder(QueueRules.active(s.entries))
    val counts = StaffViews.counts(s.entries)
    val waiting = QueueRules.callOrder(s.entries)
    val controls = rememberQueueControls(vm.membership) { e, a, h -> vm.act(e, a, h) }
    MessageHost(s.message, vm::consumeMessage) {
        AfyaScreen(
            footer = {
                CallNextButton(
                    calling = s.busy == "next:mine", enabled = waiting.isNotEmpty() && s.busy == null,
                    nobodyHint = "Nobody is waiting for you", onClick = { vm.callNextOfMine() }, waitingCount = waiting.size,
                )
            },
        ) {
            AppTopBar("My Queue", chrome.initials, chrome.onBell, chrome.onProfile, subtitle = "Patients checked in for you today.", large = true)
            Note("${counts.waiting} waiting · ${counts.called} called · ${counts.held} held · ${counts.inService} in service · ${counts.completed} done")
            when {
                vm.membership.doctorId == null -> MutedParagraph("This account isn't linked to a doctor record yet. Please contact your hospital admin.")
                s.loading -> LoadingState("Loading your queue")
                s.error != null -> MutedParagraph("We couldn't load your queue. Check your connection.")
                active.isEmpty() -> CenteredNote("Nobody is waiting for you right now.")
                else -> RowStack {
                    active.forEach { e -> OperableQueueRow(e, s.context(e), controls, busy = s.busy == e.id, enabled = s.busy == null) }
                }
            }
        }
    }
    controls.overlays()
}

/**
 * Weekly hours (set by the hospital) and the doctor's own time off. Whole
 * days only; booking hides those days for this doctor.
 */
@Composable
fun DoctorScheduleScreen(vm: DoctorScheduleViewModel, chrome: AreaChrome) {
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val days = remember { TimeOff.choosableDays(Dates.today(), TimeOff.DOCTOR_DAYS_AHEAD) }
    var day by rememberSaveable { mutableStateOf(days.first().toString()) }
    var kind by rememberSaveable { mutableStateOf(AbsenceKind.Leave) }
    var removing by remember { mutableStateOf<com.afyaqueue.app.domain.model.DoctorAbsence?>(null) }

    AfyaScreen {
        AppTopBar("Schedule", chrome.initials, chrome.onBell, chrome.onProfile, subtitle = "Your weekly hours and time off.", large = true)
        when (val l = state) {
            Load.Loading -> LoadingState("Loading your schedule")
            is Load.Failed -> MutedParagraph(l.message)
            is Load.Ready -> {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionHeader("Weekly hours")
                    val byDay = l.value.windows.groupBy { it.dayOfWeek }.toSortedMap()
                    if (byDay.isEmpty()) {
                        Note("No weekly hours are set. Patients can't book you until the hospital adds them.")
                    } else {
                        Column(
                            Modifier.outlinedTile().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            byDay.forEach { (d, windows) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                    Text(if (Weekdays.isValid(d)) Weekdays.name(d) else "Day $d", style = AfyaType.bodyStrong, color = Afya.colors.foreground, modifier = Modifier.weight(1f))
                                    Text(
                                        windows.sortedBy { it.startMinutes }.joinToString(", ") { "${Dates.minutesLabel(it.startMinutes)}–${Dates.minutesLabel(it.endMinutes)}" },
                                        style = AfyaType.supporting, color = Afya.colors.muted,
                                    )
                                }
                            }
                        }
                    }
                    Text("Weekly hours are managed by the hospital.", style = AfyaType.caption, color = Afya.colors.muted)
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionHeader("Time off")
                    if (l.value.absences.isEmpty()) Note("No time off planned.")
                    l.value.absences.forEach { a ->
                        Row(
                            Modifier.outlinedTile().padding(horizontal = Spacing.lg, vertical = Spacing.itemGap),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(TimeOff.label(a), style = AfyaType.bodyStrong, color = Afya.colors.foreground)
                                Text(a.kind.label, style = AfyaType.supporting, color = Afya.colors.muted)
                            }
                            if (TimeOff.doctorCanRemove(a)) {
                                // HeroUI ghost sm, danger label.
                                Box(
                                    Modifier
                                        .heightIn(min = Sizes.buttonSmall)
                                        .pressable(AfyaShape.buttonPill, enabled = !busy) { removing = a }
                                        .padding(horizontal = Spacing.md)
                                        .semantics { contentDescription = "Remove time off on ${TimeOff.label(a)}" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "Remove",
                                        style = AfyaType.supporting.copy(fontWeight = FontWeight.Medium),
                                        color = if (busy) Afya.colors.muted else Afya.colors.danger,
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    SectionHeader("Add time off")
                    ChoiceChips(days.map { it.toString() to Dates.shortDate(it) }, day, { day = it })
                    ChoiceChips(AbsenceKind.entries.map { it to it.label }, kind, { kind = it })
                    SecondaryButton(if (busy) "Saving…" else "Add whole day off", { vm.addDayOff(java.time.LocalDate.parse(day), kind) }, enabled = !busy)
                }
            }
        }
    }
    removing?.let { a ->
        ConfirmDialog("Remove this time off?", "Patients can book ${TimeOff.label(a)} again.", "Remove", { vm.remove(a.id) }, { removing = null })
    }
    error?.let { MessageDialog("Couldn't update your schedule", it) { vm.clearError() } }
}

@Composable
fun DoctorProfileScreen(vm: DoctorScheduleViewModel, membership: Membership, chrome: AreaChrome) {
    val doctor by vm.doctor.collectAsStateWithLifecycle()
    val s by container().session.state.collectAsStateWithLifecycle()
    val name = doctor?.name ?: s.user?.displayName.orEmpty()
    val hospital = s.hospitalName(membership.hospitalId)
    val label = listOf("Doctor", hospital).filter { it.isNotBlank() }.joinToString(" · ")
    AfyaScreen {
        AppTopBar("Profile", chrome.initials, chrome.onBell, null, large = true)
        AccountSummary(initialsFrom(withoutTitle(name), s.user?.email.orEmpty()), name, doctor?.specialty ?: s.user?.email.orEmpty(), label)
        AccountSection(label)
    }
}
