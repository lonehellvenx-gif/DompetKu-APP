package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapBucketerTest {

    @Test
    fun zeroDaysAreDistinctLevelZero_andOutlierDoesNotWashOutNormalDays() {
        val days = listOf(
            HeatmapDayValue("2026-11-01", expense = 0L, income = 0L),
            HeatmapDayValue("2026-11-02", expense = 15_000L, income = 0L),
            HeatmapDayValue("2026-11-03", expense = 30_000L, income = 0L),
            HeatmapDayValue("2026-11-04", expense = 60_000L, income = 0L),
            HeatmapDayValue("2026-11-05", expense = 120_000L, income = 0L),
            HeatmapDayValue("2026-11-06", expense = 180_000L, income = 0L),
            HeatmapDayValue("2026-11-07", expense = 250_000L, income = 0L),
            HeatmapDayValue("2026-11-08", expense = 10_000_000L, income = 0L) // huge outlier
        )

        val result = HeatmapBucketer.bucket(days, HeatmapMode.EXPENSE)
        assertEquals(0, result.cells[0].level)
        assertEquals(SignTone.NEUTRAL, result.cells[0].tone)
        assertEquals("", result.cells[0].compactLabel)

        // Normal days must span multiple gradient levels (not all crushed into level 1 by the 10M outlier!)
        val normalLevels = result.cells.subList(1, 7).map { it.level }.toSet()
        assertTrue("Expected at least 3 distinct levels among normal days, got $normalLevels", normalLevels.size >= 3)
        assertEquals(4, result.cells.last().level)
        assertEquals("10jt", result.cells.last().compactLabel)
        assertEquals(SignTone.NEGATIVE, result.cells.last().tone)
    }

    @Test
    fun incomeMode_usesPositiveTone_andNetMode_divergesBySign() {
        val days = listOf(
            HeatmapDayValue("2026-11-01", expense = 0L, income = 500_000L),
            HeatmapDayValue("2026-11-02", expense = 200_000L, income = 0L),
            HeatmapDayValue("2026-11-03", expense = 100_000L, income = 100_000L)
        )

        val incRes = HeatmapBucketer.bucket(days, HeatmapMode.INCOME)
        assertEquals(SignTone.POSITIVE, incRes.cells[0].tone)
        assertTrue(incRes.cells[0].level > 0)
        assertEquals(0, incRes.cells[1].level)

        val netRes = HeatmapBucketer.bucket(days, HeatmapMode.NET)
        assertEquals(SignTone.POSITIVE, netRes.cells[0].tone)
        assertEquals("+500rb", netRes.cells[0].compactLabel)
        assertEquals(SignTone.NEGATIVE, netRes.cells[1].tone)
        assertEquals("-200rb", netRes.cells[1].compactLabel)
        assertEquals(0, netRes.cells[2].level)
        assertEquals(SignTone.NEUTRAL, netRes.cells[2].tone)
    }
}
