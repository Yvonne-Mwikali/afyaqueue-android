package com.afyaqueue.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.usecase.NotificationRules
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing

/** Bell with the unread badge (shared inbox). */
@Composable
fun NotificationBell(onClick: () -> Unit) {
    val inbox by container().notificationCenter.inbox.collectAsStateWithLifecycle()
    val unread = inbox.unreadCount
    Box {
        IconButton(
            onClick = onClick,
            modifier = Modifier.semantics { contentDescription = if (unread > 0) "Notifications, $unread unread" else "Notifications" },
        ) {
            Icon(Icons.Rounded.NotificationsNone, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(26.dp))
        }
        if (unread > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = 6.dp)
                    .widthIn(min = 18.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Afya.colors.danger)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(NotificationRules.badge(unread), style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White)
            }
        }
    }
}

/**
 * Tab-screen header (reference: PatientHeader): brand row with the bell and
 * the profile avatar, then the screen title and optional subtitle.
 */
@Composable
fun AppTopBar(
    title: String,
    initials: String,
    onBell: () -> Unit,
    onProfile: (() -> Unit)?,
    subtitle: String? = null,
    large: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "AfyaQueue" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.MonitorHeart, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(24.dp))
                Text(
                    buildAnnotatedString {
                        append("Afya")
                        withStyle(SpanStyle(color = Afya.colors.brandVivid)) { append("Queue") }
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            NotificationBell(onBell)
            Spacer(Modifier.size(Spacing.xs))
            Box(
                Modifier
                    .clip(CircleShape)
                    .then(if (onProfile != null) Modifier.clickable(role = Role.Button, onClick = onProfile) else Modifier)
                    .semantics { contentDescription = "Your profile" },
            ) { InitialsAvatar(initials.ifBlank { "•" }, size = 40.dp) }
        }
        Column {
            Text(
                title,
                style = if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted)
        }
    }
}

/** Bottom sheet with a title and optional description (admin edits, row menus). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AfyaSheet(title: String, onDismiss: () -> Unit, description: String? = null, content: @Composable () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.gutter)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            if (description != null) Note(description)
            content()
        }
    }
}

/** One choice in a sheet (bordered row; destructive in red). */
@Composable
fun SheetAction(label: String, onClick: () -> Unit, description: String? = null, destructive: Boolean = false, enabled: Boolean = true) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Afya.colors.surfaceSecondary)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = if (destructive) Afya.colors.danger else MaterialTheme.colorScheme.onSurface)
        if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
    }
}

/** Confirmation for a consequential change. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
    dismissLabel: String = "Cancel",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirmLabel, color = if (destructive) Afya.colors.danger else Afya.colors.brandText)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

/** Simple message dialog (errors, explanations). */
@Composable
fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

/** Divider between grouped-list rows. */
@Composable
fun RowDivider() = HorizontalDivider(color = Afya.colors.separator)

/** Label + muted value row (settings style, read-only or tappable). */
@Composable
fun ValueRow(title: String, value: String? = null, onClick: (() -> Unit)? = null) {
    ListRow(
        title,
        trailing = value?.let { { Text(it, style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp)) } },
        onClick = onClick,
    )
}
