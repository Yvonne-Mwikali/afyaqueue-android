package com.afyaqueue.app.domain.usecase

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Hospital days are device-local "YYYY-MM-DD", matching the reference app. */
object Dates {
    val zone: ZoneId get() = ZoneId.systemDefault()

    fun dateKey(at: Instant): String = at.atZone(zone).toLocalDate().toString()
    fun today(): LocalDate = LocalDate.now(zone)
    fun todayKey(): String = today().toString()
    fun visitId(patientId: String, at: Instant) = "${patientId}_${dateKey(at)}"
    fun at(day: LocalDate, minutes: Int): Instant =
        day.atStartOfDay(zone).plusMinutes(minutes.toLong()).toInstant()

    private val time: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val longDate: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())
    private val shortDate: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
    private val monthYear: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    fun time(at: Instant): String = time.format(at.atZone(zone))
    fun longDate(at: Instant): String = longDate.format(at.atZone(zone))
    fun longDate(day: LocalDate): String = longDate.format(day)
    fun shortDate(at: Instant): String = shortDate.format(at.atZone(zone))
    fun shortDate(day: LocalDate): String = shortDate.format(day)
    private val dayMonth: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    fun dayMonth(at: Instant): String = dayMonth.format(at.atZone(zone))
    /** Local midnight today. */
    fun startOfToday(): Instant = today().atStartOfDay(zone).toInstant()
    fun monthYear(day: LocalDate): String = monthYear.format(day)
    fun notice(at: Instant): String = "${shortDate(at)}, ${time(at)}"
    fun minutesLabel(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    fun greeting(): String {
        val hour = Instant.now().atZone(zone).hour
        return when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
}
