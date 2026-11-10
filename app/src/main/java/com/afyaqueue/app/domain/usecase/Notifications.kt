package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.NotificationType
import java.time.Instant
import java.time.ZoneId

/** Which part of the app a signed-in user is in (notification taps depend on it). */
enum class Area { Patient, Staff, Doctor }

/** Where tapping a notification goes (reference: notification-target.ts). */
sealed interface NotificationTarget {
    data object PatientQueue : NotificationTarget
    data class PatientAppointment(val appointmentId: String) : NotificationTarget
    data object DoctorQueue : NotificationTarget
}

object NotificationRules {
    fun target(type: NotificationType, relatedAppointmentId: String?, area: Area): NotificationTarget? = when (type) {
        NotificationType.QueueCalled, NotificationType.QueueCalledAgain,
        NotificationType.QueueHeld, NotificationType.QueueResumed ->
            if (area == Area.Patient) NotificationTarget.PatientQueue else null
        NotificationType.AppointmentBooked, NotificationType.AppointmentRescheduled,
        NotificationType.AppointmentAffected ->
            if (area == Area.Patient && relatedAppointmentId != null) NotificationTarget.PatientAppointment(relatedAppointmentId) else null
        NotificationType.PatientCheckedIn -> if (area == Area.Doctor) NotificationTarget.DoctorQueue else null
    }

    /** "Today" vs "Earlier", newest first inside each; empty groups dropped. */
    fun groupByDay(items: List<AppNotification>, now: Instant, zone: ZoneId = Dates.zone): List<Pair<String, List<AppNotification>>> {
        val startOfToday = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        val at = { n: AppNotification -> n.createdAt ?: now }
        return listOf(
            "Today" to items.filter { !at(it).isBefore(startOfToday) },
            "Earlier" to items.filter { at(it).isBefore(startOfToday) },
        ).filter { it.second.isNotEmpty() }
    }

    /** "Just now", "5 min ago", a time today, else "12 Oct". */
    fun timeLabel(at: Instant?, now: Instant, zone: ZoneId = Dates.zone): String {
        val t = at ?: return "Just now"
        val minutes = Math.round((now.toEpochMilli() - t.toEpochMilli()) / 60_000.0)
        if (minutes < 1) return "Just now"
        if (minutes < 60) return "$minutes min ago"
        val sameDay = t.atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate()
        return if (sameDay) Dates.time(t) else Dates.dayMonth(t)
    }

    /** Badge text: "9+" above nine. */
    fun badge(unread: Int): String = if (unread > 9) "9+" else unread.toString()

    /** Phone alerts while the app runs: queue changes for patients, check-ins for doctors. */
    fun alertable(n: AppNotification): Boolean = !n.read && (n.type.isQueueAlert || n.type == NotificationType.PatientCheckedIn)
}
