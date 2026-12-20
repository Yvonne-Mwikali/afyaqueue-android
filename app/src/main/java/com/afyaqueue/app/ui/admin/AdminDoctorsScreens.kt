package com.afyaqueue.app.ui.admin

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.data.repository.DoctorAvailability
import com.afyaqueue.app.data.repository.DoctorInput
import com.afyaqueue.app.data.repository.NewDoctorInput
import com.afyaqueue.app.domain.model.AbsenceKind
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.DoctorAbsence
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.model.normalizeEmail
import com.afyaqueue.app.domain.usecase.AccountStatus
import com.afyaqueue.app.domain.usecase.Weekdays
import com.afyaqueue.app.domain.usecase.DoctorChoice
import com.afyaqueue.app.domain.usecase.MemberEdit
import com.afyaqueue.app.domain.usecase.TeamRules
import com.afyaqueue.app.domain.usecase.AdminRules
import com.afyaqueue.app.domain.usecase.Availability
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.TimeOff
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AfyaSheet
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.ConfirmDialog
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.components.SegmentedTabs
import com.afyaqueue.app.ui.components.SheetAction
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.flow.catch


private fun accountTone(s: AccountStatus) = when (s) {
    AccountStatus.Linked -> Tone.Success
    is AccountStatus.Pending -> Tone.Warning
    AccountStatus.None -> Tone.Muted
}

/** The hospital's doctors, with services and login status. Accounts are optional. */
@Composable
fun AdminDoctorsScreen(vm: AdminViewModel, onBack: () -> Unit, open: (String) -> Unit, add: () -> Unit) {
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    val services by vm.services.collectAsStateWithLifecycle()
    val invites by vm.invites.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(true) }
    val all = doctors.value.orEmpty()
    val rows = all.filter { it.active == activeTab }
    fun serviceNames(doctorId: String) = links.value.orEmpty().filter { it.doctorId == doctorId && it.active }
        .mapNotNull { l -> services.value.orEmpty().firstOrNull { it.id == l.serviceId }?.name }.joinToString(", ")

    AfyaScreen(header = { ScreenHeader("Doctors", onBack) }) {
        SegmentedTabs(listOf(true to "Active · ${all.count { it.active }}", false to "Inactive · ${all.count { !it.active }}"), activeTab, { activeTab = it })
        when {
            doctors.failed -> Note("We couldn't load doctors. Check your connection.", error = true)
            doctors.loading -> LoadingState("Loading doctors")
            rows.isEmpty() -> EmptyState(
                Mdi.Doctor,
                if (activeTab) "No doctors yet" else "No inactive doctors",
                if (activeTab) "Add a doctor, assign services and hours. Inviting their login is optional." else "Deactivated doctors appear here and can be reactivated.",
                if (activeTab) "Add doctor" else null,
            ) { add() }
            else -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                rows.forEach { d ->
                    val status = AdminRules.accountStatus(d, invites.value.orEmpty())
                    AdminRow(
                        title = d.name,
                        subtitle = d.specialty,
                        detail = serviceNames(d.id).ifBlank { "No services yet" },
                        pill = status.label to accountTone(status),
                        icon = Mdi.Doctor,
                        muted = !d.active,
                        onClick = { open(d.id) },
                    )
                }
            }
        }
        PrimaryButton("Add doctor", add, icon = Mdi.AccountPlusOutline)
    }
}

/** Wrapping HeroUI sm buttons, primary when chosen (reference services toggles). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServiceToggles(services: List<Pair<String, String>>, selected: (String) -> Boolean, onToggle: (String, String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        services.forEach { (id, name) ->
            AdminButton(name, { onToggle(id, name) }, primary = selected(id), small = true, selectable = true)
        }
    }
}

/**
 * Add a doctor without needing their account: the record, services and
 * weekly hours are saved together, so they're bookable straight away when
 * active. An invitation email is optional and can be sent later.
 */
@Composable
fun NewDoctorScreen(vm: AdminViewModel, onBack: () -> Unit, onCreated: (String) -> Unit) {
    val hospital by vm.hospital.collectAsStateWithLifecycle()
    val services by vm.services.collectAsStateWithLifecycle()
    val invites by vm.invites.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearAction() }
    var name by rememberSaveable { mutableStateOf("") }
    var specialty by rememberSaveable { mutableStateOf("") }
    var facility by rememberSaveable { mutableStateOf("") }
    var active by rememberSaveable { mutableStateOf(true) }
    // Recurring weekly hours: (weekday 0=Sun..6, "HH:mm", "HH:mm"); nothing preselected.
    val hours = rememberSaveable(saver = HoursSaver) { mutableStateListOf<Triple<Int, String, String>>() }
    var email by rememberSaveable { mutableStateOf("") }
    val serviceIds = remember { mutableStateListOf<String>() }
    val activeServices = services.value.orEmpty().filter { it.active }

    AfyaScreen(
        header = { ScreenHeader("Add doctor", onBack) },
        footer = {
            PrimaryButton(if (action.busy) "Saving…" else "Save doctor", {
                if (name.isBlank() || specialty.isBlank()) { vm.fail("Enter the doctor's name and specialty."); return@PrimaryButton }
                val windows = hoursToWindows(hours, "")
                AdminRules.scheduleProblem(windows)?.let { vm.fail(it); return@PrimaryButton }
                if (email.isNotBlank()) TeamRules.inviteProblem(email, members.value.orEmpty())?.let { vm.fail(it); return@PrimaryButton }
                var createdId = ""
                vm.run(then = { onCreated(createdId) }) {
                    createdId = createDoctor(
                        vm.hospitalId,
                        NewDoctorInput(
                            name = name.trim(), specialty = specialty.trim(),
                            facility = facility.trim().ifBlank { hospital.value?.name.orEmpty() }, active = active,
                            serviceIds = serviceIds.toList(),
                            windows = windows,
                            inviteEmail = email,
                        ),
                        invites.value.orEmpty(),
                    )
                }
            }, loading = action.busy)
        },
    ) {
        AdminSection("Doctor") {
            FormField("Full name", name, { name = it }, Mdi.AccountOutline, placeholder = "Dr. Jane Wanjiku", capitalization = KeyboardCapitalization.Words)
            FormField("Specialty", specialty, { specialty = it }, Mdi.Stethoscope, placeholder = "Consultant Oncologist")
            FormField("Facility / clinic", facility, { facility = it }, Mdi.HospitalBuilding, placeholder = hospital.value?.name ?: "Shown on appointment cards")
            AdminSwitchRow("Active", "Bookable once they have services and hours", active, { active = it })
        }
        AdminSection("Services") {
            if (activeServices.isEmpty()) Note("No active services yet. Add services first, or assign later.")
            else ServiceToggles(activeServices.map { it.id to it.name }, { it in serviceIds }) { id, _ -> if (id in serviceIds) serviceIds.remove(id) else serviceIds.add(id) }
        }
        AdminSection("Weekly availability") {
            Caption("Choose the days this doctor works every week, then their hours on each day. You can change them any time from the doctor's page.")
            WeeklyHoursEditor(hours)
        }
        AdminSection("Login (optional)") {
            FormField("Doctor's email", email, { email = it }, Mdi.EmailOutline, keyboardType = KeyboardType.Email, placeholder = "Invite later if you prefer")
            Caption("We'll create an invitation. When they sign in with this email (and verify it), the doctor workspace opens for them.")
        }
        action.error?.let { Note(it, error = true) }
    }
}

/** Muted 12/20 caption under a section's controls. */
@Composable
private fun Caption(text: String) = Text(text, style = AfyaType.caption, color = Afya.colors.muted)

@Composable
fun DoctorDetailScreen(vm: AdminViewModel, doctorId: String, onBack: () -> Unit, editSchedule: (String) -> Unit) {
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    val doctor = doctors.value?.firstOrNull { it.id == doctorId }
    AfyaScreen(header = { ScreenHeader(doctor?.name ?: "Doctor", onBack) }) {
        when {
            doctors.loading -> LoadingState("Loading doctor")
            doctor == null -> EmptyState(Mdi.Doctor, "Doctor not found", "This doctor isn't part of your hospital.")
            else -> {
                DoctorCard(vm, doctor)
                AccountCard(vm, doctor)
                ServicesCard(vm, doctor)
                ScheduleCard(vm, doctor) { editSchedule(doctor.id) }
                TimeOffCard(vm, doctor)
            }
        }
    }
    action.error?.let { MessageDialog("Couldn't save", it) { vm.clearAction() } }
}

@Composable
private fun DoctorCard(vm: AdminViewModel, doctor: Doctor) {
    val c = Afya.colors
    var editing by remember { mutableStateOf(false) }
    var confirmDeactivate by remember { mutableStateOf(false) }
    fun save(active: Boolean, name: String = doctor.name, specialty: String = doctor.specialty, facility: String = doctor.facility, then: () -> Unit = {}) =
        vm.run(then = then) { saveDoctor(vm.hospitalId, doctor.id, DoctorInput(name, specialty, facility, active)) }
    AdminSection("Doctor", "Edit", { editing = true }) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(doctor.name, style = AfyaType.cardPrimary, color = c.foreground)
            Text(listOf(doctor.specialty, doctor.facility).filter { it.isNotBlank() }.joinToString(" · "), style = AfyaType.supporting, color = c.muted)
        }
        AdminSwitchRow(
            if (doctor.active) "Active" else "Inactive",
            if (doctor.active) "Bookable by patients" else "Hidden from booking",
            doctor.active, { on -> if (on) save(true) else confirmDeactivate = true }, boxed = true,
        )
    }
    if (confirmDeactivate) ConfirmDialog(
        "Deactivate ${doctor.name}?", "Patients can't book them any more. Existing appointments stay as they are.",
        "Deactivate", { save(false) }, { confirmDeactivate = false },
    )
    if (editing) {
        val action by vm.action.collectAsStateWithLifecycle()
        var name by remember { mutableStateOf(doctor.name) }
        var specialty by remember { mutableStateOf(doctor.specialty) }
        var facility by remember { mutableStateOf(doctor.facility) }
        var problem by remember { mutableStateOf<String?>(null) }
        AfyaSheet("Edit doctor", { editing = false }) {
            FormField("Full name", name, { name = it }, Mdi.AccountOutline, capitalization = KeyboardCapitalization.Words)
            FormField("Specialty", specialty, { specialty = it }, Mdi.Stethoscope)
            FormField("Facility / clinic", facility, { facility = it }, Mdi.HospitalBuilding)
            problem?.let { Note(it, error = true) }
            PrimaryButton(if (action.busy) "Saving…" else "Save", {
                if (name.isBlank() || specialty.isBlank()) { problem = "Name and specialty are required."; return@PrimaryButton }
                save(doctor.active, name.trim(), specialty.trim(), facility.trim()) { editing = false }
            }, loading = action.busy)
        }
    }
}

/** Not invited / Invite pending / Linked; invite, cancel, link a team member, or unlink. */
@Composable
private fun AccountCard(vm: AdminViewModel, doctor: Doctor) {
    val invites by vm.invites.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val status = AdminRules.accountStatus(doctor, invites.value.orEmpty())
    val linked = members.value.orEmpty().firstOrNull { it.userId == doctor.userId }
    val me = container().session.state.collectAsStateWithLifecycle().value.user?.id
    var inviting by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    AdminSection("Account") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Note(
                when (status) {
                    AccountStatus.Linked -> linked?.email ?: "Signed-in doctor account"
                    is AccountStatus.Pending -> status.invite.email
                    AccountStatus.None -> "No login yet. The doctor can still be booked."
                },
                Modifier.weight(1f),
            )
            AdminPill(status.label, accountTone(status))
        }
        when (status) {
            AccountStatus.None -> {
                SecondaryButton("Invite account", { inviting = true })
                val candidates = members.value.orEmpty().filter { it.active && it.role == MemberRole.Staff }
                if (candidates.isNotEmpty()) GhostButton("Link a team member's login", { linking = true })
            }
            is AccountStatus.Pending -> GhostButton("Cancel invitation", { confirm = "cancel" }, danger = true)
            AccountStatus.Linked -> if (linked != null) GhostButton("Unlink login", { confirm = "unlink" }, danger = true)
        }
    }
    when (confirm) {
        "cancel" -> (status as? AccountStatus.Pending)?.let { p ->
            ConfirmDialog("Cancel this invitation?", "${p.invite.email} won't be able to link with it.", "Cancel invitation", { vm.run { revokeInvite(p.invite.id) } }, { confirm = null }, dismissLabel = "Keep")
        }
        "unlink" -> linked?.let { m ->
            ConfirmDialog("Unlink this login?", "The account becomes a staff member; the doctor record and its history stay.", "Unlink", { vm.editMember(m, MemberEdit(MemberRole.Staff, m.active), me) }, { confirm = null })
        }
    }
    if (linking) {
        AfyaSheet("Link a login", { linking = false }, description = "The member's workspace becomes Doctor · this hospital, working as ${doctor.name}.") {
            members.value.orEmpty().filter { it.active && it.role == MemberRole.Staff }.forEach { m ->
                SheetAction(m.displayName.ifBlank { m.email }, { linking = false; vm.editMember(m, MemberEdit(MemberRole.Doctor, m.active, DoctorChoice.Existing(doctor.id)), me) }, description = m.email)
            }
        }
    }
    if (inviting) {
        var email by remember { mutableStateOf("") }
        var sent by remember { mutableStateOf(false) }
        val action by vm.action.collectAsStateWithLifecycle()
        AfyaSheet(
            if (sent) "Invitation created" else "Invite ${doctor.name}", { inviting = false },
            description = if (sent) "Ask them to register (or sign in) with ${normalizeEmail(email)} and verify it. Their doctor workspace opens automatically."
            else "They'll be linked to this doctor record when they sign in with this email.",
        ) {
            if (sent) PrimaryButton("Done", { inviting = false })
            else {
                FormField("Doctor's email", email, { email = it }, Mdi.EmailOutline, keyboardType = KeyboardType.Email)
                PrimaryButton(if (action.busy) "Inviting…" else "Send invitation", {
                    TeamRules.inviteProblem(email, members.value.orEmpty())?.let { vm.fail(it); return@PrimaryButton }
                    val existing = invites.value.orEmpty().firstOrNull { it.email == normalizeEmail(email) }
                    vm.run(then = { sent = true }) { invite(vm.hospitalId, email, MemberRole.Doctor, doctor, existing) }
                }, loading = action.busy)
            }
        }
    }
}

@Composable
private fun ServicesCard(vm: AdminViewModel, doctor: Doctor) {
    val services by vm.services.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun linked(id: String) = links.value.orEmpty().any { it.doctorId == doctor.id && it.serviceId == id && it.active }
    val shown = services.value.orEmpty().filter { it.active || linked(it.id) }
    AdminSection("Services") {
        if (shown.isEmpty()) Note("No active services yet.")
        else ServiceToggles(shown.map { it.id to it.name }, ::linked) { id, name ->
            if (linked(id)) removing = id to name else vm.run { setLink(vm.hospitalId, doctor.id, id, true) }
        }
    }
    removing?.let { (id, name) ->
        ConfirmDialog("Remove $name?", "${doctor.name} won't be offered for $name any more.", "Remove", { vm.run { setLink(vm.hospitalId, doctor.id, id, false) } }, { removing = null })
    }
}

@Composable
private fun ScheduleCard(vm: AdminViewModel, doctor: Doctor, onEdit: () -> Unit) {
    val c = Afya.colors
    val windows by remember(doctor.id) { vm.schedule(doctor.id).catch { emit(emptyList()) } }.collectAsState(null)
    AdminSection("Weekly schedule", "Edit", onEdit) {
        if (windows == null) LoadingState("Loading hours")
        else Weekdays.MONDAY_FIRST.forEach { day ->
            val list = windows.orEmpty().filter { it.dayOfWeek == day }.sortedBy { it.startMinutes }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(Weekdays.short(day), style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold), color = c.foreground, modifier = Modifier.width(Spacing.xxxl))
                Text(
                    if (list.isEmpty()) "Unavailable" else list.joinToString(", ") { "${Dates.minutesLabel(it.startMinutes)}–${Dates.minutesLabel(it.endMinutes)}" },
                    style = AfyaType.supporting, color = c.muted, textAlign = TextAlign.End, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TimeOffCard(vm: AdminViewModel, doctor: Doctor) {
    val c = Afya.colors
    val members by vm.members.collectAsStateWithLifecycle()
    val availability by remember(doctor.id) { vm.availability(doctor.id).catch { } }.collectAsState(DoctorAvailability(emptyList(), emptyList()))
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<DoctorAbsence?>(null) }
    fun who(uid: String) = if (uid == doctor.userId) "the doctor" else members.value.orEmpty().firstOrNull { it.userId == uid }?.displayName?.ifBlank { null } ?: "an admin"
    AdminSection("Time off", "Add", { adding = true }) {
        if (availability.absences.isEmpty()) Note("No upcoming time off.")
        availability.absences.forEach { a ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(c.surfaceSecondary, AfyaShape.tile)
                    .padding(horizontal = Spacing.md, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(TimeOff.label(a), style = AfyaType.bodyStrong, color = c.foreground)
                    Text("${a.kind.label} · by ${who(a.createdBy)}", style = AfyaType.caption, color = c.muted)
                }
                AdminGhostButton("Remove", { removing = a }, danger = true)
            }
        }
    }
    removing?.let { a ->
        ConfirmDialog("Remove this time off?", "Patients can book these days again.", "Remove", { vm.runSchedule { removeAbsence(a.id) } }, { removing = null })
    }
    if (adding) {
        val days = remember { TimeOff.choosableDays(Dates.today(), TimeOff.ADMIN_DAYS_AHEAD) }
        var start by remember { mutableStateOf(days.first()) }
        var length by remember { androidx.compose.runtime.mutableIntStateOf(1) }
        var kind by remember { mutableStateOf(AbsenceKind.Leave) }
        AfyaSheet("Add time off", { adding = false }, description = "Whole days; booking hides them for this doctor.") {
            ChoiceChips(days.map { it to Dates.shortDate(it) }, start, { start = it })
            ChoiceChips(TimeOff.LENGTHS, length, { length = it })
            ChoiceChips(AbsenceKind.entries.map { it to it.label }, kind, { kind = it })
            PrimaryButton("Add time off", {
                val (from, to) = TimeOff.range(start, length)
                vm.runSchedule(then = { adding = false }) { addAbsence(vm.hospitalId, doctor.id, from, to, kind) }
            })
        }
    }
}

/** Weekly windows editor: any number of windows per day; none = unavailable. */
@Composable
fun ScheduleEditorScreen(vm: AdminViewModel, doctorId: String, onBack: () -> Unit) {
    val c = Afya.colors
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    val doctor = doctors.value?.firstOrNull { it.id == doctorId }
    val loaded by remember(doctorId) { vm.schedule(doctorId).catch { emit(emptyList()) } }.collectAsState(null)
    // Text rows ("08:00"), edited freely and validated on save.
    val rows = remember { mutableStateListOf<Triple<Int, String, String>>() }
    var initialized by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(loaded) {
        val l = loaded
        if (!initialized && l != null) {
            rows.addAll(l.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes })).map { Triple(it.dayOfWeek, Dates.minutesLabel(it.startMinutes), Dates.minutesLabel(it.endMinutes)) })
            initialized = true
        }
    }
    LaunchedEffect(Unit) { vm.clearAction() }
    AfyaScreen(
        header = { ScreenHeader(doctor?.let { "${it.name} · hours" } ?: "Weekly hours", onBack) },
        footer = if (!initialized) null else ({
            PrimaryButton(if (action.busy) "Saving…" else "Save hours", {
                val windows = hoursToWindows(rows, doctorId)
                val issue = AdminRules.scheduleProblem(windows)
                if (issue != null) { problem = issue; return@PrimaryButton }
                vm.run(then = onBack) { saveSchedule(vm.hospitalId, doctorId, windows) }
            }, loading = action.busy)
        }),
    ) {
        if (!initialized) LoadingState("Loading hours")
        else {
            Note("Repeats every week, in the hospital's time zone (24-hour). Patients can book whole appointments inside these windows, including later today.")
            WeeklyHoursEditor(rows)
        }
        action.error?.let { Note(it, error = true) }
    }
    problem?.let { MessageDialog("Check the hours", it) { problem = null } }
}

/** Editor rows → windows; unparsable times become -1 so scheduleProblem reports them. */
internal fun hoursToWindows(rows: List<Triple<Int, String, String>>, doctorId: String): List<ScheduleWindow> =
    rows.map { (d, start, end) -> ScheduleWindow("", doctorId, d, Availability.parseTime(start.trim()) ?: -1, Availability.parseTime(end.trim()) ?: -1) }

/** Keeps the onboarding hours across configuration changes. */
private val HoursSaver = listSaver<SnapshotStateList<Triple<Int, String, String>>, String>(
    save = { list -> list.map { "${it.first}|${it.second}|${it.third}" } },
    restore = { saved -> mutableStateListOf<Triple<Int, String, String>>().apply { saved.forEach { e -> e.split('|').let { add(Triple(it[0].toInt(), it[1], it[2])) } } } },
)

/**
 * Recurring weekly hours. The admin picks weekdays explicitly (Mon..Sun
 * toggles; nothing is derived from today's date) and gives each chosen day
 * one or more windows. Presets only fill the editor; what's shown is saved.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyHoursEditor(rows: SnapshotStateList<Triple<Int, String, String>>) {
    val c = Afya.colors
    val days = rows.map { it.first }.toSet()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text("Working days", style = AfyaType.label, color = c.foreground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Weekdays.MONDAY_FIRST.forEach { day ->
                val on = day in days
                AdminButton(
                    Weekdays.short(day),
                    { if (on) rows.removeAll { it.first == day } else rows.add(Triple(day, "08:00", "12:00")) },
                    Modifier.semantics { contentDescription = "${Weekdays.name(day)}, ${if (on) "selected" else "not selected"}" },
                    primary = on, small = true, selectable = true,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AdminRules.TEMPLATES.filter { it.windows.isNotEmpty() }.forEach { t ->
                AdminGhostButton("Fill: ${t.label}", {
                    rows.clear()
                    rows.addAll(t.windows.map { Triple(it.dayOfWeek, Dates.minutesLabel(it.startMinutes), Dates.minutesLabel(it.endMinutes)) })
                })
            }
            if (rows.isNotEmpty()) AdminGhostButton("Clear all", { rows.clear() }, danger = true)
        }
        if (rows.isEmpty()) Note("No days chosen: patients can't book this doctor until you add hours.")
        Weekdays.MONDAY_FIRST.filter { it in days }.forEach { day ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(c.surface, AfyaShape.tile)
                    .border(1.dp, c.border, AfyaShape.tile)
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md)
                    .animateContentSize(tween(Motion.BASE, easing = Motion.standard)),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Weekdays.name(day), style = AfyaType.bodyStrong, color = c.foreground, modifier = Modifier.weight(1f))
                    AdminGhostButton("+ Add window", {
                        val latestEnd = rows.filter { it.first == day }.maxOfOrNull { Availability.parseTime(it.third) ?: 0 } ?: 0
                        rows.add(if (latestEnd in 1..(13 * 60)) Triple(day, "14:00", "17:00") else Triple(day, "08:00", "12:00"))
                    }, Modifier.semantics { contentDescription = "Add hours on ${Weekdays.name(day)}" })
                }
                rows.withIndex().filter { it.value.first == day }.forEach { (index, row) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        TimeInput("${Weekdays.name(day)} start", row.second) { rows[index] = row.copy(second = it) }
                        Text("–", style = AfyaType.body, color = c.muted)
                        TimeInput("${Weekdays.name(day)} end", row.third) { rows[index] = row.copy(third = it) }
                        AdminGhostButton(
                            "Remove", { rows.removeAt(index) },
                            Modifier.semantics { contentDescription = "Remove ${row.second} to ${row.third} on ${Weekdays.name(day)}" },
                            danger = true,
                        )
                    }
                }
            }
        }
    }
}

/** Compact time box (`h-11 w-20 rounded-xl border bg-surface-secondary`, centred medium text). */
@Composable
private fun TimeInput(label: String, value: String, onChange: (String) -> Unit) {
    val c = Afya.colors
    val shape = AfyaShape.tileSmall
    BasicTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ':' }.take(5)) },
        singleLine = true,
        textStyle = AfyaType.detail.copy(fontWeight = FontWeight.Medium, color = c.foreground, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
            .width(80.dp)
            .height(44.dp)
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(c.surfaceSecondary, shape)
                    .border(1.dp, c.border, shape)
                    .padding(horizontal = Spacing.md),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) Text("08:00", style = AfyaType.detail, color = c.muted)
                inner()
            }
        },
    )
}
