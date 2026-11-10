package com.afyaqueue.app.domain.model

import java.time.Instant

/**
 * Appointment statuses. Patients create `booked` and change booked →
 * cancelled (or move the time); everything else is staff/system (rules 14–15).
 */
enum class AppointmentStatus(val id: String, val label: String) {
    Booked("booked", "Upcoming"),
    CheckedIn("checked-in", "Checked in"),
    Waiting("waiting", "In queue"),
    Delayed("delayed", "Delayed by clinic"),
    Completed("completed", "Completed"),
    Cancelled("cancelled", "Cancelled"),
    NoShow("no-show", "Missed");

    val finished: Boolean get() = this == Completed || this == Cancelled || this == NoShow

    companion object {
        fun from(id: Any?): AppointmentStatus? = entries.firstOrNull { it.id == id }
    }
}

/**
 * appointments/{id}. A reservation, never a queue entry: the queue is
 * joined only at check-in (rule 9). doctorId null = Any Available Doctor.
 */
data class Appointment(
    val id: String,
    val hospitalId: String,
    val patientId: String,
    val patientName: String,
    val visitId: String,
    val serviceId: String,
    val doctorId: String?,
    val scheduledAt: Instant,
    /** Hospital day "YYYY-MM-DD" (device-local, as in the reference app). */
    val date: String,
    val durationMinutes: Int?,
    val visitType: ServiceMode,
    val status: AppointmentStatus,
    val rescheduleCount: Int = 0,
    /** Callback number copied from the profile at booking ("" when none). Staff/assigned doctor only. */
    val patientPhone: String = "",
)
