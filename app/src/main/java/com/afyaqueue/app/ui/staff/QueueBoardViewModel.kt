package com.afyaqueue.app.ui.staff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.afyaqueue.app.AppContainer
import com.afyaqueue.app.data.repository.NoticeContext
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.StaffQueue
import com.afyaqueue.app.domain.model.StaffQueueEntry
import com.afyaqueue.app.domain.model.serviceIdOfQueue
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.HoldReason
import com.afyaqueue.app.domain.usecase.QueueAction
import com.afyaqueue.app.domain.usecase.QueueRules
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QueueBoardState(
    val loading: Boolean = true,
    val error: String? = null,
    val queues: List<StaffQueue> = emptyList(),
    val entries: List<StaffQueueEntry> = emptyList(),
    /** Today's appointments (doctor mode: only those assigned to this doctor). */
    val visits: List<Appointment> = emptyList(),
    val visitsLoaded: Boolean = false,
    val visitsFailed: Boolean = false,
    val services: List<Service> = emptyList(),
    val servicesLoaded: Boolean = false,
    val doctors: List<Doctor> = emptyList(),
    /** Entry id (or "next:{queueId}") whose action is running. */
    val busy: String? = null,
    /** One-off feedback for a snackbar. */
    val message: String? = null,
) {
    fun serviceName(serviceId: String?): String = services.firstOrNull { it.id == serviceId }?.name ?: "Service"
    fun doctorName(doctorId: String?): String? = doctors.firstOrNull { it.id == doctorId }?.name
    fun context(entry: StaffQueueEntry): String =
        "${serviceName(entry.serviceId)} · ${doctorName(entry.doctorId) ?: "Any available doctor"}"
}

/**
 * Today's queues for one workspace. Staff/admin: every queue of their
 * hospital. Doctor (doctorMode): only entries and appointments assigned to
 * their doctor record (rules enforce the same). Every action goes through
 * StaffQueueRepository transactions; transitions come from QueueRules.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QueueBoardViewModel(
    private val c: AppContainer,
    val membership: Membership,
    private val doctorMode: Boolean,
) : ViewModel() {
    private val _state = MutableStateFlow(QueueBoardState())
    val state: StateFlow<QueueBoardState> = _state.asStateFlow()
    private val hospitalId = membership.hospitalId
    private val role: MemberRole = membership.role

    init {
        viewModelScope.launch {
            runCatching { c.catalog.services(hospitalId) }
                .onSuccess { s -> _state.update { it.copy(services = s, servicesLoaded = true) } }
                .onFailure { _state.update { it.copy(servicesLoaded = true) } }
        }
        viewModelScope.launch {
            runCatching { c.catalog.doctors(hospitalId) }.onSuccess { d -> _state.update { it.copy(doctors = d) } }
        }
        val today = Dates.todayKey()
        if (doctorMode) {
            val doctorId = membership.doctorId
            if (doctorId == null) {
                _state.update { it.copy(loading = false, error = "This account isn't linked to a doctor record yet. Ask your hospital admin.") }
            } else {
                val since = Dates.today().atStartOfDay(Dates.zone).toInstant()
                viewModelScope.launch {
                    c.staffQueues.watchDoctorEntries(hospitalId, doctorId, since)
                        .catch { _state.update { it.copy(loading = false, error = "We couldn't load your queue. Check your connection.") } }
                        .collect { list -> _state.update { it.copy(loading = false, error = null, entries = list) } }
                }
                viewModelScope.launch {
                    c.staffQueues.watchVisits(hospitalId, today, doctorId)
                        .catch { _state.update { it.copy(visitsFailed = true) } }
                        .collect { list -> _state.update { it.copy(visits = list, visitsLoaded = true, visitsFailed = false) } }
                }
            }
        } else {
            viewModelScope.launch {
                c.staffQueues.watchVisits(hospitalId, today)
                    .catch { _state.update { it.copy(visitsFailed = true) } }
                    .collect { list -> _state.update { it.copy(visits = list, visitsLoaded = true, visitsFailed = false) } }
            }
            viewModelScope.launch {
                c.staffQueues.watchQueues(hospitalId, today)
                    .flatMapLatest { queues ->
                        c.staffQueues.watchEntries(hospitalId, queues.map { it.id }).map { queues to it }
                    }
                    .catch { _state.update { it.copy(loading = false, error = "We couldn't load today's queues. Check your connection.") } }
                    .collect { (queues, entries) ->
                        _state.update { it.copy(loading = false, error = null, queues = queues, entries = entries) }
                    }
            }
        }
    }

    private fun notice(queueId: String) = NoticeContext(
        _state.value.services.firstOrNull { it.id == serviceIdOfQueue(queueId) }?.name,
        c.session.state.value.hospitalName(hospitalId).ifBlank { null },
    )

    private fun run(key: String, block: suspend () -> String?) {
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = key) }
        viewModelScope.launch {
            val message = try {
                block()
            } catch (e: AppException) {
                e.message
            } catch (e: Exception) {
                "Something went wrong. Please try again."
            }
            _state.update { it.copy(busy = null, message = message) }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    /** Calls the next waiting patient in operational order. */
    fun callNext(queueId: String) {
        val candidates = QueueRules.callOrder(_state.value.entries.filter { it.queueId == queueId }).map { it.id }
        if (candidates.isEmpty()) {
            _state.update { it.copy(message = "No one is waiting in this queue.") }
            return
        }
        run("next:$queueId") {
            val called = c.staffQueues.callNext(queueId, candidates, role, notice(queueId))
            val number = _state.value.entries.firstOrNull { it.id == called }?.queueNumber
            if (called == null) "No one is waiting in this queue." else "Called #${number ?: ""}".trim()
        }
    }

    /**
     * Doctor: the next of *my* waiting patients, across services; each call
     * is checked against that patient's own queue.
     */
    fun callNextOfMine() {
        val waiting = QueueRules.callOrder(_state.value.entries)
        if (waiting.isEmpty()) {
            _state.update { it.copy(message = "All of your patients have been called.") }
            return
        }
        run("next:mine") {
            for (entry in waiting) {
                if (c.staffQueues.callNext(entry.queueId, listOf(entry.id), role, notice(entry.queueId)) != null) {
                    return@run "Called #${entry.queueNumber}"
                }
            }
            "All of your patients have been called."
        }
    }

    fun act(entry: StaffQueueEntry, action: QueueAction, hold: HoldReason? = null) {
        run(entry.id) {
            if (action == QueueAction.Call) {
                // Calling a specific waiting patient also moves the queue (rules).
                val called = c.staffQueues.callNext(entry.queueId, listOf(entry.id), role, notice(entry.queueId))
                if (called == null) "This patient's status has already changed." else "Called #${entry.queueNumber}"
            } else {
                c.staffQueues.perform(entry.id, action, role, notice(entry.queueId), hold)
                null
            }
        }
    }
}
