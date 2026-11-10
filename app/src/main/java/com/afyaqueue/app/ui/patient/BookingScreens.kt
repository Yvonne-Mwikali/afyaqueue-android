package com.afyaqueue.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.navigation.toTab
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.appViewModel
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SectionHeader
import com.afyaqueue.app.ui.components.SummaryBox
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing

/**
 * Booking, and rescheduling (`rescheduleId`): the same date and time steps.
 * Rescheduling moves that appointment; it never books a second one.
 */
@Composable
fun BookScreen(nav: NavHostController, serviceId: String?, doctorId: String?, rescheduleId: String?) {
    val key = rescheduleId?.let { "reschedule:$it" } ?: "book:$serviceId:$doctorId"
    val vm = appViewModel(key) { BookingViewModel(it, serviceId, doctorId, rescheduleId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val rescheduling = rescheduleId != null
    val title = if (rescheduling) "Reschedule Appointment" else "Book Appointment"

    LaunchedEffect(ui.doneId) {
        ui.doneId?.let { id ->
            nav.navigate(PatientRoutes.confirmed(id, rescheduling)) {
                // The confirmation replaces the flow; Back doesn't return to it.
                popUpTo(if (rescheduling) PatientRoutes.RESCHEDULE else PatientRoutes.BOOK) { inclusive = true }
            }
        }
    }

    val setup = (ui.setup as? Load.Ready)?.value
    val day = setup?.days?.getOrNull(ui.selectedDay)
    val start = if (day != null && ui.selectedSlot != null) Dates.at(day.date, ui.selectedSlot!!) else null

    Box(Modifier.fillMaxSize()) {
        AfyaScreen(
            header = { ScreenHeader(title, { nav.popBackStack() }) },
            footer = if (setup != null) {
                {
                    ui.error?.let { Note(it, error = true) }
                    PrimaryButton(
                        if (rescheduling) "Confirm New Time" else "Confirm Booking",
                        vm::submit,
                        icon = if (rescheduling) Icons.Rounded.EventRepeat else Icons.Rounded.CalendarMonth,
                        enabled = start != null && !ui.submitting,
                        loading = ui.submitting,
                    )
                }
            } else null,
        ) {
            when (val s = ui.setup) {
                Load.Loading -> LoadingState("Loading available times")
                is Load.Failed -> {
                    EmptyState(Icons.Rounded.EventBusy, s.message)
                    TextLink("Try again", vm::load)
                }
                is Load.Ready -> {
                    val b = s.value
                    val duration = b.moving?.durationMinutes ?: b.service.durationMinutes
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Afya.colors.surfaceSecondary, MaterialTheme.shapes.medium)
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        IconTile(serviceIcon(b.service.icon), size = 40.dp, pink = b.service.tint == "pink")
                        Column(Modifier.weight(1f)) {
                            Text("${b.service.name} · $duration min", style = MaterialTheme.typography.titleSmall)
                            Text(b.doctor?.let { "${it.name} · ${it.specialty}" } ?: "Any available doctor", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                        if (!rescheduling) TextLink("Change") { nav.popBackStack() }
                    }
                    if (b.moving != null) {
                        Note("Currently ${Dates.longDate(b.moving.scheduledAt)} · ${Dates.time(b.moving.scheduledAt)}. Choose a new time.")
                    }
                    if (b.days.none { it.hasAvailability }) {
                        EmptyState(Icons.Rounded.EventBusy, "No availability in the next two weeks.", "Try another doctor, or check back later.")
                    } else {
                        SectionHeader("Select a Date")
                        Text(Dates.monthYear(b.days[ui.selectedDay].date), style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        DateStrip(b.days, ui.selectedDay, vm::selectDay)
                        SectionHeader("Select a Time")
                        TimeSlotGrid(b.days[ui.selectedDay], ui.selectedSlot, vm::selectSlot)
                        val end = start?.plusSeconds(duration * 60L)
                        SummaryBox(
                            listOf(
                                Icons.Rounded.CalendarMonth to "${Dates.longDate(b.days[ui.selectedDay].date)} · " +
                                    if (start != null && end != null) "${Dates.time(start)} – ${Dates.time(end)}" else "choose a time",
                                Icons.Rounded.LocationOn to (b.doctor?.facility?.takeIf { it.isNotBlank() }?.let { "In-clinic visit · $it" } ?: "In-clinic visit"),
                            )
                        )
                    }
                }
            }
        }
        if (ui.submitting) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                LoadingState(if (rescheduling) "Moving your appointment" else "Confirming your appointment")
            }
        }
    }
}

/** After saving: booked, or moved to a new time. No queue entry exists yet (rule 9). */
@Composable
fun BookingConfirmedScreen(nav: NavHostController, appointmentId: String, rescheduled: Boolean) {
    val vm = appViewModel { PatientViewModel(it) }
    val appointments by vm.appointments.collectAsStateWithLifecycle()
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val appointment = (appointments as? Load.Ready)?.value?.firstOrNull { it.id == appointmentId }
    LaunchedEffect(appointment?.hospitalId) { appointment?.let { vm.ensureCatalogs(listOf(it.hospitalId)) } }
    val catalog = (appointment?.let { catalogs[it.hospitalId] } as? Load.Ready)?.value
    val service = catalog?.service(appointment?.serviceId)

    AfyaScreen(footer = {
        PrimaryButton("Back to Home", { nav.toTab(Routes.P_HOME) })
        GhostButton("View Appointment", {
            nav.toTab(Routes.P_APPOINTMENTS)
            nav.navigate(PatientRoutes.appointment(appointmentId))
        })
    }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Icon(Icons.Rounded.CheckCircle, null, tint = Afya.colors.success, modifier = Modifier.size(72.dp))
            Text(if (rescheduled) "Appointment rescheduled" else "Appointment booked", style = MaterialTheme.typography.headlineSmall)
            if (appointment != null) {
                Text(service?.name ?: "Your appointment", style = MaterialTheme.typography.titleMedium)
                Note("${Dates.shortDate(appointment.scheduledAt)} · ${Dates.time(appointment.scheduledAt)}")
                Note(catalog?.doctor(appointment.doctorId)?.name ?: "Any available doctor")
            }
            Text(
                "Check in when you arrive to join the queue.",
                style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted, textAlign = TextAlign.Center,
            )
        }
        if (service != null) {
            SummaryBox(
                listOf(
                    Icons.Rounded.Timer to "${appointment?.durationMinutes ?: service.durationMinutes} min consultation",
                    Icons.Rounded.CalendarMonth to "Checking in on time keeps your scheduled priority.",
                )
            )
        }
    }
}
