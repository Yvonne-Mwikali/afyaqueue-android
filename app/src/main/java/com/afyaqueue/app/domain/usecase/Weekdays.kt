package com.afyaqueue.app.domain.usecase

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The one place weekday numbers are mapped. doctorSchedules.dayOfWeek is
 * 0 = Sunday … 6 = Saturday, exactly JavaScript Date.getDay() as the RN
 * app writes and reads it (features/doctors/schedule.ts). java.time uses
 * MONDAY = 1 … SUNDAY = 7, so Sunday is the only value that differs.
 * A schedule weekday is a recurring day, never a date.
 */
object Weekdays {
    const val SUNDAY = 0
    const val MONDAY = 1
    const val TUESDAY = 2
    const val WEDNESDAY = 3
    const val THURSDAY = 4
    const val FRIDAY = 5
    const val SATURDAY = 6

    /** Monday first, the way clinics plan a week. */
    val MONDAY_FIRST: List<Int> = listOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY)

    private val NAMES = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    fun isValid(day: Int): Boolean = day in SUNDAY..SATURDAY

    /** Stored value for a java.time day. */
    fun fromJava(day: DayOfWeek): Int = day.value % 7

    /** java.time day for a stored value. */
    fun toJava(day: Int): DayOfWeek {
        require(isValid(day)) { "dayOfWeek must be 0..6, was $day" }
        return DayOfWeek.of(if (day == SUNDAY) 7 else day)
    }

    /** The stored weekday a calendar date falls on (patient picks a date → its weekday). */
    fun of(date: LocalDate): Int = fromJava(date.dayOfWeek)

    fun name(day: Int): String = NAMES[day]
    fun short(day: Int): String = NAMES[day].take(3)
}
