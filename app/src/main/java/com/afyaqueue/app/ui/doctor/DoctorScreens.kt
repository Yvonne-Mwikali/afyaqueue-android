package com.afyaqueue.app.ui.doctor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.FormatListNumbered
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.AbsenceKind
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.initialsFrom
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.QueueRules
import com.afyaqueue.app.domain.usecase.StaffViews
import com.afyaqueue.app.domain.usecase.TimeOff
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.components.SectionHeader
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.staff.AccountSection
import com.afyaqueue.app.ui.staff.AccountSummary
import com.afyaqueue.app.ui.staff.MessageHost
import com.afyaqueue.app.ui.staff.OperableQueueRow
import com.afyaqueue.app.ui.staff.QueueBoardViewModel
import com.afyaqueue.app.ui.staff.StaffRow
import com.afyaqueue.app.ui.staff.rememberQueueControls
import com.afyaqueue.app.ui.staff.rowContext
import com.afyaqueue.app.ui.staff.rowTime
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing

private val WEEKDAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

/** The doctor's appointments today (theirs only), with live queue status. */
@Composable
fun DoctorTodayScreen(vm: QueueBoardViewModel, chrome: AreaChrome, onOpenQueue: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val doctor = s.doctors.firstOrNull { it.id == vm.membership.doctorId }
    val name = doctor?.name ?: "Doctor"
    val rows = StaffViews.roster(s.visits, s.entries)
    val counts = StaffViews.counts(s.entries)
    AfyaScreen {
        AppTopBar("${Dates.greeting()}, $name", chrome.initials, chrome.onBell, chrome.onProfile, subtitle = doctor?.specialty ?: "Your appointments today.")
        when {
            vm.membership.doctorId == null -> Note("This account isn't linked to a doctor record yet. Please contact your hospital admin.")
            s.loading || (!s.visitsLoaded && !s.visitsFailed) -> LoadingState("Loading your day")
            s.error != null || s.visitsFailed -> Note("We couldn't load your appointments. Check your connection.", error = true)
            rows.isEmpty() -> EmptyState(Icons.Rounded.EventAvailable, "No appointments are assigned to you today.")
            else -> {
                if (counts.inQueue + counts.held > 0) {
                    AfyaCard(onClick = onOpenQueue, padding = Spacing.md) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${counts.waiting} waiting · ${counts.called} called · ${counts.held} held", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            TextLink("My Queue", onOpenQueue)
                        }
                    }
                }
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
                PrimaryButton(
                    if (s.busy == "next:mine") "Calling…" else "Call Next", { vm.callNextOfMine() }, icon = Icons.Rounded.Campaign,
                    enabled = waiting.isNotEmpty() && s.busy == null, loading = s.busy == "next:mine",
                )
                if (waiting.isEmpty()) Note("Nobody is waiting for you", Modifier.fillMaxWidth())
            },
        ) {
            AppTopBar("My Queue", chrome.initials, chrome.onBell, chrome.onProfile, subtitle = "Patients checked in for you today.", large = true)
            Note("${counts.waiting} waiting · ${counts.called} called · ${counts.held} held · ${counts.inService} in service · ${counts.completed} done")
            when {
                vm.membership.doctorId == null -> Note("This account isn't linked to a doctor record yet. Please contact your hospital admin.")
                s.loading -> LoadingState("Loading your queue")
                s.error != null -> Note("We couldn't load your queue. Check your connection.", error = true)
                active.isEmpty() -> EmptyState(Icons.Rounded.FormatListNumbered, "Nobody is waiting for you right now.")
                else -> active.forEach { e -> OperableQueueRow(e, s.context(e), controls, busy = s.busy == e.id, enabled = s.busy == null) }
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
            is Load.Failed -> Note(l.message, error = true)
            is Load.Ready -> {
                SectionHeader("Weekly hours")
                val byDay = l.value.windows.groupBy { it.dayOfWeek }.toSortedMap()
                if (byDay.isEmpty()) {
                    Note("No weekly hours are set. Patients can't book you until the hospital adds them.")
                } else {
                    AfyaCard(padding = Spacing.md) {
                        byDay.forEach { (d, windows) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(WEEKDAYS.getOrElse(d) { "Day $d" }, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    windows.joinToString(", ") { "${Dates.minutesLabel(it.startMinutes)}–${Dates.minutesLabel(it.endMinutes)}" },
                                    style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted,
                                )
                            }
                        }
                    }
                }
                Note("Weekly hours are managed by the hospital.")

                SectionHeader("Time off")
                if (l.value.absences.isEmpty()) Note("No time off planned.")
                l.value.absences.forEach { a ->
                    AfyaCard(padding = Spacing.md) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            Icon(Icons.Rounded.EventBusy, null, tint = Afya.colors.brandVivid)
                            Column(Modifier.weight(1f)) {
                                Text(TimeOff.label(a), style = MaterialTheme.typography.titleSmall)
                                Text(a.kind.label, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                            }
                            if (TimeOff.doctorCanRemove(a)) {
                                androidx.compose.material3.TextButton(onClick = { removing = a }, enabled = !busy) {
                                    Text("Remove", color = Afya.colors.danger)
                                }
                            }
                        }
                    }
                }

                SectionHeader("Add time off")
                ChoiceChips(days.map { it.toString() to Dates.shortDate(it) }, day, { day = it })
                ChoiceChips(AbsenceKind.entries.map { it to it.label }, kind, { kind = it })
                SecondaryButton(if (busy) "Saving…" else "Add whole day off", { vm.addDayOff(java.time.LocalDate.parse(day), kind) }, enabled = !busy)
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
        AccountSummary(initialsFrom(name, s.user?.email.orEmpty()), name, doctor?.specialty ?: s.user?.email.orEmpty(), label)
        AccountSection(label)
    }
}
