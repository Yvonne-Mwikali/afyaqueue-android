package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import java.time.Instant

/** One phone reminder; the id changes when the appointment moves. */
data class PlannedReminder(
    /** "appt-{appointmentId}-{24h|1h}-{scheduledAt ms}" (same scheme as the reference app). */
    val id: String,
    val at: Instant,
    val title: String,
    val body: String,
    val appointmentId: String,
)

/**
 * Reminders 24 hours and 1 hour before each booked, future appointment
 * (reference: reminders.ts). A reminder whose time has passed is skipped;
 * cancelled, checked-in or finished visits get none, so cancelling or
 * rescheduling replaces them on the next sync.
 */
object Reminders {
    const val PREFIX = "appt-"
    private const val HOUR_MS = 60 * 60_000L

    fun plan(
        appointments: List<Appointment>,
        serviceName: (Appointment) -> String?,
        hospitalName: (Appointment) -> String?,
        now: Instant,
    ): List<PlannedReminder> = appointments.flatMap { a ->
        if (a.status != AppointmentStatus.Booked) return@flatMap emptyList()
        val service = serviceName(a) ?: "Your"
        val where = hospitalName(a)?.takeIf { it.isNotBlank() }?.let { " at $it" }.orEmpty()
        val time = Dates.time(a.scheduledAt)
        val stamp = a.scheduledAt.toEpochMilli()
        listOf(
            Triple("24h", Instant.ofEpochMilli(stamp - 24 * HOUR_MS), "Appointment tomorrow" to "$service appointment$where tomorrow at $time."),
            Triple("1h", Instant.ofEpochMilli(stamp - HOUR_MS), "Appointment in 1 hour" to "$service appointment$where at $time. Check in when you arrive."),
        ).filter { it.second.isAfter(now) }.map { (key, at, text) ->
            PlannedReminder("$PREFIX${a.id}-$key-$stamp", at, text.first, text.second, a.id)
        }
    }

    /** What to cancel and add so the phone holds exactly `wanted` (other alerts untouched). */
    fun changes(scheduled: Collection<String>, wanted: List<PlannedReminder>): Pair<List<String>, List<PlannedReminder>> {
        val wantedIds = wanted.map { it.id }.toSet()
        return scheduled.filter { it.startsWith(PREFIX) && it !in wantedIds } to wanted.filter { it.id !in scheduled }
    }
}
