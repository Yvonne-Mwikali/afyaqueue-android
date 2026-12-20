package com.afyaqueue.app.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaSheet
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.GroupedList
import com.afyaqueue.app.ui.components.InitialsAvatar
import com.afyaqueue.app.ui.components.ListRow
import com.afyaqueue.app.ui.components.RowDivider
import com.afyaqueue.app.ui.components.SheetAction
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing
import com.afyaqueue.app.ui.theme.ThemeMode
import kotlinx.coroutines.launch

/** Avatar (lg, soft accent), name (20 bold), subtitle and "Role · Hospital" caption. */
@Composable
fun AccountSummary(initials: String, name: String, subtitle: String, caption: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        InitialsAvatar(initials, size = Sizes.avatarLarge)
        Column(Modifier.weight(1f)) {
            Text(name.ifBlank { "Your account" }, style = AfyaType.sectionTitle, color = Afya.colors.foreground)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = AfyaType.supporting, color = Afya.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(caption, style = AfyaType.caption, color = Afya.colors.muted)
        }
    }
}

private fun themeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.System -> "System"
    ThemeMode.Light -> "Light"
    ThemeMode.Dark -> "Dark"
}

/** Reference THEME_OPTIONS descriptions (appearance-sheet.tsx). */
private fun themeDescription(mode: ThemeMode) = when (mode) {
    ThemeMode.System -> "Match your phone's setting"
    ThemeMode.Light -> "Warm white background"
    ThemeMode.Dark -> "Easier on the eyes at night"
}

/** ListGroup item without a suffix chevron (the reference's "Log out" row). */
@Composable
private fun LogoutRow(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.row)
            .pressable(pressedScale = 0.99f, onClick = onClick)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Log out", style = AfyaType.rowTitle, color = Afya.colors.danger)
    }
}

/**
 * Workspace switch, Appearance and Log out: shared by staff Settings and
 * doctor Profile (reference: `ListGroup border p-0 shadow-none`). `extra`
 * rows (e.g. Hospital Admin) go first and end with their own [RowDivider].
 */
@Composable
fun AccountSection(workspaceLabel: String, logoutMessage: String = "You'll need to sign in again to see your queue.", extra: @Composable () -> Unit = {}) {
    val c = container()
    val scope = rememberCoroutineScope()
    val theme by c.prefs.theme.collectAsStateWithLifecycle(ThemeMode.System)
    var appearance by remember { mutableStateOf(false) }
    var logout by remember { mutableStateOf(false) }

    GroupedList {
        extra()
        ListRow(
            "Workspace", subtitle = "$workspaceLabel · Switch to Patient or another hospital",
            onClick = { c.session.switchWorkspace() },
        )
        RowDivider()
        ListRow("Appearance", subtitle = themeLabel(theme), onClick = { appearance = true })
        RowDivider()
        LogoutRow { logout = true }
    }

    if (appearance) {
        // Reference AppearanceSheet: applies on tap and closes.
        AfyaSheet("Appearance", { appearance = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemeMode.entries.forEach { mode ->
                    SheetAction(
                        themeLabel(mode),
                        {
                            scope.launch { c.prefs.setTheme(mode) }
                            appearance = false
                        },
                        description = themeDescription(mode),
                        selected = theme == mode,
                    )
                }
            }
        }
    }
    if (logout) {
        ConfirmDialog(
            "Log out of AfyaQueue?", logoutMessage, "Log out",
            onConfirm = { c.session.signOut() }, onDismiss = { logout = false },
            dismissLabel = "Stay signed in",
        )
    }
}
