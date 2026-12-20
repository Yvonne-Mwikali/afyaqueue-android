package com.afyaqueue.app.navigation

import com.afyaqueue.app.ui.common.AreaViewModelScope
import com.afyaqueue.app.AfyaLog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import com.afyaqueue.app.ui.components.FloatingBar
import com.afyaqueue.app.ui.components.LocalFloatingBar
import com.afyaqueue.app.ui.theme.Mdi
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

/**
 * An area's frame: its NavHost fills the screen and the cradle bar floats
 * over it on the tab routes (content scrolls behind the bar, which screens
 * clear via [LocalFloatingBar]).
 */
@Composable
private fun AreaFrame(
    nav: NavHostController,
    start: String,
    left: List<Tab>,
    center: Tab,
    right: List<Tab>,
    style: CradleStyle,
    alsoOn: Set<String> = emptySet(),
    graph: androidx.navigation.NavGraphBuilder.() -> Unit,
) {
    val routes = (left + center + right).map { it.route }.toSet() + alsoOn
    val transitions = androidx.compose.runtime.remember(routes) { AreaTransitions(routes) }
    // TEMPORARY diagnostics: one line per destination change (spots duplicate pushes).
    androidx.compose.runtime.DisposableEffect(nav) {
        val listener = androidx.navigation.NavController.OnDestinationChangedListener { controller, destination, _ ->
            AfyaLog.d("nav", "destination=${destination.route} previous=${controller.previousBackStackEntry?.destination?.route}")
        }
        nav.addOnDestinationChangedListener(listener)
        onDispose { nav.removeOnDestinationChangedListener(listener) }
    }
    // Tabs share this area's ViewModels (one set of live queries); cleared when the area goes.
    AreaViewModelScope {
    CompositionLocalProvider(LocalFloatingBar provides FloatingBar(routes)) {
        Box(Modifier.fillMaxSize()) {
            NavHost(
                nav, start, Modifier.fillMaxSize(),
                enterTransition = transitions.enter,
                exitTransition = transitions.exit,
                popEnterTransition = transitions.popEnter,
                popExitTransition = transitions.popExit,
                builder = graph,
            )
            CradleTabBar(nav, left, center, right, style, Modifier.align(Alignment.BottomCenter), alsoOn)
        }
    }
    }
}

@Composable
fun PatientNav() {
    val nav = rememberNavController()
    OpenCenterOnRequest(nav)
    AskNotificationPermissionOnce()
    val chrome = chromeFor(nav, Routes.P_PROFILE)
    AreaFrame(
        nav, Routes.P_HOME,
        left = listOf(
            Tab(Routes.P_HOME, "Home", Mdi.HomeOutline, Mdi.Home),
            Tab(Routes.P_APPOINTMENTS, "Appointments", Mdi.CalendarMonthOutline, Mdi.CalendarMonth),
        ),
        center = Tab(Routes.P_CONTACT, "Contact", Mdi.PhoneInTalk),
        right = listOf(
            Tab(Routes.P_QUEUE, "Queue", Mdi.AccountGroupOutline, Mdi.AccountGroup),
            Tab(Routes.P_PROFILE, "Profile", Mdi.AccountOutline, Mdi.Account),
        ),
        style = CradleStyle.Patient,
        // Services is a hidden tab in the reference: the bar stays, no tab lit.
        alsoOn = setOf(PatientRoutes.SERVICES),
    ) {
        patientGraph(nav, chrome)
        notificationsRoute(nav, Area.Patient)
    }
}

/** Staff and admins: Overview, Patients, Queue, Services, Settings; admins also reach Hospital Admin. */
@Composable
fun StaffNav(membership: Membership, isAdmin: Boolean) {
    val nav = rememberNavController()
    OpenCenterOnRequest(nav)
    val chrome = chromeFor(nav, Routes.S_SETTINGS)
    AreaFrame(
        nav, Routes.S_HOME,
        left = listOf(
            Tab(Routes.S_HOME, "Overview", Mdi.ViewDashboardOutline, Mdi.ViewDashboard),
            Tab(Routes.S_PATIENTS, "Patients", Mdi.AccountMultipleOutline, Mdi.AccountMultiple),
        ),
        center = Tab(Routes.S_QUEUE, "Queue", Mdi.FormatListNumbered),
        right = listOf(
            Tab(Routes.S_SERVICES, "Services", Mdi.MedicalBag),
            Tab(Routes.S_SETTINGS, "Settings", Mdi.CogOutline, Mdi.Cog),
        ),
        style = CradleStyle.Staff,
    ) {
        staffGraph(nav, membership, isAdmin, chrome)
        if (isAdmin) adminGraph(nav, membership)
        notificationsRoute(nav, Area.Staff)
    }
}

@Composable
fun DoctorNav(membership: Membership) {
    val nav = rememberNavController()
    OpenCenterOnRequest(nav)
    val chrome = chromeFor(nav, Routes.D_PROFILE)
    AreaFrame(
        nav, Routes.D_TODAY,
        left = listOf(
            Tab(Routes.D_TODAY, "Today", Mdi.CalendarTodayOutline, Mdi.CalendarToday),
            Tab(Routes.D_SCHEDULE, "Schedule", Mdi.CalendarClockOutline, Mdi.CalendarClock),
        ),
        center = Tab(Routes.D_QUEUE, "My Queue", Mdi.FormatListNumbered),
        right = listOf(Tab(Routes.D_PROFILE, "Profile", Mdi.AccountOutline, Mdi.Account)),
        style = CradleStyle.Doctor,
    ) {
        doctorGraph(nav, membership, chrome)
        notificationsRoute(nav, Area.Doctor)
    }
}
