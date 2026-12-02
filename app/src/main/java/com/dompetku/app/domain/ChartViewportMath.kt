package com.dompetku.app.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

data class ChartViewportState(
    val zoomScale: Double = 1.0,
    /**
     * Normalized start offset of the visible window in [0.0, 1.0 - visibleFraction].
     */
    val panOffset: Double = 0.0
) {
    val isZoomed: Boolean get() = zoomScale > 1.001
    val visibleFraction: Double get() = 1.0 / zoomScale.coerceAtLeast(1.0)
}

data class VisibleIndexWindow(
    val startIndex: Int,
    val endIndexInclusive: Int
) {
    val count: Int get() = if (endIndexInclusive >= startIndex) (endIndexInclusive - startIndex + 1) else 0
}

data class YAxisBounds(
    val minValue: Long,
    val maxValue: Long
)

data class SeriesPoint(
    val index: Int,
    val label: String,
    val value: Long
)

/**
 * Pure math engine for Custom-period chart Zoom/Pan (Work Item [16]),
 * windowed peak-preserving downsampling (60 fps for 1-3 years of daily data),
 * and collision-free value label selection (Work Item [5]).
 */
object ChartViewportMath {

    const val MIN_ZOOM = 1.0
    const val MAX_ZOOM = 10.0

    fun clampZoom(scale: Double): Double = scale.coerceIn(MIN_ZOOM, MAX_ZOOM)

    fun maxPanOffset(zoomScale: Double): Double {
        val clamped = clampZoom(zoomScale)
        return (1.0 - (1.0 / clamped)).coerceAtLeast(0.0)
    }

    fun clampPan(panOffset: Double, zoomScale: Double): Double {
        return panOffset.coerceIn(0.0, maxPanOffset(zoomScale))
    }

    fun applyPan(state: ChartViewportState, deltaNormalized: Double): ChartViewportState {
        if (!state.isZoomed) return ChartViewportState(MIN_ZOOM, 0.0)
        val nextPan = clampPan(state.panOffset + deltaNormalized, state.zoomScale)
        return state.copy(panOffset = nextPan)
    }

    /**
     * Zooms by [scaleFactor] keeping the data point at [anchorFraction] (0.0 = left edge, 1.0 = right edge)
     * visually fixed under the user's pinch center.
     */
    fun zoomAroundAnchor(
        state: ChartViewportState,
        scaleFactor: Double,
        anchorFraction: Double = 0.5
    ): ChartViewportState {
        val clampedAnchor = anchorFraction.coerceIn(0.0, 1.0)
        val oldScale = clampZoom(state.zoomScale)
        val newScale = clampZoom(oldScale * scaleFactor)
        val oldVis = 1.0 / oldScale
        val newVis = 1.0 / newScale
        val dataAnchor = state.panOffset + clampedAnchor * oldVis
        val rawNewPan = dataAnchor - clampedAnchor * newVis
        return ChartViewportState(
            zoomScale = newScale,
            panOffset = clampPan(rawNewPan, newScale)
        )
    }

    fun reset(): ChartViewportState = ChartViewportState(MIN_ZOOM, 0.0)

    fun computeVisibleWindow(totalPoints: Int, state: ChartViewportState): VisibleIndexWindow {
        if (totalPoints <= 0) return VisibleIndexWindow(0, -1)
        if (totalPoints == 1) return VisibleIndexWindow(0, 0)

        val scale = clampZoom(state.zoomScale)
        val pan = clampPan(state.panOffset, scale)
        val visFrac = 1.0 / scale
        val startFrac = pan
        val endFrac = (pan + visFrac).coerceAtMost(1.0)

        val startIdx = floor(startFrac * (totalPoints - 1)).toInt().coerceIn(0, totalPoints - 1)
        val endIdx = ceil(endFrac * (totalPoints - 1)).toInt().coerceIn(startIdx, totalPoints - 1)
        return VisibleIndexWindow(startIdx, endIdx)
    }

    /**
     * Dynamically recomputes Y-axis bounds strictly for the currently visible window.
     */
    fun computeYAxisBounds(visibleValues: List<Long>, includeZero: Boolean = true): YAxisBounds {
        if (visibleValues.isEmpty()) return YAxisBounds(0L, 1L)
        var lo = visibleValues.min()
        var hi = visibleValues.max()
        if (includeZero) {
            lo = min(lo, 0L)
            hi = max(hi, 0L)
        }
        if (lo == hi) {
            val pad = max(1L, abs(hi) / 5L)
            return YAxisBounds(if (includeZero && lo >= 0L) 0L else lo - pad, hi + pad)
        }
        val span = hi - lo
        val headroom = max(1L, (span * 0.12).toLong())
        val finalMin = if (includeZero && lo == 0L) 0L else lo - headroom
        return YAxisBounds(finalMin, hi + headroom)
    }

    /**
     * Peak-preserving bucket downsampler so dense ranges (e.g. 365-1095 daily points)
     * render smoothly at 60 fps while preserving first, last, and local min/max extrema.
     */
    fun downsamplePeakPreserving(points: List<SeriesPoint>, maxOutputPoints: Int): List<SeriesPoint> {
        if (maxOutputPoints < 4 || points.size <= maxOutputPoints) return points
        val out = ArrayList<SeriesPoint>(maxOutputPoints)
        out.add(points.first())

        val inner = points.subList(1, points.size - 1)
        val bucketCount = ((maxOutputPoints - 2) / 2).coerceAtLeast(1)
        val bucketSize = inner.size.toDouble() / bucketCount.toDouble()

        for (b in 0 until bucketCount) {
            val s = floor(b * bucketSize).toInt().coerceIn(0, inner.size - 1)
            val e = floor((b + 1) * bucketSize).toInt().coerceIn(s + 1, inner.size)
            var minPt = inner[s]
            var maxPt = inner[s]
            for (i in s until e) {
                val pt = inner[i]
                if (pt.value < minPt.value) minPt = pt
                if (pt.value > maxPt.value) maxPt = pt
            }
            if (minPt.index == maxPt.index) {
                out.add(minPt)
            } else if (minPt.index < maxPt.index) {
                out.add(minPt)
                out.add(maxPt)
            } else {
                out.add(maxPt)
                out.add(minPt)
            }
        }
        out.add(points.last())
        return out
    }

    /**
     * Collision-free value label selector (Work Item [5]).
     * Always prioritizes: 1) global max, 2) global min (if distinct), 3) last point,
     * then fills remaining points that have at least [minSpacingPx] horizontal separation.
     */
    fun selectNonOverlappingLabelIndices(
        values: List<Long>,
        xCoordsPx: List<Double>,
        minSpacingPx: Double = 36.0
    ): Set<Int> {
        val n = min(values.size, xCoordsPx.size)
        if (n == 0) return emptySet()

        val chosen = linkedSetOf<Int>()
        val chosenXs = mutableListOf<Double>()

        fun tryAdd(idx: Int): Boolean {
            if (idx !in 0 until n || idx in chosen) return false
            val x = xCoordsPx[idx]
            if (chosenXs.any { abs(it - x) < minSpacingPx }) return false
            chosen.add(idx)
            chosenXs.add(x)
            return true
        }

        // Priority 1: global max
        var maxIdx = 0
        var minIdx = 0
        for (i in 1 until n) {
            if (values[i] > values[maxIdx]) maxIdx = i
            if (values[i] < values[minIdx]) minIdx = i
        }
        tryAdd(maxIdx)
        // Priority 2: last point
        tryAdd(n - 1)
        // Priority 3: global min (if non-zero or meaningfully distinct)
        if (minIdx != maxIdx && values[minIdx] != values[maxIdx]) {
            tryAdd(minIdx)
        }
        // Priority 4: fill remaining points left-to-right where space permits
        for (i in 0 until n) {
            if (values[i] != 0L) {
                tryAdd(i)
            }
        }
        return chosen
    }
}
