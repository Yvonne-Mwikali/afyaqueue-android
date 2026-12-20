package com.afyaqueue.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Elevation
import com.afyaqueue.app.ui.theme.Motion

/** Ink (#141B34) used for the reference's warm, low-opacity shadows. */
private val Ink = Color(0xFF141B34)

/**
 * `shadow-surface`: soft and diffuse in light mode, nothing in dark mode
 * (the reference sets every shadow to transparent there).
 */
fun Modifier.surfaceShadow(shape: Shape): Modifier = composed {
    if (Afya.colors.isDark) this
    else shadow(Elevation.surface, shape, clip = false, ambientColor = Ink.copy(alpha = 0.10f), spotColor = Ink.copy(alpha = 0.14f))
}

/** `shadow-overlay`: floating UI (tab bar, sheets, menus). */
fun Modifier.overlayShadow(shape: Shape): Modifier = composed {
    if (Afya.colors.isDark) this
    else shadow(Elevation.overlay, shape, clip = false, ambientColor = Ink.copy(alpha = 0.16f), spotColor = Ink.copy(alpha = 0.22f))
}

/** `shadow-cta`: the orange glow under the primary action (none in dark mode). */
fun Modifier.ctaGlow(shape: Shape, enabled: Boolean = true): Modifier = composed {
    val glow = Afya.colors.ctaGlow
    if (!enabled || glow.alpha == 0f) this
    else shadow(Elevation.cta, shape, clip = false, ambientColor = glow, spotColor = glow)
}

/**
 * PressableFeedback: a ripple plus a slight scale-down while pressed, the
 * reference's press response on every tappable surface. Clips to [shape]
 * (so the ripple and anything drawn after it follow the corners): put
 * backgrounds after it, shadows before it.
 */
fun Modifier.pressable(
    shape: Shape = RectangleShape,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    pressedScale: Float = 0.98f,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) pressedScale else 1f, Motion.press(), label = "press")
    graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.shape = shape
        clip = shape != RectangleShape
    }
        .clickable(
            interactionSource = source,
            indication = ripple(),
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
}

/** Optional [pressable]: no-op when [onClick] is null. */
fun Modifier.pressableIf(onClick: (() -> Unit)?, shape: Shape = RectangleShape, role: Role? = Role.Button, pressedScale: Float = 0.98f): Modifier =
    if (onClick == null) this.clip(shape) else pressable(shape, role = role, pressedScale = pressedScale, onClick = onClick)
