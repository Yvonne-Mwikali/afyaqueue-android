package com.afyaqueue.app.ui.staff

import com.afyaqueue.app.ui.common.areaViewModel
import androidx.compose.runtime.remember
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.afyaqueue.app.domain.model.Membership
import com.afyaqueue.app.navigation.Routes
import com.afyaqueue.app.navigation.toTab
import com.afyaqueue.app.ui.common.AreaChrome
import kotlinx.coroutines.flow.MutableStateFlow

/** "View all" / "Open Queue": which service queue the Queue tab should open on (one-shot hint). */
private val requestedQueue = MutableStateFlow<String?>(null)

private fun consumeRequestedQueue(): String? = requestedQueue.value.also { requestedQueue.value = null }

object StaffRoutes {
    const val VISIT = "s/visit/{appointmentId}"
    const val SERVICE = "s/service/{serviceId}"
    fun visit(id: String) = "s/visit/$id"
    fun service(id: String) = "s/service/$id"
}

/** Staff/admin workspace: Overview, Patients, Queue, Services, Settings (admins also reach Hospital Admin). */
fun NavGraphBuilder.staffGraph(nav: NavHostController, membership: Membership, isAdmin: Boolean, chrome: AreaChrome) {
    val key = "staff:${membership.key}"
    val openQueue: (String?) -> Unit = { queueId ->
        requestedQueue.value = queueId
        // Same as tapping the Queue tab, so the bottom bar stays.
        nav.toTab(Routes.S_QUEUE)
    }
    val openAdmin: () -> Unit = { nav.navigate(Routes.A_HOME) }
    composable(Routes.S_HOME) {
        val vm = areaViewModel(key) { QueueBoardViewModel(it, membership, doctorMode = false) }
        StaffOverviewScreen(vm, chrome, openQueue, openAdmin)
    }
    composable(Routes.S_PATIENTS) {
        val vm = areaViewModel(key) { QueueBoardViewModel(it, membership, doctorMode = false) }
        StaffPatientsScreen(vm, chrome) { nav.navigate(StaffRoutes.visit(it)) }
    }
    composable(StaffRoutes.VISIT) { entry ->
        val vm = areaViewModel(key) { QueueBoardViewModel(it, membership, doctorMode = false) }
        StaffVisitScreen(vm, entry.arguments?.getString("appointmentId").orEmpty(), { nav.popBackStack() }, openQueue)
    }
    composable(Routes.S_QUEUE) {
        val vm = areaViewModel(key) { QueueBoardViewModel(it, membership, doctorMode = false) }
        // One-shot hand-off from Overview / Services / a visit: read once, then cleared.
        val initial = remember { consumeRequestedQueue() }
        StaffQueueScreen(vm, chrome, initial)
    }
    composable(Routes.S_SERVICES) {
        val vm = areaViewModel(key) { QueueBoardViewModel(it, membership, doctorMode = false) }
        StaffServicesScreen(vm, chrome) { nav.navigate(StaffRoutes.service(it)) }
    }
    composable(StaffRoutes.SERVICE) { entry ->
        val vm = areaViewModel(key) { QueueBoardViewModel(it, membership, doctorMode = false) }
        StaffServiceDetailScreen(vm, entry.arguments?.getString("serviceId").orEmpty(), { nav.popBackStack() }, openQueue)
    }
    composable(Routes.S_SETTINGS) {
        StaffSettingsScreen(membership, isAdmin, chrome, openAdmin)
    }
}
