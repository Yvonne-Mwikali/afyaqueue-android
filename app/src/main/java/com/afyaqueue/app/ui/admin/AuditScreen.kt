package com.afyaqueue.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.usecase.AuditEvent
import com.afyaqueue.app.domain.usecase.Dates
import com.afyaqueue.app.domain.usecase.QueueAction
import com.afyaqueue.app.ui.components.AfyaCard
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AfyaSheet
import com.afyaqueue.app.ui.components.ChoiceChips
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.components.SegmentedTabs
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.Instant

private const val ALL = "all"
private val STATUS = mapOf(
    "waiting" to "Waiting", "called" to "Called", "held" to "Held", "in-service" to "In service",
    "completed" to "Completed", "no-show" to "No show",
)

private sealed interface AuditLoad {
    data object Loading : AuditLoad
    data object Failed : AuditLoad
    data class Ready(val events: List<AuditEvent>) : AuditLoad
}

/**
 * Who did what in the queues, phone calls to patients (dialer opened, not
 * "connected") and patients' reschedules: patient display name and number only.
 */
@Composable
fun AuditScreen(vm: AdminViewModel, onBack: () -> Unit) {
    var week by rememberSaveable { mutableStateOf(false) }
    var action by rememberSaveable { mutableStateOf(ALL) }
    var actor by rememberSaveable { mutableStateOf(ALL) }
    var service by rememberSaveable { mutableStateOf(ALL) }
    var filtering by remember { mutableStateOf(false) }
    val members by vm.members.collectAsStateWithLifecycle()
    val services by vm.services.collectAsStateWithLifecycle()
    val since: Instant = remember(week) { Dates.today().minusDays(if (week) 6 else 0).atStartOfDay(Dates.zone).toInstant() }
    val load by remember(since) {
        vm.audit(since).map<List<AuditEvent>, AuditLoad> { AuditLoad.Ready(it) }.catch { emit(AuditLoad.Failed) }
    }.collectAsState(AuditLoad.Loading)
    val events = (load as? AuditLoad.Ready)?.events.orEmpty()

    fun actorName(uid: String) = members.value.orEmpty().firstOrNull { it.userId == uid }?.displayName?.ifBlank { null }
        ?: events.firstOrNull { it.by == uid && it.byRole == "patient" }?.patientName?.ifBlank { null } ?: "Team member"
    fun serviceName(id: String) = services.value.orEmpty().firstOrNull { it.id == id }?.name ?: id
    fun stamp(at: Instant?) = at?.let { "${Dates.shortDate(it)} ${Dates.time(it)}" }.orEmpty()
    val activeFilters = listOf(action, actor, service).count { it != ALL }
    val rows = events.filter { (action == ALL || it.action == action) && (actor == ALL || it.by == actor) && (service == ALL || it.serviceId == service) }
    val clear = { action = ALL; actor = ALL; service = ALL }

    AfyaScreen(header = { ScreenHeader("Audit", onBack) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SegmentedTabs(listOf(false to "Today", true to "7 days"), week, { week = it }, Modifier.weight(1f))
            SecondaryButton(if (activeFilters > 0) "Filters ($activeFilters)" else "Filters", { filtering = true }, Modifier.weight(0.6f))
        }
        when (load) {
            AuditLoad.Loading -> LoadingState("Loading history")
            AuditLoad.Failed -> EmptyState(Icons.Rounded.ErrorOutline, "Couldn't load history", "Check your connection and try again.")
            is AuditLoad.Ready -> if (rows.isEmpty()) {
                EmptyState(
                    Icons.Rounded.History,
                    when { activeFilters > 0 -> "Nothing matches these filters"; week -> "No queue activity this week"; else -> "No queue activity today" },
                    if (activeFilters > 0) "Try clearing a filter." else "Calls, holds, starts, completions, no-shows, phone calls to patients and patient reschedules appear here.",
                    if (activeFilters > 0) "Clear filters" else null,
                ) { clear() }
            } else rows.forEach { e ->
                val time = e.at?.let { if (week) stamp(it) else Dates.time(it) }.orEmpty()
                when (e.action) {
                    AuditEvent.RESCHEDULED -> AuditRow(
                        Icons.Rounded.EventRepeat, "Rescheduled", "${e.patientName.ifBlank { "Patient" }} · ${serviceName(e.serviceId)}",
                        "${stamp(e.fromAt)} → ${stamp(e.toAt)} · by the patient · $time",
                    )
                    // The dialer opened; whether the call connected isn't known.
                    AuditEvent.PHONE_CALL -> AuditRow(
                        Icons.Rounded.Phone, "Phone call",
                        "${if (e.queueNumber > 0) "#${e.queueNumber} · " else ""}${e.patientName.ifBlank { "Patient" }}",
                        "Dialer opened · ${actorName(e.by)} · $time",
                    )
                    else -> AuditRow(
                        null, QueueAction.entries.firstOrNull { it.id == e.action }?.label ?: e.action,
                        "#${e.queueNumber} · ${e.patientName.ifBlank { "Patient" }} · ${serviceName(e.serviceId)}",
                        "${STATUS[e.from] ?: e.from} → ${STATUS[e.to] ?: e.to} · ${actorName(e.by)} · $time",
                    )
                }
            }
        }
    }
    if (filtering) {
        AfyaSheet("Filters", { filtering = false }) {
            Text("Action", style = MaterialTheme.typography.labelLarge, color = Afya.colors.muted)
            ChoiceChips(
                listOf(ALL to "All") + QueueAction.entries.map { it.id to it.label } + listOf(AuditEvent.PHONE_CALL to "Phone call", AuditEvent.RESCHEDULED to "Rescheduled"),
                action, { action = it },
            )
            Text("Person", style = MaterialTheme.typography.labelLarge, color = Afya.colors.muted)
            ChoiceChips(listOf(ALL to "Everyone") + events.map { it.by }.distinct().map { it to actorName(it) }, actor, { actor = it })
            Text("Service", style = MaterialTheme.typography.labelLarge, color = Afya.colors.muted)
            ChoiceChips(listOf(ALL to "All") + events.mapNotNull { it.serviceId.ifBlank { null } }.distinct().map { it to serviceName(it) }, service, { service = it })
            PrimaryButton("Show results", { filtering = false })
            if (activeFilters > 0) GhostButton("Clear filters", clear)
        }
    }
}

@Composable
private fun AuditRow(icon: ImageVector?, title: String, subtitle: String, detail: String) {
    AfyaCard(padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (icon != null) Icon(icon, null, tint = Afya.colors.brandVivid)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
            }
        }
    }
}
