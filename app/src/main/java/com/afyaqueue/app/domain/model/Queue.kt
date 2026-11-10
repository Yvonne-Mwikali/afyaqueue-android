package com.afyaqueue.app.domain.model

import java.time.Instant

/** queueEntries status. Set by staff or the assigned doctor, never the patient. */
enum class QueueStatus(val id: String, val label: String) {
    Waiting("waiting", "Waiting"),
    Next("next", "Next"),
    Called("called", "Called"),
    InService("in-service", "In service"),
    OnHold("on-hold", "On hold"),
    Delayed("delayed", "Delayed"),
    Held("held", "Held"),
    Completed("completed", "Completed"),
    NoShow("no-show", "No show");

    companion object {
        fun from(id: Any?): QueueStatus? = entries.firstOrNull { it.id == id }
    }
}

/** A patient's own entry, with live progress from its queue. */
data class PatientQueueEntry(
    val id: String,
    val hospitalId: String,
    val appointmentId: String,
    val queueId: String,
    val queueNumber: Int,
    val status: QueueStatus,
    val scheduledPriority: Boolean,
    val nowServing: Int,
    val serviceMinutes: Int,
    /** How many times the patient has been called (Call Again increments). */
    val callCount: Int = 0,
) {
    /** Approximate until staff ordering is exposed to patients. */
    val peopleAhead: Int get() = maxOf(0, queueNumber - nowServing - 1)
    val estimatedWaitMinutes: Int get() = peopleAhead * serviceMinutes
}

/** queues/{serviceId}_{date}. */
data class StaffQueue(
    val id: String,
    val serviceId: String,
    val date: String,
    val nowServing: Int,
    val lastNumber: Int,
)

/** A queue entry as staff and doctors see it (no patient profile reads). */
data class StaffQueueEntry(
    val id: String,
    val appointmentId: String,
    val hospitalId: String,
    val queueId: String,
    val queueNumber: Int,
    val status: QueueStatus,
    val scheduledPriority: Boolean,
    val checkedInAt: Instant?,
    val callCount: Int,
    val lastCalledAt: Instant?,
    val serviceStartedAt: Instant?,
    val patientId: String,
    val patientName: String,
    val patientPhone: String,
    val doctorId: String?,
    val serviceId: String,
    val scheduledAt: Instant?,
)

fun queueIdFor(serviceId: String, date: String) = "${serviceId}_$date"
fun serviceIdOfQueue(queueId: String) = queueId.replace(Regex("_\\d{4}-\\d{2}-\\d{2}$"), "")
