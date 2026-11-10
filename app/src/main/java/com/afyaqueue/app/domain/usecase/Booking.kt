package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.ServiceMode
import java.time.Instant

/** A user-facing failure (shown as-is). */
class AppException(message: String) : Exception(message)

data class NewAppointment(
    val hospitalId: String,
    val patientId: String,
    val serviceId: String,
    val doctorId: String?,
    val scheduledAt: Instant,
    val durationMinutes: Int,
    val visitType: ServiceMode,
    val noticeTitle: String,
    val noticeBody: String,
)

/** One booked appointment moving to a new time: same id, hospital, service, doctor. */
data class Reschedule(
    val appointmentId: String,
    val hospitalId: String,
    val patientId: String,
    val doctorId: String?,
    val durationMinutes: Int,
    val from: Instant,
    val to: Instant,
    val noticeTitle: String,
    val noticeBody: String,
)

/**
 * Booking checks before anything is sent. The patient-overlap check only
 * sees this device's appointments: a courtesy. Slot locks + rules are the
 * guarantee (rules 7–8).
 */
object BookingRules {
    private fun overlaps(a: Instant, aMin: Int, b: Instant, bMin: Int): Boolean =
        a.isBefore(b.plusSeconds(bMin * 60L)) && b.isBefore(a.plusSeconds(aMin * 60L))

    private fun checkDoctor(doctorId: String?, service: Service, doctors: List<Doctor>, rescheduling: Boolean) {
        if (doctorId == null) return
        val doctor = doctors.firstOrNull { it.id == doctorId && it.active }
        if (doctor == null || service.id !in doctor.serviceIds) {
            throw AppException(
                if (rescheduling) "Your doctor isn't taking bookings for this service now. Cancel and book again with another doctor."
                else "This doctor isn't available. Choose another doctor or Any available doctor."
            )
        }
    }

    fun prepareBooking(
        hospitalId: String?,
        patientId: String?,
        service: Service?,
        doctorId: String?,
        scheduledAt: Instant?,
        hospitalName: String,
        existing: List<Appointment>,
        doctors: List<Doctor>,
        now: Instant = Instant.now(),
    ): NewAppointment {
        patientId ?: throw AppException("Please sign in again to book.")
        hospitalId ?: throw AppException("Choose your hospital before booking.")
        service ?: throw AppException("This service is no longer available.")
        scheduledAt ?: throw AppException("Choose a date and time first.")
        if (!scheduledAt.isAfter(now)) throw AppException("That time has passed. Please choose another.")
        checkDoctor(doctorId, service, doctors, rescheduling = false)
        val visitType = ServiceMode.InClinic
        if (visitType !in service.modes) throw AppException("This service isn't available for that kind of visit.")
        val clash = existing.any {
            !it.status.finished && overlaps(it.scheduledAt, it.durationMinutes ?: service.durationMinutes, scheduledAt, service.durationMinutes)
        }
        if (clash) throw AppException("You already have an appointment at this time.")
        val at = if (hospitalName.isNotBlank()) " at $hospitalName" else ""
        return NewAppointment(
            hospitalId, patientId, service.id, doctorId, scheduledAt, service.durationMinutes, visitType,
            "Appointment booked",
            "Your ${service.name} appointment$at is confirmed for ${Dates.notice(scheduledAt)}.",
        )
    }

    fun prepareReschedule(
        appointment: Appointment,
        service: Service?,
        scheduledAt: Instant?,
        patientId: String?,
        existing: List<Appointment>,
        doctors: List<Doctor>,
        now: Instant = Instant.now(),
    ): Reschedule {
        patientId ?: throw AppException("Please sign in again to reschedule.")
        if (appointment.status != AppointmentStatus.Booked) {
            throw AppException("This appointment can no longer be rescheduled in the app.")
        }
        service ?: throw AppException("This service is no longer available.")
        scheduledAt ?: throw AppException("Choose a new date and time first.")
        if (!scheduledAt.isAfter(now)) throw AppException("That time has passed. Please choose another.")
        if (scheduledAt == appointment.scheduledAt) {
            throw AppException("That's already your appointment time. Choose a different time.")
        }
        val minutes = appointment.durationMinutes ?: service.durationMinutes
        checkDoctor(appointment.doctorId, service, doctors, rescheduling = true)
        val clash = existing.any {
            it.id != appointment.id && !it.status.finished &&
                overlaps(it.scheduledAt, it.durationMinutes ?: minutes, scheduledAt, minutes)
        }
        if (clash) throw AppException("You already have an appointment at this time.")
        return Reschedule(
            appointment.id, appointment.hospitalId, patientId, appointment.doctorId, minutes,
            appointment.scheduledAt, scheduledAt,
            "Appointment rescheduled",
            "Your ${service.name} appointment is now on ${Dates.notice(scheduledAt)} (was ${Dates.notice(appointment.scheduledAt)}).",
        )
    }

    /** Patients cancel or reschedule only while booked (rule 14). */
    fun canModify(appointment: Appointment) = appointment.status == AppointmentStatus.Booked

    /** Check-in on the appointment's own (local) day. */
    fun canCheckIn(appointment: Appointment, now: Instant = Instant.now()) =
        appointment.status == AppointmentStatus.Booked && Dates.dateKey(appointment.scheduledAt) == Dates.dateKey(now)
}
