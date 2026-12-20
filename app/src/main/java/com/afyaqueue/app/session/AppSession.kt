package com.afyaqueue.app.session

import com.afyaqueue.app.AfyaLog
import com.afyaqueue.app.data.prefs.DevicePreferences
import com.afyaqueue.app.data.repository.AuthRepository
import com.afyaqueue.app.data.repository.HospitalRepository
import com.afyaqueue.app.data.repository.ProfileRepository
import com.afyaqueue.app.domain.model.AuthUser
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.usecase.HospitalRegistration
import com.afyaqueue.app.domain.model.UserProfile
import com.afyaqueue.app.domain.usecase.Destination
import com.afyaqueue.app.domain.usecase.Workspace
import com.afyaqueue.app.domain.usecase.WorkspaceRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything about "who is signed in and which context they're in". */
data class SessionState(
    /** True until Firebase reports the restored (or absent) user. */
    val restoring: Boolean = true,
    val user: AuthUser? = null,
    val profile: UserProfile? = null,
    /** Memberships + hospitals known for this user. */
    val ready: Boolean = false,
    val error: Boolean = false,
    /** Hospitals open to patients. */
    val hospitals: List<Hospital> = emptyList(),
    /** Workspace hospitals not open to patients (still need names). */
    val memberHospitals: List<Hospital> = emptyList(),
    val memberships: List<Membership> = emptyList(),
    /** null = choose (picker). */
    val workspace: Workspace? = null,
    /** Where "Cancel" returns while switching. */
    val previous: Workspace? = null,
    val switching: Boolean = false,
    val patientHospital: Hospital? = null,
    val invites: List<Invite> = emptyList(),
    val invitesDismissed: Boolean = false,
    /** Recently used patient hospitals, most recent first. */
    val recentHospitalIds: List<String> = emptyList(),
) {
    val knownHospitals: List<Hospital> get() = hospitals + memberHospitals
    fun hospitalName(id: String?): String = knownHospitals.firstOrNull { it.id == id }?.name ?: ""

    /** Pending invites for hospitals the user isn't already in. */
    val openInvites: List<Invite>
        get() = if (invitesDismissed) emptyList() else invites.filter { i -> memberships.none { it.hospitalId == i.hospitalId } }

    val destination: Destination
        get() = when {
            restoring || user == null -> Destination.Loading
            error -> Destination.Gate("We couldn't load your account. Check your connection and try again.", canRetry = true)
            !ready -> Destination.Loading
            switching -> Destination.ChooseWorkspace
            else -> WorkspaceRules.destination(workspace, patientHospital != null, hospitals.size)
        }

    /** Which area is open (notification taps depend on it). */
    val area: com.afyaqueue.app.domain.usecase.Area?
        get() = when (val w = workspace) {
            Workspace.Patient -> com.afyaqueue.app.domain.usecase.Area.Patient
            is Workspace.Member -> if (w.membership.role == MemberRole.Doctor) com.afyaqueue.app.domain.usecase.Area.Doctor else com.afyaqueue.app.domain.usecase.Area.Staff
            null -> null
        }

    /** The hospital queries are scoped to right now. */
    val activeHospitalId: String?
        get() = when (val w = workspace) {
            is Workspace.Member -> w.membership.hospitalId
            Workspace.Patient -> patientHospital?.id
            null -> null
        }
}

/**
 * Who is signed in is separate from which context they're in. Every
 * account has Patient mode plus one workspace per active membership; the
 * last valid choice is restored, a single option is picked automatically,
 * otherwise the user chooses (reference: hospital-context.tsx).
 */
class AppSession(
    private val scope: CoroutineScope,
    private val auth: AuthRepository,
    private val profiles: ProfileRepository,
    private val hospitals: HospitalRepository,
    private val prefs: DevicePreferences,
) {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state.asStateFlow()
    private var userJobs: List<Job> = emptyList()

    init {
        scope.launch {
            auth.user.collect { user ->
                val previousUid = _state.value.user?.id
                if (user?.id != previousUid || _state.value.restoring) {
                    AfyaLog.d("session", "auth user changed signedIn=${user != null} uid=${user?.id}")
                    userJobs.forEach { it.cancel() }
                    _state.value = SessionState(restoring = false, user = user)
                    if (user != null) startFor(user)
                } else {
                    _state.update { it.copy(user = user) }
                }
            }
        }
    }

    private fun startFor(user: AuthUser) {
        val uid = user.id
        var active: List<Hospital>? = null
        var memberships: List<Membership>? = null

        suspend fun settle() {
            val list = active ?: return
            val mine = memberships ?: return
            val listed = list.map { it.id }.toSet()
            val unlisted = mine.map { it.hospitalId }.distinct().filterNot { it in listed }
            val memberHospitals = if (unlisted.isEmpty()) emptyList() else hospitals.listByIds(unlisted)
            val saved = prefs.workspace(uid)
            val savedHospital = prefs.patientHospital(uid)
            val recent = prefs.recentHospitals(uid)
            val resolved = WorkspaceRules.resolve(mine, saved)
            val patientHospital = list.firstOrNull { it.id == savedHospital } ?: list.singleOrNull()
            AfyaLog.d(
                "session",
                "restore workspace saved=$saved resolved=${resolved?.let { if (it is Workspace.Member) it.membership.key else "patient" }} " +
                    "hospital saved=$savedHospital restored=${patientHospital?.id} active=${list.size} memberships=${mine.size}",
            )
            // The interaction link patient rules need; created when first used.
            if (patientHospital != null && resolved == Workspace.Patient) {
                runCatching { hospitals.joinAsPatient(patientHospital.id, uid) }
                    .onFailure { AfyaLog.d("session", "joinAsPatient failed ${AfyaLog.describe(it)}") }
            }
            _state.update { s ->
                if (s.user?.id != uid) return@update s
                s.copy(
                    ready = true, error = false, hospitals = list,
                    // Keep names already known (a just-registered hospital may not be readable yet).
                    memberHospitals = unlisted.mapNotNull { id ->
                        memberHospitals.firstOrNull { it.id == id } ?: s.memberHospitals.firstOrNull { it.id == id }
                    },
                    recentHospitalIds = recent,
                    memberships = mine,
                    // Keep an in-progress switch; otherwise apply the resolved choice.
                    workspace = if (s.switching) s.workspace else resolved,
                    patientHospital = patientHospital,
                )
            }
        }

        fun fail(step: String, e: Throwable) {
            AfyaLog.d("session", "$step failed ${AfyaLog.describe(e)}")
            _state.update { if (it.user?.id == uid) it.copy(error = true) else it }
        }

        userJobs = listOf(
            scope.launch {
                runCatching { hospitals.listActive() }
                    .onSuccess { AfyaLog.d("session", "hospitals loaded count=${it.size}"); active = it; runCatching { settle() }.onFailure { e -> fail("settle", e) } }
                    .onFailure { fail("hospitals", it) }
            },
            scope.launch {
                hospitals.watchMemberships(uid).catch { fail("memberships", it) }.collect {
                    AfyaLog.d("session", "memberships loaded count=${it.size}")
                    memberships = it
                    runCatching { settle() }.onFailure { e -> fail("settle", e) }
                }
            },
            scope.launch {
                profiles.watch(uid).catch { AfyaLog.d("session", "profile failed ${AfyaLog.describe(it)}") }.collect { p ->
                    AfyaLog.d("session", "profile loaded exists=${p != null}")
                    _state.update { if (it.user?.id == uid) it.copy(profile = p) else it }
                }
            },
            scope.launch {
                if (user.email.isNotBlank()) {
                    hospitals.watchMyInvites(user.email).catch { AfyaLog.d("session", "invites failed ${AfyaLog.describe(it)}"); emit(emptyList()) }
                        .collect { list -> _state.update { if (it.user?.id == uid) it.copy(invites = list) else it } }
                }
            },
        )
    }

    fun retry() {
        val user = _state.value.user ?: return
        userJobs.forEach { it.cancel() }
        _state.value = SessionState(restoring = false, user = user)
        startFor(user)
    }

    private fun select(workspace: Workspace, key: String) {
        val uid = _state.value.user?.id ?: return
        scope.launch { prefs.setWorkspace(uid, key) }
        _state.update { it.copy(workspace = workspace, switching = false, previous = null) }
    }

    fun chooseWorkspace(membership: Membership) = select(Workspace.Member(membership), membership.key)

    fun choosePatientMode() {
        select(Workspace.Patient, WorkspaceRules.PATIENT_KEY)
        val s = _state.value
        val uid = s.user?.id ?: return
        s.patientHospital?.let { h -> scope.launch { runCatching { hospitals.joinAsPatient(h.id, uid) } } }
    }

    suspend fun choosePatientHospital(hospital: Hospital) {
        val uid = _state.value.user?.id ?: return
        hospitals.joinAsPatient(hospital.id, uid)
        val recent = (listOf(hospital.id) + _state.value.recentHospitalIds.filter { it != hospital.id }).take(RECENT_MAX)
        prefs.setPatientHospital(uid, hospital.id)
        prefs.setRecentHospitals(uid, recent)
        _state.update { it.copy(patientHospital = hospital, recentHospitalIds = recent) }
    }

    /**
     * Registers a new hospital with this account as its first admin and
     * switches into that Admin workspace. Throws AppException on failure
     * (the previous workspace stays). Patient mode remains available.
     */
    suspend fun registerHospital(hospitalId: String, registration: HospitalRegistration) {
        val user = _state.value.user ?: return
        val membership = Membership(hospitalId, user.id, MemberRole.Admin, null)
        // Saved first: the new membership arrives (and is restored) as this workspace.
        val previousKey = prefs.workspace(user.id)
        prefs.setWorkspace(user.id, membership.key)
        try {
            hospitals.registerHospital(hospitalId, registration, user)
        } catch (e: Exception) {
            prefs.setWorkspace(user.id, previousKey ?: WorkspaceRules.PATIENT_KEY)
            throw e
        }
        val hospital = Hospital(
            id = hospitalId, name = registration.name, shortName = registration.shortName.ifBlank { null },
            location = registration.location.ifBlank { null }, phone = registration.phone.ifBlank { null },
            email = registration.email.ifBlank { null }, timeZone = registration.timeZone, active = false,
        )
        _state.update { s ->
            s.copy(
                memberHospitals = s.memberHospitals.filter { it.id != hospitalId } + hospital,
                memberships = if (s.memberships.any { it.hospitalId == hospitalId && it.role == MemberRole.Admin }) s.memberships else s.memberships + membership,
                workspace = Workspace.Member(membership), switching = false, previous = null,
            )
        }
    }

    fun switchWorkspace() = _state.update { it.copy(previous = it.workspace, switching = true) }

    fun cancelSwitch() = _state.update { it.copy(switching = false, workspace = it.previous ?: it.workspace, previous = null) }

    fun dismissInvites() = _state.update { it.copy(invitesDismissed = true) }

    /** Accepts an invitation (verified email). The membership arrives through the live query. */
    suspend fun acceptInvite(invite: Invite) {
        val fresh = auth.refresh() ?: return
        _state.update { if (it.user?.id == fresh.id) it.copy(user = fresh) else it }
        hospitals.claimInvite(invite, fresh)
    }

    fun signOut() = auth.signOut()

    suspend fun sendEmailVerification() = auth.sendEmailVerification()

    /** Re-reads the user (e.g. after verifying their email); rules then see email_verified. */
    suspend fun refreshUser() {
        val fresh = auth.refresh() ?: return
        _state.update { if (it.user?.id == fresh.id) it.copy(user = fresh) else it }
    }

    private companion object {
        const val RECENT_MAX = 5
    }
}
