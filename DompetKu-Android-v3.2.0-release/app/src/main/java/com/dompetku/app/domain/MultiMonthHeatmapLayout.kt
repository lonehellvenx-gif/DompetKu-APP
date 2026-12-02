package com.dompetku.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor

data class ContribHeatmapCell(
    val dateIso: String,
    val dayOfMonth: Int,
    val monthValue: Int,
    val year: Int,
    val rowIndex: Int, // 0 = Min (Sunday) .. 6 = Sab (Saturday)
    val level: Int,    // 0..4 quantile bucket
    val expense: Long,
    val income: Long,
    val value: Long
)

data class ContribWeekColumn(
    val columnIndex: Int,
    val monthLabel: String?, // non-null when a new month starts in this column (collision-guarded)
    val cells: List<ContribHeatmapCell?> // always size 7 (index 0..6 for Min..Sab)
)

data class ContribHeatmapGrid(
    val columns: List<ContribWeekColumn>,
    val totalDays: Int,
    val minPositive: Long,
    val maxPositive: Long
)

/**
 * Contribution-graph layout engine for ranges > 1 month (T10):
 * - Weeks as columns x 7 weekday rows (Min..Sab).
 * - Uses quantile-based 5-level bucketing (0..4) from [HeatmapBucketer].
 * - Provides lazy horizontal column windowing for full-year rendering.
 */
object MultiMonthHeatmapLayout {

    const val SINGLE_MONTH_MAX_DAYS = 31L

    fun shouldUseMultiMonthMode(
        startDate: LocalDate,
        endDate: LocalDate,
        timeframe: String
    ): Boolean {
        val tf = timeframe.trim().lowercase()
        if (tf == "three_months" || tf == "yearly") return true
        val spanDays = ChronoUnit.DAYS.between(startDate, endDate) + 1L
        return spanDays > SINGLE_MONTH_MAX_DAYS
    }

    fun sundayBasedRow(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 3
        DayOfWeek.THURSDAY -> 4
        DayOfWeek.FRIDAY -> 5
        DayOfWeek.SATURDAY -> 6
    }

    fun build(
        startDate: LocalDate,
        endDate: LocalDate,
        dailyTotals: Map<String, Pair<Long, Long>>, // iso -> (expense, income)
        mode: HeatmapMode = HeatmapMode.EXPENSE
    ): ContribHeatmapGrid {
        val safeEnd = if (endDate.isBefore(startDate)) startDate else endDate
        val dayValues = mutableListOf<HeatmapDayValue>()
        val dates = mutableListOf<LocalDate>()
        var cursor = startDate
        var guard = 0
        while (!cursor.isAfter(safeEnd) && guard++ < 1200) {
            val iso = cursor.toString()
            val pair = dailyTotals[iso] ?: (0L to 0L)
            dayValues.add(HeatmapDayValue(iso, expense = pair.first, income = pair.second))
            dates.add(cursor)
            cursor = cursor.plusDays(1)
        }

        val bucketed = HeatmapBucketer.bucket(dayValues, mode)
        val bucketByIso = bucketed.cells.associateBy { it.dateIso }

        val columns = mutableListOf<ContribWeekColumn>()
        var currentSlots = arrayOfNulls<ContribHeatmapCell>(7)
        var lastLabeledMonthKey: String? = null
        var lastLabelCol = -10

        fun flushColumn(colIdx: Int) {
            val firstValid = currentSlots.firstOrNull { it != null }
            var label: String? = null
            if (firstValid != null) {
                val monthKey = "${firstValid.year}-${firstValid.monthValue}"
                val dayOneCell = currentSlots.firstOrNull { it != null && it.dayOfMonth == 1 }
                val targetCell = dayOneCell ?: if (colIdx == 0) firstValid else null
                if (targetCell != null) {
                    val tKey = "${targetCell.year}-${targetCell.monthValue}"
                    if (tKey != lastLabeledMonthKey && (colIdx - lastLabelCol) >= 2) {
                        label = IndonesianDateFormatter.shortMonth(targetCell.monthValue)
                        lastLabeledMonthKey = tKey
                        lastLabelCol = colIdx
                    }
                } else if (monthKey != lastLabeledMonthKey && (colIdx - lastLabelCol) >= 3) {
                    label = IndonesianDateFormatter.shortMonth(firstValid.monthValue)
                    lastLabeledMonthKey = monthKey
                    lastLabelCol = colIdx
                }
            }
            columns.add(ContribWeekColumn(colIdx, label, currentSlots.toList()))
            currentSlots = arrayOfNulls(7)
        }

        for (d in dates) {
            val row = sundayBasedRow(d.dayOfWeek)
            if (row == 0 && currentSlots.any { it != null }) {
                flushColumn(columns.size)
            }
            val iso = d.toString()
            val pair = dailyTotals[iso] ?: (0L to 0L)
            val b = bucketByIso[iso]
            currentSlots[row] = ContribHeatmapCell(
                dateIso = iso,
                dayOfMonth = d.dayOfMonth,
                monthValue = d.monthValue,
                year = d.year,
                rowIndex = row,
                level = b?.level ?: 0,
                expense = pair.first,
                income = pair.second,
                value = b?.rawValue ?: 0L
            )
        }
        if (currentSlots.any { it != null }) {
            flushColumn(columns.size)
        }

        return ContribHeatmapGrid(
            columns = columns,
            totalDays = dates.size,
            minPositive = bucketed.minPositiveMagnitude,
            maxPositive = bucketed.maxPositiveMagnitude
        )
    }

    /**
     * Lazy horizontal viewport column window for smooth full-year rendering.
     */
    fun visibleColumnRange(
        totalColumns: Int,
        scrollLeftPx: Double,
        viewportWidthPx: Double,
        columnStridePx: Double,
        overscanColumns: Int = 4
    ): IntRange {
        if (totalColumns <= 0 || columnStridePx <= 0.0) return IntRange.EMPTY
        val firstVis = floor(scrollLeftPx / columnStridePx).toInt()
        val lastVis = ceil((scrollLeftPx + viewportWidthPx) / columnStridePx).toInt()
        val start = (firstVis - overscanColumns).coerceIn(0, totalColumns - 1)
        val end = (lastVis + overscanColumns).coerceIn(start, totalColumns - 1)
        return start..end
    }
}
