package com.afyaqueue.app

import android.content.Context
import com.afyaqueue.app.data.firebase.FirebaseAuthRepository
import com.afyaqueue.app.data.firebase.FirebaseSetup
import com.afyaqueue.app.data.firebase.FirestoreAdminRepository
import com.afyaqueue.app.data.firebase.FirestoreAppointmentRepository
import com.afyaqueue.app.data.firebase.FirestoreCatalogRepository
import com.afyaqueue.app.data.firebase.FirestoreHospitalRepository
import com.afyaqueue.app.data.firebase.FirestoreNotificationRepository
import com.afyaqueue.app.data.firebase.FirestoreProfileRepository
import com.afyaqueue.app.data.firebase.FirestoreScheduleRepository
import com.afyaqueue.app.data.repository.ScheduleRepository
import com.afyaqueue.app.notifications.NotificationCenter
import com.afyaqueue.app.data.firebase.FirestoreStaffQueueRepository
import com.afyaqueue.app.data.prefs.DevicePreferences
import com.afyaqueue.app.data.repository.AdminRepository
import com.afyaqueue.app.data.repository.AppointmentRepository
import com.afyaqueue.app.data.repository.AuthRepository
import com.afyaqueue.app.data.repository.CatalogRepository
import com.afyaqueue.app.data.repository.HospitalRepository
import com.afyaqueue.app.data.repository.NotificationRepository
import com.afyaqueue.app.data.repository.ProfileRepository
import com.afyaqueue.app.data.repository.StaffQueueRepository
import com.afyaqueue.app.session.AppSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Composition root (manual DI): the only place that knows the Firebase
 * implementations. ViewModels receive the interfaces.
 */
class AppContainer(private val context: Context) {
    val firebaseConfigured: Boolean = FirebaseSetup.init(context)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val prefs = DevicePreferences(context)
    val auth: AuthRepository by lazy { FirebaseAuthRepository() }
    val profiles: ProfileRepository by lazy { FirestoreProfileRepository() }
    val hospitals: HospitalRepository by lazy { FirestoreHospitalRepository() }
    val catalog: CatalogRepository by lazy { FirestoreCatalogRepository() }
    val appointments: AppointmentRepository by lazy { FirestoreAppointmentRepository() }
    val staffQueues: StaffQueueRepository by lazy { FirestoreStaffQueueRepository() }
    val notifications: NotificationRepository by lazy { FirestoreNotificationRepository() }
    val admin: AdminRepository by lazy { FirestoreAdminRepository() }
    val schedules: ScheduleRepository by lazy { FirestoreScheduleRepository() }

    /** Only built when Firebase is configured (it subscribes to auth immediately). */
    val session: AppSession by lazy { AppSession(appScope, auth, profiles, hospitals, prefs) }

    /** Inbox, unread badge, queue alerts and appointment reminders (started with the session). */
    val notificationCenter: NotificationCenter by lazy {
        NotificationCenter(context, appScope, session, notifications, appointments, catalog, prefs).also { it.start() }
    }
}
