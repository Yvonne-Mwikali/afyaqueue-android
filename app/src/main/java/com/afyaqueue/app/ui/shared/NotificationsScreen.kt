package com.afyaqueue.app.ui.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.NotificationType
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.Area
import com.afyaqueue.app.domain.usecase.NotificationRules
import com.afyaqueue.app.domain.usecase.NotificationTarget
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.Instant

private fun iconFor(type: NotificationType) = when (type) {
    NotificationType.AppointmentBooked -> Icons.Rounded.EventAvailable
    NotificationType.AppointmentRescheduled -> Icons.Rounded.EventRepeat
    NotificationType.AppointmentAffected -> Icons.Rounded.EventBusy
    NotificationType.QueueCalled, NotificationType.QueueCalledAgain -> Icons.Rounded.Campaign
    NotificationType.QueueHeld -> Icons.Rounded.PauseCircleOutline
    NotificationType.QueueResumed -> Icons.Rounded.PlayCircleOutline
    NotificationType.PatientCheckedIn -> Icons.Rounded.HowToReg
}

/** Notification center, reachable from the bell in every area: Today / Earlier, newest first. */
@Composable
fun NotificationsScreen(area: Area, onBack: () -> Unit, open: (NotificationTarget) -> Unit) {
    val center = container().notificationCenter
    val inbox by center.inbox.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // Relative times are computed against when the screen opened.
    val now = remember { Instant.now() }
    var problem by remember { mutableStateOf<String?>(null) }

    AfyaScreen(header = { ScreenHeader("Notifications", onBack) }) {
        when {
            inbox.loading -> LoadingState("Loading notifications")
            inbox.failed -> EmptyState(Icons.Rounded.WifiOff, "Couldn't load notifications", "Check your connection and try again.", "Try again") { center.retry() }
            inbox.items.isEmpty() -> EmptyState(Icons.Rounded.NotificationsNone, "No notifications yet", "Bookings, reminders and queue updates will appear here.")
            else -> {
                if (inbox.unreadCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Note("${inbox.unreadCount} unread", Modifier.weight(1f))
                        TextLink("Mark all read") {
                            scope.launch {
                                try { center.markAllRead() } catch (e: Exception) {
                                    problem = (e as? AppException)?.message ?: "Something went wrong. Please try again."
                                }
                            }
                        }
                    }
                }
                NotificationRules.groupByDay(inbox.items, now).forEach { (title, items) ->
                    Text(title, style = MaterialTheme.typography.labelLarge, color = Afya.colors.muted)
                    items.forEach { item ->
                        NotificationRow(item, now) {
                            if (!item.read) scope.launch { runCatching { center.markRead(item.id) } }
                            NotificationRules.target(item.type, item.relatedAppointmentId, area)?.let(open)
                        }
                    }
                }
            }
        }
    }
    problem?.let { MessageDialog("Couldn't update notifications", it) { problem = null } }
}

@Composable
private fun NotificationRow(item: AppNotification, now: Instant, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val time = NotificationRules.timeLabel(item.createdAt, now)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (item.read) MaterialTheme.colorScheme.surface else Afya.colors.brandSubtle.copy(alpha = 0.4f))
            .border(1.dp, if (item.read) Afya.colors.border else Afya.colors.brandSubtle, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Spacing.md)
            .semantics(mergeDescendants = true) { contentDescription = "${if (item.read) "" else "Unread. "}${item.title}. ${item.body}. $time" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Afya.colors.brandSubtle), contentAlignment = Alignment.Center) {
            Icon(iconFor(item.type), null, tint = Afya.colors.brandVivid)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title, style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (item.read) FontWeight.Medium else FontWeight.SemiBold,
                    maxLines = 1, modifier = Modifier.weight(1f),
                )
                Text(time, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
            }
            Text(item.body, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
        }
        if (!item.read) Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(Afya.colors.brandVivid))
    }
}
