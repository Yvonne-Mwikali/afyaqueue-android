package com.afyaqueue.app.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.domain.usecase.Area
import com.afyaqueue.app.domain.usecase.NotificationTarget
import com.afyaqueue.app.ui.admin.adminGraph
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.accountIdentity
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.doctor.doctorGraph
import com.afyaqueue.app.ui.patient.AskNotificationPermissionOnce
import com.afyaqueue.app.ui.patient.PatientRoutes
import com.afyaqueue.app.ui.patient.patientGraph
import com.afyaqueue.app.ui.shared.NotificationsScreen
import com.afyaqueue.app.ui.staff.staffGraph

/** Route names shared by area graphs (each area owns its own NavHost). */
object Routes {
    // Patient tabs (Contact is the raised centre)
    const val P_HOME = "p/home"
    const val P_APPOINTMENTS = "p/appointments"
    const val P_CONTACT = "p/contact"
    const val P_QUEUE = "p/queue"
    const val P_PROFILE = "p/profile"
    // Staff tabs (Queue is the centre)
    const val S_HOME = "s/home"
    const val S_PATIENTS = "s/patients"
    const val S_QUEUE = "s/queue"
    const val S_SERVICES = "s/services"
    const val S_SETTINGS = "s/settings"
    // Doctor tabs (My Queue is the centre)
    const val D_TODAY = "d/today"
    const val D_SCHEDULE = "d/schedule"
    const val D_QUEUE = "d/queue"
    const val D_PROFILE = "d/profile"
    // Admin (pushed over the staff workspace)
    const val A_HOME = "a/home"
    /** Notification center, in every area (the bell). */
    const val NOTIFICATIONS = "notifications"
}

/** The center for an area, plus "a tapped phone alert opens the center". */
private fun androidx.navigation.NavGraphBuilder.notificationsRoute(nav: NavHostController, area: Area) {
    composable(Routes.NOTIFICATIONS) {
        NotificationsScreen(area, onBack = { nav.popBackStack() }) { target ->
            when (target) {
                NotificationTarget.PatientQueue -> nav.toTab(Routes.P_QUEUE)
                is NotificationTarget.PatientAppointment -> nav.navigate(PatientRoutes.appointment(target.appointmentId))
                NotificationTarget.DoctorQueue -> nav.toTab(Routes.D_QUEUE)
            }
        }
    }
}

@Composable
private fun OpenCenterOnRequest(nav: NavHostController) {
    val center = container().notificationCenter
    val requested by center.openCenterRequest.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        if (requested) {
            center.openCenterRequest.value = false
            nav.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true }
        }
    }
}

@Composable
private fun chromeFor(nav: NavHostController, profileRoute: String): AreaChrome {
    val initials = accountIdentity().third
    return AreaChrome(
        initials = initials,
        onBell = { nav.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true } },
        onProfile = { nav.toTab(profileRoute) },
    )
}

@Composable
fun PatientNav() {
    val nav = rememberNavController()
    OpenCenterOnRequest(nav)
    AskNotificationPermissionOnce()
    val chrome = chromeFor(nav, Routes.P_PROFILE)
    Scaffold(
        bottomBar = {
            CradleBottomBar(
                nav,
                left = listOf(Tab(Routes.P_HOME, "Home", Icons.Rounded.Home), Tab(Routes.P_APPOINTMENTS, "Appointments", Icons.Rounded.CalendarMonth)),
                center = Tab(Routes.P_CONTACT, "Contact", Icons.Rounded.PhoneInTalk),
                right = listOf(Tab(Routes.P_QUEUE, "Queue", Icons.Rounded.Groups), Tab(Routes.P_PROFILE, "Profile", Icons.Rounded.Person)),
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        NavHost(nav, Routes.P_HOME, Modifier.padding(padding)) {
            patientGraph(nav, chrome)
            notificationsRoute(nav, Area.Patient)
        }
    }
}

/** Staff and admins: Overview, Patients, Queue, Services, Settings; admins also reach Hospital Admin. */
@Composable
fun StaffNav(membership: Membership, isAdmin: Boolean) {
    val nav = rememberNavController()
    OpenCenterOnRequest(nav)
    val chrome = chromeFor(nav, Routes.S_SETTINGS)
    Scaffold(
        bottomBar = {
            CradleBottomBar(
                nav,
                left = listOf(Tab(Routes.S_HOME, "Overview", Icons.Rounded.Dashboard), Tab(Routes.S_PATIENTS, "Patients", Icons.Rounded.SupervisorAccount)),
                center = Tab(Routes.S_QUEUE, "Queue", Icons.Rounded.FormatListNumbered),
                right = listOf(Tab(Routes.S_SERVICES, "Services", Icons.Rounded.MedicalServices), Tab(Routes.S_SETTINGS, "Settings", Icons.Rounded.Settings)),
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        NavHost(nav, Routes.S_HOME, Modifier.padding(padding)) {
            staffGraph(nav, membership, isAdmin, chrome)
            if (isAdmin) adminGraph(nav, membership)
            notificationsRoute(nav, Area.Staff)
        }
    }
}

@Composable
fun DoctorNav(membership: Membership) {
    val nav = rememberNavController()
    OpenCenterOnRequest(nav)
    val chrome = chromeFor(nav, Routes.D_PROFILE)
    Scaffold(
        bottomBar = {
            CradleBottomBar(
                nav,
                left = listOf(Tab(Routes.D_TODAY, "Today", Icons.Rounded.Today), Tab(Routes.D_SCHEDULE, "Schedule", Icons.Rounded.EditCalendar)),
                center = Tab(Routes.D_QUEUE, "My Queue", Icons.Rounded.FormatListNumbered),
                right = listOf(Tab(Routes.D_PROFILE, "Profile", Icons.Rounded.Person)),
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        NavHost(nav, Routes.D_TODAY, Modifier.padding(padding)) {
            doctorGraph(nav, membership, chrome)
            notificationsRoute(nav, Area.Doctor)
        }
    }
}
