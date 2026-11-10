package com.afyaqueue.app.ui.patient

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.afyaqueue.app.domain.model.ANY_DOCTOR
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.shared.RegisterHospitalScreen

/** Patient detail routes (tabs live in Routes). */
object PatientRoutes {
    /** Services: opened from Home (not a tab, as in the reference app). */
    const val SERVICES = "p/services"
    const val SERVICE = "p/service/{serviceId}"
    const val BOOK = "p/book/{serviceId}/{doctorId}"
    const val RESCHEDULE = "p/reschedule/{appointmentId}"
    const val CONFIRMED = "p/confirmed/{appointmentId}/{rescheduled}"
    const val APPOINTMENT = "p/appointment/{appointmentId}"
    const val CHECK_IN = "p/checkin/{appointmentId}"
    const val HOSPITALS = "p/hospitals"
    const val REGISTER_HOSPITAL = "p/register-hospital"

    fun service(id: String) = "p/service/$id"
    fun book(serviceId: String, doctorId: String?) = "p/book/$serviceId/${doctorId ?: ANY_DOCTOR}"
    fun reschedule(id: String) = "p/reschedule/$id"
    fun confirmed(id: String, rescheduled: Boolean) = "p/confirmed/$id/$rescheduled"
    fun appointment(id: String) = "p/appointment/$id"
    fun checkIn(id: String) = "p/checkin/$id"
}

fun NavGraphBuilder.patientGraph(nav: NavHostController, chrome: AreaChrome) {
    val back: () -> Unit = { nav.popBackStack() }
    composable(Routes.P_HOME) { PatientHomeScreen(nav, chrome) }
    composable(Routes.P_APPOINTMENTS) { AppointmentsScreen(nav, chrome) }
    composable(Routes.P_CONTACT) { ContactScreen(nav, chrome) }
    composable(Routes.P_QUEUE) { LiveQueueScreen(nav, chrome) }
    composable(Routes.P_PROFILE) { PatientProfileScreen(nav, chrome) }

    composable(PatientRoutes.SERVICES) { ServicesScreen(nav) }
    composable(PatientRoutes.SERVICE, listOf(navArgument("serviceId") { type = NavType.StringType })) {
        ServiceDetailScreen(nav, it.arguments?.getString("serviceId").orEmpty())
    }
    composable(PatientRoutes.BOOK) {
        BookScreen(
            nav, serviceId = it.arguments?.getString("serviceId"),
            doctorId = it.arguments?.getString("doctorId"), rescheduleId = null,
        )
    }
    composable(PatientRoutes.RESCHEDULE) {
        BookScreen(nav, serviceId = null, doctorId = null, rescheduleId = it.arguments?.getString("appointmentId"))
    }
    composable(PatientRoutes.CONFIRMED) {
        BookingConfirmedScreen(
            nav, it.arguments?.getString("appointmentId").orEmpty(),
            rescheduled = it.arguments?.getString("rescheduled") == "true",
        )
    }
    composable(PatientRoutes.APPOINTMENT) { AppointmentDetailScreen(nav, it.arguments?.getString("appointmentId").orEmpty()) }
    composable(PatientRoutes.CHECK_IN) { CheckInScreen(nav, it.arguments?.getString("appointmentId").orEmpty()) }
    composable(PatientRoutes.HOSPITALS) { HospitalPickerScreen(back, onRegister = { nav.navigate(PatientRoutes.REGISTER_HOSPITAL) }) }
    // On success the app switches to the new Admin workspace (this area goes away).
    composable(PatientRoutes.REGISTER_HOSPITAL) { RegisterHospitalScreen(onCancel = back) }
}
