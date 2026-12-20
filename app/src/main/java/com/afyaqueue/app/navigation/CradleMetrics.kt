package com.afyaqueue.app.navigation

import com.afyaqueue.app.ui.theme.CradleBar

/**
 * The cradle bar's geometry for one variant, in dp, measured from the bar's
 * top edge. Pure so the layout rules can be unit tested:
 *
 * - every tab (and the centre label) shares one label line at the bottom;
 * - the raised circle sits in its own reserved slot, 2 × [shoulder] wide,
 *   which the side tabs never enter;
 * - with a centre label, the cradle (U), the active arc running through it
 *   and the circle's halo all end above that label line.
 *
 * Patient keeps the reference geometry (no label under the circle). The
 * labelled variants (staff, doctor) raise the circle and use a shallower
 * cradle, because the reference geometry runs the U and its orange arc
 * straight through a label placed on the shared line.
 */
data class CradleMetrics(
    /** Circle centre below the bar's top edge. */
    val sink: Float,
    /** Gap between the circle and the cradle around it. */
    val gap: Float,
) {
    val radius: Float get() = CradleBar.CENTER_SIZE / 2 + gap
    /** Where the top edge starts curving down, from the centre. */
    val shoulder: Float get() = radius + 12f
    /** Deepest point of the U contour. */
    val uBottom: Float get() = sink + radius
    /** Lowest pixel of the active arc drawn just inside the U. */
    val arcBottom: Float get() = uBottom + 0.5f + CradleBar.INDICATOR_THICKNESS
    val ringRadius: Float get() = CradleBar.CENTER_SIZE / 2 + CradleBar.CENTER_RING_INSET
    val ringBottom: Float get() = sink + ringRadius
    /** How far the circle (with its ring) rises above the bar's top edge. */
    val protrusion: Float get() = ringRadius - sink
    /** Shoulder control point: never above the top edge, so the contour doesn't bulge. */
    val shoulderControlY: Float get() = maxOf(sink - 6f, 0f)

    companion object {
        /** Top of the shared label line. */
        const val LABEL_TOP = CradleBar.HEIGHT - CradleBar.LABEL_BOTTOM_PAD - CradleBar.LABEL_BOX
        /** Top of the tab icons (icon + gap + label stacked on the label line). */
        const val ICON_TOP = LABEL_TOP - CradleBar.ICON_LABEL_GAP - CradleBar.TAB_ICON

        /** Reference geometry (patient-bottom-navigation-reference.png). */
        val Reference = CradleMetrics(sink = 10f, gap = 8f)
        /** Circle raised 8dp and a 6dp (not 8dp) gap: U, arc and halo all clear the label line. */
        val Labelled = CradleMetrics(sink = 2f, gap = 6f)

        val MAX_PROTRUSION: Float = maxOf(Reference.protrusion, Labelled.protrusion)
    }
}
