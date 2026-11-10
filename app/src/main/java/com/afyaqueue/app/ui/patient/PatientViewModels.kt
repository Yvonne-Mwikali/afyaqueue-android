package com.afyaqueue.app.ui.patient

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.afyaqueue.app.AppContainer
import com.afyaqueue.app.domain.model.ANY_DOCTOR
import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.PatientQueueEntry
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.usecase.AppException
import com.afyaqueue.app.domain.usecase.Availability
import com.afyaqueue.app.domain.usecase.BookingRules
import com.afyaqueue.app.domain.usecase.DayAvailability
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.ui.common.Load
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A hospital's bookable catalog: active services and doctors (with their services). */
data class Catalog(val services: List<Service>, val doctors: List<Doctor>) {
    fun service(id: String?) = services.firstOrNull { it.id == id }
    fun doctor(id: String?) = doctors.firstOrNull { it.id == id }
    fun doctorsFor(serviceId: String) = doctors.filter { serviceId in it.serviceIds }
}

/**
 * The signed-in patient's appointments (every hospital) and queue entries,
 * live, plus catalogs per hospital (each appointment uses its own hospital).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PatientViewModel(private val c: AppContainer) : ViewModel() {
    private val uid = c.session.state.map { it.user?.id }.distinctUntilChanged()

    val appointments: StateFlow<Load<List<Appointment>>> = uid.flatMapLatest { id ->
        if (id == null) emptyFlow()
        else c.appointments.watchForPatient(id).map<List<Appointment>, Load<List<Appointment>>> { Load.Ready(it) }
            .catch { emit(Load.Failed("We couldn't load your appointments. Check your connection.")) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    val queue: StateFlow<Load<List<PatientQueueEntry>>> = uid.flatMapLatest { id ->
        if (id == null) emptyFlow()
        else c.appointments.watchPatientQueue(id).map<List<PatientQueueEntry>, Load<List<PatientQueueEntry>>> { Load.Ready(it) }
            .catch { emit(Load.Failed("We couldn't load your queue. Check your connection.")) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    private val _catalogs = MutableStateFlow<Map<String, Load<Catalog>>>(emptyMap())
    val catalogs: StateFlow<Map<String, Load<Catalog>>> = _catalogs.asStateFlow()

    /** Loads each hospital's catalog once (retry by calling again after a failure). */
    fun ensureCatalogs(hospitalIds: Collection<String>) {
        for (id in hospitalIds.distinct()) {
            val current = _catalogs.value[id]
            if (current is Load.Ready || current == Load.Loading) continue
            _catalogs.update { it + (id to Load.Loading) }
            viewModelScope.launch {
                val result = try {
                    Load.Ready(Catalog(c.catalog.services(id), c.catalog.doctors(id)))
                } catch (e: Exception) {
                    Load.Failed((e as? AppException)?.message ?: "We couldn't load this hospital's services.")
                }
                _catalogs.update { it + (id to result) }
            }
        }
    }

    fun retryCatalog(hospitalId: String) {
        _catalogs.update { it - hospitalId }
        ensureCatalogs(listOf(hospitalId))
    }

    // ---- appointment actions -------------------------------------------
    private val _busy = MutableStateFlow<String?>(null)
    /** "cancel" / "checkin" while an action runs. */
    val busy: StateFlow<String?> = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _checkedIn = MutableStateFlow<PatientQueueEntry?>(null)
    val checkedIn: StateFlow<PatientQueueEntry?> = _checkedIn.asStateFlow()

    fun clearError() { _error.value = null }

    fun cancel(appointmentId: String, onDone: () -> Unit = {}) {
        if (_busy.value != null) return
        _busy.value = "cancel"
        viewModelScope.launch {
            try { c.appointments.cancel(appointmentId); onDone() }
            catch (e: Exception) { _error.value = (e as? AppException)?.message ?: "Something went wrong. Please try again." }
            finally { _busy.value = null }
        }
    }

    fun checkIn(appointmentId: String) {
        if (_busy.value != null) return
        val patientId = c.session.state.value.user?.id ?: return
        _busy.value = "checkin"
        viewModelScope.launch {
            try { _checkedIn.value = c.appointments.checkIn(appointmentId, patientId) }
            catch (e: Exception) { _error.value = (e as? AppException)?.message ?: "Something went wrong. Please try again." }
            finally { _busy.value = null }
        }
    }
}

/** The bookable days for one booking (or reschedule) and its submission. */
data class BookingSetup(
    val hospitalId: String,
    val service: Service,
    /** null = Any Available Doctor. */
    val doctor: Doctor?,
    val days: List<DayAvailability>,
    /** Rescheduling: the appointment being moved. */
    val moving: Appointment?,
)

data class BookingUi(
    val setup: Load<BookingSetup> = Load.Loading,
    val selectedDay: Int = 0,
    val selectedSlot: Int? = null,
    val submitting: Boolean = false,
    val error: String? = null,
    /** Set when saved: the appointment id (same id when rescheduled). */
    val doneId: String? = null,
)

/**
 * Booking and rescheduling share one flow. Rescheduling moves the same
 * appointment (its hospital, service and doctor); it never books a second one.
 */
class BookingViewModel(
    private val c: AppContainer,
    private val serviceId: String?,
    private val doctorId: String?,
    private val rescheduleId: String?,
) : ViewModel() {
    private val _ui = MutableStateFlow(BookingUi())
    val ui: StateFlow<BookingUi> = _ui.asStateFlow()
    private var patientAppointments: List<Appointment> = emptyList()

    init { load() }

    fun load() {
        _ui.value = BookingUi()
        viewModelScope.launch {
            try {
                val state = c.session.state.value
                val uid = state.user?.id ?: throw AppException("Please sign in again.")
                patientAppointments = c.appointments.watchForPatient(uid).first()
                val moving = rescheduleId?.let { id ->
                    patientAppointments.firstOrNull { it.id == id } ?: throw AppException("This appointment can't be found. Check My Appointments.")
                }
                if (moving != null && !BookingRules.canModify(moving)) {
                    throw AppException("This appointment can no longer be rescheduled in the app. Changes are handled by hospital staff once you've checked in.")
                }
                // A reschedule stays at its appointment's hospital; a booking uses Patient mode's hospital.
                val hospitalId = moving?.hospitalId ?: state.patientHospital?.id ?: throw AppException("Choose your hospital before booking.")
                val sid = moving?.serviceId ?: serviceId ?: throw AppException("This service is not available.")
                val did = if (moving != null) moving.doctorId else doctorId?.takeIf { it != ANY_DOCTOR }
                val services = c.catalog.services(hospitalId)
                val doctors = c.catalog.doctors(hospitalId)
                val service = services.firstOrNull { it.id == sid } ?: throw AppException("This service is not available.")
                val doctor = did?.let { id ->
                    doctors.firstOrNull { it.id == id } ?: throw AppException(
                        if (moving != null) "Your doctor isn't taking bookings now. Cancel this appointment and book again with another doctor."
                        else "This doctor isn't available. Go back to choose another doctor."
                    )
                }
                val duration = moving?.durationMinutes ?: service.durationMinutes
                val windows = c.catalog.schedules(hospitalId)
                val absences = c.catalog.absences(hospitalId)
                val today = Dates.today()
                val taken = if (doctor != null) c.catalog.takenDoctorBlocks(
                    hospitalId, doctor.id, Dates.at(today, 0), Dates.at(today.plusDays(Availability.DAYS_AHEAD.toLong()), 0), rescheduleId,
                ) else emptySet()
                val days = Availability.days(
                    doctorId = doctor?.id,
                    serviceDoctorIds = doctors.filter { service.id in it.serviceIds }.map { it.id },
                    duration = duration, windows = windows, absences = absences, takenDoctorBlocks = taken,
                    patientAppointments = patientAppointments.filter { it.id != rescheduleId },
                    currentStart = moving?.scheduledAt,
                )
                val first = days.indexOfFirst { it.hasAvailability }.coerceAtLeast(0)
                _ui.value = BookingUi(setup = Load.Ready(BookingSetup(hospitalId, service, doctor, days, moving)), selectedDay = first)
            } catch (e: Exception) {
                _ui.value = BookingUi(setup = Load.Failed((e as? AppException)?.message ?: "We couldn't load available times. Please try again."))
            }
        }
    }

    fun selectDay(index: Int) = _ui.update { it.copy(selectedDay = index, selectedSlot = null, error = null) }
    fun selectSlot(start: Int) = _ui.update { it.copy(selectedSlot = start, error = null) }

    fun submit() {
        val ui = _ui.value
        // One submission at a time: repeated taps are ignored until it settles.
        if (ui.submitting || ui.doneId != null) return
        val setup = (ui.setup as? Load.Ready)?.value ?: return
        val slot = ui.selectedSlot ?: return
        val day = setup.days.getOrNull(ui.selectedDay) ?: return
        val at = Dates.at(day.date, slot)
        _ui.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            try {
                val state = c.session.state.value
                val id = if (setup.moving != null) {
                    c.appointments.reschedule(
                        BookingRules.prepareReschedule(
                            setup.moving, setup.service, at, state.user?.id, patientAppointments, c.catalog.doctors(setup.hospitalId),
                        )
                    )
                    setup.moving.id
                } else {
                    c.appointments.book(
                        BookingRules.prepareBooking(
                            setup.hospitalId, state.user?.id, setup.service, setup.doctor?.id, at,
                            state.hospitalName(setup.hospitalId), patientAppointments,
                            if (setup.doctor != null) listOf(setup.doctor) else emptyList(),
                        )
                    )
                }
                _ui.update { it.copy(submitting = false, doneId = id) }
            } catch (e: Exception) {
                _ui.update { it.copy(submitting = false, error = (e as? AppException)?.message ?: "Something went wrong. Please try again.") }
            }
        }
    }
}

/** The signed-in user's in-app notifications. */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModel(private val c: AppContainer) : ViewModel() {
    val items: StateFlow<Load<List<AppNotification>>> = c.session.state.map { it.user?.id }.distinctUntilChanged()
        .flatMapLatest { id ->
            if (id == null) emptyFlow()
            else c.notifications.watchMine(id).map<List<AppNotification>, Load<List<AppNotification>>> { Load.Ready(it) }
                .catch { emit(Load.Failed("We couldn't load your notifications.")) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    fun markRead(id: String) { viewModelScope.launch { runCatching { c.notifications.markRead(id) } } }
}

