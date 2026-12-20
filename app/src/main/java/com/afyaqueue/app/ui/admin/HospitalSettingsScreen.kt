package com.afyaqueue.app.ui.admin

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.data.repository.HospitalInput
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.Mdi

// Same patterns as firestore.rules (isPhoneOrEmpty / isValidContact) and the RN admin form.
private val PHONE = Regex("^[+0-9 ()-]{0,20}$")
private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
private val TIME_ZONE = Regex("^[A-Za-z_]+/[A-Za-z_]+.*$")

internal fun phoneProblem(value: String): String? = when {
    value.isEmpty() -> null
    !PHONE.matches(value) -> "Use digits, spaces, +, - or brackets (up to 20)."
    value.count { it.isDigit() } < 7 -> "That number looks too short."
    else -> null
}

/** Name, location, time zone and the contact details patients see. Id and `active` aren't editable here. */
@Composable
fun HospitalSettingsScreen(vm: AdminViewModel, onBack: () -> Unit) {
    val hospital by vm.hospital.collectAsStateWithLifecycle()
    val h = hospital.value
    if (h == null) {
        AfyaScreen(header = { ScreenHeader("Hospital", onBack) }) {
            if (hospital.failed) Note("We couldn't load the hospital.") else LoadingState("Loading hospital")
        }
        return
    }
    HospitalForm(vm, h, onBack)
}

@Composable
private fun HospitalForm(vm: AdminViewModel, h: Hospital, onBack: () -> Unit) {
    val action by vm.action.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearAction() }
    var name by rememberSaveable { mutableStateOf(h.name) }
    var shortName by rememberSaveable { mutableStateOf(h.shortName.orEmpty()) }
    var location by rememberSaveable { mutableStateOf(h.location.orEmpty()) }
    var timeZone by rememberSaveable { mutableStateOf(h.timeZone) }
    var phone by rememberSaveable { mutableStateOf(h.phone.orEmpty()) }
    var support by rememberSaveable { mutableStateOf(h.supportPhone.orEmpty()) }
    var emergency by rememberSaveable { mutableStateOf(h.emergencyPhone.orEmpty()) }
    var email by rememberSaveable { mutableStateOf(h.email.orEmpty()) }
    var showProblems by remember { mutableStateOf(false) }

    val problems = mapOf(
        "name" to if (name.isBlank()) "The hospital needs a name." else null,
        "timeZone" to if (!TIME_ZONE.matches(timeZone.trim())) "Use an IANA time zone such as Africa/Nairobi." else null,
        "phone" to phoneProblem(phone.trim()),
        "support" to phoneProblem(support.trim()),
        "emergency" to phoneProblem(emergency.trim()),
        "email" to email.trim().lowercase().let { if (it.isNotEmpty() && !EMAIL.matches(it)) "Enter an email such as reception@hospital.org." else null },
    )
    fun err(key: String) = if (showProblems) problems[key] else null

    AfyaScreen(
        header = { ScreenHeader("Hospital", onBack) },
        footer = {
            PrimaryButton(if (action.busy) "Saving…" else "Save", {
                if (problems.values.any { it != null }) { showProblems = true; return@PrimaryButton }
                vm.run("Hospital details updated.") {
                    updateHospital(
                        vm.hospitalId,
                        HospitalInput(
                            name = name.trim(), shortName = shortName.trim(), location = location.trim(),
                            timeZone = timeZone.trim(), phone = phone.trim(), supportPhone = support.trim(),
                            emergencyPhone = emergency.trim(), email = email.trim().lowercase(),
                        ),
                    )
                }
            }, loading = action.busy)
        },
    ) {
        AdminSection("Details") {
            FormField("Name", name, { name = it }, Mdi.HospitalBuilding, error = err("name"))
            FormField("Short name", shortName, { shortName = it }, Mdi.TagOutline)
            FormField("Location", location, { location = it }, Mdi.MapMarkerOutline, placeholder = "e.g. Ngong Road, Nairobi")
            FormField("Time zone", timeZone, { timeZone = it }, Mdi.ClockOutline, placeholder = "Africa/Nairobi", error = err("timeZone"), capitalization = KeyboardCapitalization.None)
        }
        AdminSection("Contact") {
            Note("Patients see these on Contact. Leave a field empty to hide it.")
            FormField("Main phone", phone, { phone = it }, Mdi.PhoneOutline, keyboardType = KeyboardType.Phone, placeholder = "e.g. +254 20 123 4567", error = err("phone"))
            FormField("Support phone", support, { support = it }, Mdi.Headset, keyboardType = KeyboardType.Phone, error = err("support"))
            FormField("Emergency phone (optional)", emergency, { emergency = it }, Mdi.Ambulance, keyboardType = KeyboardType.Phone, error = err("emergency"))
            FormField("Email", email, { email = it }, Mdi.EmailOutline, keyboardType = KeyboardType.Email, placeholder = "e.g. reception@hospital.org", error = err("email"))
        }
        action.error?.let { Note(it, error = true) }
        Text(
            "Hospital id: ${h.id} (can't be changed). Doctor hours use this time zone. Deactivating a hospital is done by AfyaQueue support, not from the app.",
            style = AfyaType.caption, color = Afya.colors.muted,
        )
    }
    action.done?.let { MessageDialog("Saved", it) { vm.clearAction() } }
}
