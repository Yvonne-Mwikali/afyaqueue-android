package com.afyaqueue.app.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.GroupedList
import com.afyaqueue.app.ui.components.InitialsAvatar
import com.afyaqueue.app.ui.components.ListRow
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import com.afyaqueue.app.ui.theme.ThemeMode
import kotlinx.coroutines.launch

/** Avatar, name, subtitle and "Role · Hospital" caption. */
@Composable
fun AccountSummary(initials: String, name: String, subtitle: String, caption: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        InitialsAvatar(initials, size = androidx.compose.ui.unit.Dp(56f))
        Column(Modifier.fillMaxWidth()) {
            Text(name.ifBlank { "Your account" }, style = MaterialTheme.typography.titleMedium)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted, maxLines = 1)
            Text(caption, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
        }
    }
}

private fun themeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.System -> "System"
    ThemeMode.Light -> "Light"
    ThemeMode.Dark -> "Dark"
}

/**
 * Workspace switch, Appearance and Log out: shared by staff Settings and
 * doctor Profile. `extra` rows (e.g. Hospital Admin) go first.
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
            icon = Icons.Rounded.SwapHoriz, onClick = { c.session.switchWorkspace() },
        )
        HorizontalDivider(color = Afya.colors.separator)
        ListRow("Appearance", subtitle = themeLabel(theme), icon = Icons.Rounded.DarkMode, onClick = { appearance = true })
        HorizontalDivider(color = Afya.colors.separator)
        ListRow("Log out", titleColor = Afya.colors.danger, onClick = { logout = true })
    }

    if (appearance) {
        AlertDialog(
            onDismissRequest = { appearance = false },
            title = { Text("Appearance") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = theme == mode, onClick = {
                                scope.launch { c.prefs.setTheme(mode) }
                                appearance = false
                            })
                            Text(themeLabel(mode))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { appearance = false }) { Text("Done") } },
        )
    }
    if (logout) {
        AlertDialog(
            onDismissRequest = { logout = false },
            title = { Text("Log out of AfyaQueue?") },
            text = { Text(logoutMessage) },
            confirmButton = { TextButton(onClick = { logout = false; c.session.signOut() }) { Text("Log out", color = Afya.colors.danger) } },
            dismissButton = { TextButton(onClick = { logout = false }) { Text("Stay signed in") } },
        )
    }
}
