package com.afyaqueue.app.ui.patient

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.ui.platform.LocalContext
import com.afyaqueue.app.domain.model.serviceIdOfQueue
import com.afyaqueue.app.domain.usecase.PatientViews
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.Intents
import com.afyaqueue.app.ui.components.AppTopBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.ServiceCategory
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.navigation.toTab
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.appViewModel
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.Eyebrow
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.InitialsAvatar
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SectionHeader
import com.afyaqueue.app.ui.components.StatusPill
import com.afyaqueue.app.ui.components.SummaryBox
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing

/** How many catalog services Home offers as shortcuts. */
private const val SHORTCUT_COUNT = 5

/** Current hospital, tappable to switch (Patient mode's hospital). */
@Composable
fun HospitalContextButton(nav: NavHostController) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val hospital = state.patientHospital ?: return
    val canSwitch = state.hospitals.size > 1
    AfyaCard(onClick = if (canSwitch) ({ nav.navigate(PatientRoutes.HOSPITALS) }) else null, padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            IconTile(Icons.Rounded.LocalHospital, size = 36.dp)
            Column(Modifier.weight(1f)) {
                Text(hospital.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hospital.location ?: "Your hospital", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted, maxLines = 1)
            }
            if (canSwitch) Text("Change", style = MaterialTheme.typography.labelLarge, color = Afya.colors.brandText)
        }
    }
}

@Composable
fun PatientHomeScreen(nav: NavHostController, chrome: AreaChrome) {
    val session = container().session
    val state by session.state.collectAsStateWithLifecycle()
    val vm = appViewModel { PatientViewModel(it) }
    val appointments by vm.appointments.collectAsStateWithLifecycle()
    val queue by vm.queue.collectAsStateWithLifecycle()
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val hospital = state.patientHospital
    LaunchedEffect(hospital?.id) { hospital?.let { vm.ensureCatalogs(listOf(it.id)) } }
    val catalogLoad = hospital?.let { catalogs[it.id] }
    val catalog = (catalogLoad as? Load.Ready)?.value
    val firstName = (state.profile?.fullName?.ifBlank { null } ?: state.user?.displayName).orEmpty().trim().substringBefore(" ")

    // Home is about the current hospital (My Appointments shows every hospital).
    val list = (appointments as? Load.Ready)?.value.orEmpty().filter { it.hospitalId == hospital?.id }
    val next = PatientViews.next(list)
    val today = PatientViews.group(list).today.firstOrNull()
    val live = PatientViews.mostRelevant(PatientViews.activeEntries((queue as? Load.Ready)?.value.orEmpty().filter { it.hospitalId == hospital?.id }))

    AfyaScreen {
        AppTopBar(if (firstName.isNotBlank()) "${Dates.greeting()}, $firstName 👋" else "${Dates.greeting()} 👋", chrome.initials, chrome.onBell, chrome.onProfile)
        HospitalContextButton(nav)

        when {
            appointments is Load.Loading -> LoadingState("Loading your appointments")
            appointments is Load.Failed -> {
                Note("We couldn't load your appointments.", error = true)
                TextLink("Try again") { session.retry() }
            }
            next != null -> HeroCard(onClick = { nav.navigate(PatientRoutes.appointment(next.id)) }) {
                Eyebrow(if (Dates.dateKey(next.scheduledAt) == Dates.todayKey()) "Today's visit" else "Next appointment")
                val service = catalog?.service(next.serviceId)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    IconTile(serviceIcon(service?.icon ?: ""), pink = service?.tint == "pink")
                    Column(Modifier.weight(1f)) {
                        Text(service?.name ?: "Appointment", style = MaterialTheme.typography.titleLarge)
                        Text(catalog?.doctor(next.doctorId)?.name ?: "Any available doctor", style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted)
                    }
                    StatusPill(next.status.label, next.status.tone())
                }
                SummaryBox(
                    listOf(
                        Icons.Rounded.CalendarMonth to Dates.longDate(next.scheduledAt),
                        Icons.Rounded.Schedule to "${Dates.time(next.scheduledAt)} · ${next.durationMinutes ?: service?.durationMinutes ?: 30} min",
                    )
                )
            }
            else -> HeroCard(onClick = { nav.navigate(PatientRoutes.SERVICES) }) {
                Eyebrow("No upcoming visits")
                Text("Book your next appointment", style = MaterialTheme.typography.titleLarge)
                Note("Choose a service and a time that suits you. You'll join the queue when you check in on the day.")
            }
        }

        if (live != null) {
            val service = catalog?.service(list.firstOrNull { it.id == live.appointmentId }?.serviceId ?: serviceIdOfQueue(live.queueId))
            AfyaCard(onClick = { nav.toTab(Routes.P_QUEUE) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    IconTile(Icons.Rounded.FormatListNumbered)
                    Column(Modifier.weight(1f)) {
                        Text("${service?.name ?: "Your"} queue · #${live.queueNumber}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${live.peopleAhead} ahead · ~${live.estimatedWaitMinutes} min",
                            style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted,
                        )
                    }
                    StatusPill(PatientViews.presentation(live).first, live.status.tone())
                }
            }
        }

        // Tapping a service starts booking; View all opens Services.
        when (catalogLoad) {
            is Load.Ready -> if (catalogLoad.value.services.isNotEmpty()) {
                SectionHeader("Book a Service", "View all") { nav.navigate(PatientRoutes.SERVICES) }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    catalogLoad.value.services.take(SHORTCUT_COUNT).forEach { s ->
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable(role = Role.Button) { nav.navigate(PatientRoutes.service(s.id)) }
                                .padding(vertical = Spacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            IconTile(serviceIcon(s.icon), size = 52.dp, pink = s.tint == "pink")
                            Text(s.shortName ?: s.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            is Load.Failed -> {
                Note(catalogLoad.message, error = true)
                TextLink("Try again") { hospital?.let { vm.retryCatalog(it.id) } }
            }
            else -> LoadingState("Loading services")
        }

        if (today != null && catalog?.service(today.serviceId) != null) {
            val service = catalog.service(today.serviceId)!!
            val facility = catalog.doctor(today.doctorId)?.facility?.ifBlank { null } ?: hospital?.name ?: "Your hospital"
            SectionHeader("Today's Visit")
            AfyaCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    IconTile(Icons.Rounded.LocationOn)
                    Column(Modifier.weight(1f)) {
                        Text(facility, style = MaterialTheme.typography.titleSmall)
                        Text(service.name, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                    }
                }
                TextLink("Get Directions") { Intents.directions(context, hospital?.location?.let { "$facility, $it" } ?: facility) }
            }
        }
    }
}

@Composable
fun ServicesScreen(nav: NavHostController) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val vm = appViewModel { PatientViewModel(it) }
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val hospitalId = state.patientHospital?.id
    LaunchedEffect(hospitalId) { hospitalId?.let { vm.ensureCatalogs(listOf(it)) } }
    var category by rememberSaveable { mutableStateOf<String?>(null) }

    AfyaScreen(header = { ScreenHeader("Services", { nav.popBackStack() }) }) {
        Note("At ${state.patientHospital?.name.orEmpty()}")
        ChoiceChips(
            listOf<Pair<String?, String>>(null to "All") + ServiceCategory.entries.map { it.id to it.label },
            category, { category = it },
        )
        when (val c = hospitalId?.let { catalogs[it] }) {
            is Load.Ready -> {
                val shown = c.value.services.filter { category == null || it.category.id == category }
                if (shown.isEmpty()) EmptyState(Icons.Rounded.MedicalServices, "No services here yet", "Try another category.")
                shown.forEach { s ->
                    AfyaCard(onClick = { nav.navigate(PatientRoutes.service(s.id)) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            IconTile(serviceIcon(s.icon), pink = s.tint == "pink")
                            Column(Modifier.weight(1f)) {
                                Text(s.name, style = MaterialTheme.typography.titleSmall)
                                Text("${s.durationMinutes} min · ${s.category.label}", style = MaterialTheme.typography.bodySmall, color = Afya.colors.brandText)
                            }
                        }
                        if (s.description.isNotBlank()) Note(s.description)
                    }
                }
            }
            is Load.Failed -> {
                Note(c.message, error = true)
                TextLink("Try again") { hospitalId.let(vm::retryCatalog) }
            }
            else -> LoadingState("Loading services")
        }
    }
}

/** Service details, then the doctor choice (Any Available Doctor first). */
@Composable
fun ServiceDetailScreen(nav: NavHostController, serviceId: String) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val vm = appViewModel { PatientViewModel(it) }
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val hospitalId = state.patientHospital?.id
    LaunchedEffect(hospitalId) { hospitalId?.let { vm.ensureCatalogs(listOf(it)) } }
    var choice by rememberSaveable { mutableStateOf<String?>(null) } // null = any
    val c = hospitalId?.let { catalogs[it] }
    val catalog = (c as? Load.Ready)?.value
    val service = catalog?.service(serviceId)

    AfyaScreen(
        header = { ScreenHeader("Choose a Doctor", { nav.popBackStack() }) },
        footer = {
            if (service != null) {
                PrimaryButton("Continue", { nav.navigate(PatientRoutes.book(service.id, choice)) }, icon = Icons.Rounded.Schedule)
            }
        },
    ) {
        when {
            c is Load.Failed -> Note(c.message, error = true)
            catalog == null -> LoadingState("Loading service")
            service == null -> EmptyState(Icons.Rounded.MedicalServices, "This service is not available.")
            else -> {
                HeroCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        IconTile(serviceIcon(service.icon), size = 52.dp, pink = service.tint == "pink")
                        Column(Modifier.weight(1f)) {
                            Text(service.name, style = MaterialTheme.typography.titleLarge)
                            Text("${service.durationMinutes} min · ${service.modes.joinToString { it.label }}", style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted)
                        }
                    }
                    if (service.description.isNotBlank()) Note(service.description)
                }
                SectionHeader("Choose your ${service.providerTitle.ifBlank { "doctor" }.lowercase()}")
                DoctorOption(
                    selected = choice == null, title = "Any available doctor",
                    subtitle = "The first available doctor for ${service.name}", initials = null,
                ) { choice = null }
                val doctors = catalog.doctorsFor(service.id)
                if (doctors.isEmpty()) Note("No doctors are linked to this service yet. You can still book with any available doctor once hours are set.")
                doctors.forEach { d ->
                    DoctorOption(choice == d.id, d.name, listOf(d.specialty, d.facility).filter { it.isNotBlank() }.joinToString(" · "), d.initials) { choice = d.id }
                }
            }
        }
    }
}

@Composable
private fun DoctorOption(selected: Boolean, title: String, subtitle: String, initials: String?, onClick: () -> Unit) {
    AfyaCard(onClick = onClick, padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (initials != null) InitialsAvatar(initials) else IconTile(Icons.Rounded.Groups)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
            }
            if (selected) Icon(Icons.Rounded.CheckCircle, "Selected", tint = Afya.colors.brandVivid)
            else RadioButton(selected = false, onClick = onClick, modifier = Modifier.width(24.dp))
        }
    }
}
