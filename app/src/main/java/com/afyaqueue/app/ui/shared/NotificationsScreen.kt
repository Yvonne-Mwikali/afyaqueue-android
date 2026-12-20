package com.afyaqueue.app.ui.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.Instant
import com.afyaqueue.app.ui.theme.Mdi

private fun iconFor(type: NotificationType) = when (type) {
    NotificationType.AppointmentBooked -> Mdi.CalendarCheckOutline
    NotificationType.AppointmentRescheduled -> Mdi.CalendarSyncOutline
    NotificationType.AppointmentAffected -> Mdi.CalendarAlert
    NotificationType.QueueCalled, NotificationType.QueueCalledAgain -> Mdi.BullhornOutline
    NotificationType.QueueHeld -> Mdi.PauseCircleOutline
    NotificationType.QueueResumed -> Mdi.PlayCircleOutline
    NotificationType.PatientCheckedIn -> Mdi.AccountCheckOutline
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
            inbox.failed -> EmptyState(Mdi.WifiOff, "Couldn't load notifications", "Check your connection and try again.", "Try again") { center.retry() }
            inbox.items.isEmpty() -> EmptyState(
                Mdi.BellOutline, "No notifications yet",
                // Each workspace lists only what's addressed to it.
                when (area) {
                    Area.Patient -> "Bookings, reminders and queue updates will appear here."
                    Area.Doctor -> "Check-ins for your patients at this hospital will appear here."
                    Area.Staff -> "Updates for this hospital's team will appear here."
                },
            )
            else -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg + Spacing.xs)) {
                if (inbox.unreadCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${inbox.unreadCount} unread", style = AfyaType.supporting, color = Afya.colors.muted, modifier = Modifier.weight(1f))
                        TextLink("Mark all as read") {
                            scope.launch {
                                try { center.markAllRead() } catch (e: Exception) {
                                    problem = (e as? AppException)?.message ?: "Something went wrong. Please try again."
                                }
                            }
                        }
                    }
                }
                NotificationRules.groupByDay(inbox.items, now).forEach { (title, items) ->
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(title, style = AfyaType.eyebrow, color = Afya.colors.foreground, modifier = Modifier.semantics { heading() })
                        items.forEach { item ->
                            key(item.id) {
                                NotificationRow(item, now) {
                                    if (!item.read) scope.launch { runCatching { center.markRead(item.id) } }
                                    NotificationRules.target(item.type, item.relatedAppointmentId, area)?.let(open)
                                }
                            }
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
    val c = Afya.colors
    val shape = AfyaShape.card
    val time = NotificationRules.timeLabel(item.createdAt, now)
    // Reading one settles its tint rather than snapping.
    val fill by animateColorAsState(if (item.read) c.surface else c.brandSubtle.copy(alpha = 0.4f), tween(Motion.BASE), label = "notification-fill")
    val edge by animateColorAsState(if (item.read) c.border else c.brandSubtle, tween(Motion.BASE), label = "notification-edge")
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(shape, onClick = onClick)
            .background(fill)
            .border(1.dp, edge, shape)
            .padding(Spacing.lg)
            .semantics(mergeDescendants = true) { contentDescription = "${if (item.read) "" else "Unread. "}${item.title}. ${item.body}. $time" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(Sizes.tileSmall).background(c.brandSubtle, AfyaShape.tileSmall), contentAlignment = Alignment.Center) {
            Icon(iconFor(item.type), null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    item.title,
                    style = AfyaType.bodyStrong.copy(fontWeight = if (item.read) FontWeight.Medium else FontWeight.SemiBold),
                    color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(time, style = AfyaType.caption, color = c.muted)
            }
            Text(item.body, style = AfyaType.supporting, color = c.muted)
        }
        AnimatedVisibility(!item.read, enter = fadeIn(tween(Motion.FAST)), exit = fadeOut(tween(Motion.BASE))) {
            Box(Modifier.padding(top = 6.dp).size(10.dp).background(c.brandVivid, CircleShape))
        }
    }
}
