package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.PatientQueueEntry
import com.afyaqueue.app.domain.model.QueueStatus
import java.time.Instant
import java.time.ZoneId

/** My Appointments tabs (reference: appointment.ts groupAppointments). */
data class AppointmentGroups(
    /** Today's Visit: everything still open today, in time order. */
    val today: List<Appointment>,
    /** Booked appointments on later days. */
    val upcoming: List<Appointment>,
    /** In the queue flow (checked in, waiting, delayed). */
    val active: List<Appointment>,
    /** Completed, cancelled and missed, most recent first. */
    val history: List<Appointment>,
)

object PatientViews {
    private val ACTIVE = setOf(AppointmentStatus.CheckedIn, AppointmentStatus.Waiting, AppointmentStatus.Delayed)

    fun group(list: List<Appointment>, now: Instant = Instant.now(), zone: ZoneId = Dates.zone): AppointmentGroups {
        val today = now.atZone(zone).toLocalDate()
        val startOfToday = today.atStartOfDay(zone).toInstant()
        val startOfTomorrow = today.plusDays(1).atStartOfDay(zone).toInstant()
        val byTime = list.sortedBy { it.scheduledAt }
        val isToday = { a: Appointment -> !a.scheduledAt.isBefore(startOfToday) && a.scheduledAt.isBefore(startOfTomorrow) }
        return AppointmentGroups(
            today = byTime.filter { isToday(it) && !it.status.finished },
            upcoming = byTime.filter { !isToday(it) && it.status == AppointmentStatus.Booked && !it.scheduledAt.isBefore(startOfTomorrow) },
            active = byTime.filter { it.status in ACTIVE },
            history = byTime.filter { it.status.finished }.reversed(),
        )
    }

    /** Nearest appointment that hasn't finished and isn't over yet. */
    fun next(list: List<Appointment>, now: Instant = Instant.now()): Appointment? =
        list.filter { !it.status.finished && !it.scheduledAt.plusSeconds((it.durationMinutes ?: 0) * 60L).isBefore(now) }
            .minByOrNull { it.scheduledAt }

    private val RELEVANCE = listOf(
        QueueStatus.Called, QueueStatus.Next, QueueStatus.InService, QueueStatus.Held, QueueStatus.Waiting,
        QueueStatus.Delayed, QueueStatus.OnHold, QueueStatus.Completed, QueueStatus.NoShow,
    )

    fun activeEntries(entries: List<PatientQueueEntry>) = entries.filter { it.status != QueueStatus.Completed && it.status != QueueStatus.NoShow }

    /** The entry that matters most right now (called first). */
    fun mostRelevant(entries: List<PatientQueueEntry>): PatientQueueEntry? = entries.minByOrNull { RELEVANCE.indexOf(it.status) }

    /** Patient-facing label and message per queue status (reference: queue-entry.ts). */
    fun presentation(e: PatientQueueEntry): Pair<String, String> = when (e.status) {
        QueueStatus.Waiting -> "Waiting" to (if (e.peopleAhead == 1) "There is 1 patient ahead of you." else "There are ${e.peopleAhead} patients ahead of you.")
        QueueStatus.Next -> "You're next" to "You're next. Please be ready."
        QueueStatus.Called -> if (e.callCount > 1) "Called ${e.callCount} times" to "You've been called again. Please go to the consultation room now."
        else "Called" to "It's your turn. Please go to the consultation room."
        QueueStatus.Held -> "Place held" to "Your queue position is being held. Staff will call you again."
        QueueStatus.NoShow -> "Missed" to "You were called but weren't there. Please speak to reception."
        QueueStatus.InService -> "In service" to "You're being seen now."
        QueueStatus.OnHold -> "On hold" to "You're finishing another service. Your place is being held."
        QueueStatus.Delayed -> "Clinic running late" to "The clinic is behind schedule. Your place is not affected."
        QueueStatus.Completed -> "Completed" to "All done. Thank you for visiting."
    }
}
