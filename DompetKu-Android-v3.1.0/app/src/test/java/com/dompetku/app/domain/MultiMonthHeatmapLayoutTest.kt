package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MultiMonthHeatmapLayoutTest {

    @Test
    fun modeSelection_switchesOnlyForRangesOverOneMonth() {
        assertFalse(MultiMonthHeatmapLayout.shouldUseMultiMonthMode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "monthly"))
        assertFalse(MultiMonthHeatmapLayout.shouldUseMultiMonthMode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), "custom"))
        assertTrue(MultiMonthHeatmapLayout.shouldUseMultiMonthMode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 5), "custom"))
        assertTrue(MultiMonthHeatmapLayout.shouldUseMultiMonthMode(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31), "three_months"))
        assertTrue(MultiMonthHeatmapLayout.shouldUseMultiMonthMode(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "yearly"))
    }

    @Test
    fun fullYearLayout_builds53WeekColumnsWith7WeekdayRows_quantileLevels_andLazyWindowing() {
        val totals = mapOf(
            "2026-01-05" to (20_000L to 0L),
            "2026-03-10" to (75_000L to 0L),
            "2026-06-15" to (250_000L to 0L),
            "2026-09-20" to (900_000L to 0L),
            "2026-12-02" to (2_500_000L to 0L)
        )
        val grid = MultiMonthHeatmapLayout.build(
            startDate = LocalDate.of(2026, 1, 1),
            endDate = LocalDate.of(2026, 12, 31),
            dailyTotals = totals,
            mode = HeatmapMode.EXPENSE
        )
        assertEquals(365, grid.totalDays)
        assertTrue("Expected 52-54 week columns, got ${grid.columns.size}", grid.columns.size in 52..54)
        grid.columns.forEach { col -> assertEquals(7, col.cells.size) }

        val nonNullCells = grid.columns.flatMap { it.cells }.filterNotNull()
        assertEquals(365, nonNullCells.size)
        val levels = nonNullCells.map { it.level }.toSet()
        assertTrue(0 in levels && 4 in levels)
        assertTrue(grid.columns.count { it.monthLabel != null } >= 10)

        // Lazy horizontal windowing renders only a subset of the 53 columns
        val win = MultiMonthHeatmapLayout.visibleColumnRange(
            totalColumns = grid.columns.size,
            scrollLeftPx = 180.0,
            viewportWidthPx = 300.0,
            columnStridePx = 18.0,
            overscanColumns = 4
        )
        assertEquals(6, win.first)
        assertTrue(win.last < grid.columns.size)
        assertTrue(win.count() < grid.columns.size)
    }
}
