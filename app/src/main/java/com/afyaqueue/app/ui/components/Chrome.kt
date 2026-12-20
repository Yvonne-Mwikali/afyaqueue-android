package com.afyaqueue.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.afyaqueue.app.ui.theme.Radius
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.usecase.NotificationRules
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing

/** Bell with the unread badge (reference PatientHeader): 48dp target, accent badge. */
@Composable
fun NotificationBell(onClick: () -> Unit) {
    val inbox by container().notificationCenter.inbox.collectAsStateWithLifecycle()
    val unread = inbox.unreadCount
    val c = Afya.colors
    Box(
        Modifier
            .size(Sizes.button)
            .pressable(AfyaShape.pill, pressedScale = 0.9f, onClick = onClick)
            .semantics { contentDescription = if (unread > 0) "Notifications, $unread unread" else "Notifications" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Mdi.BellOutline, null, tint = c.foreground, modifier = Modifier.size(IconSize.bell))
        AnimatedVisibility(
            unread > 0,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 4.dp),
            enter = scaleIn(Motion.settle()),
            exit = scaleOut(tween(Motion.FAST)),
        ) {
            Box(
                Modifier
                    .widthIn(min = 20.dp)
                    .background(c.accent, AfyaShape.pill)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(NotificationRules.badge(unread), style = AfyaType.micro.copy(fontWeight = FontWeight.Bold), color = c.onAccent)
            }
        }
    }
}

/**
 * Tab-screen header (reference PatientHeader): brand row with the bell and
 * the ringed profile avatar, then the title — 24 for screens ([large]),
 * 22 for a greeting — and an optional subtitle.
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
    val c = Afya.colors
    Column(verticalArrangement = Arrangement.spacedBy(if (large) Spacing.xs else Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandWordmark(Modifier.weight(1f))
            NotificationBell(onBell)
            Box(
                Modifier
                    .padding(start = Spacing.sm)
                    .pressableIf(onProfile, CircleShape, pressedScale = 0.94f)
                    .semantics { contentDescription = "Your profile" },
            ) {
                Box(Modifier.border(2.dp, c.brandSubtle, CircleShape)) {
                    InitialsAvatar(initials.ifBlank { "•" }, size = Sizes.avatar)
                }
            }
        }
        Column {
            Text(
                title,
                style = if (large) AfyaType.pageTitle else AfyaType.cardTitle,
                color = c.foreground,
                modifier = Modifier.semantics { heading() },
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = AfyaType.detail, color = c.muted)
        }
    }
}

/**
 * Bottom sheet (HeroUI BottomSheet as used by the reference): overlay
 * surface with 24dp top corners and a separator-coloured handle, 20dp
 * padding, 18 medium title, muted description. Slides up on the system's
 * sheet motion with the AfyaQueue backdrop.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AfyaSheet(title: String, onDismiss: () -> Unit, description: String? = null, content: @Composable () -> Unit) {
    val c = Afya.colors
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = AfyaShape.sheet,
        containerColor = c.overlay,
        contentColor = c.foreground,
        scrimColor = c.backdrop,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.separator, width = 36.dp, height = 4.dp) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = Spacing.sm)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(title, style = AfyaType.cardPrimary.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp), modifier = Modifier.semantics { heading() })
                if (description != null) Text(description, style = AfyaType.detail, color = c.muted)
            }
            content()
        }
    }
}

/**
 * One choice in a sheet (reference AppearanceSheet option): 56dp bordered
 * row, peach with an orange border when [selected]; destructive in red.
 */
@Composable
fun SheetAction(
    label: String,
    onClick: () -> Unit,
    description: String? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    val c = Afya.colors
    val shape = AfyaShape.tile
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pressable(shape, enabled = enabled, role = Role.Button, pressedScale = 0.99f, onClick = onClick)
            .background(if (selected) c.brandSubtle.copy(alpha = 0.4f) else c.overlay)
            .border(1.dp, if (selected) c.brandVivid.copy(alpha = 0.6f) else c.border, shape)
            .padding(horizontal = 14.dp, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = AfyaType.detail.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                color = when {
                    !enabled -> c.muted
                    destructive -> c.danger
                    else -> c.foreground
                },
            )
            if (description != null) Text(description, style = AfyaType.supportingTight, color = c.muted)
        }
        if (selected) Icon(Mdi.CheckCircle, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
    }
}

/** Confirmation for a consequential change (the reference uses the system alert). */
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
    val c = Afya.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.overlay,
        titleContentColor = c.foreground,
        textContentColor = c.muted,
        shape = DialogShape,
        tonalElevation = 0.dp,
        title = { Text(title, style = AfyaType.cardPrimary) },
        text = { Text(message, style = AfyaType.supporting) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirmLabel, style = AfyaType.button, color = if (destructive) c.danger else c.brandText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissLabel, style = AfyaType.button.copy(fontWeight = FontWeight.Medium), color = c.foreground) }
        },
    )
}

/** Simple message dialog (errors, explanations). */
@Composable
fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    val c = Afya.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.overlay,
        titleContentColor = c.foreground,
        textContentColor = c.muted,
        shape = DialogShape,
        tonalElevation = 0.dp,
        title = { Text(title, style = AfyaType.cardPrimary) },
        text = { Text(message, style = AfyaType.supporting) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK", style = AfyaType.button, color = c.brandText) } },
    )
}

/** Hairline between grouped-list rows, inset like the reference's list separators. */
@Composable
fun RowDivider() = HorizontalDivider(Modifier.padding(horizontal = Spacing.lg), color = Afya.colors.separator, thickness = 1.dp)

/** Title + muted value row (settings style, read-only or tappable). */
@Composable
fun ValueRow(title: String, value: String? = null, onClick: (() -> Unit)? = null) {
    ListRow(
        title,
        trailing = value?.let {
            {
                Text(
                    it, style = AfyaType.supportingTight, color = Afya.colors.muted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp),
                )
            }
        },
        onClick = onClick,
    )
}

private val DialogShape = RoundedCornerShape(Radius.xxxxl)
