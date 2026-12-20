package com.afyaqueue.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.afyaqueue.app.data.repository.AdminRepository
import com.afyaqueue.app.data.repository.DoctorAvailability
import com.afyaqueue.app.data.repository.ScheduleRepository
import com.afyaqueue.app.data.repository.StaffQueueRepository
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.usecase.MemberEdit
import com.afyaqueue.app.domain.usecase.TeamRules
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.AuditEvent
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.StaffViews
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

/** A live admin list: null until the first result arrives. */
data class Live<T>(val value: T?, val failed: Boolean = false) {
    val loading: Boolean get() = value == null && !failed
}

data class ActionState(val busy: Boolean = false, val error: String? = null, val done: String? = null)

/** Admin home "today at a glance". */
data class TodayCounts(val appointments: Int, val waiting: Int, val inService: Int)

/**
 * Hospital admin data for one hospital (keyed by hospitalId). Every write
 * goes through AdminRepository, which keeps it inside this hospital; the
 * rules enforce it again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val admin: AdminRepository,
    private val schedules: ScheduleRepository,
    staffQueues: StaffQueueRepository,
    val hospitalId: String,
) : ViewModel() {
    private fun <T> live(flow: Flow<T>): StateFlow<Live<T>> =
        flow.map { Live(it) }.catch { emit(Live(null, failed = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Live(null))

    val services = live(admin.watchServices(hospitalId))
    val doctors = live(admin.watchDoctors(hospitalId))
    val links = live(admin.watchLinks(hospitalId))
    val members = live(admin.watchMembers(hospitalId))
    val invites = live(admin.watchInvites(hospitalId))
    val hospital = live(admin.watchHospital(hospitalId))
    val scheduledDoctors = live(admin.watchScheduledDoctors(hospitalId))

    val today: StateFlow<Live<TodayCounts>> = live(
        kotlin.run {
            val date = Dates.todayKey()
            val visits = staffQueues.watchVisits(hospitalId, date)
            val entries = staffQueues.watchQueues(hospitalId, date).flatMapLatest { q -> staffQueues.watchEntries(hospitalId, q.map { it.id }) }
            combine(visits, entries) { v, e ->
                val c = StaffViews.counts(e)
                TodayCounts(v.size, c.waiting + c.called + c.held, c.inService)
            }
        }
    )

    fun schedule(doctorId: String): Flow<List<ScheduleWindow>> = admin.watchSchedule(hospitalId, doctorId)
    fun availability(doctorId: String): Flow<DoctorAvailability> = schedules.watchForDoctor(hospitalId, doctorId)
    fun audit(since: Instant): Flow<List<AuditEvent>> = admin.watchAudit(hospitalId, since)

    private val _action = MutableStateFlow(ActionState())
    val action: StateFlow<ActionState> = _action.asStateFlow()

    fun clearAction() { _action.value = ActionState() }

    /** Runs one admin write; `then` runs on success (e.g. navigate back). */
    fun run(doneMessage: String? = null, then: () -> Unit = {}, block: suspend AdminRepository.() -> Unit) =
        launchAction(doneMessage, then) { admin.block() }

    /** Time off writes (admins manage any doctor's in their hospital). */
    fun runSchedule(doneMessage: String? = null, then: () -> Unit = {}, block: suspend ScheduleRepository.() -> Unit) =
        launchAction(doneMessage, then) { schedules.block() }

    private fun launchAction(doneMessage: String?, then: () -> Unit, block: suspend () -> Unit) {
        if (_action.value.busy) return
        _action.value = ActionState(busy = true)
        viewModelScope.launch {
            try {
                block()
                _action.value = ActionState(done = doneMessage)
                then()
            } catch (e: AppException) {
                _action.value = ActionState(error = e.message)
            } catch (e: Exception) {
                _action.value = ActionState(error = "Something went wrong. Please try again.")
            }
        }
    }

    fun fail(message: String) { _action.value = ActionState(error = message) }

    /**
     * Team → Edit: replaces this person's role/status at this hospital
     * (one membership, updated in place). Planned against the live doctor
     * records and invitations; problems surface as the action error.
     */
    fun editMember(member: Member, edit: MemberEdit, me: String?, doneMessage: String? = null, then: () -> Unit = {}) =
        launchAction(doneMessage, then) {
            val plan = TeamRules.planEdit(member, edit, doctors.value.value.orEmpty(), invites.value.value.orEmpty(), me, admin::newRecordId)
            admin.applyMemberChange(hospitalId, plan)
        }

    /** Activate / Deactivate: role and doctor record unchanged. */
    fun setMemberActive(member: Member, active: Boolean, me: String?, then: () -> Unit = {}) =
        launchAction(null, then) { admin.applyMemberChange(hospitalId, TeamRules.planStatus(member, active, me)) }
}
