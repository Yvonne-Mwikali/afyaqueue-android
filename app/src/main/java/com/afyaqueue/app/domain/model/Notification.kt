package com.afyaqueue.app.domain.model

import java.time.Instant

/** What happened; decides the icon and where a tap goes (reference: notification.ts). */
enum class NotificationType(val id: String) {
    AppointmentBooked("appointment-booked"),
    AppointmentRescheduled("appointment-rescheduled"),
    AppointmentAffected("appointment-affected"),
    QueueCalled("queue-called"),
    QueueCalledAgain("queue-called-again"),
    QueueHeld("queue-held"),
    QueueResumed("queue-resumed"),
    PatientCheckedIn("patient-checked-in");

    /** Queue alerts (as opposed to appointment messages): shown as a phone alert too. */
    val isQueueAlert: Boolean get() = id.startsWith("queue-")

    /** Who each type is written for (see the writers and firestore.rules is*Notification). */
    val audience: NotificationAudience
        get() = if (this == PatientCheckedIn) NotificationAudience.Doctor else NotificationAudience.Patient

    companion object {
        fun from(id: Any?): NotificationType? = entries.firstOrNull { it.id == id }
    }
}

/** The role a notification type is addressed to. */
enum class NotificationAudience { Patient, Doctor, Staff }

/** notifications/{id}: one user's in-app inbox. */
data class AppNotification(
    val id: String,
    val type: NotificationType,
    val title: String,
    val body: String,
    val read: Boolean,
    /** Pending server timestamps read as null locally: shown as "now". */
    val createdAt: Instant?,
    val relatedAppointmentId: String?,
    val hospitalId: String = "",
    val relatedQueueEntryId: String? = null,
    val relatedHospitalId: String? = null,
)
