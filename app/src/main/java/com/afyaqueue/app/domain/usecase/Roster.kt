package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.QueueStatus
import com.afyaqueue.app.domain.model.StaffQueue
import com.afyaqueue.app.domain.model.StaffQueueEntry

/** Where a patient is today: not checked in yet (null queue status), or their queue status. */
data class RosterRow(
    val visit: Appointment,
    /** null = booked, not checked in. */
    val status: QueueStatus?,
    val entry: StaffQueueEntry?,
) {
    val appointmentId: String get() = visit.id
    val queueNumber: Int? get() = entry?.queueNumber
    val patientName: String get() = entry?.patientName?.ifBlank { null } ?: visit.patientName

    /** Entries carry the number from check-in; the appointment from booking. */
    fun callTarget() = CallTarget(
        appointmentId = visit.id, queueEntryId = entry?.id, queueNumber = entry?.queueNumber,
        patientId = visit.patientId, patientName = patientName,
        patientPhone = entry?.patientPhone?.ifBlank { null } ?: visit.patientPhone,
    )
}

enum class RosterFilter(val label: String) { All("All"), Waiting("Waiting"), Called("Called"), Held("Held"), InService("In Service"), Completed("Completed") }

/** Per-service counts for one day. */
data class ServiceStatus(
    val waiting: Int,
    val called: Int,
    val inService: Int,
    val completed: Int,
    val nowServing: Int?,
    val queueId: String?,
) {
    val active: Boolean get() = waiting + called + inService + completed > 0
}

data class QueueCounts(
    val waiting: Int, val called: Int, val held: Int, val noShow: Int, val inService: Int, val completed: Int,
) {
    val inQueue: Int get() = waiting + called
}

/** Staff "today" views (reference: roster.ts, staff-view.ts). */
object StaffViews {
    /** Today's appointments joined to their queue entries (entry id = appointment id). */
    fun roster(visits: List<Appointment>, entries: List<StaffQueueEntry>): List<RosterRow> {
        val byAppointment = entries.associateBy { it.appointmentId }
        return visits.filter { it.status != AppointmentStatus.Cancelled }.map { v ->
            val entry = byAppointment[v.id]
            val status = entry?.status ?: when (v.status) {
                AppointmentStatus.Completed -> QueueStatus.Completed
                AppointmentStatus.NoShow -> QueueStatus.NoShow
                else -> null
            }
            RosterRow(v, status, entry)
        }.sortedWith(compareBy<RosterRow> { it.visit.scheduledAt }.thenBy { it.patientName.lowercase() })
    }

    fun matches(row: RosterRow, filter: RosterFilter): Boolean = when (filter) {
        RosterFilter.All -> true
        RosterFilter.Waiting -> row.status == QueueStatus.Waiting
        RosterFilter.Called -> row.status == QueueStatus.Called
        RosterFilter.Held -> row.status == QueueStatus.Held
        RosterFilter.InService -> row.status == QueueStatus.InService
        RosterFilter.Completed -> row.status == QueueStatus.Completed
    }

    /** Status filter plus a case-insensitive name search. */
    fun filter(rows: List<RosterRow>, filter: RosterFilter, query: String): List<RosterRow> {
        val needle = query.trim().lowercase()
        return rows.filter { matches(it, filter) && (needle.isEmpty() || it.patientName.lowercase().contains(needle)) }
    }

    fun counts(entries: List<StaffQueueEntry>): QueueCounts {
        fun n(s: QueueStatus) = entries.count { it.status == s }
        return QueueCounts(n(QueueStatus.Waiting), n(QueueStatus.Called), n(QueueStatus.Held), n(QueueStatus.NoShow), n(QueueStatus.InService), n(QueueStatus.Completed))
    }

    fun serviceStatus(serviceId: String, queues: List<StaffQueue>, entries: List<StaffQueueEntry>): ServiceStatus {
        val queue = queues.firstOrNull { it.serviceId == serviceId }
        val own = if (queue == null) emptyList() else entries.filter { it.queueId == queue.id }
        val c = counts(own)
        return ServiceStatus(c.waiting, c.called, c.inService, c.completed, queue?.nowServing?.takeIf { it > 0 }, queue?.id)
    }
}
