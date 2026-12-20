package com.afyaqueue.app.notifications

import android.content.Context
import com.afyaqueue.app.data.prefs.DevicePreferences
import com.afyaqueue.app.data.repository.AppointmentRepository
import com.afyaqueue.app.data.repository.CatalogRepository
import com.afyaqueue.app.data.repository.NotificationRepository
import com.afyaqueue.app.domain.model.AppNotification
import com.afyaqueue.app.domain.model.Appointment
import com.afyaqueue.app.domain.usecase.InboxScope
import com.afyaqueue.app.domain.usecase.NotificationRules
import com.afyaqueue.app.domain.usecase.Reminders
import com.afyaqueue.app.domain.usecase.Workspace
import com.afyaqueue.app.session.AppSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

/** The signed-in user's inbox, shared by every bell, the center and phone alerts. */
data class InboxState(
    /** Whose inbox this is: a new sign-in never shows the previous one. */
    val userId: String? = null,
    val loading: Boolean = true,
    val failed: Boolean = false,
    val items: List<AppNotification> = emptyList(),
) {
    val unreadCount: Int get() = items.count { !it.read }
}

/**
 * One live subscription to the inbox (unread badge, notification center),
 * plus the device side: queue alerts while the app runs and appointment
 * reminders 24 h / 1 h before each booked appointment, re-synced whenever
 * appointments change and cleared on sign-out or when turned off
 * (reference: notifications-context.tsx, notification-bridge.tsx).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NotificationCenter(
    private val context: Context,
    private val scope: CoroutineScope,
    private val session: AppSession,
    private val repo: NotificationRepository,
    private val appointments: AppointmentRepository,
    private val catalog: CatalogRepository,
    private val prefs: DevicePreferences,
) {
    /** Everything addressed to the signed-in user (one subscription for all workspaces). */
    private val _all = MutableStateFlow(InboxState())

    /** The open workspace; null while choosing one (or signed out). */
    private val inboxScope: StateFlow<InboxScope?> = session.state
        .map { s -> s.area?.let { InboxScope(it, s.activeHospitalId) } }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * The inbox of the open workspace: what every bell, badge and the center
     * show. Recomputed the moment the workspace changes, so a switch to
     * Admin drops patient alerts immediately (no new query needed).
     */
    val inbox: StateFlow<InboxState> = combine(_all, inboxScope) { all, sc ->
        all.copy(items = NotificationRules.scoped(all.items, sc))
    }.stateIn(scope, SharingStarted.Eagerly, InboxState())
    private val retries = MutableStateFlow(0)
    private val syncLock = Mutex()
    /** Service names per hospital, for reminder wording. */
    private val serviceNames = mutableMapOf<String, Map<String, String>>()

    /** Set by a tapped phone alert: the open area shows the center. */
    val openCenterRequest = MutableStateFlow(false)

    fun start() {
        PhoneAlerts.createChannels(context)
        val uid = session.state.map { it.user?.id }.distinctUntilChanged()

        scope.launch {
            combine(uid, retries) { id, _ -> id }.flatMapLatest { id ->
                _all.value = InboxState(userId = id, loading = id != null)
                if (id == null) emptyFlow()
                else repo.watchMine(id).map { InboxState(id, loading = false, items = it) }
                    .catch { emit(InboxState(id, loading = false, failed = true)) }
            }.collect { _all.value = it }
        }

        // Queue alerts: only notifications that arrive while the app runs, once each.
        // Phone alerts follow the whole account (a patient's turn matters even
        // while they're in their staff workspace); only the in-app inbox is scoped.
        var seen: MutableSet<String>? = null
        var seenFor: String? = null
        scope.launch {
            combine(_all, prefs.alerts) { box, alerts -> box to alerts }.collect { (box, alerts) ->
                if (box.loading || box.failed || box.userId == null) return@collect
                if (seen == null || seenFor != box.userId) {
                    // First load: everything already in the inbox is old news.
                    seen = box.items.map { it.id }.toMutableSet(); seenFor = box.userId
                    return@collect
                }
                for (item in box.items) {
                    if (!seen!!.add(item.id)) continue
                    if (alerts.queueAlerts && NotificationRules.alertable(item, session.state.value.memberships)) {
                        PhoneAlerts.show(context, PhoneAlerts.CHANNEL_QUEUE, item.id, item.title, item.body)
                    }
                }
            }
        }

        // Reminders: re-planned whenever appointments, names or the choice change.
        var reminderJob: Job? = null
        scope.launch {
            combine(uid, prefs.alerts.map { it.appointmentReminders }.distinctUntilChanged()) { id, on -> id to on }
                .distinctUntilChanged().collect { (id, on) ->
                    reminderJob?.cancel()
                    if (id == null || !on) {
                        // Signed out or turned off: this phone shouldn't remind anyone.
                        sync(emptyList())
                        return@collect
                    }
                    reminderJob = scope.launch {
                        appointments.watchForPatient(id).catch { }.collect { list -> sync(plan(list)) }
                    }
                }
        }
    }

    private suspend fun plan(list: List<Appointment>): List<com.afyaqueue.app.domain.usecase.PlannedReminder> {
        val state = session.state.value
        for (hospitalId in list.map { it.hospitalId }.distinct()) {
            if (hospitalId !in serviceNames) {
                runCatching { catalog.services(hospitalId) }.onSuccess { s -> serviceNames[hospitalId] = s.associate { it.id to it.name } }
            }
        }
        return Reminders.plan(
            list,
            serviceName = { serviceNames[it.hospitalId]?.get(it.serviceId) },
            hospitalName = { state.hospitalName(it.hospitalId).ifBlank { null } },
            now = Instant.now(),
        )
    }

    /** Makes the phone's scheduled reminders match `wanted` (serialized). */
    private suspend fun sync(wanted: List<com.afyaqueue.app.domain.usecase.PlannedReminder>) = syncLock.withLock {
        val scheduled = prefs.scheduledReminders()
        val (cancel, add) = Reminders.changes(scheduled.keys, wanted)
        cancel.forEach { PhoneAlerts.cancel(context, it) }
        add.forEach { PhoneAlerts.schedule(context, it) }
        prefs.setScheduledReminders((scheduled - cancel.toSet()) + add.associate { it.id to PhoneAlerts.encode(it) })
    }

    fun retry() { retries.value++ }

    suspend fun markRead(id: String) = repo.markRead(id)

    suspend fun markAllRead() {
        // Only what this workspace shows: other workspaces keep their unread items.
        val unread = inbox.value.items.filter { !it.read }.map { it.id }
        if (unread.isNotEmpty()) repo.markAllRead(unread)
    }

    /** True when the app should ask for notification permission (patients with alerts on). */
    fun wantsPermission(): Boolean = session.state.value.workspace == Workspace.Patient
}
