package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartViewportMathTest {

    @Test
    fun zoomClamp_andPanBoundsStayStrictlyInRange() {
        assertEquals(1.0, ChartViewportMath.clampZoom(0.2), 0.0001)
        assertEquals(10.0, ChartViewportMath.clampZoom(25.0), 0.0001)

        val s1 = ChartViewportMath.zoomAroundAnchor(ChartViewportState(1.0, 0.0), scaleFactor = 4.0, anchorFraction = 0.5)
        assertEquals(4.0, s1.zoomScale, 0.0001)
        assertTrue(s1.isZoomed)
        // Center anchor 0.5 -> visible fraction 0.25 -> panOffset = 0.5 - 0.125 = 0.375
        assertEquals(0.375, s1.panOffset, 0.0001)

        // Panning past left or right edges clamps cleanly
        val farLeft = ChartViewportMath.applyPan(s1, -5.0)
        assertEquals(0.0, farLeft.panOffset, 0.0001)

        val farRight = ChartViewportMath.applyPan(s1, 5.0)
        assertEquals(0.75, farRight.panOffset, 0.0001)

        val reset = ChartViewportMath.reset()
        assertFalse(reset.isZoomed)
        assertEquals(0.0, reset.panOffset, 0.0001)
    }

    @Test
    fun visibleWindow_andYAxisRescaleRecomputeForZoomedSlice() {
        val total = 100
        val zoomed = ChartViewportState(zoomScale = 5.0, panOffset = 0.2) // 0.20 .. 0.40 of 0..99
        val win = ChartViewportMath.computeVisibleWindow(total, zoomed)
        assertTrue(win.startIndex in 18..20)
        assertTrue(win.endIndexInclusive in 39..41)

        val yBounds = ChartViewportMath.computeYAxisBounds(listOf(100_000L, 250_000L, 180_000L), includeZero = true)
        assertEquals(0L, yBounds.minValue)
        assertTrue(yBounds.maxValue > 250_000L)
    }

    @Test
    fun downsamplePeakPreserving_handlesThreeYearsDailyData_andPreservesGlobalPeak() {
        val threeYears = (0 until 1095).map { i ->
            val v = if (i == 512) 9_999_000L else (i % 30) * 10_000L
            SeriesPoint(i, "D$i", v)
        }
        val sampled = ChartViewportMath.downsamplePeakPreserving(threeYears, maxOutputPoints = 60)
        assertTrue(sampled.size <= 62)
        assertEquals(0, sampled.first().index)
        assertEquals(1094, sampled.last().index)
        assertTrue("Global peak must survive downsampling", sampled.any { it.value == 9_999_000L })
    }

    @Test
    fun selectNonOverlappingLabelIndices_prioritizesPeakAndLast_andPreventsOverlap() {
        val values = listOf(10_000L, 50_000L, 900_000L, 40_000L, 60_000L, 200_000L)
        val xs = listOf(10.0, 20.0, 30.0, 40.0, 50.0, 120.0) // first 5 tightly packed within 40px
        val chosen = ChartViewportMath.selectNonOverlappingLabelIndices(values, xs, minSpacingPx = 36.0)

        assertTrue(2 in chosen) // global max (900k)
        assertTrue(5 in chosen) // last point (200k)
        assertFalse(1 in chosen) // too close to max (distance 10px < 36px)
        assertFalse(3 in chosen) // too close to max (distance 10px < 36px)
    }
}
