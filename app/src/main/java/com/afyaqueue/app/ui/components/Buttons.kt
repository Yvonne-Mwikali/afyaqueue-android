package com.afyaqueue.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing

/**
 * The screen's single strongest action (reference PrimaryButton): full-width
 * 46dp orange gradient with a soft glow, optional leading icon and a
 * trailing chevron. Disabled is a flat neutral button, not a faded orange
 * one. While [loading] the chevron becomes a small spinner and the label
 * cross-fades to the caller's busy text.
 */
@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val c = Afya.colors
    val shape = AfyaShape.button
    val active = enabled
    val fg = if (active) c.onAccent else c.muted
    Box(
        modifier
            .fillMaxWidth()
            .height(Sizes.primaryButton)
            .ctaGlow(shape, enabled = active)
            .pressable(shape, enabled = active && !loading, onClick = onClick)
            .background(if (active) Brush.horizontalGradient(listOf(c.ctaFrom, c.ctaTo)) else Brush.linearGradient(listOf(c.defaultFill, c.defaultFill))),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.padding(horizontal = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(IconSize.lg))
            AnimatedContent(
                label,
                transitionSpec = { fadeIn(tween(Motion.FAST)) togetherWith fadeOut(tween(Motion.FAST)) },
                label = "primary-label",
            ) { text ->
                Text(text, style = AfyaType.button, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.align(Alignment.CenterEnd).padding(end = Spacing.lg)) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), color = fg, strokeWidth = 2.dp)
            } else {
                Icon(Mdi.ChevronRight, null, tint = fg, modifier = Modifier.size(IconSize.lg))
            }
        }
    }
}

/**
 * HeroUI `secondary` button: warm neutral fill with an accent-tinted label,
 * 48dp, 3xl corners. The reference's second action on a screen.
 */
@Composable
fun SecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    NeutralButton(label, onClick, modifier.fillMaxWidth(), enabled, icon, Afya.colors.accentSoftForeground, Sizes.button)
}

/** HeroUI `tertiary` sm button ("Try again", "Hold"): neutral fill, ink label, 40dp. */
@Composable
fun TertiaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    NeutralButton(label, onClick, modifier, enabled, icon, Afya.colors.foreground, Sizes.buttonSmall, small = true)
}

@Composable
private fun NeutralButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    icon: ImageVector?,
    fg: Color,
    height: androidx.compose.ui.unit.Dp,
    small: Boolean = false,
) {
    val shape = AfyaShape.buttonPill
    Row(
        modifier
            .height(height)
            .pressable(shape, enabled = enabled, onClick = onClick)
            .background(Afya.colors.defaultFill)
            .padding(horizontal = if (small) 14.dp else Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (small) 6.dp else Spacing.sm, Alignment.CenterHorizontally),
    ) {
        val tint = if (enabled) fg else Afya.colors.muted
        if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(if (small) IconSize.md else IconSize.lg))
        Text(
            label,
            style = (if (small) AfyaType.supporting else AfyaType.button).copy(fontWeight = FontWeight.Medium),
            color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** HeroUI `ghost` button: no fill; orange (or danger) label. */
@Composable
fun GhostButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false, enabled: Boolean = true) {
    val c = Afya.colors
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.button)
            .pressable(AfyaShape.buttonPill, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = AfyaType.button,
            color = when {
                !enabled -> c.muted
                danger -> c.danger
                else -> c.brandText
            },
        )
    }
}

/** Inline link ("Forgot password?", "View all"): small semibold orange text. */
@Composable
fun TextLink(label: String, onClick: () -> Unit) = TextLink(label, onClick, Modifier)

/** [TextLink] with a modifier, optionally bold (the "Register" / "Sign In" switch). */
@Composable
fun TextLink(label: String, onClick: () -> Unit, modifier: Modifier, bold: Boolean = false) {
    Box(
        modifier
            .heightIn(min = 32.dp)
            .pressable(AfyaShape.segment, role = Role.Button, pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = Spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = AfyaType.supporting.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold),
            color = Afya.colors.brandText,
        )
    }
}
