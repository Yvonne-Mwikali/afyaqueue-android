package com.afyaqueue.app.data.repository

import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.AuthUser
import com.afyaqueue.app.domain.model.Doctor
import com.afyaqueue.app.domain.model.DoctorAbsence
import com.afyaqueue.app.domain.model.DoctorServiceLink
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.domain.model.Invite
import com.afyaqueue.app.domain.model.Member
import com.afyaqueue.app.domain.model.MemberRole
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.model.PatientQueueEntry
import com.afyaqueue.app.domain.model.ScheduleWindow
import com.afyaqueue.app.domain.model.Service
import com.afyaqueue.app.domain.model.StaffQueue
import com.afyaqueue.app.domain.model.StaffQueueEntry
import com.afyaqueue.app.domain.model.UserProfile
import com.afyaqueue.app.domain.model.AbsenceKind
import com.afyaqueue.app.domain.usecase.AuditEvent
import com.afyaqueue.app.domain.usecase.CallTarget
import com.afyaqueue.app.domain.usecase.HospitalRegistration
import com.afyaqueue.app.domain.usecase.HoldReason
import com.afyaqueue.app.domain.usecase.MemberChangePlan
import com.afyaqueue.app.domain.usecase.NewAppointment
import com.afyaqueue.app.domain.usecase.QueueAction
import com.afyaqueue.app.domain.usecase.Reschedule
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * Feature boundaries. Screens and ViewModels depend on these, never on
 * Firebase. Every write keeps to the shapes firestore.rules verifies.
 */
interface AuthRepository {
    /** The signed-in user (null when signed out), now and on every change. */
    val user: Flow<AuthUser?>
    suspend fun signIn(email: String, password: String)
    suspend fun register(fullName: String, phone: String, email: String, password: String)
    suspend fun sendPasswordReset(email: String)
    /** Reloads the user and token (e.g. after verifying an email). */
    suspend fun refresh(): AuthUser?
    suspend fun sendEmailVerification()
    fun signOut()
}

interface ProfileRepository {
    fun watch(uid: String): Flow<UserProfile?>
    suspend fun update(uid: String, fullName: String, phone: String)
}

interface HospitalRepository {
    /** Hospitals open to patients. */
    suspend fun listActive(): List<Hospital>
    /** Hospitals the user works at, open to patients or not. */
    suspend fun listByIds(ids: List<String>): List<Hospital>
    fun watchHospital(hospitalId: String): Flow<Hospital?>
    fun watchMemberships(uid: String): Flow<List<Membership>>
    /** hospitalPatients link: rules let patients read/book only at joined hospitals. */
    suspend fun joinAsPatient(hospitalId: String, uid: String)
    fun watchMyInvites(email: String): Flow<List<Invite>>
    /** Accepts an invite (verified email): invite → accepted + membership (+ doctor link), one batch. */
    suspend fun claimInvite(invite: Invite, user: AuthUser)
    /**
     * Creates a NEW hospital (closed to patients) with this user as its first
     * admin, in one batch the rules check together. Repeating a registration
     * that already succeeded resolves without changes.
     */
    suspend fun registerHospital(hospitalId: String, registration: HospitalRegistration, user: AuthUser)
}

/** A doctor's weekly hours and upcoming time off (doctor workspace, admin doctor page). */
data class DoctorAvailability(val windows: List<ScheduleWindow>, val absences: List<DoctorAbsence>)

interface ScheduleRepository {
    fun watchForDoctor(hospitalId: String, doctorId: String): Flow<DoctorAvailability>
    /**
     * Whole-day time off. Then, best effort, tells each patient booked with
     * this doctor in that time ("{appointmentId}_affected_{absenceId}").
     */
    suspend fun addAbsence(hospitalId: String, doctorId: String, startAt: Instant, endAt: Instant, kind: AbsenceKind)
    suspend fun removeAbsence(absenceId: String)
}

interface CatalogRepository {
    /** Active services, by sortOrder (patients see only these). */
    suspend fun services(hospitalId: String): List<Service>
    /** Active doctors with their active service links. */
    suspend fun doctors(hospitalId: String): List<Doctor>
    suspend fun schedules(hospitalId: String, doctorId: String? = null): List<ScheduleWindow>
    suspend fun absences(hospitalId: String, doctorId: String? = null): List<DoctorAbsence>
    /** Busy doctor blocks (start millis) between two times. */
    suspend fun takenDoctorBlocks(hospitalId: String, doctorId: String, from: Instant, to: Instant, ignoreAppointmentId: String?): Set<Long>
}

interface AppointmentRepository {
    fun watchForPatient(patientId: String): Flow<List<Appointment>>
    /** Appointment + slot locks + confirmation, one batch; returns the id. */
    suspend fun book(appointment: NewAppointment): String
    /** Moves the same appointment in one transaction; never creates another. */
    suspend fun reschedule(change: Reschedule)
    suspend fun cancel(appointmentId: String)
    /** booked → checked-in + queue counter + queue entry, one transaction. */
    suspend fun checkIn(appointmentId: String, patientId: String): PatientQueueEntry
    fun watchPatientQueue(patientId: String): Flow<List<PatientQueueEntry>>
}

interface StaffQueueRepository {
    fun watchVisits(hospitalId: String, date: String, doctorId: String? = null): Flow<List<Appointment>>
    fun watchQueues(hospitalId: String, date: String): Flow<List<StaffQueue>>
    fun watchEntries(hospitalId: String, queueIds: List<String>): Flow<List<StaffQueueEntry>>
    fun watchDoctorEntries(hospitalId: String, doctorId: String, since: Instant): Flow<List<StaffQueueEntry>>
    /** Calls the first candidate still waiting; returns its id or null. */
    suspend fun callNext(queueId: String, candidates: List<String>, role: MemberRole, context: NoticeContext): String?
    suspend fun perform(entryId: String, action: QueueAction, role: MemberRole, context: NoticeContext, holdReason: HoldReason? = null)
    /** Records that this member opened the dialer for a patient (callLogs). Never touches the queue. */
    suspend fun logCallAttempt(hospitalId: String, target: CallTarget, role: MemberRole)
}

/** Names for the patient's notification wording. */
data class NoticeContext(val serviceName: String?, val hospitalName: String?)

interface NotificationRepository {
    fun watchMine(uid: String): Flow<List<AppNotification>>
    suspend fun markRead(id: String)
    suspend fun markAllRead(ids: List<String>)
}

/** Hospital admin configuration, always scoped to one hospital. */
interface AdminRepository {
    fun watchServices(hospitalId: String): Flow<List<Service>>
    suspend fun saveService(hospitalId: String, serviceId: String?, input: ServiceInput): String
    fun watchDoctors(hospitalId: String): Flow<List<Doctor>>
    fun watchLinks(hospitalId: String): Flow<List<DoctorServiceLink>>
    suspend fun saveDoctor(hospitalId: String, doctorId: String?, input: DoctorInput): String
    suspend fun setLink(hospitalId: String, doctorId: String, serviceId: String, active: Boolean)
    fun watchSchedule(hospitalId: String, doctorId: String): Flow<List<ScheduleWindow>>
    suspend fun saveSchedule(hospitalId: String, doctorId: String, windows: List<ScheduleWindow>)
    fun watchHospital(hospitalId: String): Flow<Hospital?>
    suspend fun updateHospital(hospitalId: String, input: HospitalInput)
    fun watchMembers(hospitalId: String): Flow<List<Member>>
    /**
     * Applies a Team edit planned by TeamRules.planEdit/planStatus: updates the
     * existing membership in place (never a new membership or invitation) and
     * links/unlinks/creates the doctor record the role needs, atomically.
     */
    suspend fun applyMemberChange(hospitalId: String, plan: MemberChangePlan)
    /** A new URL-safe record id from a name (ids are global). */
    fun newRecordId(name: String): String
    fun watchInvites(hospitalId: String): Flow<List<Invite>>
    suspend fun invite(hospitalId: String, email: String, role: MemberRole, doctor: Doctor?, existing: Invite?)
    suspend fun revokeInvite(inviteId: String)
    /** Doctor record + services + weekly hours (+ optional invitation), one batch; returns the id. */
    suspend fun createDoctor(hospitalId: String, input: NewDoctorInput, existingInvites: List<Invite>): String
    /** Opens a new hospital to patients (false → true only; closing is done by support). */
    suspend fun openToPatients(hospitalId: String)
    /** Ids of doctors with weekly hours, live. */
    fun watchScheduledDoctors(hospitalId: String): Flow<Set<String>>
    /** Queue events, appointment reschedules and phone-call attempts since a time, newest first. */
    fun watchAudit(hospitalId: String, since: Instant): Flow<List<AuditEvent>>
}

data class NewDoctorInput(
    val name: String,
    val specialty: String,
    val facility: String,
    val active: Boolean,
    val serviceIds: List<String>,
    val windows: List<ScheduleWindow>,
    /** Optional: also invite this email to become the doctor's login. */
    val inviteEmail: String,
)

data class ServiceInput(
    val name: String,
    val description: String,
    val category: String,
    val icon: String,
    val providerTitle: String,
    val durationMinutes: Int,
    val modes: List<String>,
    val active: Boolean,
    val sortOrder: Int,
)

data class DoctorInput(val name: String, val specialty: String, val facility: String, val active: Boolean)

data class HospitalInput(
    val name: String,
    val shortName: String,
    val location: String,
    val timeZone: String,
    val phone: String,
    val supportPhone: String,
    val emergencyPhone: String,
    val email: String,
)
