package com.afyaqueue.app.ui.doctor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.afyaqueue.app.AppContainer
import com.afyaqueue.app.data.repository.DoctorAvailability
import com.afyaqueue.app.domain.model.AbsenceKind
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.TimeOff
import com.afyaqueue.app.ui.common.Load
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The doctor's own record, weekly hours (set by the hospital) and time off,
 * live. Doctors add and remove their own *future* whole days off (rules);
 * patients booked on those days are told their appointment may change.
 */
class DoctorScheduleViewModel(private val c: AppContainer, private val membership: Membership) : ViewModel() {
    private val _state = MutableStateFlow<Load<DoctorAvailability>>(Load.Loading)
    val state: StateFlow<Load<DoctorAvailability>> = _state.asStateFlow()
    private val _doctor = MutableStateFlow<Doctor?>(null)
    val doctor: StateFlow<Doctor?> = _doctor.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        val doctorId = membership.doctorId
        if (doctorId == null) {
            _state.value = Load.Failed("This account isn't linked to a doctor record yet. Please contact your hospital admin.")
        } else {
            viewModelScope.launch {
                runCatching { c.catalog.doctors(membership.hospitalId) }.onSuccess { list -> _doctor.value = list.firstOrNull { it.id == doctorId } }
            }
            viewModelScope.launch {
                c.schedules.watchForDoctor(membership.hospitalId, doctorId)
                    .catch { _state.value = Load.Failed("We couldn't load your schedule. Check your connection.") }
                    .collect { _state.value = Load.Ready(it) }
            }
        }
    }

    fun clearError() { _error.value = null }

    private fun run(block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try { block() }
            catch (e: AppException) { _error.value = e.message }
            catch (e: Exception) { _error.value = "Something went wrong. Please try again." }
            finally { _busy.value = false }
        }
    }

    /** Whole-day absence: local midnight to the next midnight. */
    fun addDayOff(day: LocalDate, kind: AbsenceKind) {
        val doctorId = membership.doctorId ?: return
        val (start, end) = TimeOff.range(day, 1)
        run { c.schedules.addAbsence(membership.hospitalId, doctorId, start, end, kind) }
    }

    fun remove(absenceId: String) = run { c.schedules.removeAbsence(absenceId) }
}
