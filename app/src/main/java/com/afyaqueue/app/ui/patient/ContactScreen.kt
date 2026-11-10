package com.afyaqueue.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import com.afyaqueue.app.ui.components.ListRow
import com.afyaqueue.app.ui.components.LoadingState
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.RowDivider
import com.afyaqueue.app.ui.components.SecondaryButton
import com.afyaqueue.app.ui.theme.Afya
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
            is Load.Failed -> EmptyState(Icons.Rounded.WifiOff, "Couldn't load contact details", "Check your connection and try again.", "Try again") { attempt++ }
            is Load.Ready -> {
                val h = d.value
                if (h == null) EmptyState(Icons.Rounded.LocalHospital, "No hospital chosen", "Choose a hospital to see how to reach it.")
                else {
                    HospitalContextButton(nav)
                    ContactDetails(h)
                }
            }
        }
    }
}

@Composable
private fun ContactDetails(h: Hospital) {
    val context = LocalContext.current
    var problem by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun call(phone: String) {
        when {
            CallRules.dialNumber(phone) == null -> problem = "Couldn't start the call" to "Please dial $phone yourself."
            !Intents.dial(context, phone) -> problem = "Couldn't open" to "This phone can't place calls. The number is $phone."
        }
    }
    HeroCard {
        Text("Contact ${h.name}", style = MaterialTheme.typography.titleLarge)
        Note(h.phone?.let { "Reception · $it" } ?: "This hospital hasn't added a phone number yet. Please ask at reception.")
        PrimaryButton("Call hospital", { h.phone?.let(::call) }, icon = Icons.Rounded.Phone, enabled = h.phone != null)
    }
    h.emergencyPhone?.let { emergency ->
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Afya.colors.danger.copy(alpha = 0.10f))
                .border(1.dp, Afya.colors.danger.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                .padding(Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Icon(Icons.Rounded.Emergency, null, tint = Afya.colors.danger)
            Column(Modifier.weight(1f)) {
                Text("Emergency", style = MaterialTheme.typography.titleSmall)
                Text(emergency, style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
            }
            SecondaryButton("Call", { call(emergency) }, Modifier.weight(0.6f))
        }
    }
    if (h.supportPhone != null || h.email != null || h.location != null) {
        GroupedList {
            var first = true
            h.supportPhone?.let { ListRow("Support", subtitle = it, icon = Icons.Rounded.HeadsetMic, onClick = { call(it) }); first = false }
            h.email?.let {
                if (!first) RowDivider()
                ListRow("Email", subtitle = it, icon = Icons.Rounded.Email, onClick = {
                    if (!Intents.email(context, it)) problem = "Couldn't open" to "No email app is set up. The address is $it."
                })
                first = false
            }
            h.location?.let {
                if (!first) RowDivider()
                ListRow("Location", subtitle = it, icon = Icons.Rounded.LocationOn, onClick = { Intents.directions(context, "${h.name}, $it") })
            }
        }
    }
    Text("For a medical emergency, call your local emergency number.", style = MaterialTheme.typography.bodySmall, color = Afya.colors.muted)
    problem?.let { (t, m) -> MessageDialog(t, m) { problem = null } }
}
