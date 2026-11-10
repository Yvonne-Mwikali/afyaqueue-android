package com.afyaqueue.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.afyaqueue.app.domain.usecase.AdminRules
import com.afyaqueue.app.domain.usecase.Availability
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.TimeOff
import com.afyaqueue.app.ui.components.AfyaCard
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
import com.afyaqueue.app.ui.components.StatusPill
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.flow.catch

private val WEEKDAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
/** Monday first, the way clinics plan a week. */
private val WEEK_ORDER = listOf(1, 2, 3, 4, 5, 6, 0)

private fun accountTone(s: AccountStatus) = when (s) {
    AccountStatus.Linked -> Tone.Success
    is AccountStatus.Pending -> Tone.Warning
    AccountStatus.None -> Tone.Muted
}

/** Section card with a title and optional action ("Edit", "Add"). */
@Composable
internal fun AdminSection(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null, content: @Composable () -> Unit) {
    AfyaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (actionLabel != null && onAction != null) TextLink(actionLabel, onAction)
        }
        content()
    }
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

    AfyaScreen(
        header = { ScreenHeader("Doctors", onBack) },
        footer = { PrimaryButton("Add doctor", add, icon = Icons.Rounded.PersonAdd) },
    ) {
        SegmentedTabs(listOf(true to "Active · ${all.count { it.active }}", false to "Inactive · ${all.count { !it.active }}"), activeTab, { activeTab = it })
        when {
            doctors.failed -> Note("We couldn't load doctors. Check your connection.", error = true)
            doctors.loading -> LoadingState("Loading doctors")
            rows.isEmpty() -> EmptyState(
                Icons.Rounded.HealthAndSafety,
                if (activeTab) "No doctors yet" else "No inactive doctors",
                if (activeTab) "Add a doctor, assign services and hours. Inviting their login is optional." else "Deactivated doctors appear here and can be reactivated.",
                if (activeTab) "Add doctor" else null,
            ) { add() }
            else -> rows.forEach { d ->
                val status = AdminRules.accountStatus(d, invites.value.orEmpty())
                AfyaCard(onClick = { open(d.id) }, padding = Spacing.md) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, style = MaterialTheme.typography.titleSmall, color = if (d.active) MaterialTheme.colorScheme.onSurface else Afya.colors.muted)
                            if (d.specialty.isNotBlank()) Text(d.specialty, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                            Text(serviceNames(d.id).ifBlank { "No services yet" }, style = MaterialTheme.typography.bodySmall, color = Afya.colors.brandText)
                        }
                        StatusPill(status.label, accountTone(status))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceToggles(services: List<Pair<String, String>>, selected: (String) -> Boolean, onToggle: (String, String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        services.forEach { (id, name) ->
            FilterChip(
                selected = selected(id), onClick = { onToggle(id, name) }, label = { Text(name) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Afya.colors.brandSubtle, selectedLabelColor = Afya.colors.onBrandSubtle),
            )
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
    val action by vm.action.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearAction() }
    var name by rememberSaveable { mutableStateOf("") }
    var specialty by rememberSaveable { mutableStateOf("") }
    var facility by rememberSaveable { mutableStateOf("") }
    var active by rememberSaveable { mutableStateOf(true) }
    var template by rememberSaveable { mutableStateOf("weekdays") }
    var email by rememberSaveable { mutableStateOf("") }
    val serviceIds = remember { mutableStateListOf<String>() }
    val activeServices = services.value.orEmpty().filter { it.active }

    AfyaScreen(
        header = { ScreenHeader("Add doctor", onBack) },
        footer = {
            PrimaryButton(if (action.busy) "Saving…" else "Save doctor", {
                if (name.isBlank() || specialty.isBlank()) { vm.fail("Enter the doctor's name and specialty."); return@PrimaryButton }
                var createdId = ""
                vm.run(then = { onCreated(createdId) }) {
                    createdId = createDoctor(
                        vm.hospitalId,
                        NewDoctorInput(
                            name = name.trim(), specialty = specialty.trim(),
                            facility = facility.trim().ifBlank { hospital.value?.name.orEmpty() }, active = active,
                            serviceIds = serviceIds.toList(),
                            windows = AdminRules.TEMPLATES.firstOrNull { it.id == template }?.windows.orEmpty(),
                            inviteEmail = email,
                        ),
                        invites.value.orEmpty(),
                    )
                }
            }, loading = action.busy)
        },
    ) {
        AdminSection("Doctor") {
            FormField("Full name", name, { name = it }, Icons.Rounded.Person, placeholder = "Dr. Jane Wanjiku")
            FormField("Specialty", specialty, { specialty = it }, Icons.Rounded.HealthAndSafety, placeholder = "Consultant Oncologist")
            FormField("Facility / clinic", facility, { facility = it }, Icons.Rounded.LocalHospital, placeholder = hospital.value?.name ?: "Shown on appointment cards")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Active", style = MaterialTheme.typography.titleSmall)
                    Note("Bookable once they have services and hours")
                }
                Switch(active, { active = it }, colors = SwitchDefaults.colors(checkedTrackColor = Afya.colors.brandVivid))
            }
        }
        AdminSection("Services") {
            if (activeServices.isEmpty()) Note("No active services yet. Add services first, or assign later.")
            else ServiceToggles(activeServices.map { it.id to it.name }, { it in serviceIds }) { id, _ -> if (id in serviceIds) serviceIds.remove(id) else serviceIds.add(id) }
        }
        AdminSection("Weekly availability") {
            AdminRules.TEMPLATES.forEach { t ->
                SheetAction(t.label + if (template == t.id) "  ✓" else "", { template = t.id })
            }
            Note("You can fine-tune hours per day after saving.")
        }
        AdminSection("Login (optional)") {
            FormField("Doctor's email", email, { email = it }, Icons.Rounded.Email, keyboardType = KeyboardType.Email, placeholder = "Invite later if you prefer")
            Note("We'll create an invitation. When they sign in with this email (and verify it), the doctor workspace opens for them.")
        }
        action.error?.let { Note(it, error = true) }
    }
}

@Composable
fun DoctorDetailScreen(vm: AdminViewModel, doctorId: String, onBack: () -> Unit, editSchedule: (String) -> Unit) {
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    val doctor = doctors.value?.firstOrNull { it.id == doctorId }
    AfyaScreen(header = { ScreenHeader(doctor?.name ?: "Doctor", onBack) }) {
        when {
            doctors.loading -> LoadingState("Loading doctor")
            doctor == null -> EmptyState(Icons.Rounded.HealthAndSafety, "Doctor not found", "This doctor isn't part of your hospital.")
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
    var editing by remember { mutableStateOf(false) }
    var confirmDeactivate by remember { mutableStateOf(false) }
    fun save(active: Boolean, name: String = doctor.name, specialty: String = doctor.specialty, facility: String = doctor.facility, then: () -> Unit = {}) =
        vm.run(then = then) { saveDoctor(vm.hospitalId, doctor.id, DoctorInput(name, specialty, facility, active)) }
    AdminSection("Doctor", "Edit", { editing = true }) {
        Text(doctor.name, style = MaterialTheme.typography.titleMedium)
        Note(listOf(doctor.specialty, doctor.facility).filter { it.isNotBlank() }.joinToString(" · "))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (doctor.active) "Active" else "Inactive", style = MaterialTheme.typography.titleSmall)
                Note(if (doctor.active) "Bookable by patients" else "Hidden from booking")
            }
            Switch(doctor.active, { on -> if (on) save(true) else confirmDeactivate = true }, colors = SwitchDefaults.colors(checkedTrackColor = Afya.colors.brandVivid))
        }
    }
    if (confirmDeactivate) ConfirmDialog(
        "Deactivate ${doctor.name}?", "Patients can't book them any more. Existing appointments stay as they are.",
        "Deactivate", { save(false) }, { confirmDeactivate = false },
    )
    if (editing) {
        var name by remember { mutableStateOf(doctor.name) }
        var specialty by remember { mutableStateOf(doctor.specialty) }
        var facility by remember { mutableStateOf(doctor.facility) }
        var problem by remember { mutableStateOf<String?>(null) }
        AfyaSheet("Edit doctor", { editing = false }) {
            FormField("Full name", name, { name = it }, Icons.Rounded.Person)
            FormField("Specialty", specialty, { specialty = it }, Icons.Rounded.HealthAndSafety)
            FormField("Facility / clinic", facility, { facility = it }, Icons.Rounded.LocalHospital)
            problem?.let { Note(it, error = true) }
            PrimaryButton("Save", {
                if (name.isBlank() || specialty.isBlank()) { problem = "Name and specialty are required."; return@PrimaryButton }
                save(doctor.active, name.trim(), specialty.trim(), facility.trim()) { editing = false }
            })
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
            StatusPill(status.label, accountTone(status))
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
            ConfirmDialog("Unlink this login?", "The account becomes a staff member; the doctor record and its history stay.", "Unlink", { vm.run { unlinkDoctorAccount(vm.hospitalId, doctor.id, m) } }, { confirm = null })
        }
    }
    if (linking) {
        AfyaSheet("Link a login", { linking = false }, description = "The member's workspace becomes Doctor · this hospital, working as ${doctor.name}.") {
            members.value.orEmpty().filter { it.active && it.role == MemberRole.Staff }.forEach { m ->
                SheetAction(m.displayName.ifBlank { m.email }, { linking = false; vm.run { linkDoctorAccount(vm.hospitalId, doctor.id, m) } }, description = m.email)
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
                FormField("Doctor's email", email, { email = it }, Icons.Rounded.Email, keyboardType = KeyboardType.Email)
                PrimaryButton(if (action.busy) "Inviting…" else "Send invitation", {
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
    val windows by remember(doctor.id) { vm.schedule(doctor.id).catch { emit(emptyList()) } }.collectAsState(null)
    AdminSection("Weekly schedule", "Edit", onEdit) {
        if (windows == null) LoadingState("Loading hours")
        else WEEK_ORDER.forEach { day ->
            val list = windows.orEmpty().filter { it.dayOfWeek == day }.sortedBy { it.startMinutes }
            Row(Modifier.fillMaxWidth()) {
                Text(WEEKDAYS[day].take(3), style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(48.dp))
                Text(
                    if (list.isEmpty()) "Unavailable" else list.joinToString(", ") { "${Dates.minutesLabel(it.startMinutes)}–${Dates.minutesLabel(it.endMinutes)}" },
                    style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted, textAlign = TextAlign.End, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TimeOffCard(vm: AdminViewModel, doctor: Doctor) {
    val members by vm.members.collectAsStateWithLifecycle()
    val availability by remember(doctor.id) { vm.availability(doctor.id).catch { } }.collectAsState(DoctorAvailability(emptyList(), emptyList()))
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<DoctorAbsence?>(null) }
    fun who(uid: String) = if (uid == doctor.userId) "the doctor" else members.value.orEmpty().firstOrNull { it.userId == uid }?.displayName?.ifBlank { null } ?: "an admin"
    AdminSection("Time off", "Add", { adding = true }) {
        if (availability.absences.isEmpty()) Note("No upcoming time off.")
        availability.absences.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(TimeOff.label(a), style = MaterialTheme.typography.titleSmall)
                    Text("${a.kind.label} · by ${who(a.createdBy)}", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
                }
                TextButton(onClick = { removing = a }) { Text("Remove", color = Afya.colors.danger) }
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
        footer = {
            PrimaryButton(if (action.busy) "Saving…" else "Save hours", {
                val windows = rows.map { (d, s, e) -> ScheduleWindow("", doctorId, d, Availability.parseTime(s.trim()) ?: -1, Availability.parseTime(e.trim()) ?: -1) }
                val issue = AdminRules.scheduleProblem(windows)
                if (issue != null) { problem = issue; return@PrimaryButton }
                vm.run(then = onBack) { saveSchedule(vm.hospitalId, doctorId, windows) }
            }, loading = action.busy, enabled = initialized)
        },
    ) {
        Note("24-hour times in the hospital's time zone. Patients can book whole appointments inside these windows.")
        if (!initialized) LoadingState("Loading hours")
        else WEEK_ORDER.forEach { day ->
            AfyaCard(padding = Spacing.md) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(WEEKDAYS[day], style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextLink("+ Add") {
                        val hasOne = rows.any { it.first == day }
                        rows.add(if (hasOne) Triple(day, "14:00", "17:00") else Triple(day, "08:00", "12:00"))
                    }
                }
                val dayRows = rows.withIndex().filter { it.value.first == day }
                if (dayRows.isEmpty()) Note("Unavailable")
                dayRows.forEach { (index, row) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        TimeInput("${WEEKDAYS[day]} start", row.second) { rows[index] = row.copy(second = it) }
                        Text("–", color = Afya.colors.muted)
                        TimeInput("${WEEKDAYS[day]} end", row.third) { rows[index] = row.copy(third = it) }
                        TextButton(onClick = { rows.removeAt(index) }) { Text("Remove", color = Afya.colors.danger) }
                    }
                }
            }
        }
        action.error?.let { Note(it, error = true) }
    }
    problem?.let { MessageDialog("Check the hours", it) { problem = null } }
}

@Composable
private fun TimeInput(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ':' }.take(5)) },
        singleLine = true, modifier = Modifier.width(92.dp).semantics { contentDescription = label },
        placeholder = { Text("08:00") }, label = null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        supportingText = null,
        textStyle = MaterialTheme.typography.bodyLarge,
    )
}
