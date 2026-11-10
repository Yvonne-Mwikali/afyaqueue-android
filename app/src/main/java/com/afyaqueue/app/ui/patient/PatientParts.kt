package com.afyaqueue.app.ui.patient

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.usecase.DayAvailability
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.theme.Afya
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

/** Two weeks of days; days without a free slot are dimmed but still choosable. */
@Composable
fun DateStrip(days: List<DayAvailability>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        days.forEachIndexed { index, day ->
            val isSelected = index == selected
            val shape = RoundedCornerShape(18.dp)
            val weekday = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            Column(
                Modifier
                    .width(60.dp)
                    .clip(shape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .border(BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else Afya.colors.border), shape)
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .alpha(if (day.hasAvailability || isSelected) 1f else 0.45f)
                    .padding(vertical = Spacing.md)
                    .semantics {
                        this.selected = isSelected
                        contentDescription = "${Dates.longDate(day.date)}${if (day.hasAvailability) "" else ", fully booked"}"
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                Text(weekday, style = MaterialTheme.typography.labelSmall, color = if (isSelected) fg else Afya.colors.muted)
                Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = fg)
            }
        }
    }
}

/** Times for one day; taken ones are shown struck through and can't be chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeSlotGrid(day: DayAvailability, selected: Int?, onSelect: (Int) -> Unit) {
    if (day.slots.isEmpty()) {
        Note("No times on this day. Choose another date.")
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        day.slots.forEach { slot ->
            val isSelected = slot.start == selected
            val shape = RoundedCornerShape(14.dp)
            val label = Dates.time(Dates.at(day.date, slot.start))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    !slot.available -> Afya.colors.muted
                    else -> MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (slot.available) null else TextDecoration.LineThrough,
                modifier = Modifier
                    .width(96.dp)
                    .heightIn(min = 44.dp)
                    .clip(shape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else if (slot.available) MaterialTheme.colorScheme.surface else Afya.colors.surfaceTertiary)
                    .border(BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else Afya.colors.border), shape)
                    .clickable(enabled = slot.available, role = Role.RadioButton) { onSelect(slot.start) }
                    .padding(vertical = Spacing.md)
                    .semantics { contentDescription = if (slot.available) label else "$label, taken" },
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
