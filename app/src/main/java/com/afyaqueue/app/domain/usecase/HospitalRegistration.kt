package com.afyaqueue.app.domain.usecase

import java.time.ZoneId
import java.util.Locale
import kotlin.random.Random

/** hospitals.facilityType (registration). */
enum class FacilityType(val id: String, val label: String) {
    Hospital("hospital", "Hospital"),
    Clinic("clinic", "Clinic"),
    MedicalCentre("medical-centre", "Medical centre"),
    Dental("dental", "Dental clinic"),
    Diagnostic("diagnostic", "Diagnostic centre"),
    Other("other", "Other"),
}

/** A new hospital or clinic; its creator becomes the first admin (reference: hospital-registration.ts). */
data class HospitalRegistration(
    val name: String = "",
    val shortName: String = "",
    val facilityType: FacilityType = FacilityType.Hospital,
    val location: String = "",
    /** Main line: patients' "Call hospital". */
    val phone: String = "",
    val email: String = "",
    /** IANA zone; doctor hours are in this time. */
    val timeZone: String = HospitalRules.deviceTimeZone(),
)

/** Public contact details an admin maintains; empty = not provided (hidden, never invented). */
data class HospitalContact(val phone: String = "", val supportPhone: String = "", val emergencyPhone: String = "", val email: String = "")

object HospitalRules {
    // Same patterns as firestore.rules (isPhoneOrEmpty, isValidContact, isValidTimeZone, isHospitalId).
    private val PHONE = Regex("^[+0-9 ()-]{0,20}$")
    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val TIME_ZONE = Regex("^[A-Za-z_]+(/[A-Za-z0-9_+-]+)+$")
    val HOSPITAL_ID = Regex("^[a-z0-9][a-z0-9-]{2,62}$")

    val COMMON_TIME_ZONES = listOf(
        "Africa/Nairobi", "Africa/Kampala", "Africa/Dar_es_Salaam", "Africa/Kigali", "Africa/Addis_Ababa",
        "Africa/Lagos", "Africa/Accra", "Africa/Johannesburg", "Africa/Cairo", "Europe/London",
    )

    fun deviceTimeZone(): String = runCatching { ZoneId.systemDefault().id }.getOrNull()
        ?.takeIf { TIME_ZONE.matches(it) } ?: "Africa/Nairobi"

    fun isValidTimeZone(zone: String) = TIME_ZONE.matches(zone.trim())

    fun clean(r: HospitalRegistration) = r.copy(
        name = r.name.trim().replace(Regex("\\s+"), " "),
        shortName = r.shortName.trim(), location = r.location.trim(), phone = r.phone.trim(),
        email = r.email.trim().lowercase(Locale.ROOT), timeZone = r.timeZone.trim(),
    )

    fun cleanContact(c: HospitalContact) = HospitalContact(
        c.phone.trim(), c.supportPhone.trim(), c.emergencyPhone.trim(), c.email.trim().lowercase(Locale.ROOT),
    )

    private fun phoneProblem(value: String): String? {
        if (value.isEmpty()) return null
        if (!PHONE.matches(value)) return "Use digits, spaces, +, - or brackets (up to 20)."
        return if (value.count { it.isDigit() } < 7) "That number looks too short." else null
    }

    /** Field → message; empty = valid. Keys: phone, supportPhone, emergencyPhone, email. */
    fun contactProblems(c: HospitalContact): Map<String, String> = buildMap {
        phoneProblem(c.phone)?.let { put("phone", it) }
        phoneProblem(c.supportPhone)?.let { put("supportPhone", it) }
        phoneProblem(c.emergencyPhone)?.let { put("emergencyPhone", it) }
        if (c.email.isNotEmpty() && !EMAIL.matches(c.email)) put("email", "Enter an email such as reception@hospital.org.")
    }

    /** Field → message for what must be fixed before review; empty = valid. */
    fun registrationProblems(input: HospitalRegistration): Map<String, String> {
        val v = clean(input)
        val problems = mutableMapOf<String, String>()
        if (v.name.length < 3) problems["name"] = "Enter the hospital or clinic name."
        else if (v.name.length > 80) problems["name"] = "Keep the name under 80 characters."
        if (v.shortName.length > 30) problems["shortName"] = "Keep the short name under 30 characters."
        if (v.location.length < 3) problems["location"] = "Enter where patients find you."
        else if (v.location.length > 120) problems["location"] = "Keep the location under 120 characters."
        if (v.phone.isEmpty()) problems["phone"] = "Patients use this number to call you."
        if (!TIME_ZONE.matches(v.timeZone)) problems["timeZone"] = "Use a time zone such as Africa/Nairobi."
        val contact = contactProblems(HospitalContact(phone = v.phone, email = v.email))
        contact["phone"]?.let { problems["phone"] = it }
        contact["email"]?.let { problems["email"] = it }
        return problems
    }

    /**
     * A new, permanent hospital id: slug of the name + 4 random characters
     * ("riverside-clinic-k3x9"). Generated once per form so a retried
     * submission can't create two; rules refuse to overwrite an existing id.
     */
    fun newHospitalId(name: String, random: Random = Random.Default): String {
        val slug = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFKD)
            .lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).trimEnd('-')
        val alphabet = "abcdefghijkmnpqrstuvwxyz23456789"
        val suffix = (1..4).map { alphabet[random.nextInt(31)] }.joinToString("")
        return "${if (slug.length >= 2) slug else "hospital"}-$suffix"
    }
}
