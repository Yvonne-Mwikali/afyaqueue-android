package com.afyaqueue.app.ui.admin

import com.afyaqueue.app.ui.common.areaViewModel
import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.navigation.Routes

/** Admin routes, pushed over the staff workspace (admins only). */
internal object AdminRoutes {
    const val SERVICES = "a/services"
    const val SERVICE = "a/service/{id}"
    const val DOCTORS = "a/doctors"
    const val DOCTOR_NEW = "a/doctors/new"
    const val DOCTOR = "a/doctor/{id}"
    const val SCHEDULE = "a/schedule/{id}"
    const val HOSPITAL = "a/hospital"
    const val TEAM = "a/team"
    const val AUDIT = "a/audit"
    const val NEW = "new"
    fun service(id: String) = "a/service/$id"
    fun doctor(id: String) = "a/doctor/$id"
    fun schedule(id: String) = "a/schedule/$id"
}

/** One admin ViewModel per hospital, shared by every admin screen. */
@Composable
internal fun adminViewModel(hospitalId: String): AdminViewModel =
    areaViewModel(key = "admin:$hospitalId") { AdminViewModel(it.admin, it.schedules, it.staffQueues, hospitalId) }

fun NavGraphBuilder.adminGraph(nav: NavHostController, membership: Membership) {
    val hospitalId = membership.hospitalId
    val back: () -> Unit = { nav.popBackStack() }
    composable(Routes.A_HOME) {
        AdminHomeScreen(adminViewModel(hospitalId), onBack = back, open = { nav.navigate(it) })
    }
    composable(AdminRoutes.SERVICES) {
        AdminServicesScreen(adminViewModel(hospitalId), onBack = back, open = { nav.navigate(AdminRoutes.service(it)) })
    }
    composable(AdminRoutes.SERVICE) { entry ->
        ServiceFormScreen(adminViewModel(hospitalId), entry.arguments?.getString("id") ?: AdminRoutes.NEW, onBack = back)
    }
    composable(AdminRoutes.DOCTORS) {
        AdminDoctorsScreen(adminViewModel(hospitalId), onBack = back, open = { nav.navigate(AdminRoutes.doctor(it)) }, add = { nav.navigate(AdminRoutes.DOCTOR_NEW) })
    }
    composable(AdminRoutes.DOCTOR_NEW) {
        NewDoctorScreen(adminViewModel(hospitalId), onBack = back) { id ->
            nav.navigate(AdminRoutes.doctor(id)) { popUpTo(AdminRoutes.DOCTORS) }
        }
    }
    composable(AdminRoutes.DOCTOR) { entry ->
        DoctorDetailScreen(
            adminViewModel(hospitalId), entry.arguments?.getString("id").orEmpty(), onBack = back,
            editSchedule = { nav.navigate(AdminRoutes.schedule(it)) },
        )
    }
    composable(AdminRoutes.SCHEDULE) { entry ->
        ScheduleEditorScreen(adminViewModel(hospitalId), entry.arguments?.getString("id").orEmpty(), onBack = back)
    }
    composable(AdminRoutes.HOSPITAL) { HospitalSettingsScreen(adminViewModel(hospitalId), onBack = back) }
    composable(AdminRoutes.TEAM) { TeamScreen(adminViewModel(hospitalId), onBack = back) }
    composable(AdminRoutes.AUDIT) { AuditScreen(adminViewModel(hospitalId), onBack = back) }
}
