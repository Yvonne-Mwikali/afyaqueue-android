package com.afyaqueue.app.navigation

import com.afyaqueue.app.ui.theme.CradleBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The raised centre control and its cradle never reach a tab label. */
class CradleGeometryTest {
    private val labelled = CradleMetrics.Labelled
    private val reference = CradleMetrics.Reference

    @Test fun `labelled variants keep cradle, active arc and halo above the label line`() {
        assertTrue(labelled.uBottom < CradleMetrics.LABEL_TOP)
        assertTrue(labelled.arcBottom <= CradleMetrics.LABEL_TOP)
        assertTrue(labelled.ringBottom <= CradleMetrics.LABEL_TOP)
    }

    @Test fun `staff and doctor use the labelled geometry, patient the reference`() {
        assertEquals(labelled, CradleStyle.Staff.metrics)
        assertEquals(labelled, CradleStyle.Doctor.metrics)
        assertEquals(reference, CradleStyle.Patient.metrics)
        assertTrue(!CradleStyle.Patient.centerLabel)
    }

    @Test fun `the circle stays inside its reserved slot and the contour never bulges up`() {
        listOf(reference, labelled).forEach { m ->
            assertTrue(m.ringRadius <= m.shoulder)
            assertTrue(m.shoulderControlY >= 0f)
            assertTrue(m.protrusion <= CradleMetrics.MAX_PROTRUSION)
        }
    }

    @Test fun `icons clear the top-edge indicator`() {
        // Icon lift is 2dp; the edge indicator is drawn ~4dp deep.
        assertTrue(CradleMetrics.ICON_TOP - 2f > CradleBar.INDICATOR_THICKNESS + 0.5f)
    }

    private fun assertSlotsClearCentre(left: List<String>, right: List<String>, weights: List<Float>, m: CradleMetrics) {
        val width = 328f // 360dp phone minus side margins
        val cx = width / 2
        val slots = tabSlots(width, m.shoulder, left, right, weights)
        assertEquals(left.size + right.size, slots.size)
        slots.forEach { (route, s) ->
            val l = s.x - s.width / 2
            val r = s.x + s.width / 2
            assertTrue("$route enters the centre slot", r <= cx - m.shoulder + 0.01f || l >= cx + m.shoulder - 0.01f)
            assertTrue("$route outside the bar", l >= -0.01f && r <= width + 0.01f)
        }
        val sorted = slots.map { it.second }.sortedBy { it.x }
        sorted.zipWithNext().forEach { (a, b) -> assertTrue(a.x + a.width / 2 <= b.x - b.width / 2 + 0.01f) }
        assertEquals(width - 2 * m.shoulder, slots.sumOf { it.second.width.toDouble() }.toFloat(), 0.01f)
    }

    @Test fun `slots for every workspace leave the centre slot free`() {
        assertSlotsClearCentre(listOf("home", "appointments"), listOf("queue", "profile"), CradleStyle.Patient.sideWeights, reference)
        assertSlotsClearCentre(listOf("overview", "patients"), listOf("services", "settings"), CradleStyle.Staff.sideWeights, labelled)
        // Doctor: two tabs left of My Queue, one right.
        assertSlotsClearCentre(listOf("today", "schedule"), listOf("profile"), CradleStyle.Doctor.sideWeights, labelled)
    }
}
