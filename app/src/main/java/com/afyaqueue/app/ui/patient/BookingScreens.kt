package com.afyaqueue.app.ui.patient

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.navigation.finishFlow
import com.afyaqueue.app.navigation.toTab
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.appViewModel
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.TertiaryButton
import com.afyaqueue.app.ui.components.TextLink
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
import kotlinx.coroutines.launch

private val BOOKING_STEPS = listOf("Choose Doctor", "Date & Time", "Confirm")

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
        // One-shot: the result is consumed once, so recomposition (or this
        // screen lingering during its exit animation) never navigates again.
        vm.takeResult()?.let { id ->
            nav.navigate(PatientRoutes.confirmed(id, rescheduling)) {
                // The confirmation replaces the flow; Back doesn't return to it.
                popUpTo(if (rescheduling) PatientRoutes.RESCHEDULE else PatientRoutes.BOOK) { inclusive = true }
                launchSingleTop = true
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
                        icon = if (rescheduling) Mdi.CalendarSyncOutline else Mdi.CalendarCheckOutline,
                        enabled = start != null && !ui.submitting,
                        loading = ui.submitting,
                    )
                }
            } else null,
        ) {
            when (val s = ui.setup) {
                Load.Loading -> LoadingState("Loading available times")
                is Load.Failed -> {
                    Text(s.message, style = AfyaType.body, color = Afya.colors.muted)
                    TertiaryButton("Try again", vm::load)
                }
                is Load.Ready -> {
                    val b = s.value
                    val duration = b.moving?.durationMinutes ?: b.service.durationMinutes
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
                        if (b.moving != null) {
                            Text(
                                "Currently ${Dates.longDate(b.moving.scheduledAt)} · ${Dates.time(b.moving.scheduledAt)}. Choose a new time.",
                                style = AfyaType.supporting, color = Afya.colors.muted,
                            )
                        } else {
                            Stepper(BOOKING_STEPS, current = 1)
                        }
                        BookingContext(
                            icon = serviceIcon(b.service.icon),
                            pink = b.service.tint == "pink",
                            title = "${b.service.name} · $duration min",
                            doctorLabel = b.doctor?.let { "${it.name} · ${it.specialty}" } ?: "Any available doctor",
                            onChange = if (rescheduling) null else ({ nav.popBackStack(); Unit }),
                        )
                    }
                    if (b.days.none { it.hasAvailability }) {
                        Text("No availability in the next two weeks.", style = AfyaType.body, color = Afya.colors.muted)
                    } else {
                        val selectedDay = b.days[ui.selectedDay]
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                                Text(
                                    "Select a Date", style = AfyaType.sectionTitle, color = Afya.colors.foreground,
                                    modifier = Modifier
                                        .weight(1f)
                                        .alignByBaseline()
                                        .semantics { heading() },
                                )
                                Text(
                                    Dates.monthYear(selectedDay.date), style = AfyaType.supporting, color = Afya.colors.muted,
                                    modifier = Modifier.alignByBaseline(),
                                )
                            }
                            DateStrip(b.days, ui.selectedDay, vm::selectDay)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            Text(
                                "Select a Time", style = AfyaType.sectionTitle, color = Afya.colors.foreground,
                                modifier = Modifier.semantics { heading() },
                            )
                            TimeSlotGrid(selectedDay, ui.selectedSlot, vm::selectSlot)
                        }
                        val end = start?.plusSeconds(duration * 60L)
                        BookingSummary(
                            listOf(
                                Mdi.CalendarClockOutline to "${Dates.longDate(selectedDay.date)} · " +
                                    if (start != null && end != null) "${Dates.time(start)} – ${Dates.time(end)}" else "choose a time",
                                Mdi.MapMarkerOutline to (b.doctor?.facility?.takeIf { it.isNotBlank() }?.let { "In-clinic visit · $it" } ?: "In-clinic visit"),
                            )
                        )
                    }
                }
            }
        }
        if (ui.submitting) {
            // Covers the screen and blocks input while the time is reserved.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Afya.colors.background)
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = Spacing.xxl),
                contentAlignment = Alignment.Center,
            ) {
                LoadingState(
                    if (rescheduling) "Moving your appointment" else "Confirming your appointment",
                    message = "We're reserving your selected time.",
                    icon = if (rescheduling) Mdi.CalendarSyncOutline else Mdi.CalendarCheckOutline,
                )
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
    val doctor = catalog?.doctor(appointment?.doctorId)

    // Back leaves the finished flow too, instead of stepping into its middle.
    BackHandler { nav.finishFlow(Routes.P_HOME) }
    AfyaScreen(footer = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            // Terminal screen: both actions remove the whole flow (reference leaveFlow).
            PrimaryButton("Back to Home", { nav.finishFlow(Routes.P_HOME) })
            GhostButton("View Appointments", { nav.finishFlow(Routes.P_APPOINTMENTS) })
        }
    }) {
        SuccessState(
            if (rescheduled) "Appointment rescheduled" else "Appointment booked",
            Modifier.padding(top = Spacing.xl),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(service?.name ?: "Your appointment", style = AfyaType.cardPrimary, color = Afya.colors.foreground, textAlign = TextAlign.Center)
                    if (appointment != null) {
                        Text(
                            "${Dates.shortDate(appointment.scheduledAt)} · ${Dates.time(appointment.scheduledAt)}",
                            style = AfyaType.body, color = Afya.colors.muted, textAlign = TextAlign.Center,
                        )
                        Text(doctor?.name ?: "Any available doctor", style = AfyaType.body, color = Afya.colors.muted, textAlign = TextAlign.Center)
                    }
                    Text(
                        "Check in when you arrive to join the queue.",
                        style = AfyaType.supporting, color = Afya.colors.muted, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
                BookingSummary(
                    buildList {
                        add(Mdi.MapMarkerOutline to (doctor?.facility?.takeIf { it.isNotBlank() }?.let { "In-clinic visit · $it" } ?: "In-clinic visit"))
                        if (service != null) add(Mdi.TimerOutline to "${appointment?.durationMinutes ?: service.durationMinutes} min consultation")
                        add(Mdi.AccountClockOutline to "Checking in on time keeps your scheduled priority.")
                    }
                )
            }
        }
    }
}

/* ---------- Booking pieces (reference stepper, booking-summary, success-state) ---------- */

/** One-line progress (reference Stepper): small dot + label per step, joined by short lines. */
@Composable
private fun Stepper(steps: List<String>, current: Int) {
    val c = Afya.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Step ${current + 1} of ${steps.size}: ${steps.getOrElse(current) { "" }}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        steps.forEachIndexed { index, label ->
            val done = index < current
            val active = index == current
            if (index > 0) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(if (index <= current) c.brandVivid.copy(alpha = 0.5f) else c.separator),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .size(16.dp)
                        .then(
                            if (done || active) Modifier.background(c.accent, CircleShape)
                            else Modifier.background(c.surface, CircleShape).border(1.dp, c.separator, CircleShape)
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Icon(Mdi.Check, null, tint = c.onAccent, modifier = Modifier.size(10.dp))
                }
                Text(
                    label,
                    style = AfyaType.micro.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (active) c.brandText else c.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Context line at the top of booking (reference BookingContext): service, doctor choice and Change. */
@Composable
private fun BookingContext(icon: ImageVector, pink: Boolean, title: String, doctorLabel: String, onChange: (() -> Unit)?) {
    val c = Afya.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.surfaceSecondary, AfyaShape.tile)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconTile(icon, size = Sizes.tileSmall, pink = pink)
        Column(Modifier.weight(1f)) {
            Text(title, style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold), color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(doctorLabel, style = AfyaType.caption, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onChange != null) TextLink("Change", onChange)
    }
}

/** Compact "when and where" summary (reference BookingSummaryCard): 16dp icons, 14 text. */
@Composable
private fun BookingSummary(rows: List<Pair<ImageVector, String>>) {
    val c = Afya.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.surfaceSecondary, AfyaShape.tile)
            .padding(horizontal = 14.dp, vertical = Spacing.itemGap)
            .clearAndSetSemantics { contentDescription = "Appointment summary. " + rows.joinToString(". ") { it.second } },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        rows.forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
                Icon(icon, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.sm))
                Text(text, style = AfyaType.supporting, color = c.foreground, modifier = Modifier.weight(1f))
            }
        }
    }
}

private const val MARK_SIZE = 72f
private const val CHECK_STROKE = 5f

/**
 * Completion mark (reference SuccessMark, ~750ms): the orange circle settles
 * in with one small overshoot, the check draws on, then a single soft ring
 * pulses out. Final state immediately when motion is reduced.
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
        launch { check.animateTo(1f, tween(third, delayMillis = third, easing = Motion.standard)) }
        launch { pulse.animateTo(1f, tween(third * 2, delayMillis = third, easing = Motion.standard)) }
    }
    Box(Modifier.size(112.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(96.dp).background(c.brandSubtle, CircleShape))
        Box(
            Modifier
                .size(MARK_SIZE.dp)
                .graphicsLayer {
                    alpha = 0.5f * (1f - pulse.value)
                    val s = 1f + 0.45f * pulse.value
                    scaleX = s; scaleY = s
                }
                .border(2.dp, c.brandVivid.copy(alpha = 0.5f), CircleShape),
        )
        Box(
            Modifier
                .size(MARK_SIZE.dp)
                .graphicsLayer {
                    scaleX = circle.value; scaleY = circle.value
                    alpha = (circle.value * 1.6f - 0.6f).coerceIn(0f, 1f)
                }
                .background(Brush.linearGradient(listOf(c.ctaFrom, c.ctaTo)), CircleShape),
        ) {
            val onAccent = c.onAccent
            Canvas(Modifier.matchParentSize()) {
                val unit = size.width / MARK_SIZE
                val full = Path().apply {
                    moveTo(22f * unit, 37f * unit)
                    lineTo(32f * unit, 47f * unit)
                    lineTo(51f * unit, 27f * unit)
                }
                val measure = PathMeasure().apply { setPath(full, false) }
                val drawn = Path()
                measure.getSegment(0f, measure.length * check.value, drawn, true)
                drawPath(drawn, onAccent, style = Stroke(width = CHECK_STROKE * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Success/completion (reference SuccessState): animated mark, title, then the follow-up content fading in. */
@Composable
private fun SuccessState(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val reduce = reducedMotion()
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SuccessMark()
        FadeInAfter(if (reduce) 0 else Motion.SUCCESS / 2, reduce) {
            Text(
                title,
                style = AfyaType.cardTitle,
                color = Afya.colors.foreground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
            )
        }
        FadeInAfter(if (reduce) 0 else Motion.SUCCESS, reduce) { content() }
    }
}

/** Reanimated `FadeIn.delay(d).duration(base)` on first composition. */
@Composable
private fun FadeInAfter(delay: Int, reduce: Boolean, content: @Composable () -> Unit) {
    val visible = remember { MutableTransitionState(reduce).apply { targetState = true } }
    AnimatedVisibility(visible, enter = fadeIn(tween(Motion.BASE, delayMillis = delay, easing = Motion.standard))) {
        content()
    }
}
