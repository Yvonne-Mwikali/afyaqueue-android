package com.afyaqueue.app.ui.patient

import com.afyaqueue.app.ui.common.areaViewModel
import com.afyaqueue.app.ui.components.EmptyState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.serviceIdOfQueue
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.PatientViews
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.navigation.toTab
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.Intents
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.accountIdentity
import com.afyaqueue.app.ui.common.appViewModel
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.Eyebrow
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SearchBox
import com.afyaqueue.app.ui.components.SectionHeader
import com.afyaqueue.app.ui.components.TertiaryButton
import com.afyaqueue.app.ui.components.bleedHorizontally
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.components.serviceIcon
import com.afyaqueue.app.ui.components.surfaceShadow
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Radius
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.time.format.TextStyle
import java.util.Locale

/** How many catalog services Home offers as shortcuts. */
private const val SHORTCUT_COUNT = 5

/** Visible shortcut columns on a standard phone; the fraction lets the next tile peek. */
private const val VISIBLE_COLUMNS = 4.25f

/** Narrowest readable shortcut column before system font scaling. */
private val MIN_COLUMN_WIDTH = 76.dp

/** Services filter chips (reference SERVICE_FILTERS), keyed by category id; null = all. */
private val SERVICE_FILTERS = listOf<Pair<String?, String>>(
    null to "All Services",
    "primary" to "Primary Care",
    "specialty" to "Specialties",
    "diagnostic" to "Diagnostics",
)

/**
 * "AfyaCare Hospital ▾ · Westlands, Nairobi" (reference HospitalContextButton):
 * the patient's current hospital, tap to switch.
 */
@Composable
fun HospitalContextButton(nav: NavHostController) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val hospital = state.patientHospital ?: return
    val canSwitch = state.hospitals.size > 1
    val c = Afya.colors
    Row(
        if (canSwitch) {
            Modifier
                .pressable(AfyaShape.pill, pressedScale = 0.97f) { nav.navigate(PatientRoutes.HOSPITALS) }
                .semantics(mergeDescendants = true) { contentDescription = "Hospital: ${hospital.name}. Switch hospital" }
        } else Modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Mdi.HospitalBuilding, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.sm))
        Text(
            hospital.name,
            style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold),
            color = c.foreground,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (canSwitch) Icon(Mdi.ChevronDown, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.sm))
        hospital.location?.takeIf { it.isNotBlank() }?.let { location ->
            Text(
                "· $location", style = AfyaType.caption, color = c.muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

@Composable
fun PatientHomeScreen(nav: NavHostController, chrome: AreaChrome) {
    val session = container().session
    val state by session.state.collectAsStateWithLifecycle()
    val vm = areaViewModel(PATIENT_DATA) { PatientViewModel(it) }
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
    // The hero waits for the catalog so it doesn't flash a placeholder service.
    val loadingNext = appointments is Load.Loading || (next != null && hospital != null && catalogLoad !is Load.Ready && catalogLoad !is Load.Failed)

    AfyaScreen {
        AppTopBar(if (firstName.isNotBlank()) "${Dates.greeting()}, $firstName 👋" else "${Dates.greeting()} 👋", chrome.initials, chrome.onBell, chrome.onProfile)
        HospitalContextButton(nav)

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
            when {
                loadingNext -> LoadingState("Loading your appointments")
                appointments is Load.Failed -> RetryBlock("We couldn't load your appointments.", Modifier.padding(vertical = Spacing.lg)) { session.retry() }
                next != null -> {
                    val service = catalog?.service(next.serviceId)
                    val doctorName = catalog?.doctor(next.doctorId)?.name ?: "Any available doctor"
                    val serviceName = service?.name ?: "Appointment"
                    val ends = next.scheduledAt.plusSeconds((next.durationMinutes ?: service?.durationMinutes ?: 30) * 60L)
                    val day = relativeDay(next.scheduledAt)
                    val date = Dates.shortDate(next.scheduledAt)
                    val range = "${Dates.time(next.scheduledAt)} – ${Dates.time(ends)}"
                    AppointmentHero(
                        description = "Next appointment, $day: $serviceName with $doctorName, $date, $range",
                        chip = day,
                        title = serviceName,
                        rows = listOf(
                            Triple(Mdi.AccountOutline, doctorName, false),
                            Triple(Mdi.CalendarClockOutline, "$date · $range", true),
                        ),
                    ) { nav.navigate(PatientRoutes.appointment(next.id)) }
                }
                else -> AppointmentHero(
                    description = "No upcoming appointments. Book a service.",
                    chip = null,
                    title = "No upcoming appointments",
                    rows = listOf(Triple(Mdi.Stethoscope, "Book a service to get started.", true)),
                ) { nav.navigate(PatientRoutes.SERVICES) }
            }

            if (live != null) {
                val service = catalog?.service(list.firstOrNull { it.id == live.appointmentId }?.serviceId ?: serviceIdOfQueue(live.queueId))
                QueueSummaryCard(
                    serviceName = service?.name ?: "Your",
                    queueNumber = live.queueNumber,
                    peopleAhead = live.peopleAhead,
                    waitMinutes = live.estimatedWaitMinutes,
                ) { nav.toTab(Routes.P_QUEUE) }
            }
        }

        // Open layout: tapping a service starts booking; View all opens Services.
        when (catalogLoad) {
            is Load.Ready -> if (catalogLoad.value.services.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    SectionHeader("Book a Service", "View all") { nav.navigate(PatientRoutes.SERVICES) }
                    ServiceShortcutRow(catalogLoad.value.services.take(SHORTCUT_COUNT)) { nav.navigate(PatientRoutes.service(it.id)) }
                }
            }
            is Load.Failed -> RetryBlock(catalogLoad.message) { hospital?.let { vm.retryCatalog(it.id) } }
            else -> Unit
        }

        if (today != null && catalog?.service(today.serviceId) != null) {
            val service = catalog.service(today.serviceId)!!
            val facility = catalog.doctor(today.doctorId)?.facility?.ifBlank { null } ?: hospital?.name ?: "Your hospital"
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SectionHeader("Today's Visit")
                VisitLocationCard(facility, service.name) {
                    Intents.directions(context, hospital?.location?.let { "$facility, $it" } ?: facility)
                }
            }
        }
    }
}

@Composable
fun ServicesScreen(nav: NavHostController) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val vm = areaViewModel(PATIENT_DATA) { PatientViewModel(it) }
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val hospitalId = state.patientHospital?.id
    LaunchedEffect(hospitalId) { hospitalId?.let { vm.ensureCatalogs(listOf(it)) } }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val initials = accountIdentity().third

    AfyaScreen {
        AppTopBar(
            "Services", initials,
            onBell = { nav.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true } },
            onProfile = { nav.toTab(Routes.P_PROFILE) },
            subtitle = "Find and book the right care for you.",
            large = true,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            SearchBox(query, { query = it }, "Search for a service, specialty or condition...")
            ChoiceChips(SERVICE_FILTERS, category, { category = it })
        }
        val c = hospitalId?.let { catalogs[it] }
        val all = (c as? Load.Ready)?.value?.services.orEmpty()
        val needle = query.trim().lowercase()
        val shown = all.filter {
            (category == null || it.category.id == category) &&
                (needle.isEmpty() || it.name.lowercase().contains(needle) || it.description.lowercase().contains(needle))
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            shown.chunked(2).forEach { row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    row.forEach { s ->
                        ServiceCard(s, Modifier.weight(1f).fillMaxHeight()) { nav.navigate(PatientRoutes.service(s.id)) }
                    }
                    // Keep a lone last card at half width.
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            when {
                c is Load.Failed && all.isEmpty() ->
                    RetryBlock("We couldn't load services. Check your connection.", Modifier.padding(vertical = Spacing.xxl)) { hospitalId?.let(vm::retryCatalog) }
                c !is Load.Ready && all.isEmpty() -> LoadingState("Loading services")
                shown.isEmpty() -> if (all.isEmpty()) {
                    EmptyState(Mdi.MedicalBag, "No services yet", "This hospital hasn't listed any services. Check back soon or contact the hospital.")
                } else {
                    EmptyState(Mdi.Magnify, "No matching services", "Try another word, or browse all services.")
                }
            }
        }
    }
}

/** Service details, then the doctor choice (Any Available Doctor first). */
@Composable
fun ServiceDetailScreen(nav: NavHostController, serviceId: String) {
    val state by container().session.state.collectAsStateWithLifecycle()
    val vm = areaViewModel(PATIENT_DATA) { PatientViewModel(it) }
    val catalogs by vm.catalogs.collectAsStateWithLifecycle()
    val hospitalId = state.patientHospital?.id
    LaunchedEffect(hospitalId) { hospitalId?.let { vm.ensureCatalogs(listOf(it)) } }
    var choice by rememberSaveable { mutableStateOf<String?>(null) } // null = any
    val c = hospitalId?.let { catalogs[it] }
    val catalog = (c as? Load.Ready)?.value
    val service = catalog?.service(serviceId)

    AfyaScreen(
        header = { ScreenHeader(service?.name ?: "Service", { nav.popBackStack() }) },
        footer = if (service != null) {
            { PrimaryButton("Continue", { nav.navigate(PatientRoutes.book(service.id, choice)) }) }
        } else null,
    ) {
        when {
            c is Load.Failed -> RetryBlock("We couldn't load this service. Check your connection.", alignStart = true) {
                hospitalId?.let(vm::retryCatalog)
            }
            catalog == null -> LoadingState("Loading service")
            service == null -> Text("This service is not available.", style = AfyaType.body, color = Afya.colors.muted)
            else -> {
                ServiceDetailCard(service)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
                    Column {
                        Text(
                            "Choose a Doctor", style = AfyaType.sectionTitle, color = Afya.colors.foreground,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text("Select a doctor to continue with your booking.", style = AfyaType.supporting, color = Afya.colors.muted)
                    }
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AnyDoctorOption(service.providerTitle, selected = choice == null) { choice = null }
                        val doctors = catalog.doctorsFor(service.id)
                        doctors.forEach { d -> DoctorOption(d, selected = choice == d.id) { choice = d.id } }
                        if (doctors.isEmpty()) {
                            Text(
                                "No specific doctors are listed for this service yet.",
                                style = AfyaType.supporting, color = Afya.colors.muted,
                                modifier = Modifier.padding(horizontal = Spacing.xs),
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ---------- Home pieces (reference appointment-hero, queue-summary-card, service-shortcut, visit-location-card) ---------- */

/** "Today", "Tomorrow", else the short weekday (reference formatRelativeDay). */
private fun relativeDay(at: Instant): String {
    val day = at.atZone(Dates.zone).toLocalDate()
    return when (ChronoUnit.DAYS.between(Dates.today(), day)) {
        0L -> "Today"
        1L -> "Tomorrow"
        else -> day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    }
}

/** Muted message with a tertiary "Try again" (the reference's inline error states). */
@Composable
private fun RetryBlock(message: String, modifier: Modifier = Modifier, alignStart: Boolean = false, onRetry: () -> Unit) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (alignStart) Spacing.md else Spacing.sm),
    ) {
        Text(message, style = AfyaType.body, color = Afya.colors.muted, textAlign = if (alignStart) TextAlign.Start else TextAlign.Center)
        TertiaryButton("Try again", onRetry)
    }
}

/**
 * Home's lead block (reference AppointmentHero / AppointmentHeroEmpty):
 * hero gradient, calendar eyebrow with a relative-day chip, the 22 title,
 * icon detail rows, and the portrait slot anchored bottom-right.
 */
@Composable
private fun AppointmentHero(
    description: String,
    chip: String?,
    title: String,
    rows: List<Triple<ImageVector, String, Boolean>>,
    onClick: () -> Unit,
) {
    val c = Afya.colors
    val shape = AfyaShape.card
    Box(
        Modifier
            .fillMaxWidth()
            .surfaceShadow(shape)
            .pressable(shape, onClick = onClick)
            .background(Brush.horizontalGradient(listOf(c.heroFrom, c.heroTo)))
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.BottomEnd) { PortraitSlot() }
        Column(Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Icon(Mdi.CalendarMonthOutline, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
                Text("Next Appointment", style = AfyaType.eyebrow, color = c.brandText, modifier = Modifier.weight(1f))
                if (chip != null) {
                    Box(
                        Modifier
                            .background(c.brandSubtle, AfyaShape.pill)
                            .padding(horizontal = Spacing.md, vertical = Spacing.xxs),
                    ) {
                        Text(chip, style = AfyaType.caption.copy(fontWeight = FontWeight.SemiBold), color = c.onBrandSubtle, maxLines = 1)
                    }
                }
            }
            Text(
                title, style = AfyaType.cardTitle, color = c.foreground,
                modifier = Modifier.padding(top = Spacing.xxs, end = if (chip == null) 120.dp else 0.dp),
            )
            // End padding keeps text clear of the 122dp portrait slot.
            Column(Modifier.padding(top = Spacing.sm, end = 120.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                rows.forEach { (icon, text, muted) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.itemGap)) {
                        Icon(icon, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
                        Text(
                            text,
                            style = if (muted) AfyaType.supporting else AfyaType.detail,
                            color = if (muted) c.muted else c.foreground,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Portrait slot at the reference proportions: 152dp wide, full height, soft
 * peach shapes and an arch holding the doctor glyph (placeholder until owned
 * doctor imagery exists).
 */
@Composable
private fun PortraitSlot() {
    val c = Afya.colors
    Box(
        Modifier
            .width(152.dp)
            .fillMaxHeight(),
    ) {
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 32.dp, y = 24.dp)
                .size(160.dp)
                .background(c.brandSubtle, CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 16.dp, y = 24.dp)
                .size(96.dp)
                .alpha(0.7f)
                .background(c.brandBlob, CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-12).dp)
                .size(width = 122.dp, height = 120.dp)
                .clip(RoundedCornerShape(topStartPercent = 50, topEndPercent = 50))
                .background(c.surface.copy(alpha = 0.7f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Icon(Mdi.Doctor, null, tint = c.brandBlob, modifier = Modifier.size(104.dp))
        }
    }
}

/** Compact live-queue status, secondary to the hero (reference QueueSummaryCard). */
@Composable
private fun QueueSummaryCard(serviceName: String, queueNumber: Int, peopleAhead: Int, waitMinutes: Int, onClick: () -> Unit) {
    val c = Afya.colors
    val shape = AfyaShape.card
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(shape, onClickLabel = "Open the Queue tab", onClick = onClick)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            .clearAndSetSemantics {
                contentDescription = "Live queue, $serviceName. Number $queueNumber in line, $peopleAhead ahead, about $waitMinutes minutes."
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(Mdi.AccountGroup, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.lg))
        Column(Modifier.weight(1f)) {
            Eyebrow("Live Queue")
            Text("#$queueNumber in line", style = AfyaType.cardPrimary, color = c.foreground)
            Text("$peopleAhead ahead · ~$waitMinutes min", style = AfyaType.supporting, color = c.muted)
        }
        Icon(Mdi.ChevronRight, null, tint = c.muted, modifier = Modifier.size(IconSize.md))
    }
}

/**
 * One scrolling row of 56dp service tiles with labels (reference
 * ServiceShortcutRow): about four visible, the next one peeking; columns
 * never shrink below a readable width.
 */
@Composable
private fun ServiceShortcutRow(services: List<Service>, onClick: (Service) -> Unit) {
    val screen = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val fontScale = LocalDensity.current.fontScale
    val width: Dp = max((screen - Spacing.gutter) / VISIBLE_COLUMNS, MIN_COLUMN_WIDTH * maxOf(1f, fontScale))
    Row(
        Modifier
            .bleedHorizontally(Spacing.gutter)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.sm),
    ) {
        services.forEach { s ->
            Column(
                Modifier
                    .width(width)
                    .pressable(AfyaShape.tile, pressedScale = 0.96f) { onClick(s) }
                    .clearAndSetSemantics { contentDescription = "Book ${s.name}" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.itemGap),
            ) {
                IconTile(serviceIcon(s.icon), size = Sizes.tile, pink = s.tint == "pink")
                Text(
                    s.shortName ?: s.name, style = AfyaType.tileLabel, color = Afya.colors.foreground,
                    textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Where today's visit is, plus a small Directions pill (reference VisitLocationCard). */
@Composable
private fun VisitLocationCard(facility: String, department: String, onDirections: () -> Unit) {
    val c = Afya.colors
    val shape = AfyaShape.card
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.surface, shape)
            .border(1.dp, c.border, shape)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
        ) {
            Text(facility, style = AfyaType.cardPrimary, color = c.foreground)
            Text(department, style = AfyaType.supporting, color = c.muted)
        }
        Row(
            Modifier
                .height(Sizes.chip)
                .pressable(AfyaShape.pill, pressedScale = 0.96f, onClick = onDirections)
                .background(c.brandSubtle)
                .padding(horizontal = Spacing.md)
                .clearAndSetSemantics { contentDescription = "Get directions to $facility" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(Mdi.MapMarker, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.sm))
            Text("Directions", style = AfyaType.caption.copy(fontWeight = FontWeight.SemiBold), color = c.onBrandSubtle)
        }
    }
}

/* ---------- Services pieces (reference service-card, service-detail-card, doctor-option) ---------- */

/** Light card for the two-column Services grid, with soft corner circles (reference ServiceCard). */
@Composable
private fun ServiceCard(service: Service, modifier: Modifier, onClick: () -> Unit) {
    val c = Afya.colors
    val shape = AfyaShape.card
    val pink = service.tint == "pink"
    Box(
        modifier
            .surfaceShadow(shape)
            .pressable(shape, onClick = onClick)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .semantics(mergeDescendants = true) { contentDescription = "${service.name}. ${service.description}" },
    ) {
        // Decorative corner circles.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 32.dp, y = (-32).dp)
                .size(96.dp)
                .alpha(0.6f)
                .background(if (pink) c.tintPink else c.brandSubtle, CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 12.dp, y = (-12).dp)
                .size(56.dp)
                .alpha(0.8f)
                .background(c.surfaceSecondary, CircleShape),
        )
        Column(
            Modifier
                .fillMaxHeight()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            IconTile(serviceIcon(service.icon), size = Sizes.tile, pink = pink)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(service.name, style = AfyaType.itemTitle, color = c.foreground, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(service.description, style = AfyaType.supportingTight, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("View Details", style = AfyaType.supporting.copy(fontWeight = FontWeight.Bold), color = c.brandText, modifier = Modifier.weight(1f))
                Icon(Mdi.ChevronRight, null, tint = c.brandText, modifier = Modifier.size(IconSize.md))
            }
        }
    }
}

/** Service summary at the top of Service Detail: hero band, then three key facts (reference ServiceDetailCard). */
@Composable
private fun ServiceDetailCard(service: Service) {
    val c = Afya.colors
    val shape = AfyaShape.card
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(c.heroFrom, c.heroTo)))
            .border(1.dp, c.border, shape),
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            IconTile(serviceIcon(service.icon), size = Sizes.tile, pink = service.tint == "pink")
            Column(Modifier.weight(1f)) {
                Text(service.name, style = AfyaType.sectionTitle, color = c.foreground)
                if (service.description.isNotBlank()) Text(service.description, style = AfyaType.supporting, color = c.muted)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(c.surface)
                .padding(horizontal = Spacing.xs, vertical = Spacing.sm),
        ) {
            Fact(Mdi.AccountTieOutline, "Consultation", service.providerTitle)
            FactDivider()
            Fact(Mdi.CalendarClockOutline, "Duration", "${service.durationMinutes} min")
            FactDivider()
            Fact(Mdi.VideoOutline, "Available", service.modes.joinToString(" & ") { it.label })
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Fact(icon: ImageVector, label: String, value: String) {
    Row(
        Modifier
            .weight(1f)
            .padding(horizontal = Spacing.sm)
            .clearAndSetSemantics { contentDescription = "$label $value" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = AfyaType.caption, color = Afya.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = AfyaType.caption.copy(fontWeight = FontWeight.SemiBold), color = Afya.colors.foreground, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FactDivider() {
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(Afya.colors.separator),
    )
}

/**
 * Compact selectable card (reference OptionShell): media, content and a
 * radio. Selected adds a thin orange border and a faint warm tint.
 */
@Composable
private fun OptionShell(
    selected: Boolean,
    description: String,
    onSelect: () -> Unit,
    media: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = Afya.colors
    val shape = AfyaShape.card
    val fill by animateColorAsState(if (selected) c.brandSubtle.copy(alpha = 0.4f) else c.surface, tween(Motion.FAST), label = "option-fill")
    val edge by animateColorAsState(if (selected) c.brandVivid.copy(alpha = 0.7f) else c.border, tween(Motion.FAST), label = "option-edge")
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(shape, role = Role.RadioButton, pressedScale = 0.99f, onClick = onSelect)
            .background(fill)
            .border(1.dp, edge, shape)
            .padding(horizontal = Spacing.md, vertical = Spacing.itemGap)
            .clearAndSetSemantics {
                this.selected = selected
                contentDescription = description
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        media()
        Column(Modifier.weight(1f)) { content() }
        Radio(selected)
    }
}

@Composable
private fun Radio(selected: Boolean) {
    val c = Afya.colors
    val dot by animateFloatAsState(if (selected) 1f else 0f, Motion.snappy(), label = "radio-dot")
    val ring by animateColorAsState(if (selected) c.brandVivid else c.muted.copy(alpha = 0.5f), tween(Motion.FAST), label = "radio-ring")
    Box(
        Modifier
            .size(24.dp)
            .border(2.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(12.dp)
                .graphicsLayer { scaleX = dot; scaleY = dot; alpha = dot.coerceIn(0f, 1f) }
                .background(c.brandVivid, CircleShape),
        )
    }
}

/** The first-class "Any available doctor" option: a simple choice, not a profile. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnyDoctorOption(providerTitle: String, selected: Boolean, onSelect: () -> Unit) {
    val c = Afya.colors
    val subtitle = "Next available ${providerTitle.ifBlank { "doctor" }.lowercase()}"
    OptionShell(
        selected = selected,
        description = "Any available doctor. $subtitle. Shortest wait time.",
        onSelect = onSelect,
        media = {
            Box(Modifier.size(48.dp).background(c.brandSubtle, AfyaShape.tile), contentAlignment = Alignment.Center) {
                Icon(Mdi.AccountGroup, null, tint = c.brandVivid, modifier = Modifier.size(26.dp))
            }
        },
    ) {
        Text("Any available doctor", style = AfyaType.cardPrimary, color = c.foreground)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(subtitle, style = AfyaType.supporting, color = c.muted)
            Box(
                Modifier
                    .background(c.brandSubtle, RoundedCornerShape(Radius.lg))
                    .padding(horizontal = 6.dp, vertical = Spacing.xxs),
            ) {
                Text("Shortest wait time", style = AfyaType.caption.copy(fontWeight = FontWeight.SemiBold), color = c.onBrandSubtle)
            }
        }
    }
}

/** A specific doctor: initials portrait, name, specialty, and one rating · facility line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DoctorOption(doctor: Doctor, selected: Boolean, onSelect: () -> Unit) {
    val c = Afya.colors
    val rating = String.format(Locale.getDefault(), "%.1f", doctor.rating)
    OptionShell(
        selected = selected,
        description = "${doctor.name}, ${doctor.specialty}. Rated $rating from ${doctor.reviewCount} reviews. ${doctor.facility}.",
        onSelect = onSelect,
        media = {
            Box(
                Modifier
                    .size(Sizes.tile)
                    .background(Brush.linearGradient(listOf(c.tileFrom, c.tileTo)), AfyaShape.tile),
                contentAlignment = Alignment.Center,
            ) {
                Text(doctor.initials, style = AfyaType.cardPrimary.copy(fontWeight = FontWeight.Bold), color = c.onBrandSubtle)
            }
        },
    ) {
        Text(doctor.name, style = AfyaType.cardPrimary, color = c.foreground)
        if (doctor.specialty.isNotBlank()) Text(doctor.specialty, style = AfyaType.supporting, color = c.muted)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Mdi.Star, null, tint = c.brandVivid, modifier = Modifier.size(14.dp))
            Text(rating, style = AfyaType.caption.copy(fontWeight = FontWeight.SemiBold), color = c.brandText)
            Text(
                "(${doctor.reviewCount})" + if (doctor.facility.isNotBlank()) " · ${doctor.facility}" else "",
                style = AfyaType.caption, color = c.muted,
            )
        }
    }
}
