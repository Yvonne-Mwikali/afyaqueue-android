package com.afyaqueue.app.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.StaffQueueEntry
import com.afyaqueue.app.domain.usecase.CallRules
import com.afyaqueue.app.domain.usecase.CallTarget
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.HoldReason
import com.afyaqueue.app.domain.usecase.QueueAction
import com.afyaqueue.app.domain.usecase.QueueRules
import com.afyaqueue.app.ui.common.Intents
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaSheet
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.SheetAction
import com.afyaqueue.app.ui.components.StatusPill
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.Instant

/** Staff-facing status label and tone; null status = booked, not checked in (reference: staff-queue-row.tsx). */
fun staffStatus(status: QueueStatus?): Pair<String, Tone> = when (status) {
    null -> "Not checked in" to Tone.Neutral
    QueueStatus.Waiting, QueueStatus.Next -> "Waiting" to Tone.Accent
    QueueStatus.Called -> "Called" to Tone.Warning
    QueueStatus.InService -> "In Service" to Tone.Success
    QueueStatus.Completed -> "Completed" to Tone.Muted
    QueueStatus.OnHold -> "On hold" to Tone.Warning
    QueueStatus.Held -> "Held" to Tone.Warning
    QueueStatus.NoShow -> "No show" to Tone.Muted
    QueueStatus.Delayed -> "Delayed" to Tone.Warning
}

/** "Called 2 times · last called 3 min ago" for called/held rows. */
fun callNote(entry: StaffQueueEntry, now: Instant = Instant.now()): String? {
    if (entry.status != QueueStatus.Called && entry.status != QueueStatus.Held) return null
    val parts = mutableListOf<String>()
    if (entry.status == QueueStatus.Held) parts += "On hold"
    if (entry.callCount > 1) parts += "Called ${entry.callCount} times"
    entry.lastCalledAt?.let {
        val minutes = (now.toEpochMilli() - it.toEpochMilli()) / 60_000
        parts += if (minutes < 1) "last called just now" else "last called $minutes min ago"
    }
    return parts.joinToString(" · ").ifBlank { null }
}

fun StaffQueueEntry.callTarget() = CallTarget(appointmentId, id, queueNumber, patientId, patientName, patientPhone)

/** Queue number in a peach tile ("–" before check-in). */
@Composable
fun QueueNumberBadge(number: Int?) {
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Afya.colors.brandSubtle)
            .semantics { contentDescription = if (number == null) "No queue number yet" else "Number $number" },
        contentAlignment = Alignment.Center,
    ) {
        Text(number?.toString() ?: "–", style = MaterialTheme.typography.titleSmall, color = Afya.colors.onBrandSubtle)
    }
}

/**
 * One patient in a staff list: number tile, name, context, status and time,
 * an optional primary action and "⋯" for the rest (reference: StaffQueueRow).
 */
@Composable
fun StaffRow(
    queueNumber: Int?,
    name: String,
    context: String,
    time: String,
    status: QueueStatus?,
    note: String? = null,
    actionLabel: String? = null,
    actionBusy: Boolean = false,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val (label, tone) = staffStatus(status)
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Afya.colors.border, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.md, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        QueueNumberBadge(queueNumber)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name.ifBlank { "Patient" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(context, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Afya.colors.brandText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusPill(label, tone)
            if (time.isNotBlank()) Text(time, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
        }
        if (actionLabel != null && onAction != null) {
            FilledTonalButton(
                onClick = onAction,
                enabled = actionEnabled && !actionBusy,
                modifier = Modifier.heightIn(min = 40.dp),
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Afya.colors.brandSubtle, contentColor = Afya.colors.onBrandSubtle),
            ) {
                if (actionBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Afya.colors.onBrandSubtle)
                else Text(actionLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        if (onMore != null) {
            IconButton(onClick = onMore, modifier = Modifier.semantics { contentDescription = "More actions for ${name.ifBlank { "patient" }}" }) {
                Icon(Icons.Rounded.MoreHoriz, null)
            }
        }
    }
}

/**
 * "Call patient": dialer (ACTION_DIAL) with the callback number, then a
 * callLogs record (best effort). Never changes the queue; never claims the
 * call connected. Explains a missing number or a phone that can't call.
 */
class CallPatientHandler(val call: (CallTarget) -> Unit, val dialog: @Composable () -> Unit)

@Composable
fun rememberCallPatient(membership: Membership): CallPatientHandler {
    val c = container()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var problem by remember { mutableStateOf<Pair<String, String>?>(null) }
    return CallPatientHandler(
        call = { target ->
            val name = target.patientName.ifBlank { "This patient" }
            when {
                CallRules.dialNumber(target.patientPhone) == null ->
                    problem = "No phone number" to "$name hasn't added a phone number. Try calling them in the queue instead."
                !Intents.dial(context, target.patientPhone) ->
                    problem = "Couldn't start the call" to "This phone can't place calls. The number is ${target.patientPhone}."
                else -> scope.launch {
                    // Only once the dialer opened. A failed record doesn't stop the call.
                    runCatching { c.staffQueues.logCallAttempt(membership.hospitalId, target, membership.role) }
                }
            }
        },
        dialog = { problem?.let { (t, m) -> MessageDialog(t, m) { problem = null } } },
    )
}

/**
 * Contextual queue actions for staff and doctor screens: the likeliest next
 * step on the row, the rest (and Call patient) in a sheet behind "⋯".
 * Hold asks for a reason; No Show asks to confirm.
 */
class QueueControls(
    val primaryFor: (StaffQueueEntry) -> QueueAction?,
    val openMenu: (StaffQueueEntry) -> Unit,
    val run: (StaffQueueEntry, QueueAction) -> Unit,
    val overlays: @Composable () -> Unit,
)

@Composable
fun rememberQueueControls(membership: Membership, onAction: (StaffQueueEntry, QueueAction, HoldReason?) -> Unit): QueueControls {
    val caller = rememberCallPatient(membership)
    var menuFor by remember { mutableStateOf<StaffQueueEntry?>(null) }
    var holding by remember { mutableStateOf<StaffQueueEntry?>(null) }
    var noShow by remember { mutableStateOf<StaffQueueEntry?>(null) }
    val run: (StaffQueueEntry, QueueAction) -> Unit = { entry, action ->
        when (action) {
            QueueAction.Hold -> holding = entry
            QueueAction.NoShow -> noShow = entry
            else -> onAction(entry, action, null)
        }
    }
    return QueueControls(
        primaryFor = { QueueRules.actionsFor(it).first },
        openMenu = { menuFor = it },
        run = run,
        overlays = {
            caller.dialog()
            menuFor?.let { entry ->
                val secondary = QueueRules.actionsFor(entry).second
                AfyaSheet(
                    "#${entry.queueNumber} · ${entry.patientName.ifBlank { "Patient" }}", { menuFor = null },
                    description = if (entry.callCount > 1) "Called ${entry.callCount} times" else null,
                ) {
                    // A phone call only: the queue doesn't change.
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Afya.colors.brandSubtle)
                            .clickable(role = Role.Button) { menuFor = null; caller.call(entry.callTarget()) }
                            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
                            .semantics { contentDescription = if (entry.patientPhone.isNotBlank()) "Call patient on ${entry.patientPhone}. Opens your phone's dialer; the queue doesn't change." else "Call patient. No phone number on file" },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Icon(Icons.Rounded.Phone, null, tint = if (entry.patientPhone.isNotBlank()) Afya.colors.brandVivid else Afya.colors.muted)
                        Column {
                            Text("Call patient", style = MaterialTheme.typography.titleSmall)
                            Text(entry.patientPhone.ifBlank { "No phone number on file" }, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                    }
                    secondary.forEach { action ->
                        SheetAction(action.label, { menuFor = null; run(entry, action) }, destructive = action == QueueAction.NoShow)
                    }
                }
            }
            holding?.let { entry ->
                var reason by remember(entry.id) { mutableStateOf(HoldReason.NotPresent) }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { holding = null },
                    title = { Text("Put #${entry.queueNumber} on hold?") },
                    text = {
                        Column {
                            Text("Their number is kept; others are called meanwhile.", style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted)
                            HoldReason.entries.forEach { r ->
                                Row(
                                    Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { reason = r },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = reason == r, onClick = { reason = r })
                                    Text(r.label)
                                }
                            }
                        }
                    },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { holding = null; onAction(entry, QueueAction.Hold, reason) }) { Text("Put on Hold") } },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { holding = null }) { Text("Cancel") } },
                )
            }
            noShow?.let { entry ->
                ConfirmDialog(
                    "Mark #${entry.queueNumber} as no-show?",
                    "They leave the queue and the visit is recorded as missed. This can't be undone.",
                    "No Show", { onAction(entry, QueueAction.NoShow, null) }, { noShow = null },
                    dismissLabel = "Keep in queue",
                )
            }
        },
    )
}

/** Row text: service · doctor (or Any available doctor) and the appointment time. */
fun rowContext(serviceName: String, doctorName: String?): String = "$serviceName · ${doctorName ?: "Any available doctor"}"

fun rowTime(at: Instant?): String = at?.let { Dates.time(it) }.orEmpty()

/** Operable queue row (staff Queue and doctor My Queue). */
@Composable
fun OperableQueueRow(entry: StaffQueueEntry, context: String, controls: QueueControls, busy: Boolean, enabled: Boolean) {
    val primary = controls.primaryFor(entry)
    StaffRow(
        queueNumber = entry.queueNumber, name = entry.patientName, context = context,
        time = listOfNotNull(rowTime(entry.scheduledAt).ifBlank { null }, if (entry.scheduledPriority) null else "Late").joinToString(" · "),
        status = entry.status, note = callNote(entry),
        actionLabel = primary?.label, actionBusy = busy, actionEnabled = enabled,
        onAction = primary?.let { { controls.run(entry, it) } },
        // Always available: Call patient lives in the sheet too.
        onMore = { controls.openMenu(entry) },
    )
}
