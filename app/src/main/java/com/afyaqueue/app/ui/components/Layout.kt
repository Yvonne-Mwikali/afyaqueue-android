package com.afyaqueue.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.CradleBar
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing

/**
 * The floating cradle bar an area shows on its tab routes. Screens on those
 * routes pad their content (and lift their footer) clear of it; pushed
 * screens in the same area don't.
 */
@Immutable
data class FloatingBar(val routes: Set<String>)

val LocalFloatingBar = compositionLocalOf<FloatingBar?> { null }

/** Gap below the floating bar: just above the system navigation, or 12dp without one. */
@Composable
fun cradleBarBottomOffset(): Dp {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return max(nav - Spacing.sm, Spacing.md)
}

/** Bottom of the screen to the top of the bar's raised centre circle (cradleTabBarClearance). */
@Composable
fun cradleBarClearance(): Dp = CradleBar.height + cradleBarBottomOffset() + com.afyaqueue.app.navigation.CradleMetrics.MAX_PROTRUSION.dp

/** Clearance for the current destination: the bar's when this route shows it, else 0. */
@Composable
private fun floatingBarClearance(): Dp {
    val bar = LocalFloatingBar.current ?: return 0.dp
    val route = (LocalViewModelStoreOwner.current as? NavBackStackEntry)?.destination?.route
    return if (route != null && route in bar.routes) cradleBarClearance() else 0.dp
}

/**
 * A full screen (reference Screen): warm page, optional fixed header that
 * gains a hairline once content scrolls beneath it, scrolling content with
 * the standard gutter and 16dp section rhythm, and an optional fixed footer
 * (the CTA). Inside tabs it clears the floating cradle bar.
 */
@Composable
fun AfyaScreen(
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    scrollable: Boolean = true,
    contentPadding: PaddingValues? = null,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Afya.colors
    val barClearance = floatingBarClearance()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        if (header != null) {
            val scrolled = scrollState.value > 0
            val line by animateColorAsState(if (scrolled) c.separator else Color.Transparent, tween(Motion.FAST), label = "header-line")
            Column(Modifier.fillMaxWidth().background(c.background)) {
                Box(Modifier.padding(horizontal = Spacing.gutter)) { header() }
                Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            }
        }
        val bottom = when {
            footer != null -> Spacing.lg
            barClearance > 0.dp -> barClearance + Spacing.lg
            else -> navInset + Spacing.lg
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (scrollable) Modifier.verticalScroll(scrollState) else Modifier)
                .padding(contentPadding ?: PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.md, bottom = bottom)),
            verticalArrangement = Arrangement.spacedBy(Spacing.sectionGap),
            content = content,
        )
        if (footer != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(c.background)
                    .padding(
                        start = Spacing.gutter, end = Spacing.gutter, top = Spacing.md,
                        bottom = if (barClearance > 0.dp) barClearance + Spacing.md else max(navInset, Spacing.md),
                    ),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) { footer() }
        }
    }
}

/**
 * Header for pushed screens (reference ScreenHeader): orange back arrow, a
 * centred 18 semibold title, balanced on the right (or the screen's actions).
 */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Sizes.header),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .offset(x = (-12).dp)
                    .size(Sizes.button)
                    .pressable(AfyaShape.pill, pressedScale = 0.9f, onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) { Icon(Mdi.ArrowLeft, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.lg)) }
        } else {
            Spacer(Modifier.width(Sizes.button - 12.dp))
        }
        Text(
            title,
            style = AfyaType.cardPrimary,
            color = Afya.colors.foreground,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .offset(x = (-6).dp)
                .semantics { heading() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Balances the back button so the title stays centred.
        Box(Modifier.width(Sizes.button - 12.dp), contentAlignment = Alignment.CenterEnd) { actions() }
    }
}

/**
 * Section title (20 bold) with an optional peach pill link
 * ("View all →"), as in the reference SectionHeader.
 */
@Composable
fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    val c = Afya.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(
            title,
            style = AfyaType.sectionTitle,
            color = c.foreground,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (actionLabel != null && onAction != null) {
            Row(
                Modifier
                    .height(36.dp)
                    .pressable(AfyaShape.pill, pressedScale = 0.96f, onClick = onAction)
                    .background(c.brandSubtle)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(actionLabel, style = AfyaType.supporting.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.onBrandSubtle)
                Icon(Mdi.ArrowRight, null, tint = c.onBrandSubtle, modifier = Modifier.size(IconSize.sm))
            }
        }
    }
}

@Composable
fun Gap(size: Dp = Spacing.sm) = Spacer(Modifier.size(size))

@Composable
fun HGap(size: Dp = Spacing.sm) = Spacer(Modifier.width(size))
