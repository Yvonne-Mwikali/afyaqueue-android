package com.afyaqueue.app.domain.model

/** hospitals/{id}. Every operational record carries its id (hospital isolation). */
data class Hospital(
    val id: String,
    val name: String,
    val shortName: String? = null,
    val location: String? = null,
    val phone: String? = null,
    val supportPhone: String? = null,
    val emergencyPhone: String? = null,
    val email: String? = null,
    val timeZone: String = "Africa/Nairobi",
    /** Open to patients: listed, joinable, bookable. */
    val active: Boolean = true,
)

/** Hospital roles. Patients are never members (see hospitalPatients). */
enum class MemberRole(val id: String, val label: String) {
    Staff("staff", "Staff"),
    Doctor("doctor", "Doctor"),
    Admin("admin", "Admin");

    companion object {
        fun from(id: Any?): MemberRole? = entries.firstOrNull { it.id == id }
    }
}

/** hospitalMembers/{hospitalId}_{uid}: what an account may do at one hospital. */
data class Membership(
    val hospitalId: String,
    val userId: String,
    val role: MemberRole,
    /** Doctors: the doctors/{id} record this account operates. */
    val doctorId: String?,
) {
    /** Saved-workspace key, the same format as the reference app: "{role}:{hospitalId}". */
    val key: String get() = "${role.id}:$hospitalId"
}

/** hospitalMembers as admins see them (Team). */
data class Member(
    val id: String,
    val hospitalId: String,
    val userId: String,
    val role: MemberRole,
    val doctorId: String?,
    val displayName: String,
    val email: String,
    val active: Boolean,
)

enum class InviteStatus(val id: String) {
    Pending("pending"), Accepted("accepted"), Revoked("revoked");

    companion object {
        fun from(id: Any?): InviteStatus = entries.firstOrNull { it.id == id } ?: Pending
    }
}

/** hospitalInvites/{hospitalId}_{email}. */
data class Invite(
    val id: String,
    val hospitalId: String,
    val email: String,
    val role: MemberRole,
    val doctorId: String?,
    val doctorName: String,
    val status: InviteStatus,
)

fun normalizeEmail(email: String): String = email.trim().lowercase()
fun inviteId(hospitalId: String, email: String): String = "${hospitalId}_${normalizeEmail(email)}"

/** users/{uid}: the person (role is no longer used for access). */
data class UserProfile(
    val id: String,
    val fullName: String,
    val phone: String,
    val email: String,
)

data class AuthUser(
    val id: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean,
)
