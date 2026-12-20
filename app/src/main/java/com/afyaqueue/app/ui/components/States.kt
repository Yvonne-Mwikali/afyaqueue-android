package com.afyaqueue.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Spacing

/** The OS "remove animations" setting (Reanimated's useReducedMotion). */
@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Loading state for fetching and submitting (reference LoadingState): a
 * small looping motif with contextual text, fading in. Queue dots by
 * default; an icon badge with soft rings when [icon] is given.
 */
@Composable
fun LoadingState(title: String, modifier: Modifier = Modifier, message: String? = null, icon: ImageVector? = null) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(visible, enter = fadeIn(tween(Motion.BASE, easing = Motion.standard))) {
        Column(
            modifier
                .fillMaxWidth()
                .padding(vertical = 40.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = if (message != null) "$title. $message" else title
                    liveRegion = LiveRegionMode.Polite
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            if (icon != null) PulseBadge(icon) else QueueDots()
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(title, style = AfyaType.cardPrimary, color = Afya.colors.foreground, textAlign = TextAlign.Center)
                if (message != null) Text(message, style = AfyaType.supporting, color = Afya.colors.muted, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * AfyaEmptyState: a quiet card for "nothing here yet". An icon in a soft
 * double ring, a title, one short explanation (width-limited so it wraps
 * evenly) and an optional action. Sized to its content: no tall blank area.
 */
// `onAction` stays last so callers can pass it as a trailing lambda.
@Suppress("ModifierParameter")
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String? = null,
    actionLabel: String? = null,
    modifier: Modifier = Modifier,
    onAction: (() -> Unit)? = null,
) {
    val c = Afya.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(c.surfaceSecondary, AfyaShape.card)
            .border(1.dp, c.border.copy(alpha = 0.6f), AfyaShape.card)
            .padding(horizontal = Spacing.xl, vertical = Spacing.xl)
            .semantics(mergeDescendants = true) { },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(64.dp).background(c.brandSubtle.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(48.dp).background(c.brandSubtle, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = c.brandVivid, modifier = Modifier.size(24.dp))
            }
        }
        Text(
            title,
            style = AfyaType.itemTitle, color = c.foreground, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.md).semantics { heading() },
        )
        if (description != null) {
            Text(
                description,
                style = AfyaType.supportingTight, color = c.muted, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.xs).widthIn(max = 300.dp),
            )
        }
        if (actionLabel != null && onAction != null) {
            TertiaryButton(actionLabel, onAction, Modifier.padding(top = Spacing.md))
        }
    }
}

/** One-line empty note inside a section that has a heading of its own (icon + text, left-aligned). */
@Composable
fun InlineEmpty(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    val c = Afya.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(c.surfaceSecondary, AfyaShape.tile)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(icon, null, tint = c.muted, modifier = Modifier.size(20.dp))
        Text(text, style = AfyaType.supportingTight, color = c.muted, modifier = Modifier.weight(1f))
    }
}

/** Muted paragraph for inline notes; danger text for errors. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, error: Boolean = false) {
    Text(
        text,
        modifier = if (error) modifier.semantics { liveRegion = LiveRegionMode.Polite } else modifier,
        style = AfyaType.supporting,
        color = if (error) Afya.colors.danger else Afya.colors.muted,
    )
}

/** The AfyaQueue mark: heart-pulse glyph (40) and the two-tone wordmark (28). */
@Composable
fun BrandWordmark(modifier: Modifier = Modifier, compact: Boolean = false) {
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "AfyaQueue"; heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Icon(Mdi.HeartPulse, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(if (compact) 32.dp else 40.dp))
        Text(
            buildAnnotatedString {
                append("Afya")
                withStyle(SpanStyle(color = Afya.colors.brandVivid)) { append("Queue") }
            },
            style = if (compact) AfyaType.cardTitle else AfyaType.wordmark,
            color = Afya.colors.foreground,
        )
    }
}

/** Short orange label above a card title ("Next Appointment", 13 semibold). */
@Composable
fun Eyebrow(text: String) {
    Text(text, style = AfyaType.eyebrow, color = Afya.colors.brandText)
}

/* ---------- Motifs (reference feedback/motifs.tsx) ---------- */

private const val DOT_COUNT = 4
private val DOT_SIZE = 10.dp
private val DOT_SPACING = 18.dp

/**
 * Queue motif: four small "patients" stepping forward in line; the front
 * dot moves out and a new one fades in at the back. Static with reduced motion.
 */
@Composable
fun QueueDots(modifier: Modifier = Modifier) {
    val reduce = reducedMotion()
    val t by rememberInfiniteTransition(label = "queue").animateFloat(
        0f, 1f, infiniteRepeatable(tween(Motion.LOOP_QUEUE, easing = LinearEasing)), label = "queue-t",
    )
    val phase = if (reduce) 0f else t
    val spacingPx = with(LocalDensity.current) { DOT_SPACING.toPx() }
    val c = Afya.colors
    Box(modifier.size(DOT_SPACING * (DOT_COUNT - 1) + DOT_SIZE, DOT_SIZE)) {
        repeat(DOT_COUNT) { index ->
            Box(
                Modifier
                    .size(DOT_SIZE)
                    .graphicsLayer {
                        val position = (index + phase) % DOT_COUNT
                        translationX = position * spacingPx
                        val fade = when {
                            position < 0.6f -> position / 0.6f
                            position <= DOT_COUNT - 1 -> 1f
                            else -> 1f - (position - (DOT_COUNT - 1))
                        }.coerceIn(0f, 1f)
                        alpha = fade * (0.45f + 0.55f * (position / (DOT_COUNT - 1)).coerceAtMost(1f))
                    }
                    .background(c.brandVivid, CircleShape),
            )
        }
    }
}

/** Status badge: an icon in a peach circle with soft rings expanding behind it. */
@Composable
fun PulseBadge(icon: ImageVector, size: Dp = 88.dp) {
    val c = Afya.colors
    Box(Modifier.size(size * 1.8f), contentAlignment = Alignment.Center) {
        PulseRing(size, 0)
        PulseRing(size, Motion.LOOP_RINGS / 2)
        Box(Modifier.size(size).background(c.brandSubtle, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.brandVivid, modifier = Modifier.size(size * 0.45f))
        }
    }
}

@Composable
private fun PulseRing(size: Dp, delay: Int) {
    val reduce = reducedMotion()
    val t by rememberInfiniteTransition(label = "ring").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(Motion.LOOP_RINGS, easing = LinearEasing), RepeatMode.Restart, StartOffset(delay)),
        label = "ring-t",
    )
    val c = Afya.colors
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                if (reduce) {
                    alpha = 0.35f; scaleX = 1.25f; scaleY = 1.25f
                } else {
                    alpha = if (t < 0.15f) t / 0.15f * 0.45f else 0.45f * (1f - (t - 0.15f) / 0.85f)
                    val s = 1f + 0.8f * t
                    scaleX = s; scaleY = s
                }
            }
            .background(c.brandSubtle.copy(alpha = 0.4f), CircleShape)
            .border(2.dp, c.brandVivid.copy(alpha = 0.4f), CircleShape),
    )
}

/** Breathing glow for a live value: "active and updating", not "loading". */
@Composable
fun BreathingHalo(size: Dp, modifier: Modifier = Modifier) {
    val reduce = reducedMotion()
    val t by rememberInfiniteTransition(label = "breathe").animateFloat(
        0f, 1f, infiniteRepeatable(tween(Motion.LOOP_BREATHE, easing = LinearEasing)), label = "breathe-t",
    )
    val c = Afya.colors
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                val wave = if (reduce) 0.5f else 1f - kotlin.math.abs(t * 2f - 1f)
                alpha = 0.25f + 0.3f * wave
                val s = 1f + 0.08f * wave
                scaleX = s; scaleY = s
            }
            .background(c.brandSubtle, CircleShape),
    )
}
