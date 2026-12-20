package com.afyaqueue.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.afyaqueue.app.domain.model.Hospital
import com.afyaqueue.app.domain.usecase.CallRules
import com.afyaqueue.app.ui.common.AreaChrome
import com.afyaqueue.app.ui.common.Intents
import com.afyaqueue.app.ui.common.Load
import com.afyaqueue.app.ui.common.container
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.AppTopBar
import com.afyaqueue.app.ui.components.EmptyState
import com.afyaqueue.app.ui.components.GroupedList
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.RowDivider
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.components.pressableIf
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Contact the patient's current hospital (follows hospital switching), live:
 * admin edits appear immediately. Only real details: a missing field is
 * hidden, and "Call hospital" is disabled without a main phone number.
 */
@Composable
fun ContactScreen(nav: NavHostController, chrome: AreaChrome) {
    val c = container()
    val state by c.session.state.collectAsStateWithLifecycle()
    val hospitalId = state.patientHospital?.id
    var attempt by remember { mutableIntStateOf(0) }
    val details by remember(hospitalId, attempt) {
        if (hospitalId == null) kotlinx.coroutines.flow.flowOf<Load<Hospital?>>(Load.Ready(null))
        else c.hospitals.watchHospital(hospitalId).map<Hospital?, Load<Hospital?>> { Load.Ready(it) }
            .catch { emit(Load.Failed("Couldn't load contact details")) }
    }.collectAsState(Load.Loading)

    AfyaScreen {
        AppTopBar("Contact", chrome.initials, chrome.onBell, chrome.onProfile, large = true)
        when (val d = details) {
            Load.Loading -> LoadingState("Loading contact details")
            is Load.Failed -> EmptyState(Mdi.WifiOff, "Couldn't load contact details", "Check your connection and try again.", "Try again") { attempt++ }
            is Load.Ready -> {
                val h = d.value
                if (h == null) EmptyState(Mdi.HospitalBuilding, "No hospital chosen", "Choose a hospital to see how to reach it.")
                else ContactDetails(h, nav)
            }
        }
    }
}

@Composable
private fun ContactDetails(h: Hospital, nav: NavHostController) {
    val context = LocalContext.current
    val c = Afya.colors
    var problem by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun call(phone: String) {
        when {
            CallRules.dialNumber(phone) == null -> problem = "Couldn't start the call" to "Please dial $phone yourself."
            !Intents.dial(context, phone) -> problem = "Couldn't open" to "This phone can't place calls. The number is $phone."
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg + Spacing.xs)) {
        HospitalContextButton(nav)

        HeroCard {
            Text("Contact ${h.name}", style = AfyaType.cardTitle, color = c.foreground)
            Text(
                h.phone?.let { "Reception · $it" } ?: "This hospital hasn't added a phone number yet. Please ask at reception.",
                style = AfyaType.supporting, color = c.muted,
            )
            PrimaryButton("Call hospital", { h.phone?.let(::call) }, icon = Mdi.PhoneOutline, enabled = h.phone != null)
        }

        h.emergencyPhone?.let { emergency ->
            val shape = AfyaShape.card
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(c.danger.copy(alpha = 0.10f), shape)
                    .border(1.dp, c.danger.copy(alpha = 0.3f), shape)
                    .padding(Spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Icon(Mdi.Ambulance, null, tint = c.danger, modifier = Modifier.size(IconSize.lg))
                Column(Modifier.weight(1f)) {
                    Text("Emergency", style = AfyaType.bodyStrong, color = c.foreground)
                    Text(emergency, style = AfyaType.supporting, color = c.muted)
                }
                // HeroUI secondary sm.
                Box(
                    Modifier
                        .heightIn(min = Sizes.buttonSmall)
                        .pressable(AfyaShape.buttonPill, onClickLabel = "Call emergency line $emergency") { call(emergency) }
                        .background(c.defaultFill)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Call", style = AfyaType.supporting.copy(fontWeight = FontWeight.Medium), color = c.accentSoftForeground)
                }
            }
        }

        if (h.supportPhone != null || h.email != null || h.location != null) {
            GroupedList {
                var first = true
                h.supportPhone?.let { DetailRow(Mdi.Headset, "Support", it) { call(it) }; first = false }
                h.email?.let {
                    if (!first) RowDivider()
                    DetailRow(Mdi.EmailOutline, "Email", it) {
                        if (!Intents.email(context, it)) problem = "Couldn't open" to "No email app is set up. The address is $it."
                    }
                    first = false
                }
                h.location?.let {
                    if (!first) RowDivider()
                    DetailRow(Mdi.MapMarkerOutline, "Location", it) { Intents.directions(context, "${h.name}, $it") }
                }
            }
        }

        Text("For a medical emergency, call your local emergency number.", style = AfyaType.caption, color = c.muted)
    }
    problem?.let { (t, m) -> MessageDialog(t, m) { problem = null } }
}

/** ListGroup item with a plain orange glyph prefix (reference hospital-contact DetailRow). */
@Composable
private fun DetailRow(icon: ImageVector, title: String, value: String, onClick: (() -> Unit)?) {
    val c = Afya.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.row)
            .pressableIf(onClick, pressedScale = 0.99f)
            .padding(Spacing.lg)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $value" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(icon, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = AfyaType.rowTitle, color = c.foreground)
            Text(value, style = AfyaType.supportingTight, color = c.muted)
        }
        if (onClick != null) Icon(Mdi.ChevronRight, null, tint = c.muted, modifier = Modifier.size(IconSize.md))
    }
}
