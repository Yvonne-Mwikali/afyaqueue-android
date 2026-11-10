package com.afyaqueue.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.afyaqueue.app.ui.theme.Afya

data class Tab(val route: String, val label: String, val icon: ImageVector)

/** Goes to a tab the way the bar does (tabs keep their own back stacks). */
fun NavHostController.toTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/**
 * The AfyaQueue bar: side tabs with a short top-edge indicator and a raised
 * orange circle in the centre for the area's primary place (Contact,
 * Queue, My Queue), like the reference app's cradle bar. Shown on tab
 * screens only.
 */
@Composable
fun CradleBottomBar(nav: NavHostController, left: List<Tab>, center: Tab, right: List<Tab>) {
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    if ((left + center + right).none { it.route == current }) return
    val c = Afya.colors
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(top = 18.dp).background(MaterialTheme.colorScheme.surface)) {
            HorizontalDivider(color = c.separator)
            Row(Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                left.forEach { SideTab(it, current == it.route, Modifier.weight(1f)) { nav.toTab(it.route) } }
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                    Text(
                        center.label, style = MaterialTheme.typography.labelSmall,
                        color = if (current == center.route) c.brandText else c.muted,
                        modifier = Modifier.padding(top = 38.dp), maxLines = 1,
                    )
                }
                right.forEach { SideTab(it, current == it.route, Modifier.weight(1f)) { nav.toTab(it.route) } }
            }
        }
        val on = current == center.route
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(60.dp)
                .shadow(if (on) 10.dp else 6.dp, CircleShape, ambientColor = c.brandVivid, spotColor = c.brandVivid)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.ctaFrom, c.ctaTo)))
                .border(4.dp, MaterialTheme.colorScheme.surface, CircleShape)
                .clickable(role = Role.Tab) { nav.toTab(center.route) }
                .semantics { contentDescription = center.label; selected = on },
            contentAlignment = Alignment.Center,
        ) {
            Icon(center.icon, null, tint = if (c.isDark) Color(0xFF14161D) else Color.White, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun SideTab(tab: Tab, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Afya.colors
    Column(
        modifier
            .height(64.dp)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = on },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // Short top-edge indicator on the active tab.
        Box(
            Modifier
                .width(28.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                .background(if (on) c.brandVivid else Color.Transparent)
        )
        Spacer(Modifier.height(4.dp))
        Icon(tab.icon, null, tint = if (on) c.brandVivid else c.muted, modifier = Modifier.size(24.dp))
        Text(
            tab.label, style = MaterialTheme.typography.labelSmall, color = if (on) c.brandText else c.muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
