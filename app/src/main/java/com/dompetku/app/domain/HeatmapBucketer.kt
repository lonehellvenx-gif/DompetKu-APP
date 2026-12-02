package com.dompetku.app.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

enum class HeatmapMode(val wireKey: String) {
    EXPENSE("expense"),
    INCOME("income"),
    NET("net");

    companion object {
        fun fromWireKey(key: String?): HeatmapMode = when (key?.lowercase()?.trim()) {
            "income" -> INCOME
            "net" -> NET
            else -> EXPENSE
        }
    }
}

data class HeatmapDayValue(
    val dateIso: String,
    val expense: Long,
    val income: Long
) {
    fun valueFor(mode: HeatmapMode): Long = when (mode) {
        HeatmapMode.EXPENSE -> expense.coerceAtLeast(0L)
        HeatmapMode.INCOME -> income.coerceAtLeast(0L)
        HeatmapMode.NET -> income - expense
    }
}

data class HeatmapCellBucket(
    val dateIso: String,
    val rawValue: Long,
    /**
     * Intensity level:
     * 0 = zero / no data (distinct neutral empty cell)
     * 1..4 = low -> high intensity
     */
    val level: Int,
    /**
     * Sign tone for color ramp selection:
     * EXPENSE mode -> NEGATIVE (red gradient)
     * INCOME mode  -> POSITIVE (green gradient)
     * NET mode     -> POSITIVE if rawValue > 0, NEGATIVE if rawValue < 0, NEUTRAL if 0
     */
    val tone: SignTone,
    val compactLabel: String
)

data class HeatmapBucketResult(
    val mode: HeatmapMode,
    val cells: List<HeatmapCellBucket>,
    val minPositiveMagnitude: Long,
    val maxPositiveMagnitude: Long,
    val thresholds: List<Long>
)

/**
 * Pure outlier-resistant intensity bucketer for the Calendar Heatmap (Work Item [4]).
 *
 * Uses quantile-based cutoffs (25th, 50th, 75th percentiles of non-zero magnitudes) blended with
 * square-root scaling fallback on small sample sizes (< 4 distinct non-zero magnitudes), so a single
 * huge outlier (e.g. rent or monthly salary) never washes out ordinary daily activity.
 */
object HeatmapBucketer {

    fun bucket(
        days: List<HeatmapDayValue>,
        mode: HeatmapMode
    ): HeatmapBucketResult {
        val rawValues = days.map { it.dateIso to it.valueFor(mode) }
        val nonZeroMags = rawValues
            .map { abs(it.second) }
            .filter { it > 0L }
            .sorted()

        if (nonZeroMags.isEmpty()) {
            val emptyCells = rawValues.map { (dateIso, v) ->
                HeatmapCellBucket(
                    dateIso = dateIso,
                    rawValue = v,
                    level = 0,
                    tone = SignTone.NEUTRAL,
                    compactLabel = ""
                )
            }
            return HeatmapBucketResult(
                mode = mode,
                cells = emptyCells,
                minPositiveMagnitude = 0L,
                maxPositiveMagnitude = 0L,
                thresholds = emptyList()
            )
        }

        val minMag = nonZeroMags.first()
        val maxMag = nonZeroMags.last()
        val distinctCount = nonZeroMags.distinct().size

        // Quantile cutoffs when enough distinct points exist; sqrt scaling when dataset is small/flat
        val useQuantiles = distinctCount >= 4
        val q25 = percentile(nonZeroMags, 0.25)
        val q50 = percentile(nonZeroMags, 0.50)
        val q75 = percentile(nonZeroMags, 0.75)

        val cells = rawValues.map { (dateIso, rawVal) ->
            val mag = abs(rawVal)
            val level = if (mag == 0L) {
                0
            } else if (minMag == maxMag) {
                2 // single uniform magnitude -> medium level so it stands out cleanly from empty (0)
            } else if (useQuantiles) {
                when {
                    mag <= q25 -> 1
                    mag <= q50 -> 2
                    mag <= q75 -> 3
                    else -> 4
                }
            } else {
                // Sqrt-normalized scaling into 1..4
                val sqrtMin = sqrt(minMag.toDouble())
                val sqrtMax = sqrt(maxMag.toDouble())
                val ratio = ((sqrt(mag.toDouble()) - sqrtMin) / (sqrtMax - sqrtMin)).coerceIn(0.0, 1.0)
                when {
                    ratio < 0.25 -> 1
                    ratio < 0.50 -> 2
                    ratio < 0.75 -> 3
                    else -> 4
                }
            }

            val tone = when {
                mag == 0L -> SignTone.NEUTRAL
                mode == HeatmapMode.EXPENSE -> SignTone.NEGATIVE
                mode == HeatmapMode.INCOME -> SignTone.POSITIVE
                else -> if (rawVal > 0L) SignTone.POSITIVE else SignTone.NEGATIVE
            }

            val compact = if (mag == 0L) {
                ""
            } else if (mode == HeatmapMode.NET) {
                CompactCurrencyFormatter.format(rawVal, includeCurrencyPrefix = false, showPlusSign = true)
            } else {
                CompactCurrencyFormatter.format(mag, includeCurrencyPrefix = false, showPlusSign = false)
            }

            HeatmapCellBucket(
                dateIso = dateIso,
                rawValue = rawVal,
                level = level,
                tone = tone,
                compactLabel = compact
            )
        }

        val thresholds = if (useQuantiles) listOf(q25, q50, q75, maxMag) else listOf(minMag, maxMag)
        return HeatmapBucketResult(
            mode = mode,
            cells = cells,
            minPositiveMagnitude = minMag,
            maxPositiveMagnitude = maxMag,
            thresholds = thresholds
        )
    }

    internal fun percentile(sortedValues: List<Long>, p: Double): Long {
        if (sortedValues.isEmpty()) return 0L
        if (sortedValues.size == 1) return sortedValues[0]
        val clamped = p.coerceIn(0.0, 1.0)
        val pos = clamped * (sortedValues.size - 1)
        val lo = floor(pos).toInt()
        val hi = ceil(pos).toInt()
        if (lo == hi) return sortedValues[lo]
        val frac = pos - lo
        return Math.round(sortedValues[lo] + frac * (sortedValues[hi] - sortedValues[lo]))
    }
}
