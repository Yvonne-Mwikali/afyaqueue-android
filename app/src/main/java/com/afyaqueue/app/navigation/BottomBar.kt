package com.afyaqueue.app.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.afyaqueue.app.ui.components.cradleBarBottomOffset
import com.afyaqueue.app.ui.components.ctaGlow
import com.afyaqueue.app.ui.components.overlayShadow
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.components.reducedMotion
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.CradleBar
import com.afyaqueue.app.ui.theme.Motion
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A tab: outline icon normally, filled [activeIcon] when selected (reference CradleTabItem). */
data class Tab(val route: String, val label: String, val icon: ImageVector, val activeIcon: ImageVector = icon)

/**
 * Routes of one-off flows (booking, rescheduling, check-in, their success
 * screens). A tab's saved back stack never contains one: leaving a tab while
 * one is open discards that tab's stack instead of saving it, so a tab can't
 * later restore a finished (or half-finished) flow.
 */
val TransientRoutes: Set<String> = setOf(
    com.afyaqueue.app.ui.patient.PatientRoutes.BOOK,
    com.afyaqueue.app.ui.patient.PatientRoutes.RESCHEDULE,
    com.afyaqueue.app.ui.patient.PatientRoutes.CONFIRMED,
    com.afyaqueue.app.ui.patient.PatientRoutes.CHECK_IN,
    com.afyaqueue.app.ui.patient.PatientRoutes.REGISTER_HOSPITAL,
)

/** Whether [route] (a route pattern) is anywhere on the back stack. */
private fun NavHostController.onStack(route: String): Boolean = runCatching { getBackStackEntry(route) }.isSuccess

/**
 * Goes to a top-level tab the way the bar does.
 * - Re-selecting the tab you're in returns to its root (children discarded).
 * - Other tabs keep their own back stacks (list state, a detail you had
 *   open) unless that stack holds a [TransientRoutes] flow, which is dropped.
 */
fun NavHostController.toTab(route: String) {
    val start = graph.findStartDestination()
    if (currentDestination?.route == route) return
    if (onStack(route)) {
        // Already in this tab's stack (or Home, the root): back to its root.
        popBackStack(route, inclusive = false)
        return
    }
    val keep = TransientRoutes.none { onStack(it) }
    navigate(route) {
        popUpTo(start.id) { saveState = keep }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Leaves a finished flow (a success screen): the whole flow is removed, and
 * the destination tab opens at its root with no saved state, so neither the
 * tabs nor Back can return to the flow. Equivalent to the reference's
 * `router.dismissAll(); router.replace(to)`.
 */
fun NavHostController.finishFlow(tab: String) {
    val start = graph.findStartDestination()
    // Everything above Home goes, unsaved.
    popBackStack(start.id, inclusive = false)
    if (tab == start.route) return
    // Forget any stack saved for that tab earlier; open it fresh.
    clearBackStack(tab)
    navigate(tab) { launchSingleTop = true }
}

/**
 * The reference's bar variants. Patient: the outermost tabs' indicator runs
 * into the bar's corners, no label under the circle, a bordered ring + halo.
 * Staff / doctor: short top-edge segments, the centre label in line with
 * the others, one restrained halo. [metrics] is the variant's geometry.
 */
data class CradleStyle(
    val sideWeights: List<Float> = listOf(0.42f, 0.58f),
    val edgeIndicator: Boolean = false,
    val centerLabel: Boolean = false,
    val doubleRing: Boolean = true,
    val metrics: CradleMetrics = if (centerLabel) CradleMetrics.Labelled else CradleMetrics.Reference,
) {
    companion object {
        val Patient = CradleStyle()
        val Staff = CradleStyle(sideWeights = listOf(0.5f, 0.5f), edgeIndicator = true, centerLabel = true, doubleRing = false)
        val Doctor = CradleStyle(edgeIndicator = true, centerLabel = true, doubleRing = false)
    }
}

/**
 * AfyaQueue bottom navigation (reference CradleTabBar): a floating bar whose
 * continuous top contour dips into a U that cradles a raised orange circle,
 * with an orange stroke that slides along the border to the active
 * destination. Shown on tab routes only; content scrolls behind it.
 */
@Composable
fun CradleTabBar(
    nav: NavHostController,
    left: List<Tab>,
    center: Tab,
    right: List<Tab>,
    style: CradleStyle,
    modifier: Modifier = Modifier,
    /** Routes that show the bar without a tab of their own (reference `href: null`, e.g. Services). */
    alsoOn: Set<String> = emptySet(),
) {
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    val onTab = (left + center + right).any { it.route == current } || current in alsoOn
    AnimatedVisibility(
        visible = onTab,
        modifier = modifier,
        enter = slideInVertically(tween(Motion.BASE, easing = Motion.standard)) { it / 2 } + fadeIn(tween(Motion.BASE)),
        exit = slideOutVertically(tween(Motion.FAST, easing = Motion.exit)) { it / 2 } + fadeOut(tween(Motion.FAST)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = CradleBar.sideMargin)
                .padding(bottom = cradleBarBottomOffset()),
        ) {
            // The circle and its label are one control: pressing either presses the circle.
            val centerPress = remember { MutableInteractionSource() }
            Box(Modifier.padding(top = style.metrics.protrusion.dp)) { BarBody(nav, current, left, center, right, style, centerPress) }
            // The raised circle lives here (not inside the bar) so its whole
            // area, including the part above the bar, receives touches. It
            // never moves: only its press scale animates.
            CenterButton(center, current == center.route, style.doubleRing, centerPress) { nav.toTab(center.route) }
        }
    }
}

/** A tab's horizontal slot, in px: centre [x] and [width]. */
internal data class Slot(val x: Float, val width: Float)

@Composable
private fun BarBody(
    nav: NavHostController,
    current: String?,
    left: List<Tab>,
    center: Tab,
    right: List<Tab>,
    style: CradleStyle,
    centerPress: MutableInteractionSource,
) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(CradleBar.height)) {
        val widthPx = with(density) { maxWidth.toPx() }
        val dp = density.density
        val m = style.metrics
        // The centre owns 2 × shoulder in the middle; side tabs split the rest.
        val centerSlot = (m.shoulder * 2).dp
        val slots = remember(widthPx, dp, left, right, style) {
            tabSlots(widthPx, m.shoulder * dp, left.map { it.route }, right.map { it.route }, style.sideWeights)
        }
        val geometry = remember(widthPx, dp, m) { Geometry(widthPx, CradleBar.HEIGHT * dp, widthPx / 2, dp, m) }
        val track = remember(geometry) { buildTrack(geometry) }

        // Soft floating shadow; the visible outline is drawn on the canvas.
        Box(Modifier.fillMaxSize().overlayShadow(RoundedCornerShape(CradleBar.RADIUS.dp)))
        BarSurface(geometry, track, slots, current, center.route, style.edgeIndicator, glowInCradle = !style.centerLabel)

        Row(Modifier.fillMaxSize()) {
            left.forEach { tab -> TabButton(tab, slots, current == tab.route) { nav.toTab(tab.route) } }
            if (style.centerLabel) {
                CenterLabel(center.label, current == center.route, centerSlot, centerPress) { nav.toTab(center.route) }
            } else {
                Spacer(Modifier.width(centerSlot))
            }
            right.forEach { tab -> TabButton(tab, slots, current == tab.route) { nav.toTab(tab.route) } }
        }
    }
}

/** Side slots, weighted outer → inner (mirrored on the right); the centre slot is reserved. */
internal fun tabSlots(widthPx: Float, shoulderPx: Float, left: List<String>, right: List<String>, weights: List<Float>): List<Pair<String, Slot>> {
    val sideWidth = widthPx / 2 - shoulderPx
    fun weight(position: Int, count: Int) = if (count == weights.size) weights[position] else 1f / count
    return buildList {
        var cursor = 0f
        left.forEachIndexed { i, tab ->
            val w = sideWidth * weight(i, left.size)
            add(tab to Slot(cursor + w / 2, w)); cursor += w
        }
        cursor = widthPx / 2 + shoulderPx
        right.forEachIndexed { i, tab ->
            val w = sideWidth * weight(right.size - 1 - i, right.size)
            add(tab to Slot(cursor + w / 2, w)); cursor += w
        }
    }
}

/* ---------------- Geometry ---------------- */

private class Geometry(val width: Float, val height: Float, val cx: Float, val dp: Float, m: CradleMetrics) {
    val r = CradleBar.RADIUS * dp
    val cy = m.sink * dp
    val bigR = m.radius * dp
    val shoulder = m.shoulder * dp
    /** Shoulder's second control point height (kept at or below the top edge). */
    val shoulderY = m.shoulderControlY * dp
    val twelve = 12f * dp
}

/** Bar outline: rounded rectangle whose top edge dips into a U cradle. */
private fun barPath(g: Geometry): Path = Path().apply {
    val w = g.width; val h = g.height; val cx = g.cx; val r = g.r
    val cy = g.cy; val bigR = g.bigR; val s = g.shoulder
    moveTo(r, 0f)
    lineTo(cx - s, 0f)
    // Shoulder: leaves the top edge horizontally, meets the cradle vertically.
    cubicTo(cx - s + g.twelve, 0f, cx - bigR, g.shoulderY, cx - bigR, cy)
    // Cradle: half circle concentric with the centre button.
    arcTo(Rect(cx - bigR, cy - bigR, cx + bigR, cy + bigR), 180f, -180f, false)
    cubicTo(cx + bigR, g.shoulderY, cx + s - g.twelve, 0f, cx + s, 0f)
    lineTo(w - r, 0f)
    arcTo(Rect(w - 2 * r, 0f, w, 2 * r), 270f, 90f, false)
    lineTo(w, h - r)
    arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 0f, 90f, false)
    lineTo(r, h)
    arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false)
    lineTo(0f, r)
    arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
    close()
}


/**
 * The bar's border as a sampled polyline (reference buildTrack): left
 * corner → top edge (down through the U) → right corner, then around the
 * bottom back to the start, then the top again so a trip that wraps past the
 * start stays continuous. Points sit just inside the outline.
 */
private class Track(
    val xs: FloatArray,
    val ys: FloatArray,
    val ss: FloatArray,
    /** Length of the top border (left corner → right corner). */
    val length: Float,
    /** Length of one full lap (top + bottom). */
    val loopLength: Float,
    val topEnd: Int,
    val uStart: Int,
    val uEnd: Int,
)

private const val U_SAMPLES = 60

private fun buildTrack(g: Geometry): Track {
    val pts = ArrayList<Offset>()
    fun arc(ox: Float, oy: Float, rad: Float, a0: Double, a1: Double, n: Int, first: Boolean = false) {
        for (i in (if (first) 0 else 1)..n) {
            val t = a0 + (a1 - a0) * i / n
            pts += Offset(ox + rad * cos(t).toFloat(), oy + rad * sin(t).toFloat())
        }
    }
    fun line(x1: Float, y1: Float, n: Int) {
        val p0 = pts.lastOrNull() ?: Offset(x1, y1)
        for (i in 1..n) pts += Offset(p0.x + (x1 - p0.x) * i / n, p0.y + (y1 - p0.y) * i / n)
    }
    fun cubic(p1: Offset, p2: Offset, p3: Offset, n: Int) {
        val p0 = pts.lastOrNull() ?: p3
        for (i in 1..n) {
            val t = i.toFloat() / n
            val u = 1 - t
            pts += Offset(
                u * u * u * p0.x + 3 * u * u * t * p1.x + 3 * u * t * t * p2.x + t * t * t * p3.x,
                u * u * u * p0.y + 3 * u * u * t * p1.y + 3 * u * t * t * p2.y + t * t * t * p3.y,
            )
        }
    }
    val pi = Math.PI
    val w = g.width; val h = g.height; val cx = g.cx; val r = g.r
    val cy = g.cy; val bigR = g.bigR; val sh = g.shoulder
    arc(r, r, r, pi, 1.5 * pi, 12, first = true) // top-left corner
    line(cx - sh, 0f, 24)
    cubic(Offset(cx - sh + g.twelve, 0f), Offset(cx - bigR, g.shoulderY), Offset(cx - bigR, cy), 20) // left shoulder
    val uStart = pts.size - 1
    arc(cx, cy, bigR, pi, 0.0, U_SAMPLES) // the U, through its bottom
    val uEnd = pts.size - 1
    cubic(Offset(cx + bigR, g.shoulderY), Offset(cx + sh - g.twelve, 0f), Offset(cx + sh, 0f), 20) // right shoulder
    line(w - r, 0f, 24)
    arc(w - r, r, r, 1.5 * pi, 2 * pi, 12) // top-right corner
    val topEnd = pts.size - 1
    // Bottom lap: down the right side, along the bottom, up the left side.
    line(w, h - r, 16)
    arc(w - r, h - r, r, 0.0, 0.5 * pi, 12)
    line(r, h, 40)
    arc(r, h - r, r, 0.5 * pi, pi, 12)
    line(0f, r, 16)
    val loopEnd = pts.size - 1
    // The top again, so positions just past one lap are still on the track.
    pts.addAll(pts.subList(1, topEnd + 1).toList())

    // Offset each point inward by half the stroke so the line sits on the border.
    val inset = (CradleBar.INDICATOR_THICKNESS / 2 + 0.5f) * g.dp
    val n = pts.size
    val xs = FloatArray(n)
    val ys = FloatArray(n)
    for (i in 0 until n) {
        val p = pts[maxOf(i - 1, 0)]
        val q = pts[minOf(i + 1, n - 1)]
        val len = hypot(q.x - p.x, q.y - p.y).takeIf { it > 0f } ?: 1f
        xs[i] = pts[i].x + (-(q.y - p.y) / len) * inset
        ys[i] = pts[i].y + ((q.x - p.x) / len) * inset
    }
    val ss = FloatArray(n)
    for (i in 1 until n) ss[i] = ss[i - 1] + hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
    return Track(xs, ys, ss, ss[topEnd], ss[loopEnd], topEnd, uStart, uEnd)
}

/** Distance along the track where it reaches x, searching samples [from, to]. */
private fun distanceAtX(t: Track, x: Float, from: Int, to: Int): Float {
    for (i in from until to) {
        val x0 = t.xs[i]
        val x1 = t.xs[i + 1]
        if (x in x0..x1) {
            val k = if (x1 == x0) 0f else (x - x0) / (x1 - x0)
            return t.ss[i] + k * (t.ss[i + 1] - t.ss[i])
        }
    }
    return if (x < t.xs[from]) t.ss[from] else t.ss[to]
}

/**
 * The stretch of border each destination owns: tabs cover their slot (the
 * outermost patient tabs run into the corners), the centre covers the U.
 */
private fun indicatorRange(
    t: Track,
    slots: List<Pair<String, Slot>>,
    cx: Float,
    route: String?,
    onCenter: Boolean,
    edgeOnly: Boolean,
    inset: Float,
): Pair<Float, Float>? {
    if (onCenter) return t.ss[t.uStart] to t.ss[t.uEnd]
    val slot = slots.firstOrNull { it.first == route }?.second ?: return null
    val xs = slots.map { it.second.x }
    val isFirst = !edgeOnly && slot.x == xs.min()
    val isLast = !edgeOnly && slot.x == xs.max()
    val (from, to) = if (slot.x < cx) 0 to t.uStart else t.uEnd to t.topEnd
    val start = if (isFirst) 0f else distanceAtX(t, slot.x - slot.width / 2 + inset, from, to)
    val end = if (isLast) t.length else distanceAtX(t, slot.x + slot.width / 2 - inset, from, to)
    return start to end
}

/* ---------------- Surface + indicator ---------------- */

/** Overlapping layers that build the fading tail; more layers = smoother fade. */
private const val TAIL_LAYERS = 6
private const val TAIL_LAYER_OPACITY = 0.45f
/** Share of the line, from its trailing end, that fades out. */
private const val TAIL_FADE = 0.75f

/**
 * One move of the indicator between two stretches of the track. Both ends
 * are driven by a single 0→1 progress: the leading end eases straight to its
 * target, the trailing end starts [CradleBar.TRAIL_DELAY] later and catches
 * up, so the line stretches and settles in one decelerating motion. A new
 * selection mid-move starts from wherever the line currently is.
 */
private class IndicatorMove(tail: Float, head: Float) {
    var fromTail = tail; var fromHead = head
    var toTail = tail; var toHead = head
    /** +1 travelling forward along the track, -1 backward. */
    var direction = 1f
    /** Distance subtracted once a forward lap (last → first tab) completes. */
    var lapOffset = 0f

    private fun lead(p: Float) = Motion.standard.transform(p)
    private fun trail(p: Float) = Motion.standard.transform(((p - CradleBar.TRAIL_DELAY) / (1f - CradleBar.TRAIL_DELAY)).coerceIn(0f, 1f))

    fun tailAt(p: Float) = fromTail + (toTail - fromTail) * (if (direction > 0) trail(p) else lead(p))
    fun headAt(p: Float) = fromHead + (toHead - fromHead) * (if (direction > 0) lead(p) else trail(p))

    fun settle() {
        fromTail = toTail - lapOffset; fromHead = toHead - lapOffset
        toTail = fromTail; toHead = fromHead
        lapOffset = 0f
    }
}

@Composable
private fun BarSurface(
    g: Geometry,
    track: Track,
    slots: List<Pair<String, Slot>>,
    current: String?,
    centerRoute: String,
    edgeOnly: Boolean,
    /** The soft glow is skipped in the cradle when a label sits right under it. */
    glowInCradle: Boolean,
) {
    val c = Afya.colors
    val outline = remember(g) { barPath(g) }
    val lineInset = CradleBar.TAB_LINE_INSET * g.dp
    val onCenter = current == centerRoute
    val range = remember(track, slots, current, edgeOnly) {
        indicatorRange(track, slots, g.cx, current, onCenter, edgeOnly, lineInset)
    }
    // First and last tabs by position, for the last → first trip along the bottom border.
    val ends = remember(track, slots, edgeOnly) {
        val byPosition = slots.sortedBy { it.second.x }
        byPosition.firstOrNull()?.let { indicatorRange(track, slots, g.cx, it.first, false, edgeOnly, lineInset) } to
            byPosition.lastOrNull()?.let { indicatorRange(track, slots, g.cx, it.first, false, edgeOnly, lineInset) }
    }

    val reduce = reducedMotion()
    val (startTarget, endTarget) = range ?: (0f to 0f)
    val move = remember(track) { IndicatorMove(startTarget, endTarget) }
    val progress = remember(track) { Animatable(1f) }
    val visible by animateFloatAsState(if (range != null) 1f else 0f, tween(Motion.FAST), label = "indicator-visible")

    LaunchedEffect(startTarget, endTarget, track) {
        if (range == null) return@LaunchedEffect
        // Start from where the line is now (mid-move included), back on the first lap.
        val p = progress.value
        var tailNow = move.tailAt(p)
        var headNow = move.headAt(p)
        if (minOf(tailNow, headNow) >= track.loopLength) { tailNow -= track.loopLength; headNow -= track.loopLength }
        val near = { a: Float, b: Float -> abs(a - b) < 1f }
        val (first, last) = ends
        val wrap = last != null && first != null && near(tailNow, last.first) && near(headNow, last.second) &&
            near(startTarget, first.first) && near(endTarget, first.second)
        move.fromTail = tailNow; move.fromHead = headNow
        if (wrap) {
            // Last → first: keep going forward around the bottom border (one lap).
            move.toTail = track.loopLength + startTarget; move.toHead = track.loopLength + endTarget
            move.lapOffset = track.loopLength
            move.direction = 1f
        } else {
            move.toTail = startTarget; move.toHead = endTarget
            move.lapOffset = 0f
            move.direction = if (startTarget >= tailNow) 1f else -1f
        }
        if (reduce) {
            move.settle(); progress.snapTo(1f); return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(CradleBar.SELECT_MS, easing = LinearEasing))
        move.settle()
    }

    // Reused every frame: the indicator only rewinds and refills these.
    val paths = remember { Array(TAIL_LAYERS + 1) { Path() } }
    val thickness = CradleBar.INDICATOR_THICKNESS * g.dp
    val glowStroke = remember(thickness) { Stroke(width = thickness * 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val lineStroke = remember(thickness) { Stroke(width = thickness, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val hairline = remember(g) { Stroke(width = g.dp) }

    Canvas(Modifier.fillMaxSize()) {
        drawPath(outline, c.surface.copy(alpha = 0.96f))
        drawPath(outline, c.border, style = hairline)
        val p = progress.value
        val tail = move.tailAt(p)
        val head = move.headAt(p)
        val a = minOf(tail, head)
        val b = maxOf(tail, head)
        if (visible <= 0f || b - a <= 0f) return@Canvas
        val color = c.brandVivid
        val settledInCradle = onCenter && p >= 1f
        // Soft glow on the bright front half only.
        if (glowInCradle || !settledInCradle) {
            drawTail(paths[TAIL_LAYERS], track, a, b, move.direction, 0.5f, glowStroke, color.copy(alpha = 0.18f * visible))
        }
        val layerColor = color.copy(alpha = TAIL_LAYER_OPACITY * visible)
        for (layer in 0 until TAIL_LAYERS) {
            drawTail(paths[layer], track, a, b, move.direction, TAIL_FADE * layer / TAIL_LAYERS, lineStroke, layerColor)
        }
    }
}

/** One translucent copy of the indicator with [cut] trimmed from its trailing end. */
private fun DrawScope.drawTail(path: Path, t: Track, a: Float, b: Float, direction: Float, cut: Float, stroke: Stroke, color: Color) {
    val trim = cut * (b - a)
    val from = if (direction > 0) a + trim else a
    val to = if (direction > 0) b else b - trim
    if (to <= from) return
    fillTrackSubpath(path, t, from, to)
    drawPath(path, color, style = stroke)
}

/** First sample index whose distance is ≥ [dist] (binary search; ss is increasing). */
private fun indexAtOrAfter(ss: FloatArray, dist: Float): Int {
    var lo = 0
    var hi = ss.size - 1
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (ss[mid] < dist) lo = mid + 1 else hi = mid
    }
    return lo
}

/** Rewinds [path] to the stretch of the track between distances [from] and [to]. */
private fun fillTrackSubpath(path: Path, t: Track, from: Float, to: Float) {
    fun moveOrLine(dist: Float, move: Boolean) {
        val i = indexAtOrAfter(t.ss, dist).coerceAtLeast(1)
        val s0 = t.ss[i - 1]
        val s1 = t.ss[i]
        val k = if (s1 == s0) 0f else ((dist - s0) / (s1 - s0)).coerceIn(0f, 1f)
        val x = t.xs[i - 1] + k * (t.xs[i] - t.xs[i - 1])
        val y = t.ys[i - 1] + k * (t.ys[i] - t.ys[i - 1])
        if (move) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.rewind()
    moveOrLine(from, move = true)
    var i = indexAtOrAfter(t.ss, from)
    while (i < t.ss.size && t.ss[i] < to) {
        if (t.ss[i] > from) path.lineTo(t.xs[i], t.ys[i])
        i++
    }
    moveOrLine(to, move = false)
}

/* ---------------- Buttons ---------------- */

/** The label line every tab shares; shrinks slightly rather than truncating on narrow phones. */
@Composable
private fun TabLabel(text: String, focused: Boolean, color: Color) {
    Box(Modifier.fillMaxWidth().height(CradleBar.LABEL_BOX.dp).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        BasicText(
            text,
            // One weight for both states: only the colour changes, so the label
            // never re-measures (or shifts) while the selection animates.
            style = AfyaType.caption.copy(
                fontWeight = FontWeight.SemiBold,
                color = color,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = AfyaType.caption.fontSize, stepSize = 0.5.sp),
        )
    }
}

/** Column shared by tabs and the centre label: content stacked on the bottom label line. */
@Composable
private fun TabColumn(width: Dp, modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .width(width)
            .height(CradleBar.height)
            .padding(bottom = CradleBar.LABEL_BOTTOM_PAD.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CradleBar.ICON_LABEL_GAP.dp, Alignment.Bottom),
    ) { content() }
}

@Composable
private fun TabButton(tab: Tab, slots: List<Pair<String, Slot>>, focused: Boolean, onClick: () -> Unit) {
    val c = Afya.colors
    val density = LocalDensity.current
    val widthDp = with(density) { (slots.firstOrNull { it.first == tab.route }?.second?.width ?: 0f).toDp() }
    val reduce = reducedMotion()
    // One transition per tab: lift, icon tint and label tint move together, no overshoot.
    val transition = updateTransition(focused, label = "tab")
    val spec = if (reduce) tween<Float>(0) else tween(CradleBar.SELECT_MS, easing = Motion.standard)
    val lift by transition.animateFloat({ spec }, label = "tab-lift") { if (it) 1f else 0f }
    val tint by transition.animateColor({ tween(if (reduce) 0 else CradleBar.SELECT_MS, easing = Motion.standard) }, label = "tab-tint") {
        if (it) c.brandVivid else c.muted
    }
    val labelColor by transition.animateColor({ tween(if (reduce) 0 else CradleBar.SELECT_MS, easing = Motion.standard) }, label = "tab-label") {
        if (it) c.brandText else c.muted
    }
    TabColumn(
        widthDp,
        Modifier
            .pressable(RoundedCornerShape(CradleBar.RADIUS.dp), role = Role.Tab, pressedScale = 0.96f, onClick = onClick)
            .semantics { selected = focused; contentDescription = tab.label },
    ) {
        Icon(
            if (focused) tab.activeIcon else tab.icon, null, tint = tint,
            modifier = Modifier
                .size(CradleBar.tabIcon)
                .graphicsLayer {
                    translationY = -2.dp.toPx() * lift
                    val s = 1f + 0.06f * lift
                    scaleX = s; scaleY = s
                },
        )
        TabLabel(tab.label, focused, labelColor)
    }
}

/** The centre route's label in the circle's reserved slot, on the shared label line. */
@Composable
private fun CenterLabel(label: String, focused: Boolean, width: Dp, press: MutableInteractionSource, onClick: () -> Unit) {
    val c = Afya.colors
    // No scale or ripple of its own: its presses drive the circle, so circle,
    // glow, icon and label respond as one unit (the label itself never moves).
    TabColumn(
        width,
        Modifier
            .clickable(interactionSource = press, indication = null, onClick = onClick)
            .clearAndSetSemantics { },
    ) {
        val color by androidx.compose.animation.animateColorAsState(
            if (focused) c.brandText else c.muted,
            tween(if (reducedMotion()) 0 else CradleBar.SELECT_MS, easing = Motion.standard),
            label = "center-label",
        )
        TabLabel(label, focused, color)
    }
}

/** 60dp orange circle sitting in the cradle; always orange, the active state is the arc. */
@Composable
private fun CenterButton(center: Tab, focused: Boolean, doubleRing: Boolean, source: MutableInteractionSource, onClick: () -> Unit) {
    val c = Afya.colors
    val ringSize = (CradleBar.CENTER_SIZE + CradleBar.CENTER_RING_INSET * 2).dp
    val pressed by source.collectIsPressedAsState()
    // Visual scale only (no layout change). The glow is inside the scaled
    // layer, so the shadow shrinks with the circle instead of flickering.
    val scale by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        tween(if (pressed) Motion.FAST else CradleBar.SELECT_MS - 60, easing = Motion.standard),
        label = "center-press",
    )
    // Ring top = bar top - protrusion, i.e. the top of the bar's container.
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .size(ringSize)
                .background(c.brandVivid.copy(alpha = if (doubleRing) 0.10f else 0.08f), CircleShape)
                .then(if (doubleRing) Modifier.border(1.dp, c.brandVivid.copy(alpha = 0.30f), CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(CradleBar.CENTER_SIZE.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .ctaGlow(CircleShape)
                    .clip(CircleShape)
                    .clickable(interactionSource = source, indication = ripple(), role = Role.Tab, onClick = onClick)
                    .background(Brush.linearGradient(listOf(c.brandVivid, c.ctaFrom)))
                    .semantics { selected = focused; contentDescription = center.label },
                contentAlignment = Alignment.Center,
            ) {
                Icon(center.icon, null, tint = c.onAccent, modifier = Modifier.size(CradleBar.centerIcon))
            }
        }
    }
}
