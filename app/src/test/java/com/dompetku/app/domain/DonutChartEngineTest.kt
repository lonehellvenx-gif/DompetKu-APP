package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DonutChartEngineTest {

    @Test
    fun groupsSlicesBelow4PercentIntoSingleLainnya_andSkipsZeroValues() {
        val items = listOf(
            DonutInputItem("c_kos", "Kos", "home", 600_000L),
            DonutInputItem("c_food", "Makanan", "utensils", 350_000L),
            DonutInputItem("c_zero", "Kosong", "tag", 0L),
            DonutInputItem("c_hair", "Potong Rambut", "scissors", 25_000L), // 2.5%
            DonutInputItem("c_water", "Galon", "droplet", 15_000L),         // 1.5%
            DonutInputItem("c_admin", "Admin", "receipt", 10_000L)          // 1.0%
        )
        val grouped = DonutChartEngine.groupSlices(items)
        assertEquals(3, grouped.size)
        assertEquals("c_kos", grouped[0].key)
        assertEquals("c_food", grouped[1].key)
        val other = grouped[2]
        assertTrue(other.isOtherGroup)
        assertEquals(DonutChartEngine.OTHER_SLICE_KEY, other.key)
        assertEquals(50_000L, other.amount)
        assertEquals(5, other.percentRounded)
        assertEquals(3, other.groupedItems.size)
        assertEquals(1_000_000L, grouped.sumOf { it.amount })
    }

    @Test
    fun angleMath_clampsTo360_neverOverlaps_handlesSingle100PercentAndManyTinySlices() {
        // Single 100% slice -> full 360 deg, zero gap
        val single = DonutChartEngine.groupSlices(listOf(DonutInputItem("c_1", "Satu", "tag", 5L)))
        val singleArcs = DonutChartEngine.computeArcs(single, animationProgress = 1.0)
        assertEquals(1, singleArcs.size)
        assertEquals(0.0, singleArcs[0].startAngleDeg, 0.001)
        assertEquals(360.0, singleArcs[0].sweepAngleDeg, 0.001)

        // Multi-slice -> strict non-overlap with 1.8 deg gap
        val multi = DonutChartEngine.groupSlices(
            listOf(
                DonutInputItem("a", "A", "tag", 500L),
                DonutInputItem("b", "B", "tag", 300L),
                DonutInputItem("c", "C", "tag", 200L)
            )
        )
        val arcs = DonutChartEngine.computeArcs(multi, animationProgress = 1.0)
        assertEquals(3, arcs.size)
        for (i in 0 until arcs.size - 1) {
            assertTrue("Overlap between $i and ${i + 1}", arcs[i].endAngleDeg < arcs[i + 1].startAngleDeg)
        }
        assertTrue(arcs.last().endAngleDeg <= 360.0)

        // Halfway animation scales all slices with one unified progress value
        val halfArcs = DonutChartEngine.computeArcs(multi, animationProgress = 0.5)
        assertEquals(arcs[0].sweepAngleDeg * 0.5, halfArcs[0].sweepAngleDeg, 0.001)
        assertEquals(arcs[1].sweepAngleDeg * 0.5, halfArcs[1].sweepAngleDeg, 0.001)

        // Edge case: 30 tiny equal slices (< 4% each) all group safely into single Lainnya 100% slice
        val many = (1..30).map { DonutInputItem("c_$it", "Cat $it", "tag", 10L) }
        val groupedMany = DonutChartEngine.groupSlices(many)
        assertEquals(1, groupedMany.size)
        assertTrue(groupedMany[0].isOtherGroup)
        assertEquals(30, groupedMany[0].groupedItems.size)
    }

    @Test
    fun polarHitTest_respectsRingBandAndQuadrantAngles() {
        val slices = DonutChartEngine.groupSlices(
            listOf(
                DonutInputItem("q1", "Q1", "tag", 250L), // 0..90 deg (top-right: +x, -y)
                DonutInputItem("q2", "Q2", "tag", 250L), // 90..180 deg (bottom-right: +x, +y)
                DonutInputItem("q3", "Q3", "tag", 250L), // 180..270 deg (bottom-left: -x, +y)
                DonutInputItem("q4", "Q4", "tag", 250L)  // 270..360 deg (top-left: -x, -y)
            )
        )
        val arcs = DonutChartEngine.computeArcs(slices)
        val innerR = 55.0
        val outerR = 90.0

        // Center hole & outside ring miss
        assertNull(DonutChartEngine.hitTest(0.0, 0.0, innerR, outerR, arcs))
        assertNull(DonutChartEngine.hitTest(100.0, 0.0, innerR, outerR, arcs))

        // Mid-ring taps in each quadrant hit exact slice
        val hit1 = DonutChartEngine.hitTest(50.0, -50.0, innerR, outerR, arcs)
        val hit2 = DonutChartEngine.hitTest(50.0, 50.0, innerR, outerR, arcs)
        val hit3 = DonutChartEngine.hitTest(-50.0, 50.0, innerR, outerR, arcs)
        val hit4 = DonutChartEngine.hitTest(-50.0, -50.0, innerR, outerR, arcs)
        assertNotNull(hit1); assertEquals("q1", hit1!!.slice.key)
        assertNotNull(hit2); assertEquals("q2", hit2!!.slice.key)
        assertNotNull(hit3); assertEquals("q3", hit3!!.slice.key)
        assertNotNull(hit4); assertEquals("q4", hit4!!.slice.key)
    }

    @Test
    fun lainnyaTwoStepTap_selectsFirst_opensSheetOnSecond_andEmptySpaceDeselects() {
        val grouped = DonutChartEngine.groupSlices(
            listOf(
                DonutInputItem("c_kos", "Kos", "home", 950_000L),
                DonutInputItem("c_hair", "Potong Rambut", "scissors", 25_000L),
                DonutInputItem("c_galon", "Galon", "droplet", 25_000L)
            )
        )
        val kos = grouped[0]
        val lainnya = grouped[1]
        assertTrue(lainnya.isOtherGroup)

        // 1st tap on Lainnya -> selects ONLY, does NOT open sheet
        val tap1 = DonutChartEngine.resolveTapSelection(null, lainnya)
        assertEquals(DonutChartEngine.OTHER_SLICE_KEY, tap1.nextSelectedKey)
        assertEquals(false, tap1.openOtherDetailSheet)

        // 2nd tap on already-selected Lainnya -> opens detail sheet
        val tap2 = DonutChartEngine.resolveTapSelection(tap1.nextSelectedKey, lainnya)
        assertEquals(DonutChartEngine.OTHER_SLICE_KEY, tap2.nextSelectedKey)
        assertEquals(true, tap2.openOtherDetailSheet)

        // Tapping another slice moves selection without opening Other sheet
        val tapOther = DonutChartEngine.resolveTapSelection(tap2.nextSelectedKey, kos)
        assertEquals("c_kos", tapOther.nextSelectedKey)
        assertEquals(false, tapOther.openOtherDetailSheet)

        // Tapping empty space deselects
        val tapEmpty = DonutChartEngine.resolveTapSelection(tapOther.nextSelectedKey, null)
        assertNull(tapEmpty.nextSelectedKey)
        assertEquals(false, tapEmpty.openOtherDetailSheet)
    }
}
