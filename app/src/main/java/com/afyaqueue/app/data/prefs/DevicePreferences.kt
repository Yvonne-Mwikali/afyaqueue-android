package com.afyaqueue.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.afyaqueue.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("afyaqueue")

/** Profile → Preferences: which phone alerts this device shows (reference: notification-preferences.ts). */
data class AlertPreferences(
    /** Local reminders 24 hours and 1 hour before a booked appointment. */
    val appointmentReminders: Boolean = true,
    /** A phone alert when staff call, call again, hold or resume your queue place. */
    val queueAlerts: Boolean = true,
)

/**
 * Device-only choices (never permissions): the last workspace per account
 * ("patient" or "{role}:{hospitalId}"), Patient mode's hospital and recent
 * hospitals, appearance, phone-alert choices and the reminders this phone
 * has scheduled. Same keys as the reference app.
 */
class DevicePreferences(private val context: Context) {
    private fun key(name: String) = stringPreferencesKey(name)

    suspend fun read(name: String): String? = runCatching { context.store.data.first()[key(name)] }.getOrNull()

    suspend fun write(name: String, value: String) {
        runCatching { context.store.edit { it[key(name)] = value } }
    }

    suspend fun workspace(uid: String) = read("workspace:$uid")
    suspend fun setWorkspace(uid: String, value: String) = write("workspace:$uid", value)
    suspend fun patientHospital(uid: String) = read("patient-hospital:$uid")
    suspend fun setPatientHospital(uid: String, id: String) = write("patient-hospital:$uid", id)

    /** Recently used patient hospitals, most recent first. */
    suspend fun recentHospitals(uid: String): List<String> = read("recent-hospitals:$uid").orEmpty().split(",").filter { it.isNotBlank() }
    suspend fun setRecentHospitals(uid: String, ids: List<String>) = write("recent-hospitals:$uid", ids.joinToString(","))

    val theme: Flow<ThemeMode> = context.store.data.map { prefs ->
        ThemeMode.entries.firstOrNull { it.name == prefs[key("theme")] } ?: ThemeMode.System
    }

    suspend fun setTheme(mode: ThemeMode) = write("theme", mode.name)

    val alerts: Flow<AlertPreferences> = context.store.data.map { prefs ->
        val saved = prefs[key("notification-preferences")].orEmpty()
        AlertPreferences(
            appointmentReminders = !saved.contains("\"appointmentReminders\":false"),
            queueAlerts = !saved.contains("\"queueAlerts\":false"),
        )
    }

    suspend fun setAlerts(value: AlertPreferences) = write(
        "notification-preferences",
        "{\"appointmentReminders\":${value.appointmentReminders},\"queueAlerts\":${value.queueAlerts}}",
    )

    /** Reminders this phone holds (id → "atMillis|title|body|appointmentId"), so they can be cancelled or restored after reboot. */
    suspend fun scheduledReminders(): Map<String, String> =
        read("scheduled-reminders").orEmpty().split("\n").filter { it.contains('\t') }
            .associate { it.substringBefore('\t') to it.substringAfter('\t') }

    suspend fun setScheduledReminders(value: Map<String, String>) =
        write("scheduled-reminders", value.entries.joinToString("\n") { "${it.key}\t${it.value}" })
}
