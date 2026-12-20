package com.afyaqueue.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.domain.usecase.DoctorChoice
import com.afyaqueue.app.domain.usecase.MemberEdit
import com.afyaqueue.app.domain.usecase.TeamRules
import com.afyaqueue.app.ui.components.SelectField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.normalizeEmail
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
import com.afyaqueue.app.ui.components.SearchBox
import com.afyaqueue.app.ui.components.SegmentedTabs
import com.afyaqueue.app.ui.components.SheetAction
import com.afyaqueue.app.ui.components.Tone
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Spacing
import com.afyaqueue.app.ui.theme.Mdi

private enum class TeamFilter(val label: String) { All("All"), Staff("Staff"), Doctor("Doctors"), Admin("Admins"), Inactive("Inactive") }

private fun roleTone(role: MemberRole) = when (role) {
    MemberRole.Staff -> Tone.Muted
    MemberRole.Doctor -> Tone.Accent
    MemberRole.Admin -> Tone.Success
}

/** A pending change waiting for confirmation. */
private data class Pending(val title: String, val message: String, val label: String, val destructive: Boolean, val apply: () -> Unit)

/**
 * Members and invitations. Invitations only bring someone new in (claimed
 * when that person signs in with the verified address). Existing members
 * have one membership here, edited in place: role (Staff/Doctor/Admin) and
 * status (Active/Inactive). Never your own, so the hospital keeps an admin.
 */
@Composable
fun TeamScreen(vm: AdminViewModel, onBack: () -> Unit) {
    val me = container().session.state.collectAsStateWithLifecycle().value.user?.id
    val members by vm.members.collectAsStateWithLifecycle()
    val invites by vm.invites.collectAsStateWithLifecycle()
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(TeamFilter.All) }
    var selected by remember { mutableStateOf<Member?>(null) }
    var editing by remember { mutableStateOf<Member?>(null) }
    var inviting by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pending?>(null) }

    val needle = query.trim().lowercase()
    val rows = members.value.orEmpty().filter { m ->
        val byFilter = when (filter) {
            TeamFilter.Inactive -> !m.active
            TeamFilter.All -> m.active
            TeamFilter.Staff -> m.active && m.role == MemberRole.Staff
            TeamFilter.Doctor -> m.active && m.role == MemberRole.Doctor
            TeamFilter.Admin -> m.active && m.role == MemberRole.Admin
        }
        byFilter && (needle.isEmpty() || m.displayName.lowercase().contains(needle) || m.email.lowercase().contains(needle))
    }
    val invited = invites.value.orEmpty().filter { it.status == InviteStatus.Pending && (needle.isEmpty() || it.email.contains(needle)) }
    fun name(m: Member) = m.displayName.ifBlank { m.email }

    AfyaScreen(header = { ScreenHeader("Team", onBack) }) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SearchBox(query, { query = it }, "Search by name or email")
            ChoiceChips(TeamFilter.entries.map { it to it.label }, filter, { filter = it })
        }
        AnimatedVisibility(
            invited.isNotEmpty() && filter != TeamFilter.Inactive,
            enter = fadeIn(tween(Motion.BASE, easing = Motion.standard)) + expandVertically(tween(Motion.BASE, easing = Motion.standard)),
            exit = fadeOut(tween(Motion.FAST, easing = Motion.exit)) + shrinkVertically(tween(Motion.FAST, easing = Motion.exit)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    "Invited", style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold), color = Afya.colors.muted,
                    modifier = Modifier.padding(horizontal = Spacing.xs),
                )
                invited.forEach { inv ->
                    AdminRow(
                        title = inv.email,
                        subtitle = if (inv.role == MemberRole.Doctor) "Doctor · ${inv.doctorName}" else inv.role.label,
                        pill = "Pending" to Tone.Warning,
                        icon = Mdi.EmailOutline,
                        onClick = {
                            pending = Pending("Cancel this invitation?", "${inv.email} won't be able to join with it.", "Cancel invitation", true) { vm.run { revokeInvite(inv.id) } }
                        },
                    )
                }
            }
        }
        when {
            members.failed -> Note("We couldn't load the team. Check your connection.", error = true)
            members.loading -> LoadingState("Loading team")
            rows.isEmpty() -> EmptyState(
                Mdi.AccountSearchOutline,
                when { needle.isNotEmpty() -> "No one matches"; filter == TeamFilter.Inactive -> "No inactive members"; else -> "No members yet" },
                if (needle.isNotEmpty()) "Try another name or email." else "Invite staff and admins by email; they join when they sign in.",
                if (needle.isEmpty()) "Invite member" else null,
            ) { inviting = true }
            else -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                rows.forEach { m ->
                    val self = m.userId == me
                    val doctor = doctors.value.orEmpty().firstOrNull { it.id == m.doctorId }
                    AdminRow(
                        title = "${m.displayName.ifBlank { "(no name)" }}${if (self) " · you" else ""}",
                        subtitle = doctor?.name ?: m.email,
                        pill = if (m.active) m.role.label to roleTone(m.role) else "Inactive" to Tone.Muted,
                        muted = !m.active,
                        onClick = if (self) null else ({ selected = m }),
                    )
                }
            }
        }
        PrimaryButton("Invite member", { inviting = true }, icon = Mdi.AccountPlusOutline)
        Text(
            "Invite people who aren't on the team yet. Existing members are managed with Edit. You can't change your own access, so the hospital always keeps an admin.",
            style = AfyaType.caption, color = Afya.colors.muted,
        )
    }

    selected?.let { m ->
        val doctor = doctors.value.orEmpty().firstOrNull { it.id == m.doctorId }
        AfyaSheet(
            name(m), { selected = null },
            description = listOfNotNull(m.role.label, doctor?.name?.takeIf { m.role == MemberRole.Doctor }, if (m.active) "Active" else "Inactive").joinToString(" · "),
        ) {
            SheetAction("Edit", { selected = null; editing = m }, description = "Change role or status")
            if (m.active) {
                SheetAction("Deactivate", {
                    selected = null
                    pending = Pending(
                        "Deactivate ${name(m)}?",
                        "They keep their AfyaQueue login and stay ${m.role.label} here, but can't open this hospital's workspace until reactivated.",
                        "Deactivate", true,
                    ) { vm.setMemberActive(m, false, me) }
                }, description = "Removes their access to this hospital. Role and history are kept.", destructive = true)
            } else {
                SheetAction("Activate", { selected = null; vm.setMemberActive(m, true, me) }, description = "Restores access as ${m.role.label}")
            }
        }
    }
    editing?.let { m -> EditMemberSheet(vm, m, me) { editing = null } }
    pending?.let { p -> ConfirmDialog(p.title, p.message, p.label, p.apply, { pending = null }, destructive = p.destructive) }
    if (inviting) InviteSheet(vm) { inviting = false }
    // The edit and invite sheets show their own errors inline.
    if (editing == null && !inviting) action.error?.let { MessageDialog("Couldn't update", it) { vm.clearAction() } }
}

/** Email + role (Staff/Admin) for someone new. Doctors are invited from their doctor page. */
@Composable
private fun InviteSheet(vm: AdminViewModel, onClose: () -> Unit) {
    val invites by vm.invites.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(MemberRole.Staff) }
    var state by remember { mutableStateOf("idle") }
    var error by remember { mutableStateOf<String?>(null) }
    AfyaSheet(
        if (state == "done") "Invitation created" else "Invite member", onClose,
        description = if (state == "done") "Ask them to register (or sign in) to AfyaQueue with ${normalizeEmail(email)}. They'll be asked to verify the email, then join automatically."
        else "They join this hospital when they sign in with this email.",
    ) {
        if (state == "done") PrimaryButton("Done", onClose)
        else {
            FormField("Email", email, { email = it; error = null }, Mdi.EmailOutline, keyboardType = KeyboardType.Email, placeholder = "name@hospital.org", error = error)
            SegmentedTabs(listOf(MemberRole.Staff to "Staff", MemberRole.Admin to "Admin"), role, { role = it })
            PrimaryButton(if (state == "saving") "Inviting…" else "Send invitation", {
                if (state == "saving") return@PrimaryButton
                TeamRules.inviteProblem(email, members.value.orEmpty())?.let { error = it; return@PrimaryButton }
                state = "saving"
                val existing = invites.value.orEmpty().firstOrNull { it.email == normalizeEmail(email) }
                vm.run(then = { state = "done" }) { invite(vm.hospitalId, email, role, null, existing) }
            }, loading = state == "saving")
            GhostButton("Cancel", onClose)
            val action by vm.action.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(action) {
                if (state == "saving" && !action.busy && action.error != null) {
                    error = action.error; state = "idle"; vm.clearAction()
                }
            }
        }
    }
}

private const val NEW_DOCTOR = "__new__"

private fun roleCaption(role: MemberRole) = when (role) {
    MemberRole.Staff -> "Runs today's queues and check-ins"
    MemberRole.Doctor -> "Works one doctor record's queue and time off"
    MemberRole.Admin -> "Manages team, doctors, services and hospital"
}

/**
 * Team → Edit: role and status of an existing member, saved as one update
 * of their membership (no new invitation). Choosing Doctor links a doctor
 * record (an unlinked one, or a new profile created with the change);
 * leaving Doctor unlinks it, optionally hiding it from booking.
 */
@Composable
private fun EditMemberSheet(vm: AdminViewModel, member: Member, me: String?, onClose: () -> Unit) {
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val services by vm.services.collectAsStateWithLifecycle()
    val hospital by vm.hospital.collectAsStateWithLifecycle()
    val action by vm.action.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.clearAction() }
    val linkable = TeamRules.linkableDoctors(member, doctors.value.orEmpty())
    var role by remember { mutableStateOf(member.role) }
    var active by remember { mutableStateOf(member.active) }
    var doctorPick by remember { mutableStateOf(member.doctorId?.takeIf { member.role == MemberRole.Doctor } ?: NEW_DOCTOR) }
    var doctorName by remember { mutableStateOf(member.displayName) }
    var specialty by remember { mutableStateOf("") }
    val serviceIds = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var stopBookings by remember { mutableStateOf(false) }
    val oldDoctor = doctors.value.orEmpty().firstOrNull { it.id == member.doctorId }.takeIf { member.role == MemberRole.Doctor }

    val choice: DoctorChoice? = if (role != MemberRole.Doctor) null
    else if (doctorPick == NEW_DOCTOR) DoctorChoice.New(doctorName, specialty, hospital.value?.name.orEmpty(), serviceIds.toList())
    else DoctorChoice.Existing(doctorPick)
    val unchanged = role == member.role && active == member.active && (role != MemberRole.Doctor || doctorPick == member.doctorId)

    AfyaSheet("Edit ${member.displayName.ifBlank { member.email }}", onClose, description = "${member.email} · changes apply immediately") {
        Column(
            Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            SelectField("Role", TeamRules.EDITABLE_ROLES.map { it to it.label }, role, { role = it }, Mdi.AccountTieOutline, captionFor = ::roleCaption)
            SelectField(
                "Status", listOf(true to "Active", false to "Inactive"), active, { active = it }, Mdi.ShieldAccountOutline,
                captionFor = { if (it) "Can open this hospital's workspace" else "Keeps their login; no access to this hospital" },
            )
            if (role == MemberRole.Doctor) {
                SelectField(
                    "Doctor record",
                    linkable.map { it.id to it.name } + (NEW_DOCTOR to "New doctor profile"),
                    doctorPick, { doctorPick = it }, Mdi.Stethoscope,
                    captionFor = { id ->
                        if (id == NEW_DOCTOR) "Create a profile linked to this login"
                        else linkable.firstOrNull { it.id == id }?.let { d -> listOf(d.specialty, if (d.active) "Bookable" else "Hidden from booking").filter { it.isNotBlank() }.joinToString(" · ") }
                    },
                )
                if (doctorPick == NEW_DOCTOR) {
                    FormField("Doctor's name", doctorName, { doctorName = it }, Mdi.AccountOutline, placeholder = "Dr. Jane Wanjiku", capitalization = KeyboardCapitalization.Words)
                    FormField("Specialty", specialty, { specialty = it }, Mdi.Stethoscope, placeholder = "General Practitioner")
                    val activeServices = services.value.orEmpty().filter { it.active }
                    if (activeServices.isNotEmpty()) {
                        Text("Services", style = AfyaType.label, color = Afya.colors.foreground, modifier = Modifier.padding(horizontal = 6.dp))
                        ServiceToggles(activeServices.map { it.id to it.name }, { it in serviceIds }) { id, _ -> if (id in serviceIds) serviceIds.remove(id) else serviceIds.add(id) }
                    }
                    Text("Set weekly hours from the doctor's page after saving; until then patients can't book them.", style = AfyaType.caption, color = Afya.colors.muted)
                }
            }
            if (oldDoctor != null && role != MemberRole.Doctor) {
                AdminSwitchRow(
                    "Stop bookings for ${oldDoctor.name}",
                    if (stopBookings) "The doctor record is hidden from booking. Existing appointments stay."
                    else "${oldDoctor.name} stays bookable without a login; their queue goes to staff.",
                    stopBookings, { stopBookings = it }, boxed = true,
                )
            }
            if (member.role != role || member.active != active) {
                Note("${member.role.label} · ${if (member.active) "Active" else "Inactive"}  →  ${role.label} · ${if (active) "Active" else "Inactive"}")
            }
            action.error?.let { Note(it, error = true) }
        }
        PrimaryButton(if (action.busy) "Saving…" else "Save changes", {
            if (action.busy || unchanged) { if (unchanged) onClose(); return@PrimaryButton }
            vm.editMember(member, MemberEdit(role, active, choice, stopOldDoctorBookings = stopBookings), me, then = onClose)
        }, loading = action.busy)
        GhostButton("Cancel", onClose)
    }
}
