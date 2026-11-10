package com.afyaqueue.app.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.usecase.AdminRules
import com.afyaqueue.app.domain.usecase.SetupStep
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.Eyebrow
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing

private fun plural(n: Int, one: String, many: String = "${one}s") = "$n ${if (n == 1) one else many}"

private val STEP_ROUTES = mapOf(
    SetupStep.Created to AdminRoutes.HOSPITAL, SetupStep.Service to AdminRoutes.SERVICES,
    SetupStep.Doctor to AdminRoutes.DOCTORS, SetupStep.Hours to AdminRoutes.DOCTORS,
    SetupStep.Team to AdminRoutes.TEAM, SetupStep.Open to AdminRoutes.HOSPITAL,
)

/**
 * Hospital Admin home: setup guidance while a new hospital isn't open to
 * patients, today at a glance, then the management areas.
 */
@Composable
fun AdminHomeScreen(vm: AdminViewModel, onBack: () -> Unit, open: (String) -> Unit) {
    val hospital by vm.hospital.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val invites by vm.invites.collectAsStateWithLifecycle()
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val services by vm.services.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    val scheduled by vm.scheduledDoctors.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    var confirmOpen by remember { mutableStateOf(false) }

    val team = members.value.orEmpty().filter { it.active }
    val pending = invites.value.orEmpty().count { it.status == com.afyaqueue.app.domain.model.InviteStatus.Pending }
    val activeDoctors = doctors.value.orEmpty().filter { it.active }
    val withoutServices = activeDoctors.count { d -> links.value.orEmpty().none { it.doctorId == d.id && it.active } }
    val setupReady = listOf(hospital, members, invites, doctors, services, links, scheduled).none { it.loading }
    val h = hospital.value

    AfyaScreen(header = { ScreenHeader("Hospital Admin", onBack) }) {
        Column {
            Eyebrow("Hospital Admin")
            Text(h?.name ?: " ", style = MaterialTheme.typography.headlineSmall)
        }
        if (setupReady && h != null && !h.active) {
            val setup = AdminRules.setupProgress(
                open = h.active, services = services.value.orEmpty(), doctors = doctors.value.orEmpty(),
                links = links.value.orEmpty(), scheduledDoctorIds = scheduled.value.orEmpty(),
                members = members.value.orEmpty(), invites = invites.value.orEmpty(),
            )
            HeroCard {
                Text("Set up AfyaQueue", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Note("${setup.doneCount} of ${setup.done.size} done · patients can't see this hospital yet")
                setup.done.filterKeys { it != SetupStep.Open }.forEach { (step, done) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .then(if (!done) Modifier.clickable(role = Role.Button) { open(STEP_ROUTES.getValue(step)) } else Modifier)
                            .semantics(mergeDescendants = true) { contentDescription = if (done) "${step.title}, done" else "${step.title}. ${step.hint}" },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (done) Afya.colors.success else Afya.colors.muted)
                        Column(Modifier.weight(1f)) {
                            Text(step.title, style = MaterialTheme.typography.titleSmall, color = if (done) Afya.colors.muted else MaterialTheme.colorScheme.onSurface)
                            if (!done) Text(step.hint, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                        }
                        if (!done) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Afya.colors.brandVivid)
                    }
                }
                PrimaryButton(if (action.busy) "Opening…" else "Open to patients", { confirmOpen = true }, enabled = setup.bookable && !action.busy, loading = action.busy)
                Text(
                    if (setup.bookable) "Patients will be able to find and book this hospital." else "Available once a service has a doctor with weekly hours.",
                    style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        HeroCard {
            val t = today.value
            Row(Modifier.fillMaxWidth()) {
                listOf("Appointments" to t?.appointments, "Waiting" to t?.waiting, "In service" to t?.inService).forEach { (label, value) ->
                    Column(
                        Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${value ?: 0} $label today" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(value?.toString() ?: "–", style = MaterialTheme.typography.headlineSmall)
                        Text(label, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                    }
                }
            }
        }
        AdminAreaCard(Icons.Rounded.Groups, "Team", "${plural(team.size, "member")}${if (pending > 0) " · $pending invited" else ""}", "Invite people and manage access and roles") { open(AdminRoutes.TEAM) }
        AdminAreaCard(Icons.Rounded.HealthAndSafety, "Doctors", plural(activeDoctors.size, "active doctor"), "Add doctors, services, accounts and time off") { open(AdminRoutes.DOCTORS) }
        AdminAreaCard(Icons.Rounded.MedicalServices, "Services", plural(services.value.orEmpty().count { it.active }, "active service"), "Create services, durations and who provides them") { open(AdminRoutes.SERVICES) }
        AdminAreaCard(
            Icons.Rounded.EditCalendar, "Schedules",
            if (withoutServices > 0) "${plural(withoutServices, "doctor")} without services" else "Weekly hours per doctor",
            "Set weekly hours from each doctor's page",
        ) { open(AdminRoutes.DOCTORS) }
        AdminAreaCard(Icons.Rounded.LocalHospital, "Hospital", h?.location, "Name, location, time zone and contact details") { open(AdminRoutes.HOSPITAL) }
        AdminAreaCard(Icons.Rounded.History, "Audit", null, "Who called, held, started and completed visits") { open(AdminRoutes.AUDIT) }
    }
    if (confirmOpen) {
        ConfirmDialog(
            "Open to patients?",
            "Patients will be able to find this hospital and book its services. Closing it again is done by AfyaQueue support.",
            "Open", { vm.run { openToPatients(vm.hospitalId) } }, { confirmOpen = false },
            destructive = false, dismissLabel = "Not yet",
        )
    }
    action.error?.let { MessageDialog("Couldn't open", it) { vm.clearAction() } }
}

@Composable
private fun AdminAreaCard(icon: ImageVector, title: String, count: String?, description: String, onClick: () -> Unit) {
    AfyaCard(onClick = onClick, padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            IconTile(icon, size = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (!count.isNullOrBlank()) Text(count, style = MaterialTheme.typography.labelMedium, color = Afya.colors.brandText)
                Text(description, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Afya.colors.brandVivid)
        }
    }
}

