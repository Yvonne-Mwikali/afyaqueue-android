package com.afyaqueue.app.domain

import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.usecase.AdminRules
import com.afyaqueue.app.domain.usecase.Availability
import com.afyaqueue.app.domain.usecase.DayAvailability
import com.afyaqueue.app.domain.usecase.Weekdays
import com.afyaqueue.app.ui.admin.hoursToWindows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Doctor hours are recurring weekly windows (weekday + times), never dates.
 * Booking maps a calendar date to its weekday and generates slots from it.
 * 2026-11-16 is a Monday; all times are Africa/Nairobi (UTC+3, no DST).
 */
class WeeklyScheduleTest {
    private val nairobi = ZoneId.of("Africa/Nairobi")
    private val monday = LocalDate.of(2026, 11, 16)
    private fun at(day: LocalDate, hh: Int, mm: Int = 0): Instant = LocalDateTime.of(day, java.time.LocalTime.of(hh, mm)).atZone(nairobi).toInstant()
    private fun t(hhmm: String) = Availability.parseTime(hhmm)!!
    private fun w(day: Int, from: String, to: String, doctor: String = "d1") = ScheduleWindow("", doctor, day, t(from), t(to))

    private fun days(windows: List<ScheduleWindow>, now: Instant, duration: Int = 30): List<DayAvailability> =
        Availability.days("d1", listOf("d1"), duration, windows, emptyList(), emptySet(), emptyList(), now = now, zone = nairobi)

    private fun labels(day: DayAvailability) = day.slots.filter { it.available }.map { "%02d:%02d".format(it.start / 60, it.start % 60) }

    // --- weekday mapping (RN/Kotlin/Firestore) ---------------------------------

    @Test fun `stored weekday matches JavaScript getDay for a whole week`() {
        // Sun 15 Nov .. Sat 21 Nov 2026 -> 0..6, exactly what RN's Date.getDay() returns.
        val sunday = LocalDate.of(2026, 11, 15)
        assertEquals((0..6).toList(), (0..6).map { Weekdays.of(sunday.plusDays(it.toLong())) })
        assertEquals(Weekdays.MONDAY, Weekdays.of(monday))
    }

    @Test fun `java time mapping round-trips and only Sunday differs`() {
        for (d in 0..6) assertEquals(d, Weekdays.fromJava(Weekdays.toJava(d)))
        assertEquals(DayOfWeek.SUNDAY, Weekdays.toJava(0))
        assertEquals(DayOfWeek.MONDAY, Weekdays.toJava(1))
        assertEquals(DayOfWeek.SATURDAY, Weekdays.toJava(6))
        assertEquals("Monday", Weekdays.name(1))
        assertEquals("Sun", Weekdays.short(0))
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 0), Weekdays.MONDAY_FIRST)
    }

    @Test fun `java's 7 for Sunday is not a valid stored weekday`() {
        assertNotNull(AdminRules.scheduleProblem(listOf(w(7, "09:00", "12:00"))))
        assertNotNull(AdminRules.scheduleProblem(listOf(w(-1, "09:00", "12:00"))))
        assertNull(AdminRules.scheduleProblem(listOf(w(0, "09:00", "12:00"))))
    }

    // --- admin choices --------------------------------------------------------------

    @Test fun `choosing Monday explicitly stores Monday`() {
        val windows = hoursToWindows(listOf(Triple(Weekdays.MONDAY, "09:00", "12:00")), "d1")
        assertEquals(listOf(w(1, "09:00", "12:00")), windows)
        assertNull(AdminRules.scheduleProblem(windows))
    }

    @Test fun `choosing several weekdays stores each one`() {
        val windows = hoursToWindows(
            listOf(
                Triple(Weekdays.MONDAY, "09:00", "12:00"), Triple(Weekdays.MONDAY, "14:00", "17:00"),
                Triple(Weekdays.WEDNESDAY, "10:00", "16:00"), Triple(Weekdays.FRIDAY, "08:00", "13:00"),
            ),
            "d1",
        )
        assertEquals(setOf(1, 3, 5), windows.map { it.dayOfWeek }.toSet())
        assertNull(AdminRules.scheduleProblem(windows))
        // Booking: Mon 16, Wed 18, Fri 20 have hours; Tue, Thu, Sat, Sun don't.
        val week = days(windows, at(monday, 6))
        assertEquals(listOf(true, false, true, false, true, false, false), week.take(7).map { it.hasAvailability })
    }

    @Test fun `bad times are reported, not saved`() {
        assertNotNull(AdminRules.scheduleProblem(hoursToWindows(listOf(Triple(1, "9", "12:00")), "d1")))
        assertNotNull(AdminRules.scheduleProblem(hoursToWindows(listOf(Triple(1, "12:00", "09:00")), "d1")))
        assertNotNull(AdminRules.scheduleProblem(hoursToWindows(listOf(Triple(1, "09:00", "12:00"), Triple(1, "11:00", "13:00")), "d1")))
    }

    // --- booking: date -> weekday -> slots ---------------------------------------

    @Test fun `Monday hours are bookable today when today is Monday`() {
        val week = days(listOf(w(1, "09:00", "12:00")), now = at(monday, 7))
        assertEquals(monday, week[0].date)
        assertEquals(listOf("09:00", "09:30", "10:00", "10:30", "11:00", "11:30"), labels(week[0]))
        // The booking screen opens on the first day with a free slot: today, not next Monday.
        assertEquals(0, week.indexOfFirst { it.hasAvailability })
    }

    @Test fun `Monday hours never appear on Tuesday, and repeat next Monday`() {
        val week = days(listOf(w(1, "09:00", "12:00")), now = at(monday, 7))
        assertTrue(week[1].slots.isEmpty())
        assertEquals(DayOfWeek.TUESDAY, week[1].date.dayOfWeek)
        assertEquals(monday.plusDays(7), week[7].date)
        assertEquals(labels(week[0]), labels(week[7]))
        assertEquals(listOf(0, 7), week.withIndex().filter { it.value.slots.isNotEmpty() }.map { it.index })
    }

    @Test fun `several windows on one day`() {
        val week = days(listOf(w(1, "09:00", "12:00"), w(1, "14:00", "17:00")), now = at(monday, 7))
        val today = labels(week[0])
        assertTrue(today.containsAll(listOf("11:30", "14:00", "16:30")))
        assertTrue(today.none { it in listOf("12:00", "12:30", "13:00", "13:30", "17:00") })
        assertEquals(12, today.size)
    }

    @Test fun `a whole visit must fit inside the window`() {
        val window = listOf(w(1, "09:00", "10:00"))
        assertEquals(listOf("09:00", "09:30"), labels(days(window, at(monday, 6), duration = 30)[0]))
        assertEquals(listOf("09:00"), labels(days(window, at(monday, 6), duration = 45)[0]))
        assertTrue(days(window, at(monday, 6), duration = 75)[0].slots.isEmpty())
        // A window starting off the half hour offers its first half-hour start.
        assertEquals(listOf("09:30"), labels(days(listOf(w(1, "09:15", "10:00")), at(monday, 6), duration = 30)[0]))
    }

    @Test fun `times already past today (plus one hour) are not offered`() {
        val hours = listOf(w(1, "09:00", "12:00"))
        // 10:10 now -> nothing before 11:10, so 11:30 is the only time left today.
        assertEquals(listOf("11:30"), labels(days(hours, at(monday, 10, 10))[0]))
        // After 11:30 today is used up; the next Monday is the first day with times.
        val late = days(hours, at(monday, 11, 45))
        assertTrue(late[0].slots.isEmpty())
        assertEquals(7, late.indexOfFirst { it.hasAvailability })
    }

    @Test fun `days and times are Nairobi wall clock whatever the instant's UTC date`() {
        // 22:30 UTC on Sunday 15 Nov = 01:30 Monday 16 Nov in Nairobi: today is Monday.
        val now = Instant.parse("2026-11-15T22:30:00Z")
        val week = days(listOf(w(1, "09:00", "12:00")), now)
        assertEquals(monday, week[0].date)
        assertTrue(week[0].hasAvailability)
        // 09:00 Nairobi is 06:00 UTC.
        assertEquals(Instant.parse("2026-11-16T06:00:00Z"), at(monday, 9))
        assertEquals(9 * 60, week[0].slots.first().start)
        // A Sunday window isn't offered on this (Nairobi) Monday even though UTC says Sunday.
        assertTrue(days(listOf(w(0, "09:00", "12:00")), now)[0].slots.isEmpty())
    }

    @Test fun `windows of another doctor are ignored`() {
        val week = days(listOf(w(1, "09:00", "12:00", doctor = "someone-else")), now = at(monday, 7))
        assertTrue(week.none { it.hasAvailability })
    }
}
