package com.afyaqueue.app.data.firebase

import com.afyaqueue.app.domain.model.AbsenceKind
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppointmentStatus
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.DoctorAbsence
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.InviteStatus
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.ServiceCategory
import com.afyaqueue.app.domain.model.ServiceMode
import com.afyaqueue.app.domain.model.initialsFrom
import com.afyaqueue.app.domain.usecase.Availability
import com.google.firebase.firestore.DocumentSnapshot

/** Document → domain mappers. Malformed documents map to null (one bad doc never breaks a list). */
object Parsers {
    fun hospital(d: DocumentSnapshot): Hospital? {
        val name = d.str("name") ?: return null
        return Hospital(
            id = d.id, name = name,
            shortName = d.text("shortName").ifBlank { null },
            location = d.text("location").ifBlank { null },
            phone = d.text("phone").ifBlank { null },
            supportPhone = d.text("supportPhone").ifBlank { null },
            emergencyPhone = d.text("emergencyPhone").ifBlank { null },
            email = d.text("email").ifBlank { null },
            timeZone = d.str("timeZone") ?: "Africa/Nairobi",
            active = d.bool("active"),
        )
    }

    fun membership(d: DocumentSnapshot): Membership? {
        val hospitalId = d.str("hospitalId") ?: return null
        val role = MemberRole.from(d.get("role")) ?: return null
        return Membership(hospitalId, d.str("userId") ?: "", role, d.str("doctorId"))
    }

    fun member(d: DocumentSnapshot): Member? {
        val m = membership(d) ?: return null
        return Member(d.id, m.hospitalId, m.userId, m.role, m.doctorId, d.text("displayName"), d.text("email"), d.bool("active"))
    }

    fun invite(d: DocumentSnapshot): Invite? {
        val hospitalId = d.str("hospitalId") ?: return null
        val email = d.str("email") ?: return null
        val role = MemberRole.from(d.get("role")) ?: return null
        return Invite(d.id, hospitalId, email, role, d.str("doctorId"), d.text("doctorName"), InviteStatus.from(d.get("status")))
    }

    fun service(d: DocumentSnapshot): Service? {
        val name = d.str("name") ?: return null
        val duration = d.int("durationMinutes") ?: return null
        val category = ServiceCategory.from(d.get("category")) ?: return null
        val modes = (d.get("modes") as? List<*>)?.mapNotNull { ServiceMode.from(it) }.orEmpty()
        return Service(
            id = d.id, hospitalId = d.str("hospitalId") ?: "", name = name,
            shortName = d.str("shortName"), description = d.text("description"), category = category,
            icon = d.str("icon") ?: "medical-bag", tint = d.str("tint"),
            providerTitle = d.text("providerTitle"), durationMinutes = duration,
            modes = modes.ifEmpty { listOf(ServiceMode.InClinic) }, active = d.bool("active"),
            sortOrder = d.int("sortOrder") ?: 0,
        )
    }

    fun doctor(d: DocumentSnapshot, serviceIds: List<String>): Doctor? {
        val name = d.str("name") ?: return null
        return Doctor(
            id = d.id, hospitalId = d.str("hospitalId") ?: "", name = name,
            specialty = d.text("specialty"), facility = d.text("hospital"),
            initials = d.str("initials")?.ifBlank { null } ?: initialsFrom(name),
            rating = (d.get("rating") as? Number)?.toDouble() ?: 0.0,
            reviewCount = d.int("reviewCount") ?: 0, active = d.bool("active"),
            sortOrder = d.int("sortOrder") ?: 0, userId = d.str("userId"), serviceIds = serviceIds,
        )
    }

    fun window(d: DocumentSnapshot): ScheduleWindow? {
        val start = Availability.parseTime(d.get("startTime")) ?: return null
        val end = Availability.parseTime(d.get("endTime")) ?: return null
        val day = d.int("dayOfWeek") ?: return null
        if (end <= start || !d.bool("active")) return null
        return ScheduleWindow(d.id, d.str("doctorId") ?: return null, day, start, end)
    }

    fun absence(d: DocumentSnapshot): DoctorAbsence? {
        val doctorId = d.str("doctorId") ?: return null
        val startAt = d.instant("startAt") ?: return null
        val endAt = d.instant("endAt") ?: return null
        return DoctorAbsence(d.id, doctorId, startAt, endAt, AbsenceKind.from(d.get("kind")), d.text("createdBy"))
    }

    fun appointment(d: DocumentSnapshot): Appointment? {
        val status = AppointmentStatus.from(d.get("status")) ?: return null
        val at = d.instant("scheduledAt") ?: return null
        return Appointment(
            id = d.id, hospitalId = d.str("hospitalId") ?: return null,
            patientId = d.text("patientId"), patientName = d.text("patientName"),
            patientPhone = d.text("patientPhone"),
            visitId = d.str("visitId") ?: return null, serviceId = d.str("serviceId") ?: return null,
            doctorId = d.str("doctorId"), scheduledAt = at, date = d.text("date"),
            durationMinutes = d.int("durationMinutes"),
            visitType = ServiceMode.from(d.get("visitType")) ?: ServiceMode.InClinic,
            status = status, rescheduleCount = d.int("rescheduleCount") ?: 0,
        )
    }
}
