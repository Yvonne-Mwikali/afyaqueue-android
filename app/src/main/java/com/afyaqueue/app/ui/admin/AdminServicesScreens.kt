package com.afyaqueue.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.data.repository.ServiceInput
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.ServiceCategory
import com.afyaqueue.app.domain.model.ServiceMode
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing

/** All of this hospital's services, active and inactive. Never deleted: deactivate instead. */
@Composable
fun AdminServicesScreen(vm: AdminViewModel, onBack: () -> Unit, open: (String) -> Unit) {
    val services by vm.services.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    AfyaScreen(header = { ScreenHeader("Services", onBack) }) {
        val list = services.value
        when {
            services.failed -> Note("We couldn't load services. Check your connection.", error = true)
            list == null -> LoadingState("Loading services")
            list.isEmpty() -> EmptyState(
                Mdi.MedicalBag, "No services yet",
                "Create the services patients can book, then assign doctors.", "Add service",
            ) { open(AdminRoutes.NEW) }
            else -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                list.forEach { s ->
                    val doctors = links.value.orEmpty().count { it.serviceId == s.id && it.active }
                    AdminRow(
                        title = s.name,
                        subtitle = "${s.durationMinutes} min · ${s.modes.joinToString(" & ") { it.label }}",
                        detail = "$doctors doctor${if (doctors == 1) "" else "s"}",
                        pill = if (s.active) "Active" to Tone.Success else "Inactive" to Tone.Muted,
                        icon = serviceIcon(s.icon),
                        muted = !s.active,
                        onClick = { open(s.id) },
                    )
                }
            }
        }
        PrimaryButton("Add service", { open(AdminRoutes.NEW) }, icon = Mdi.Plus)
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
            if (services.value == null && !services.failed) LoadingState("Loading service") else Note("This service isn't in your hospital.")
        }
        return
    }
    ServiceForm(vm, existing, nextSortOrder = (services.value?.maxOfOrNull { it.sortOrder } ?: 0) + 1, onBack = onBack)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceForm(vm: AdminViewModel, s: Service?, nextSortOrder: Int, onBack: () -> Unit) {
    val c = Afya.colors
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
        header = { ScreenHeader(if (s == null) "Add service" else s.name, onBack) },
        footer = {
            PrimaryButton(if (action.busy) "Saving…" else "Save service", {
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            IconTile(serviceIcon(icon), size = Sizes.tile)
            Text(
                if (s != null) "Changes apply to new bookings right away." else "New services are bookable once saved and active.",
                style = AfyaType.supporting, color = c.muted, modifier = Modifier.weight(1f),
            )
        }
        AdminSection("Details") {
            FormField("Name", name, { name = it }, Mdi.TagOutline, error = err("name"), placeholder = "e.g. Physiotherapy")
            FormField("Description", description, { description = it }, Mdi.Text, placeholder = "Short line patients see")
            FormField("Who patients see", provider, { provider = it }, Mdi.AccountOutline, placeholder = "e.g. Physiotherapist")
            FormField("Sort order", sortOrder, { sortOrder = it.filter { ch -> ch.isDigit() || ch == '-' } }, Mdi.Numeric, keyboardType = KeyboardType.Number, error = err("sort"))
        }
        AdminSection("Category") {
            ChoiceChips(ServiceCategory.entries.map { it to it.label }, category, { category = it })
        }
        AdminSection("Icon") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SERVICE_ICONS.forEach { id ->
                    AdminButton(
                        "", { icon = id }, Modifier.semantics { contentDescription = "Icon $id" },
                        primary = icon == id, small = true, selectable = true,
                    ) { IconTile(serviceIcon(id), size = Sizes.tileSmall - Spacing.sm) }
                }
            }
        }
        AdminSection("Duration") {
            // Durations that fit slot locks (up to 45 minutes).
            ChoiceChips(listOf("15", "20", "30", "45").map { it to "$it min" }, duration, { duration = it })
            err("duration")?.let { Note(it, error = true) }
        }
        AdminSection("Visit types") {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AdminButton(ServiceMode.InClinic.label, { inClinic = !inClinic }, primary = inClinic, small = true, selectable = true)
                AdminButton(ServiceMode.Online.label, { online = !online }, primary = online, small = true, selectable = true)
            }
            err("modes")?.let { Note(it, error = true) }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(c.surface, AfyaShape.tile)
                .border(1.dp, c.border, AfyaShape.tile)
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        ) {
            AdminSwitchRow(
                "Active", "Shown to patients for booking", active,
                { on -> if (!on && s?.active == true) confirmDeactivate = true else active = on },
                supportingCaption = true,
            )
        }
        if (s != null) ServiceDoctors(vm, s)
        action.error?.let { Note(it, error = true) }
    }
    if (confirmDeactivate) {
        ConfirmDialog(
            "Deactivate ${s?.name}?", "It disappears from booking. Existing appointments and history stay. You can reactivate it later.",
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceDoctors(vm: AdminViewModel, service: Service) {
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<Doctor?>(null) }
    fun linked(id: String) = links.value.orEmpty().any { it.serviceId == service.id && it.doctorId == id && it.active }
    val shown = doctors.value.orEmpty().filter { it.active || linked(it.id) }
    AdminSection("Doctors") {
        if (shown.isEmpty()) Note("No doctors yet. Add doctors in Hospital Admin → Doctors.")
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            shown.forEach { d ->
                AdminButton(
                    d.name,
                    { if (linked(d.id)) removing = d else vm.run { setLink(vm.hospitalId, d.id, service.id, true) } },
                    primary = linked(d.id), small = true, selectable = true,
                )
            }
        }
    }
    removing?.let { d ->
        ConfirmDialog(
            "Remove ${d.name}?", "${d.name} won't be offered for ${service.name} any more.", "Remove",
            { vm.run { setLink(vm.hospitalId, d.id, service.id, false) } }, { removing = null },
        )
    }
}
