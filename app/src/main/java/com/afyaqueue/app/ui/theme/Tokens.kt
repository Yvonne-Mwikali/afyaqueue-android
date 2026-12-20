package com.afyaqueue.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/*
 * AfyaQueue design tokens, one-to-one with the reference app's
 * src/design-system (spacing.ts, radius.ts, icons.ts, motion.ts, shadows.ts)
 * and the HeroUI sizes its components resolve to. Screens use these names,
 * never ad-hoc dp values.
 */

/** Spacing on a 4-point grid (spacing.ts + layout). */
object Spacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
    /** Horizontal padding for screen content (px-4). */
    val gutter = 16.dp
    /** Gap between major sections on a screen (gap-4). */
    val sectionGap = 16.dp
    /** Gap between related cards inside a section (gap-2.5). */
    val itemGap = 10.dp
    val minTouch = 48.dp
}

/**
 * Radius scale (radius.ts, RADIUS_BASE 6). Cards and grouped surfaces 3xl,
 * icon tiles / inputs / CTA 2xl, segments xl, sheets 4xl, pills full.
 */
object Radius {
    val sm = 3.dp
    val md = 4.5.dp
    val lg = 6.dp
    val xl = 9.dp
    val xxl = 12.dp
    val xxxl = 18.dp
    val xxxxl = 24.dp
    val field = 12.dp
}

object AfyaShape {
    val card = RoundedCornerShape(Radius.xxxl)
    val tile = RoundedCornerShape(Radius.xxl)
    val tileSmall = RoundedCornerShape(Radius.xl)
    val field = RoundedCornerShape(Radius.field)
    val button = RoundedCornerShape(Radius.xxl)
    val buttonPill = RoundedCornerShape(Radius.xxxl)
    val segment = RoundedCornerShape(Radius.xl)
    val sheet = RoundedCornerShape(topStart = Radius.xxxxl, topEnd = Radius.xxxxl)
    val pill = RoundedCornerShape(percent = 50)
}

/** icons.ts: sm inline/chevrons, md tiles and rows, lg standalone actions. */
object IconSize {
    val sm = 16.dp
    val md = 20.dp
    val lg = 24.dp
    val bell = 26.dp
}

/** Component heights the reference resolves to (HeroUI sizes + overrides). */
object Sizes {
    /** PrimaryButton: h-11.5. */
    val primaryButton = 46.dp
    /** HeroUI Button md. */
    val button = 48.dp
    /** HeroUI Button sm. */
    val buttonSmall = 40.dp
    /** FormField input (h-12). */
    val field = 48.dp
    /** SegmentedTabs segment (min-h-9). */
    val segment = 36.dp
    /** FilterChips chip (h-9). */
    val chip = 36.dp
    /** ScreenHeader (h-14). */
    val header = 56.dp
    /** Header avatar (Avatar sm). */
    val avatar = 40.dp
    val avatarLarge = 56.dp
    /** IconTile md / sm. */
    val tile = 56.dp
    val tileSmall = 40.dp
    /** ListGroup item. */
    val row = 56.dp
}

/**
 * Elevation (shadows.ts / global.css). Soft and diffuse in light mode; no
 * shadows in dark mode, where surfaces separate by tone instead.
 */
object Elevation {
    /** shadow-surface: 0 4 16 / 5% ink. */
    val surface = 6.dp
    /** shadow-overlay: 0 12 32 / 10% ink (sheets, floating tab bar). */
    val overlay = 14.dp
    /** shadow-cta: 0 6 16 orange glow. */
    val cta = 10.dp
}

/** CradleTabBar geometry (cradle-tab-bar.tsx), in dp. */
object CradleBar {
    val height = 64.dp
    const val HEIGHT = 64f
    const val RADIUS = 28f
    const val CENTER_SIZE = 60f
    const val CENTER_RING_INSET = 4f
    const val TAB_LINE_INSET = 10f
    const val INDICATOR_THICKNESS = 3.5f
    const val TAB_ICON = 24f
    /** One label line for every tab (caption line height), anchored to the bar's bottom. */
    const val LABEL_BOX = 20f
    const val LABEL_BOTTOM_PAD = 2f
    const val ICON_LABEL_GAP = 2f
    val tabIcon = TAB_ICON.dp
    val centerIcon = 26.dp
    val sideMargin = 16.dp
    /** Tab selection: one decelerating move of indicator, icon lift and tint. */
    const val SELECT_MS = 300
    /** Share of [SELECT_MS] the trailing end of the indicator waits before following. */
    const val TRAIL_DELAY = 0.15f
}

/**
 * motion.ts: calm and reassuring — short, decelerating, never bouncy on
 * clinical information.
 */
object Motion {
    /** Press feedback, toggles. */
    const val FAST = 150
    /** Element enter/exit, content changes. */
    const val BASE = 250
    /** Large surfaces: sheets, full-screen transitions. */
    const val SLOW = 400
    /** Whole success sequence. */
    const val SUCCESS = 750

    /** Looping periods for ambient motion. */
    const val LOOP_QUEUE = 1600
    const val LOOP_RINGS = 2000
    const val LOOP_BREATHE = 2600

    /** Elements entering or changing. */
    val standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    /** Elements leaving the screen. */
    val exit: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f)
    /** Symmetric ease for breathing loops (Easing.inOut(quad)). */
    val inOut: Easing = CubicBezierEasing(0.455f, 0.03f, 0.515f, 0.955f)
    val linear: Easing = LinearEasing

    /*
     * Reanimated springs (damping, stiffness, mass) converted to Compose:
     * dampingRatio = damping / (2 * sqrt(stiffness * mass)).
     */
    /** Gentle settle for sheets and layout changes; no visible overshoot. */
    fun <T> gentle(): SpringSpec<T> = spring(dampingRatio = 0.88f, stiffness = 220f)
    /** Quick, crisp response for small elements (tab icon lift). */
    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = 0.67f, stiffness = 425f)
    /** Success marks: a single small overshoot, then rest. */
    fun <T> settle(): SpringSpec<T> = spring(dampingRatio = 0.52f, stiffness = 222f)
    /** Press scale-down feedback. */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
}
