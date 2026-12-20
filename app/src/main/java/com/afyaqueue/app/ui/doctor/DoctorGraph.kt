package com.afyaqueue.app.ui.doctor

import com.afyaqueue.app.ui.common.areaViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.navigation.toTab
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.staff.QueueBoardViewModel

/** Doctor workspace: Today, Schedule, My Queue, Profile (own doctor record only). */
fun NavGraphBuilder.doctorGraph(nav: NavHostController, membership: Membership, chrome: AreaChrome) {
    val key = "doctor:${membership.key}"
    composable(Routes.D_TODAY) {
        val vm = areaViewModel(key) { QueueBoardViewModel(it, membership, doctorMode = true) }
        DoctorTodayScreen(vm, chrome) { nav.toTab(Routes.D_QUEUE) }
    }
    composable(Routes.D_QUEUE) {
        val vm = areaViewModel(key) { QueueBoardViewModel(it, membership, doctorMode = true) }
        DoctorQueueScreen(vm, chrome)
    }
    composable(Routes.D_SCHEDULE) {
        val vm = areaViewModel("$key:schedule") { DoctorScheduleViewModel(it, membership) }
        DoctorScheduleScreen(vm, chrome)
    }
    composable(Routes.D_PROFILE) {
        val vm = areaViewModel("$key:schedule") { DoctorScheduleViewModel(it, membership) }
        DoctorProfileScreen(vm, membership, chrome)
    }
}
