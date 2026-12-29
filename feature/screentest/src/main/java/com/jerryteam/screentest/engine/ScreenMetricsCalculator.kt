package com.jerryteam.screentest.engine

import kotlin.math.max
import kotlin.math.min

/**
 * Snapshot of live frame rate & pacing statistics computed from Choreographer timestamps.
 */
data class FrameRateSnapshot(
    val currentFps: Double = 0.0,
    val averageFrameTimeMs: Double = 0.0,
    val lastFrameTimeMs: Double = 0.0,
    val minFps: Double = 0.0,
    val maxFps: Double = 0.0,
    val droppedFrames: Int = 0,
    val sampleCount: Int = 0
)

/**
 * Pure Kotlin rolling frame-rate & frame-time analyzer driven by nanosecond frame timestamps.
 */
class FrameRateAnalyzer(
    private val windowSize: Int = 60,
    private val targetRefreshRateHz: Double = 60.0
) {
    private val frameDeltasNanos = ArrayDeque<Long>(windowSize + 1)
    private var lastFrameTimeNanos: Long = -1L
    private var minFps: Double = Double.POSITIVE_INFINITY
    private var maxFps: Double = 0.0
    private var droppedFrames: Int = 0
    private var totalIntervals: Int = 0

    fun onFrame(frameTimeNanos: Long): FrameRateSnapshot {
        if (lastFrameTimeNanos < 0L) {
            lastFrameTimeNanos = frameTimeNanos
            return snapshot()
        }

        val deltaNanos = frameTimeNanos - lastFrameTimeNanos
        lastFrameTimeNanos = frameTimeNanos

        // Ignore zero, negative, or absurdly large (> 2 s pause) gaps.
        if (deltaNanos <= 0L || deltaNanos > MAX_VALID_DELTA_NANOS) {
            return snapshot()
        }

        if (frameDeltasNanos.size >= windowSize) {
            frameDeltasNanos.removeFirst()
        }
        frameDeltasNanos.addLast(deltaNanos)
        totalIntervals++

        val instantFps = NANOS_PER_SECOND / deltaNanos.toDouble()
        minFps = min(minFps, instantFps)
        maxFps = max(maxFps, instantFps)

        val expectedFrameNanos = NANOS_PER_SECOND / max(targetRefreshRateHz, 1.0)
        if (deltaNanos > expectedFrameNanos * JANK_THRESHOLD_MULTIPLIER) {
            droppedFrames++
        }

        return snapshot()
    }

    fun snapshot(): FrameRateSnapshot {
        if (frameDeltasNanos.isEmpty()) {
            return FrameRateSnapshot()
        }

        var sumNanos = 0L
        for (delta in frameDeltasNanos) {
            sumNanos += delta
        }
        val avgDeltaNanos = sumNanos.toDouble() / frameDeltasNanos.size
        val currentFps = if (avgDeltaNanos > 0.0) NANOS_PER_SECOND / avgDeltaNanos else 0.0
        val avgFrameTimeMs = avgDeltaNanos / NANOS_PER_MILLI
        val lastFrameTimeMs = frameDeltasNanos.last().toDouble() / NANOS_PER_MILLI

        return FrameRateSnapshot(
            currentFps = currentFps,
            averageFrameTimeMs = avgFrameTimeMs,
            lastFrameTimeMs = lastFrameTimeMs,
            minFps = if (minFps.isFinite()) minFps else 0.0,
            maxFps = maxFps,
            droppedFrames = droppedFrames,
            sampleCount = totalIntervals
        )
    }

    fun reset() {
        frameDeltasNanos.clear()
        lastFrameTimeNanos = -1L
        minFps = Double.POSITIVE_INFINITY
        maxFps = 0.0
        droppedFrames = 0
        totalIntervals = 0
    }

    companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val NANOS_PER_MILLI = 1_000_000.0
        const val MAX_VALID_DELTA_NANOS = 2_000_000_000L
        const val JANK_THRESHOLD_MULTIPLIER = 1.5
    }
}

data class InsetEdges(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
)

data class CutoutRectBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = max(0, right - left)
    val height: Int get() = max(0, bottom - top)
}

data class SafeAreaBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = max(0, right - left)
    val height: Int get() = max(0, bottom - top)
}

object SafeAreaCalculator {
    fun pxToDp(px: Int, density: Float): Float {
        if (density <= 0f) return 0f
        return px / density
    }

    fun combineInsets(vararg insets: InsetEdges): InsetEdges {
        var left = 0
        var top = 0
        var right = 0
        var bottom = 0
        for (edge in insets) {
            left = max(left, max(0, edge.left))
            top = max(top, max(0, edge.top))
            right = max(right, max(0, edge.right))
            bottom = max(bottom, max(0, edge.bottom))
        }
        return InsetEdges(left = left, top = top, right = right, bottom = bottom)
    }

    fun computeSafeArea(
        screenWidthPx: Int,
        screenHeightPx: Int,
        statusBar: InsetEdges,
        navBar: InsetEdges,
        cutout: InsetEdges
    ): SafeAreaBounds {
        val safeW = max(0, screenWidthPx)
        val safeH = max(0, screenHeightPx)
        val combined = combineInsets(statusBar, navBar, cutout)
        val left = min(combined.left, safeW)
        val top = min(combined.top, safeH)
        val right = max(left, safeW - combined.right)
        val bottom = max(top, safeH - combined.bottom)
        return SafeAreaBounds(left = left, top = top, right = right, bottom = bottom)
    }

    fun computeSafeAreaCoveragePercent(
        screenWidthPx: Int,
        screenHeightPx: Int,
        safeArea: SafeAreaBounds
    ): Float {
        val totalArea = screenWidthPx.toLong() * screenHeightPx.toLong()
        if (totalArea <= 0L) return 0f
        val safeAreaPixels = safeArea.width.toLong() * safeArea.height.toLong()
        return ((safeAreaPixels.toDouble() / totalArea.toDouble()) * 100.0)
            .toFloat()
            .coerceIn(0f, 100f)
    }
}
