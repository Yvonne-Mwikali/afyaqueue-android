package com.afyaqueue.app.ui.patient

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.usecase.DayAvailability
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.components.bleedHorizontally
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Spacing
import java.time.format.TextStyle
import java.util.Locale

fun AppointmentStatus.tone(): Tone = when (this) {
    AppointmentStatus.Booked -> Tone.Neutral
    AppointmentStatus.CheckedIn -> Tone.Success
    AppointmentStatus.Waiting -> Tone.Accent
    AppointmentStatus.Delayed -> Tone.Warning
    else -> Tone.Muted
}

fun QueueStatus.tone(): Tone = when (this) {
    QueueStatus.Called, QueueStatus.InService -> Tone.Success
    QueueStatus.Held, QueueStatus.OnHold, QueueStatus.Delayed -> Tone.Warning
    QueueStatus.Completed, QueueStatus.NoShow -> Tone.Muted
    else -> Tone.Accent
}

/** Patient-facing wording for a queue status. */
fun QueueStatus.patientLabel(): String = when (this) {
    QueueStatus.Waiting, QueueStatus.Next -> "Waiting"
    QueueStatus.Called -> "It's your turn"
    QueueStatus.InService -> "In service"
    QueueStatus.Held, QueueStatus.OnHold -> "Place held"
    QueueStatus.Delayed -> "Delayed by clinic"
    QueueStatus.Completed -> "Completed"
    QueueStatus.NoShow -> "Missed"
}

/**
 * Two weeks of compact 48x60 date cards (reference DateStrip), bleeding to
 * the screen edges. Selected = orange CTA gradient, fading in; days without
 * a free slot are dimmed but still choosable.
 */
@Composable
fun DateStrip(days: List<DayAvailability>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .bleedHorizontally(Spacing.gutter)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        days.forEachIndexed { index, day ->
            val isSelected = index == selected
            val locale = Locale.getDefault()
            DateCard(
                weekday = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                dayOfMonth = day.date.dayOfMonth.toString(),
                month = day.date.month.getDisplayName(TextStyle.SHORT, locale),
                selected = isSelected,
                available = day.hasAvailability,
                description = "${Dates.longDate(day.date)}${if (day.hasAvailability) "" else ", no availability"}",
            ) { onSelect(index) }
        }
    }
}

@Composable
private fun DateCard(
    weekday: String,
    dayOfMonth: String,
    month: String,
    selected: Boolean,
    available: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    val c = Afya.colors
    val fill by animateFloatAsState(if (selected) 1f else 0f, tween(Motion.FAST, easing = Motion.standard), label = "date-fill")
    val ink by animateColorAsState(if (selected) c.onAccent else c.foreground, tween(Motion.FAST), label = "date-ink")
    val quiet by animateColorAsState(if (selected) c.onAccent else c.muted, tween(Motion.FAST), label = "date-quiet")
    Box(
        Modifier
            .size(width = 48.dp, height = 60.dp)
            .alpha(if (available || selected) 1f else 0.4f)
            .pressable(AfyaShape.tileSmall, role = Role.RadioButton, pressedScale = 0.95f, onClick = onClick)
            .background(c.surfaceSecondary)
            .semantics {
                this.selected = selected
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = fill }
                .background(Brush.linearGradient(listOf(c.ctaFrom, c.ctaTo))),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(weekday, style = AfyaType.micro, color = quiet, maxLines = 1)
            Text(dayOfMonth, style = AfyaType.itemTitle, color = ink, maxLines = 1)
            Text(month, style = AfyaType.micro, color = quiet, maxLines = 1)
        }
    }
}

/**
 * Time pills for one day (reference TimeSlotGrid): 4 per row (3 on compact
 * layouts), 40dp cream pills; selected = orange gradient, taken = faded and
 * struck through, not choosable.
 */
@Composable
fun TimeSlotGrid(day: DayAvailability, selected: Int?, onSelect: (Int) -> Unit) {
    if (day.slots.none { it.available }) {
        Text(
            "No times left on this day. Please choose another date.",
            style = AfyaType.supporting,
            color = Afya.colors.muted,
        )
        return
    }
    val compact = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value } / LocalDensity.current.fontScale < 400
    val columns = if (compact) 3 else 4
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        day.slots.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                row.forEach { slot ->
                    TimePill(
                        label = Dates.time(Dates.at(day.date, slot.start)),
                        selected = slot.start == selected,
                        available = slot.available,
                        modifier = Modifier.weight(1f),
                    ) { onSelect(slot.start) }
                }
                // Keep the last row's pills the same width as full rows.
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TimePill(label: String, selected: Boolean, available: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Afya.colors
    val fill by animateFloatAsState(if (selected) 1f else 0f, tween(Motion.FAST, easing = Motion.standard), label = "slot-fill")
    val ink by animateColorAsState(
        when {
            selected -> c.onAccent
            available -> c.foreground
            else -> c.muted
        },
        tween(Motion.FAST), label = "slot-ink",
    )
    Box(
        modifier
            .heightIn(min = 40.dp)
            .alpha(if (available) 1f else 0.5f)
            .pressable(AfyaShape.tileSmall, enabled = available, role = Role.RadioButton, pressedScale = 0.95f, onClick = onClick)
            .background(c.surfaceSecondary)
            .semantics {
                this.selected = selected
                contentDescription = if (available) label else "$label, unavailable"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = fill }
                .background(Brush.horizontalGradient(listOf(c.ctaFrom, c.ctaTo))),
        )
        Text(
            label,
            style = AfyaType.supporting.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = ink,
            maxLines = 1,
            textDecoration = if (available) null else TextDecoration.LineThrough,
            modifier = Modifier.padding(horizontal = Spacing.xs),
        )
    }
}
