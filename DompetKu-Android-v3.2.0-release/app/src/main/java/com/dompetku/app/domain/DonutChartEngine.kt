package com.dompetku.app.domain

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

data class DonutInputItem(
    val key: String,
    val label: String,
    val iconKey: String,
    val amount: Long,
    val colorToken: String = ""
)

data class DonutGroupedSlice(
    val key: String,
    val label: String,
    val iconKey: String,
    val amount: Long,
    val fraction: Double,
    val percentRounded: Int,
    val isOtherGroup: Boolean = false,
    val groupedItems: List<DonutInputItem> = emptyList(),
    val colorToken: String = ""
)

data class DonutArcSegment(
    val slice: DonutGroupedSlice,
    val startAngleDeg: Double,
    val sweepAngleDeg: Double,
    val endAngleDeg: Double
)

data class DonutTapOutcome(
    val nextSelectedKey: String?,
    val openOtherDetailSheet: Boolean
)

/**
 * Pure math engine for Donut charts (T7):
 * - Groups slices strictly below [OTHER_SLICE_THRESHOLD] (4%) into a single "Lainnya" slice.
 * - Computes exact cumulative start angles clamped to 360 deg with a constant gap ([SLICE_GAP_DEGREES])
 *   and ONE shared animation progress multiplier so adjacent slices NEVER overlap.
 * - Polar hit-testing via atan2 from center restricted to the ring band [innerRadius, outerRadius].
 */
object DonutChartEngine {
    const val OTHER_SLICE_THRESHOLD = 0.04
    const val SLICE_GAP_DEGREES = 1.8
    const val OTHER_SLICE_KEY = "__other__"
    const val OTHER_SLICE_LABEL = "Lainnya"
    const val OTHER_SLICE_ICON = "layers"

    fun groupSlices(
        items: List<DonutInputItem>,
        threshold: Double = OTHER_SLICE_THRESHOLD
    ): List<DonutGroupedSlice> {
        val positive = items.filter { it.amount > 0L }.sortedByDescending { it.amount }
        if (positive.isEmpty()) return emptyList()

        val total = positive.sumOf { it.amount }.toDouble()
        if (total <= 0.0) return emptyList()

        val major = mutableListOf<DonutGroupedSlice>()
        val minor = mutableListOf<DonutInputItem>()

        for (item in positive) {
            val frac = item.amount.toDouble() / total
            if (frac < threshold) {
                minor.add(item)
            } else {
                major.add(
                    DonutGroupedSlice(
                        key = item.key,
                        label = item.label,
                        iconKey = item.iconKey,
                        amount = item.amount,
                        fraction = frac,
                        percentRounded = (frac * 100.0).roundToInt(),
                        isOtherGroup = false,
                        groupedItems = emptyList(),
                        colorToken = item.colorToken
                    )
                )
            }
        }

        if (minor.isNotEmpty()) {
            val minorSum = minor.sumOf { it.amount }
            val minorFrac = minorSum.toDouble() / total
            major.add(
                DonutGroupedSlice(
                    key = OTHER_SLICE_KEY,
                    label = OTHER_SLICE_LABEL,
                    iconKey = OTHER_SLICE_ICON,
                    amount = minorSum,
                    fraction = minorFrac,
                    percentRounded = (minorFrac * 100.0).roundToInt(),
                    isOtherGroup = true,
                    groupedItems = minor,
                    colorToken = "var(--donut-others)"
                )
            )
        }
        return major
    }

    /**
     * Computes non-overlapping arc segments from exact cumulative fractions clamped to 360 deg.
     * Single 100% slice gets 0 gap and full 360 deg sweep.
     */
    fun computeArcs(
        slices: List<DonutGroupedSlice>,
        gapDegrees: Double = SLICE_GAP_DEGREES,
        animationProgress: Double = 1.0
    ): List<DonutArcSegment> {
        val valid = slices.filter { it.amount > 0L && it.fraction > 0.0 }
        if (valid.isEmpty()) return emptyList()

        val anim = animationProgress.coerceIn(0.0, 1.0)
        val totalFrac = valid.sumOf { it.fraction }.coerceAtLeast(1e-12)

        if (valid.size == 1) {
            val sweep = 360.0 * anim
            return listOf(DonutArcSegment(valid[0], 0.0, sweep, sweep))
        }

        val out = ArrayList<DonutArcSegment>(valid.size)
        var cumFrac = 0.0
        for (slice in valid) {
            val normFrac = slice.fraction / totalFrac
            val startDeg = (cumFrac * 360.0).coerceIn(0.0, 360.0)
            cumFrac = (cumFrac + normFrac).coerceAtMost(1.0)
            val nextStartDeg = (cumFrac * 360.0).coerceIn(startDeg, 360.0)
            val rawSweep = (nextStartDeg - startDeg).coerceAtLeast(0.0)
            val effectiveGap = min(gapDegrees.coerceAtLeast(0.0), rawSweep * 0.45)
            val gapStart = startDeg + effectiveGap / 2.0
            val sweep = ((rawSweep - effectiveGap).coerceAtLeast(0.0)) * anim
            val endDeg = (gapStart + sweep).coerceAtMost(360.0)
            out.add(DonutArcSegment(slice, gapStart, sweep, endDeg))
        }
        return out
    }

    /**
     * Computes inset arc radius so butt-capped stroke stays strictly inside outerRadius.
     */
    fun insetRadius(outerRadius: Double, strokeWidth: Double): Double {
        return (outerRadius - strokeWidth / 2.0).coerceAtLeast(1.0)
    }

    /**
     * Polar hit-testing via atan2 from center inside the ring band [innerRadius, outerRadius].
     * Coordinates: dx = tapX - centerX, dy = tapY - centerY (screen coordinates: +y down).
     * Angle 0 deg = 12 o'clock, increasing clockwise to 360 deg.
     */
    fun hitTest(
        dx: Double,
        dy: Double,
        innerRadius: Double,
        outerRadius: Double,
        arcs: List<DonutArcSegment>,
        gapToleranceDeg: Double = SLICE_GAP_DEGREES / 2.0 + 0.1
    ): DonutArcSegment? {
        if (arcs.isEmpty()) return null
        val dist = hypot(dx, dy)
        if (dist < innerRadius || dist > outerRadius) return null

        val rawDeg = Math.toDegrees(atan2(dy, dx)) + 90.0
        val angleDeg = ((rawDeg % 360.0) + 360.0) % 360.0

        // Direct hit inside arc sweep
        for (arc in arcs) {
            if (arc.sweepAngleDeg >= 359.999) return arc
            if (angleDeg >= arc.startAngleDeg && angleDeg <= arc.endAngleDeg) {
                return arc
            }
        }

        // Tolerance fallback for taps landing on the 1.8 deg inter-slice gap
        var best: DonutArcSegment? = null
        var bestDist = Double.MAX_VALUE
        for (arc in arcs) {
            val dStart = circularDistanceDeg(angleDeg, arc.startAngleDeg)
            val dEnd = circularDistanceDeg(angleDeg, arc.endAngleDeg)
            val d = min(dStart, dEnd)
            if (d <= gapToleranceDeg && d < bestDist) {
                bestDist = d
                best = arc
            }
        }
        return best
    }

    /**
     * R12 two-step selection state machine for Donut taps:
     * - Tapping null (empty space) deselects.
     * - First tap on "Lainnya" ONLY selects it (openOtherDetailSheet = false).
     * - Second tap on already-selected "Lainnya" keeps it selected and opens the detail sheet.
     * - Tapping any other slice selects it, or deselects if already selected.
     */
    fun resolveTapSelection(
        currentSelectedKey: String?,
        tappedSlice: DonutGroupedSlice?
    ): DonutTapOutcome {
        if (tappedSlice == null) {
            return DonutTapOutcome(nextSelectedKey = null, openOtherDetailSheet = false)
        }
        if (tappedSlice.isOtherGroup) {
            return if (currentSelectedKey == tappedSlice.key) {
                DonutTapOutcome(nextSelectedKey = tappedSlice.key, openOtherDetailSheet = true)
            } else {
                DonutTapOutcome(nextSelectedKey = tappedSlice.key, openOtherDetailSheet = false)
            }
        }
        val next = if (currentSelectedKey == tappedSlice.key) null else tappedSlice.key
        return DonutTapOutcome(nextSelectedKey = next, openOtherDetailSheet = false)
    }

    private fun circularDistanceDeg(a: Double, b: Double): Double {
        val diff = kotlin.math.abs(a - b) % 360.0
        return if (diff > 180.0) 360.0 - diff else diff
    }
}
