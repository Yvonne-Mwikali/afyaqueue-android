package com.afyaqueue.app.ui.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.FacilityType
import com.afyaqueue.app.domain.usecase.HospitalRegistration
import com.afyaqueue.app.domain.usecase.HospitalRules
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SummaryBox
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/** "Details · Review" progress (two steps). */
@Composable
private fun Stepper(current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        listOf("Details", "Review").forEachIndexed { i, label ->
            Text(
                "${i + 1}. $label", style = MaterialTheme.typography.labelLarge,
                color = if (i == current) Afya.colors.brandText else Afya.colors.muted,
            )
        }
    }
}

/**
 * Register a hospital or clinic: details, then review, then Create. The
 * account becomes the hospital's first admin and the app switches to that
 * Admin workspace (Patient mode stays available). Later team members join
 * through invitations (reference: hospital-registration-flow.tsx).
 */
@Composable
fun RegisterHospitalScreen(onCancel: () -> Unit) {
    val session = container().session
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf(HospitalRegistration()) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var showProblems by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    // One id per registration: a retried or doubled submission can't create two.
    var hospitalId by rememberSaveable { mutableStateOf<String?>(null) }
    val problems = HospitalRules.registrationProblems(form)
    fun problem(key: String) = if (showProblems) problems[key] else null
    val value = HospitalRules.clean(form)
    val zones = (listOf(HospitalRules.deviceTimeZone()) + HospitalRules.COMMON_TIME_ZONES).distinct().take(6)

    fun create() {
        if (creating) return
        creating = true
        val id = hospitalId ?: HospitalRules.newHospitalId(value.name).also { hospitalId = it }
        scope.launch {
            try {
                // On success the app switches to "Admin · {name}"; this screen goes away.
                session.registerHospital(id, value)
            } catch (e: Exception) {
                creating = false
                failure = (e as? AppException)?.message ?: "Something went wrong. Please try again."
            }
        }
    }

    if (reviewing) {
        Box(Modifier.fillMaxSize()) {
            AfyaScreen(
                header = { ScreenHeader("Register a Hospital", { reviewing = false }) },
                footer = {
                    PrimaryButton("Create Hospital", ::create, icon = Icons.Rounded.LocalHospital, enabled = !creating, loading = creating)
                    GhostButton("Edit details", { reviewing = false }, enabled = !creating)
                },
            ) {
                Stepper(1)
                HeroCard {
                    Text(value.name, style = MaterialTheme.typography.titleLarge)
                    Text(listOf(value.facilityType.label, value.shortName).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted)
                }
                SummaryBox(
                    listOfNotNull(
                        Icons.Rounded.LocationOn to value.location,
                        Icons.Rounded.Phone to value.phone,
                        value.email.takeIf { it.isNotBlank() }?.let { Icons.Rounded.Email to it },
                        Icons.Rounded.Schedule to "Time zone ${value.timeZone}",
                    )
                )
                Text("What happens next", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Note("You become this hospital's first Admin and switch to its workspace. Your Patient workspace stays available.")
                Note("Patients won't see it until you add a service and open it to patients from Hospital Admin.")
            }
            if (creating) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LoadingState("Creating your hospital")
                        Note("Setting you up as its first admin.")
                    }
                }
            }
        }
    } else {
        AfyaScreen(
            header = { ScreenHeader("Register a Hospital", onCancel) },
            footer = { PrimaryButton("Review", { if (problems.isNotEmpty()) showProblems = true else reviewing = true }) },
        ) {
            Stepper(0)
            Note("Set up your hospital or clinic on AfyaQueue. You can change these details later in Hospital Admin.")
            FormField("Hospital or clinic name", form.name, { form = form.copy(name = it) }, Icons.Rounded.LocalHospital, placeholder = "e.g. Riverside Medical Centre", error = problem("name"))
            FormField("Short name (optional)", form.shortName, { form = form.copy(shortName = it) }, Icons.Rounded.Sell, placeholder = "e.g. Riverside", error = problem("shortName"))
            Text("Facility type", style = MaterialTheme.typography.labelLarge)
            ChoiceChips(FacilityType.entries.map { it to it.label }, form.facilityType, { form = form.copy(facilityType = it) })
            FormField("Location", form.location, { form = form.copy(location = it) }, Icons.Rounded.LocationOn, placeholder = "e.g. Ngong Road, Nairobi", error = problem("location"))
            FormField("Main phone", form.phone, { form = form.copy(phone = it) }, Icons.Rounded.Phone, keyboardType = KeyboardType.Phone, placeholder = "e.g. +254 20 123 4567", error = problem("phone"))
            FormField("Email (optional)", form.email, { form = form.copy(email = it) }, Icons.Rounded.Email, keyboardType = KeyboardType.Email, placeholder = "e.g. reception@hospital.org", error = problem("email"))
            FormField("Time zone", form.timeZone, { form = form.copy(timeZone = it) }, Icons.Rounded.Schedule, placeholder = "Africa/Nairobi", error = problem("timeZone"))
            ChoiceChips(zones.map { it to it.substringAfterLast('/').replace('_', ' ') }, form.timeZone, { form = form.copy(timeZone = it) })
            Note("Doctor hours and queue days use this time zone.", Modifier.fillMaxWidth())
        }
    }
    failure?.let { MessageDialog("Couldn't create the hospital", it) { failure = null } }
}
