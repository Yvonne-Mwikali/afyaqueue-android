package com.afyaqueue.app.domain.model

import java.time.Instant

enum class ServiceCategory(val id: String, val label: String) {
    Primary("primary", "Primary care"),
    Specialty("specialty", "Specialty"),
    Diagnostic("diagnostic", "Diagnostic");

    companion object {
        fun from(id: Any?): ServiceCategory? = entries.firstOrNull { it.id == id }
    }
}

enum class ServiceMode(val id: String, val label: String) {
    InClinic("in-clinic", "In-clinic"),
    Online("online", "Online");

    companion object {
        fun from(id: Any?): ServiceMode? = entries.firstOrNull { it.id == id }
    }
}

/** services/{id}. */
data class Service(
    val id: String,
    val hospitalId: String,
    val name: String,
    val shortName: String?,
    val description: String,
    val category: ServiceCategory,
    /** MaterialCommunityIcons name from the shared schema; mapped to a Material icon in the UI. */
    val icon: String,
    val tint: String?,
    val providerTitle: String,
    val durationMinutes: Int,
    val modes: List<ServiceMode>,
    val active: Boolean,
    val sortOrder: Int,
)

/** doctors/{id} plus the services it provides (doctorServices, many-to-many). */
data class Doctor(
    val id: String,
    val hospitalId: String,
    val name: String,
    val specialty: String,
    val facility: String,
    val initials: String,
    val rating: Double,
    val reviewCount: Int,
    val active: Boolean,
    val sortOrder: Int,
    val userId: String?,
    val serviceIds: List<String>,
)

/** doctorServices/{doctorId}_{serviceId}. */
data class DoctorServiceLink(val doctorId: String, val serviceId: String, val active: Boolean)

/** doctorSchedules: weekly window in hospital local time. dayOfWeek 0 = Sunday. */
data class ScheduleWindow(
    val id: String,
    val doctorId: String,
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
)

enum class AbsenceKind(val id: String, val label: String) {
    Leave("leave", "Leave"),
    Unavailable("unavailable", "Unavailable"),
    Temporary("temporary", "Temporary absence");

    companion object {
        fun from(id: Any?): AbsenceKind = entries.firstOrNull { it.id == id } ?: Unavailable
    }
}

/** doctorAbsences/{auto}. */
data class DoctorAbsence(
    val id: String,
    val doctorId: String,
    val startAt: Instant,
    val endAt: Instant,
    val kind: AbsenceKind,
    val createdBy: String,
)

/** Any Available Doctor: the patient's choice not to pick a doctor (doctorId = null). */
const val ANY_DOCTOR = "any"

fun initialsFrom(name: String, fallback: String = ""): String {
    val words = name.replace(Regex("^Dr\\.?\\s+"), "").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val letters = words.take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
    return letters.ifEmpty { fallback.take(1).uppercase() }
}
