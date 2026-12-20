package com.afyaqueue.app.domain.usecase

import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.DoctorServiceLink
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.model.Service
import java.time.Instant

enum class SetupStep(val title: String, val hint: String) {
    Created("Hospital created", "You're its first admin"),
    Service("Add your first service", "What patients can book"),
    Doctor("Add your first doctor", "And the services they provide"),
    Hours("Set weekly hours", "From a doctor's page"),
    Team("Invite team members", "Staff, doctors or another admin"),
    Open("Open to patients", "Patients can find and book you"),
}

data class SetupProgress(val done: Map<SetupStep, Boolean>, val bookable: Boolean) {
    val doneCount: Int get() = done.values.count { it }
}

/** Not invited / Invite pending / Linked, for a doctor record. */
sealed interface AccountStatus {
    val label: String
    data object Linked : AccountStatus { override val label = "Linked" }
    data class Pending(val invite: Invite) : AccountStatus { override val label = "Invite pending" }
    data object None : AccountStatus { override val label = "Not invited" }
}

/** One audit row: a queue action, a phone call attempt, or a patient reschedule. */
data class AuditEvent(
    val id: String,
    /** QueueAction id, "phone-call" or "appointment-rescheduled". */
    val action: String,
    val from: String,
    val to: String,
    val at: Instant?,
    val by: String,
    /** staff · doctor · admin · patient */
    val byRole: String,
    /** "" when unknown (a phone call). */
    val serviceId: String,
    val queueId: String,
    /** 0 for a phone call before check-in. */
    val queueNumber: Int,
    val patientName: String,
    val fromAt: Instant? = null,
    val toAt: Instant? = null,
) {
    companion object {
        const val PHONE_CALL = "phone-call"
        const val RESCHEDULED = "appointment-rescheduled"
    }
}

data class ScheduleTemplate(val id: String, val label: String, val windows: List<ScheduleWindow>)

/** Admin guidance and checks (reference: setup.ts, admin.ts, doctor-status.ts). */
object AdminRules {
    private fun w(day: Int, start: Int, end: Int) = ScheduleWindow("", "", day, start, end)

    /** Default weekly hours offered when adding a doctor. */
    val TEMPLATES = listOf(
        ScheduleTemplate("weekdays", "Mon–Fri 08:00–12:00, 13:00–16:00", (1..5).flatMap { listOf(w(it, 480, 720), w(it, 780, 960)) }),
        ScheduleTemplate("mornings", "Mon–Fri 08:00–12:00", (1..5).map { w(it, 480, 720) }),
        ScheduleTemplate("later", "Set hours later", emptyList()),
    )

    /**
     * A new hospital's setup from what its admin can see. "Bookable" = an
     * active service provided by an active doctor who has weekly hours.
     */
    fun setupProgress(
        open: Boolean,
        services: List<Service>,
        doctors: List<Doctor>,
        links: List<DoctorServiceLink>,
        scheduledDoctorIds: Collection<String>,
        members: List<Member>,
        invites: List<Invite>,
    ): SetupProgress {
        val activeServices = services.filter { it.active }
        val activeDoctors = doctors.filter { it.active }
        val scheduled = scheduledDoctorIds.toSet()
        val bookable = links.any { l ->
            l.active && activeServices.any { it.id == l.serviceId } && activeDoctors.any { it.id == l.doctorId } && l.doctorId in scheduled
        }
        return SetupProgress(
            linkedMapOf(
                SetupStep.Created to true,
                SetupStep.Service to activeServices.isNotEmpty(),
                SetupStep.Doctor to activeDoctors.isNotEmpty(),
                SetupStep.Hours to activeDoctors.any { it.id in scheduled },
                SetupStep.Team to (members.count { it.active } > 1 || invites.any { it.status != InviteStatus.Revoked }),
                SetupStep.Open to open,
            ),
            bookable,
        )
    }

    /** Valid times, end after start, no overlaps within a day; null = fine. */
    fun scheduleProblem(windows: List<ScheduleWindow>): String? {
        for (x in windows) {
            if (!Weekdays.isValid(x.dayOfWeek)) return "Choose a day of the week for each window."
            if (x.startMinutes !in 0 until 24 * 60 || x.endMinutes !in 0 until 24 * 60) return "Use 24-hour times like 08:00."
            if (x.endMinutes <= x.startMinutes) return "Each window must end after it starts."
        }
        for (day in 0..6) {
            val ordered = windows.filter { it.dayOfWeek == day }.sortedBy { it.startMinutes }
            for (i in 1 until ordered.size) {
                if (ordered[i].startMinutes < ordered[i - 1].endMinutes) return "Windows on the same day can't overlap."
            }
        }
        return null
    }

    fun accountStatus(doctor: Doctor, invites: List<Invite>): AccountStatus {
        if (doctor.userId != null) return AccountStatus.Linked
        val invite = invites.firstOrNull { it.doctorId == doctor.id && it.status == InviteStatus.Pending }
        return if (invite != null) AccountStatus.Pending(invite) else AccountStatus.None
    }
}
