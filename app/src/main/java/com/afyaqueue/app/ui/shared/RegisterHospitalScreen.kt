package com.afyaqueue.app.ui.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.FacilityType
import com.afyaqueue.app.domain.usecase.HospitalRegistration
import com.afyaqueue.app.domain.usecase.HospitalRules
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.launch

private val STEPS = listOf("Details", "Review")

/** One-line progress (reference Stepper): small dot + label per step, joined by short lines. */
@Composable
private fun Stepper(current: Int) {
    val c = Afya.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Step ${current + 1} of ${STEPS.size}: ${STEPS.getOrElse(current) { "" }}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        STEPS.forEachIndexed { index, label ->
            val done = index < current
            val active = index == current
            if (index > 0) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(if (index <= current) c.brandVivid.copy(alpha = 0.5f) else c.separator),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .size(16.dp)
                        .then(
                            if (done || active) Modifier.background(c.accent, CircleShape)
                            else Modifier.background(c.surface, CircleShape).border(1.dp, c.separator, CircleShape)
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Icon(Mdi.Check, null, tint = c.onAccent, modifier = Modifier.size(10.dp))
                }
                Text(
                    label,
                    style = AfyaType.micro.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (active) c.brandText else c.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Compact summary (reference BookingSummaryCard): cream 2xl box, 16dp icons, 14 text. */
@Composable
private fun SummaryCard(rows: List<Pair<ImageVector, String>>) {
    val c = Afya.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.surfaceSecondary, AfyaShape.tile)
            .padding(horizontal = 14.dp, vertical = Spacing.itemGap)
            .clearAndSetSemantics { contentDescription = "Summary. " + rows.joinToString(". ") { it.second } },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        rows.forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
                Icon(icon, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.sm))
                Text(text, style = AfyaType.supporting, color = c.foreground, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Muted 14/24 paragraph. */
@Composable
private fun Paragraph(text: String) = Text(text, style = AfyaType.supporting, color = Afya.colors.muted)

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
                    PrimaryButton("Create Hospital", ::create, icon = Mdi.HospitalBuilding, enabled = !creating, loading = creating)
                    GhostButton("Edit details", { reviewing = false }, enabled = !creating)
                },
            ) {
                Stepper(1)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(value.name, style = AfyaType.cardTitle, color = Afya.colors.foreground)
                    Text(
                        listOf(value.facilityType.label, value.shortName).filter { it.isNotBlank() }.joinToString(" · "),
                        style = AfyaType.supporting, color = Afya.colors.muted,
                    )
                }
                SummaryCard(
                    listOfNotNull(
                        Mdi.MapMarkerOutline to value.location,
                        Mdi.PhoneOutline to value.phone,
                        value.email.takeIf { it.isNotBlank() }?.let { Mdi.EmailOutline to it },
                        Mdi.ClockOutline to "Time zone ${value.timeZone}",
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("What happens next", style = AfyaType.sectionTitle, color = Afya.colors.foreground, modifier = Modifier.semantics { heading() })
                    Paragraph("You become this hospital's first Admin and switch to its workspace. Your Patient workspace stays available.")
                    Paragraph("Patients won't see it until you add a service and open it to patients from Hospital Admin.")
                }
            }
            if (creating) {
                // Full-screen cover (reference LoadingState fullScreen): blocks touches beneath.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Afya.colors.background)
                        .pointerInput(Unit) {}
                        .padding(horizontal = Spacing.xxl),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingState("Creating your hospital", message = "Setting you up as its first admin.", icon = Mdi.HospitalBuilding)
                }
            }
        }
    } else {
        AfyaScreen(
            header = { ScreenHeader("Register a Hospital", onCancel) },
            footer = { PrimaryButton("Review", { if (problems.isNotEmpty()) showProblems = true else reviewing = true }) },
        ) {
            Stepper(0)
            Paragraph("Set up your hospital or clinic on AfyaQueue. You can change these details later in Hospital Admin.")
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                FormField(
                    "Hospital or clinic name", form.name, { form = form.copy(name = it) }, Mdi.HospitalBuilding,
                    placeholder = "e.g. Riverside Medical Centre", error = problem("name"), capitalization = KeyboardCapitalization.Words,
                )
                FormField("Short name (optional)", form.shortName, { form = form.copy(shortName = it) }, Mdi.TagOutline, placeholder = "e.g. Riverside", error = problem("shortName"))
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Facility type", style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold), color = Afya.colors.foreground)
                    ChoiceChips(FacilityType.entries.map { it to it.label }, form.facilityType, { form = form.copy(facilityType = it) })
                }
                FormField("Location", form.location, { form = form.copy(location = it) }, Mdi.MapMarkerOutline, placeholder = "e.g. Ngong Road, Nairobi", error = problem("location"))
                FormField("Main phone", form.phone, { form = form.copy(phone = it) }, Mdi.PhoneOutline, keyboardType = KeyboardType.Phone, placeholder = "e.g. +254 20 123 4567", error = problem("phone"))
                FormField("Email (optional)", form.email, { form = form.copy(email = it) }, Mdi.EmailOutline, keyboardType = KeyboardType.Email, placeholder = "e.g. reception@hospital.org", error = problem("email"))
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    FormField(
                        "Time zone", form.timeZone, { form = form.copy(timeZone = it) }, Mdi.ClockOutline,
                        placeholder = "Africa/Nairobi", error = problem("timeZone"), capitalization = KeyboardCapitalization.None,
                    )
                    ChoiceChips(zones.map { it to it.substringAfterLast('/').replace('_', ' ') }, form.timeZone, { form = form.copy(timeZone = it) })
                    Text("Doctor hours and queue days use this time zone.", style = AfyaType.caption, color = Afya.colors.muted)
                }
            }
        }
    }
    failure?.let { MessageDialog("Couldn't create the hospital", it) { failure = null } }
}
