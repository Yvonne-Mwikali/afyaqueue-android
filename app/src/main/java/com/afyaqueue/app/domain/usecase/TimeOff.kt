package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.DoctorAbsence
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Whole-day time off (reference: doctor/schedule.tsx, admin doctor TimeOffCard). */
object TimeOff {
    /** Doctors mark days from tomorrow, three weeks ahead; admins a month. */
    const val DOCTOR_DAYS_AHEAD = 21
    const val ADMIN_DAYS_AHEAD = 30
    val LENGTHS = listOf(1 to "1 day", 2 to "2 days", 5 to "5 days", 7 to "1 week")

    fun choosableDays(today: LocalDate, count: Int): List<LocalDate> = (1..count).map { today.plusDays(it.toLong()) }

    /** Local midnight of `first` to local midnight `days` later. */
    fun range(first: LocalDate, days: Int, zone: ZoneId = Dates.zone): Pair<Instant, Instant> =
        first.atStartOfDay(zone).toInstant() to first.plusDays(days.toLong()).atStartOfDay(zone).toInstant()

    /** Doctors may only remove absences that haven't started (rules). */
    fun doctorCanRemove(a: DoctorAbsence, now: Instant = Instant.now()) = a.startAt.isAfter(now)

    /** "Mon, 3 Nov" or "Mon, 3 Nov – Fri, 7 Nov". */
    fun label(a: DoctorAbsence, zone: ZoneId = Dates.zone): String {
        val first = a.startAt.atZone(zone).toLocalDate()
        val last = a.endAt.minusMillis(1).atZone(zone).toLocalDate()
        return if (first == last) Dates.shortDate(first) else "${Dates.shortDate(first)} – ${Dates.shortDate(last)}"
    }

    /** Notification wording for a patient whose booking falls in new time off. */
    fun affectedBody(doctorName: String?, hospitalName: String?, at: Instant): String =
        "${doctorName ?: "Your doctor"} is unavailable on ${Dates.shortDate(at)}. Your ${Dates.time(at)} appointment may need a new time. ${hospitalName ?: "The hospital"} will contact you."
}
