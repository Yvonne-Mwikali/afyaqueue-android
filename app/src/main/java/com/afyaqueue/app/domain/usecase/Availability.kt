package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.DoctorAbsence
import com.afyaqueue.app.domain.model.ScheduleWindow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Minutes after midnight, e.g. 600 = 10:00. */
data class TimeSlot(val start: Int, val available: Boolean)
data class DayAvailability(val date: LocalDate, val slots: List<TimeSlot>) {
    val hasAvailability: Boolean get() = slots.any { it.available }
}

/**
 * Bookable times (reference: firestore-availability-source.ts):
 * - a specific doctor: weekly windows, minus absences, minus locked blocks;
 * - Any Available Doctor: when at least one linked doctor is scheduled and present.
 * Always minus the patient's own clashes; nothing within the next hour.
 */
object Availability {
    const val DAYS_AHEAD = 14
    private const val STEP = 30
    private const val LEAD_MINUTES = 60L

    fun parseTime(value: Any?): Int? {
        val m = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$").find(value as? String ?: return null) ?: return null
        return m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
    }

    /**
     * Start times on a calendar [day] from the doctor's recurring weekly
     * windows: the date's weekday (Weekdays.of) selects the windows; a
     * schedule weekday is never itself a date. A whole visit must fit
     * inside one window.
     */
    fun scheduledStarts(windows: List<ScheduleWindow>, doctorId: String, day: LocalDate, duration: Int): List<Int> {
        val starts = sortedSetOf<Int>()
        val weekday = Weekdays.of(day)
        for (w in windows) {
            if (w.doctorId != doctorId || w.dayOfWeek != weekday) continue
            var start = ((w.startMinutes + STEP - 1) / STEP) * STEP
            while (start + duration <= w.endMinutes) { starts += start; start += STEP }
        }
        return starts.toList()
    }

    fun isAbsent(absences: List<DoctorAbsence>, doctorId: String, start: Instant, end: Instant) =
        absences.any { it.doctorId == doctorId && it.startAt.isBefore(end) && start.isBefore(it.endAt) }

    fun days(
        doctorId: String?,
        serviceDoctorIds: List<String>,
        duration: Int,
        windows: List<ScheduleWindow>,
        absences: List<DoctorAbsence>,
        takenDoctorBlocks: Set<Long>,
        patientAppointments: List<Appointment>,
        /** Rescheduling: its current time isn't offered again. */
        currentStart: Instant? = null,
        now: Instant = Instant.now(),
        /** Schedules are wall-clock times in this zone (the hospital's; Africa/Nairobi). */
        zone: ZoneId = Dates.zone,
    ): List<DayAvailability> {
        // Today (in [zone]) is day 0: a window on today's weekday counts today,
        // limited only by the lead time, absences, locks and the patient's own visits.
        val today = now.atZone(zone).toLocalDate()
        fun at(day: LocalDate, minutes: Int): Instant = day.atStartOfDay(zone).plusMinutes(minutes.toLong()).toInstant()
        val doctorIds = if (doctorId != null) listOf(doctorId) else serviceDoctorIds
        val open = patientAppointments.filterNot { it.status.finished }
        return (0 until DAYS_AHEAD).map { offset ->
            val day = today.plusDays(offset.toLong())
            val starts = sortedSetOf<Int>()
            for (id in doctorIds) {
                for (start in scheduledStarts(windows, id, day, duration)) {
                    val at = at(day, start)
                    if (at.isBefore(now.plusSeconds(LEAD_MINUTES * 60))) continue
                    if (!isAbsent(absences, id, at, at.plusSeconds(duration * 60L))) starts += start
                }
            }
            DayAvailability(day, starts.map { start ->
                val at = at(day, start)
                val end = at.plusSeconds(duration * 60L)
                val clash = open.any {
                    val aEnd = it.scheduledAt.plusSeconds((it.durationMinutes ?: duration) * 60L)
                    at.isBefore(aEnd) && it.scheduledAt.isBefore(end)
                }
                val locked = doctorId != null && SlotLocks.blockStarts(at, duration).any { it in takenDoctorBlocks }
                TimeSlot(start, !clash && !locked && at != currentStart)
            })
        }
    }
}
