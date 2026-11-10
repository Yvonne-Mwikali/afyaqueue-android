package com.afyaqueue.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.data.repository.ServiceInput
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.ServiceCategory
import com.afyaqueue.app.domain.model.ServiceMode
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.GroupedList
import com.afyaqueue.app.ui.components.ListRow
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.StatusPill
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.theme.Spacing

/** All of this hospital's services, active and inactive. Never deleted: deactivate instead. */
@Composable
fun AdminServicesScreen(vm: AdminViewModel, onBack: () -> Unit, open: (String) -> Unit) {
    val services by vm.services.collectAsStateWithLifecycle()
    AfyaScreen(
        header = { ScreenHeader("Services", onBack) { TextLink("Add") { open(AdminRoutes.NEW) } } },
        footer = { PrimaryButton("Add service", { open(AdminRoutes.NEW) }) },
    ) {
        val list = services.value
        when {
            services.failed -> Note("We couldn't load services. Check your connection.", error = true)
            list == null -> LoadingState("Loading services")
            list.isEmpty() -> EmptyState(
                Icons.Rounded.MedicalServices, "No services yet",
                "Add what patients can book, such as General Consultation.", "Add service",
            ) { open(AdminRoutes.NEW) }
            else -> GroupedList {
                list.forEach { s ->
                    ListRow(
                        title = s.name,
                        subtitle = "${s.durationMinutes} min · ${s.category.label}",
                        icon = serviceIcon(s.icon),
                        trailing = { StatusPill(if (s.active) "Active" else "Inactive", if (s.active) Tone.Success else Tone.Muted) },
                        onClick = { open(s.id) },
                    )
                }
            }
        }
    }
}

/** Create or edit a service (rules: duration 5–45, at least one valid mode, valid category). */
@Composable
fun ServiceFormScreen(vm: AdminViewModel, id: String, onBack: () -> Unit) {
    val services by vm.services.collectAsStateWithLifecycle()
    val isNew = id == AdminRoutes.NEW
    val existing = services.value?.firstOrNull { it.id == id }
    if (!isNew && existing == null) {
        AfyaScreen(header = { ScreenHeader("Service", onBack) }) {
            if (services.value == null && !services.failed) LoadingState("Loading service") else Note("This service could not be found.")
        }
        return
    }
    ServiceForm(vm, existing, nextSortOrder = (services.value?.maxOfOrNull { it.sortOrder } ?: 0) + 1, onBack = onBack)
}

@Composable
private fun ServiceForm(vm: AdminViewModel, s: Service?, nextSortOrder: Int, onBack: () -> Unit) {
    val action by vm.action.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearAction() }
    var name by rememberSaveable { mutableStateOf(s?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(s?.description.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(s?.category ?: ServiceCategory.Primary) }
    var provider by rememberSaveable { mutableStateOf(s?.providerTitle ?: "Doctor") }
    var duration by rememberSaveable { mutableStateOf((s?.durationMinutes ?: 15).toString()) }
    var icon by rememberSaveable { mutableStateOf(s?.icon ?: "medical-bag") }
    var confirmDeactivate by remember { mutableStateOf(false) }
    var inClinic by rememberSaveable { mutableStateOf(s?.modes?.contains(ServiceMode.InClinic) ?: true) }
    var online by rememberSaveable { mutableStateOf(s?.modes?.contains(ServiceMode.Online) ?: false) }
    var active by rememberSaveable { mutableStateOf(s?.active ?: true) }
    var sortOrder by rememberSaveable { mutableStateOf((s?.sortOrder ?: nextSortOrder).toString()) }
    var showProblems by remember { mutableStateOf(false) }

    val minutes = duration.trim().toIntOrNull()
    val problems = mapOf(
        "name" to if (name.isBlank()) "Enter the service name." else null,
        "duration" to if (minutes == null || minutes !in 5..45) "Use 5 to 45 minutes." else null,
        "modes" to if (!inClinic && !online) "Choose at least one visit type." else null,
        "sort" to if (sortOrder.trim().toIntOrNull() == null) "Use a whole number." else null,
    )
    fun err(key: String) = if (showProblems) problems[key] else null

    AfyaScreen(
        header = { ScreenHeader(if (s == null) "New service" else "Edit service", onBack) },
        footer = {
            PrimaryButton(if (s == null) "Create service" else "Save", {
                if (problems.values.any { it != null }) { showProblems = true; return@PrimaryButton }
                vm.run(then = onBack) {
                    saveService(
                        vm.hospitalId, s?.id,
                        ServiceInput(
                            name = name.trim(), description = description.trim(), category = category.id,
                            icon = icon, providerTitle = provider.trim(),
                            durationMinutes = minutes ?: 15,
                            modes = listOfNotNull(ServiceMode.InClinic.id.takeIf { inClinic }, ServiceMode.Online.id.takeIf { online }),
                            active = active, sortOrder = sortOrder.trim().toIntOrNull() ?: nextSortOrder,
                        ),
                    )
                }
            }, loading = action.busy)
        },
    ) {
        FormField("Name", name, { name = it }, Icons.Rounded.MedicalServices, error = err("name"), placeholder = "e.g. General Consultation")
        FormField("Description", description, { description = it }, Icons.Rounded.Description, singleLine = false)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Category", style = MaterialTheme.typography.labelMedium)
            ChoiceChips(ServiceCategory.entries.map { it to it.label }, category, { category = it })
        }
        FormField("Provider title", provider, { provider = it }, Icons.Rounded.Badge, placeholder = "e.g. Oncologist")
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Icon", style = MaterialTheme.typography.labelMedium)
            ChoiceChips(SERVICE_ICONS.map { it to "" }, icon, { icon = it }, iconFor = { serviceIcon(it) })
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // Durations that fit slot locks (up to 45 minutes).
            Text("Duration", style = MaterialTheme.typography.labelMedium)
            ChoiceChips(listOf("15", "20", "30", "45").map { it to "$it min" }, duration, { duration = it })
            err("duration")?.let { Note(it, error = true) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Visit types", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(selected = inClinic, onClick = { inClinic = !inClinic }, label = { Text(ServiceMode.InClinic.label) })
                FilterChip(selected = online, onClick = { online = !online }, label = { Text(ServiceMode.Online.label) })
            }
            err("modes")?.let { Note(it, error = true) }
        }
        FormField("Sort order", sortOrder, { sortOrder = it.filter { c -> c.isDigit() || c == '-' } }, Icons.Rounded.Numbers, keyboardType = KeyboardType.Number, error = err("sort"))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Active", style = MaterialTheme.typography.titleSmall)
                Note(if (active) "Patients can book it." else "Hidden from patients.")
            }
            Switch(checked = active, onCheckedChange = { on -> if (!on && s?.active == true) confirmDeactivate = true else active = on })
        }
        if (s != null) ServiceDoctors(vm, s)
        action.error?.let { Note(it, error = true) }
    }
    if (confirmDeactivate) {
        com.afyaqueue.app.ui.components.ConfirmDialog(
            "Deactivate ${s?.name}?", "Patients can't book it any more. Existing appointments stay as they are.",
            "Deactivate", { active = false }, { confirmDeactivate = false },
        )
    }
}

/** MaterialCommunityIcons names offered for services (shared schema). */
private val SERVICE_ICONS = listOf(
    "stethoscope", "tooth-outline", "ribbon", "baby-face-outline", "hand-back-right-outline", "flask-outline",
    "heart-pulse", "eye-outline", "bone", "brain", "medical-bag",
)

/** Who provides this service (doctorServices links). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ServiceDoctors(vm: AdminViewModel, service: Service) {
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<com.afyaqueue.app.domain.model.Doctor?>(null) }
    fun linked(id: String) = links.value.orEmpty().any { it.serviceId == service.id && it.doctorId == id && it.active }
    val shown = doctors.value.orEmpty().filter { it.active || linked(it.id) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("Doctors", style = MaterialTheme.typography.labelMedium)
        if (shown.isEmpty()) Note("No doctors yet. Add doctors in Hospital Admin → Doctors.")
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            shown.forEach { d ->
                FilterChip(
                    selected = linked(d.id), label = { Text(d.name) },
                    onClick = { if (linked(d.id)) removing = d else vm.run { setLink(vm.hospitalId, d.id, service.id, true) } },
                )
            }
        }
    }
    removing?.let { d ->
        com.afyaqueue.app.ui.components.ConfirmDialog(
            "Remove ${d.name}?", "${d.name} won't be offered for ${service.name} any more.", "Remove",
            { vm.run { setLink(vm.hospitalId, d.id, service.id, false) } }, { removing = null },
        )
    }
}
