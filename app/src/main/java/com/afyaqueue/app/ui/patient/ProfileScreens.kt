package com.afyaqueue.app.ui.patient

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.afyaqueue.app.data.prefs.AlertPreferences
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.AuthValidation
import com.afyaqueue.app.notifications.PhoneAlerts
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.accountIdentity
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AfyaSheet
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.GroupedList
import com.afyaqueue.app.ui.components.InitialsAvatar
import com.afyaqueue.app.ui.components.ListRow
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.RowDivider
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.ValueRow
import com.afyaqueue.app.ui.root.HospitalList
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import com.afyaqueue.app.ui.theme.ThemeMode
import kotlinx.coroutines.launch

fun ThemeMode.label() = when (this) {
    ThemeMode.System -> "System"
    ThemeMode.Light -> "Light"
    ThemeMode.Dark -> "Dark"
}

private fun ThemeMode.description() = when (this) {
    ThemeMode.System -> "Match your phone's setting"
    ThemeMode.Light -> "Warm white background"
    ThemeMode.Dark -> "Easier on the eyes at night"
}

/**
 * Asks for notification permission (Android 13+) when an alert is on.
 * Returns a function that asks now; `onResult(false)` explains where to
 * change it (the in-app center keeps working either way).
 */
@Composable
fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onResult(granted) }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !PhoneAlerts.canPost(context)) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else onResult(PhoneAlerts.canPost(context))
    }
}

/** Patient mode: ask once (the phone remembers) so the first queue call can alert. */
@Composable
fun AskNotificationPermissionOnce() {
    val prefs = container().prefs
    val alerts by prefs.alerts.collectAsStateWithLifecycle(AlertPreferences())
    val ask = rememberNotificationPermission { }
    LaunchedEffect(Unit) { if (alerts.queueAlerts || alerts.appointmentReminders) ask() }
}

@Composable
private fun ToggleRow(title: String, description: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Switch) { onChange(!value) }
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
        }
        Switch(
            checked = value, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Afya.colors.brandVivid),
        )
    }
}

@Composable
fun PatientProfileScreen(nav: NavHostController, chrome: AreaChrome) {
    val c = container()
    val session = c.session
    val state by session.state.collectAsStateWithLifecycle()
    val theme by c.prefs.theme.collectAsStateWithLifecycle(ThemeMode.System)
    val alerts by c.prefs.alerts.collectAsStateWithLifecycle(AlertPreferences())
    val scope = rememberCoroutineScope()
    var appearanceOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    val (name, email, initials) = accountIdentity()
    val askPermission = rememberNotificationPermission { granted ->
        if (!granted) dialog = "Notifications are off" to "Allow notifications for AfyaQueue in your phone's settings to get alerts. You'll still see everything under the bell."
    }
    val setAlerts: (AlertPreferences, Boolean) -> Unit = { next, turnedOn ->
        scope.launch { c.prefs.setAlerts(next) }
        if (turnedOn) askPermission()
    }

    AfyaScreen {
        AppTopBar("Profile", chrome.initials, chrome.onBell, null, large = true)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            InitialsAvatar(initials.ifBlank { "•" }, size = 56.dp)
            Column {
                Text(name.ifBlank { "Your account" }, style = MaterialTheme.typography.titleMedium)
                Note(email)
            }
        }
        if (state.profile == null) {
            Note("Your profile details aren't available yet.")
        } else {
            GroupedList("Personal Information") {
                ValueRow("Full name", name)
                RowDivider()
                ValueRow("Phone", state.profile?.phone?.ifBlank { null } ?: "Not added")
                RowDivider()
                ValueRow("Email", email)
                RowDivider()
                ListRow("Edit details", titleColor = Afya.colors.brandText, onClick = { editing = true })
            }
        }
        GroupedList("Preferences") {
            ToggleRow("Appointment reminders", "24 hours and 1 hour before", alerts.appointmentReminders) { on ->
                setAlerts(alerts.copy(appointmentReminders = on), on)
            }
            RowDivider()
            ToggleRow("Queue alerts", "When you're called, held or back in the queue", alerts.queueAlerts) { on ->
                setAlerts(alerts.copy(queueAlerts = on), on)
            }
            RowDivider()
            // Switching only changes where you browse and book; appointments everywhere stay.
            ValueRow("Hospital", state.patientHospital?.name.orEmpty(), if (state.hospitals.size > 1) ({ nav.navigate(PatientRoutes.HOSPITALS) }) else null)
            if (state.memberships.isNotEmpty()) {
                RowDivider()
                ValueRow("Workspace", "Patient", { session.switchWorkspace() })
            }
            RowDivider()
            ValueRow("Appearance", theme.label(), { appearanceOpen = true })
        }
        GroupedList("Organisation") {
            ListRow("Register a Hospital / Clinic", onClick = { nav.navigate(PatientRoutes.REGISTER_HOSPITAL) })
        }
        GroupedList("Account") {
            ListRow("Log out", titleColor = Afya.colors.danger, onClick = { confirmLogout = true })
        }
    }

    if (appearanceOpen) {
        AfyaSheet("Appearance", { appearanceOpen = false }) {
            ThemeMode.entries.forEach { mode ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.RadioButton) { scope.launch { c.prefs.setTheme(mode) }; appearanceOpen = false }
                        .padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == theme, onClick = null)
                    Column(Modifier.padding(start = Spacing.sm)) {
                        Text(mode.label(), style = MaterialTheme.typography.titleSmall)
                        Text(mode.description(), style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                    }
                }
            }
        }
    }
    if (editing) EditProfileSheet(name, state.profile?.phone.orEmpty()) { editing = false }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out of AfyaQueue?") },
            text = { Text("You'll need to sign in again to book or check in.") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; session.signOut() }) { Text("Log out", color = Afya.colors.danger) } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Stay signed in") } },
        )
    }
    dialog?.let { (t, m) -> MessageDialog(t, m) { dialog = null } }
}

/**
 * Name and phone (rules allow only these on users/{uid}). Existing bookings
 * keep the details they were made with; new bookings use the new ones.
 */
@Composable
private fun EditProfileSheet(currentName: String, currentPhone: String, onClose: () -> Unit) {
    val c = container()
    val scope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf(currentName) }
    var phone by remember { mutableStateOf(currentPhone) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var saving by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    AfyaSheet("Edit details", onClose, description = "Hospitals see your name and callback number on new bookings.") {
        FormField("Full name", fullName, { fullName = it; errors = errors - "name" }, Icons.Rounded.Person, error = errors["name"])
        FormField("Phone", phone, { phone = it; errors = errors - "phone" }, Icons.Rounded.Phone, keyboardType = KeyboardType.Phone, error = errors["phone"])
        failure?.let { Note(it, error = true) }
        PrimaryButton(if (saving) "Saving…" else "Save", {
            val problems = listOfNotNull(
                AuthValidation.fullName(fullName)?.let { "name" to it },
                AuthValidation.phone(phone)?.let { "phone" to it },
            ).toMap()
            if (problems.isNotEmpty()) { errors = problems; return@PrimaryButton }
            val uid = c.session.state.value.user?.id ?: return@PrimaryButton
            saving = true
            scope.launch {
                try {
                    c.profiles.update(uid, fullName.trim(), phone.trim())
                    onClose()
                } catch (e: Exception) {
                    failure = (e as? AppException)?.message ?: "Something went wrong. Please try again."
                } finally { saving = false }
            }
        }, loading = saving)
    }
}

/** Switch Patient mode's hospital; appointments at every hospital stay in My Appointments. */
@Composable
fun HospitalPickerScreen(onBack: () -> Unit, onRegister: () -> Unit) {
    val session = container().session
    val state by session.state.collectAsStateWithLifecycle()
    AfyaScreen(header = { ScreenHeader("Choose Hospital", onBack) }) {
        Note("Services, doctors, booking and queues follow this hospital.")
        HospitalList(state, session, onChosen = onBack)
        ListRow("Register a Hospital / Clinic", onClick = onRegister)
    }
}
