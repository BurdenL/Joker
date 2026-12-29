package com.jerryteam.screentest

import com.jerryteam.screentest.engine.CutoutRectBounds
import com.jerryteam.screentest.engine.FrameRateAnalyzer
import com.jerryteam.screentest.engine.InsetEdges
import com.jerryteam.screentest.engine.SafeAreaCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenMetricsCalculatorTest {

    @Test
    fun frameRateAnalyzer_steady60Hz_computesExpectedFpsAndFrameTime() {
        val analyzer = FrameRateAnalyzer(windowSize = 60, targetRefreshRateHz = 60.0)
        val intervalNanos = 16_666_667L // ~60 FPS
        var timestamp = 1_000_000_000L

        analyzer.onFrame(timestamp)
        var snap = analyzer.snapshot()
        assertEquals(0, snap.sampleCount)

        repeat(10) {
            timestamp += intervalNanos
            snap = analyzer.onFrame(timestamp)
        }

        assertEquals(10, snap.sampleCount)
        assertEquals(60.0, snap.currentFps, 0.1)
        assertEquals(16.67, snap.averageFrameTimeMs, 0.05)
        assertEquals(60.0, snap.minFps, 0.1)
        assertEquals(60.0, snap.maxFps, 0.1)
        assertEquals(0, snap.droppedFrames)
    }

    @Test
    fun frameRateAnalyzer_steady120Hz_computesExpectedFps() {
        val analyzer = FrameRateAnalyzer(windowSize = 30, targetRefreshRateHz = 120.0)
        val intervalNanos = 8_333_333L // ~120 FPS
        var ts = 5_000_000_000L

        analyzer.onFrame(ts)
        var snap = analyzer.snapshot()
        repeat(15) {
            ts += intervalNanos
            snap = analyzer.onFrame(ts)
        }

        assertEquals(120.0, snap.currentFps, 0.2)
        assertEquals(8.33, snap.averageFrameTimeMs, 0.05)
        assertEquals(0, snap.droppedFrames)
    }

    @Test
    fun frameRateAnalyzer_detectsJankFramesAndMinMax() {
        val analyzer = FrameRateAnalyzer(windowSize = 10, targetRefreshRateHz = 60.0)
        var ts = 0L
        analyzer.onFrame(ts)

        // Normal 60Hz frame (~16.67 ms)
        ts += 16_666_667L
        analyzer.onFrame(ts)

        // Slow 20Hz jank frame (50 ms -> > 1.5x of 16.67 ms)
        ts += 50_000_000L
        val snap = analyzer.onFrame(ts)

        assertEquals(2, snap.sampleCount)
        assertEquals(1, snap.droppedFrames)
        assertEquals(20.0, snap.minFps, 0.1)
        assertEquals(60.0, snap.maxFps, 0.1)
        assertEquals(50.0, snap.lastFrameTimeMs, 0.01)

        analyzer.reset()
        val afterReset = analyzer.snapshot()
        assertEquals(0, afterReset.sampleCount)
        assertEquals(0, afterReset.droppedFrames)
        assertEquals(0.0, afterReset.currentFps, 0.001)
    }

    @Test
    fun frameRateAnalyzer_ignoresInvalidAndPausedDeltas() {
        val analyzer = FrameRateAnalyzer(windowSize = 10, targetRefreshRateHz = 60.0)
        analyzer.onFrame(1_000_000_000L)
        // Duplicate timestamp (delta = 0)
        analyzer.onFrame(1_000_000_000L)
        // Out-of-order negative timestamp
        analyzer.onFrame(500_000_000L)
        // Huge 5-second pause
        analyzer.onFrame(5_500_000_000L)

        assertEquals(0, analyzer.snapshot().sampleCount)
    }

    @Test
    fun safeAreaCalculator_pxToDp_handlesPositiveAndInvalidDensity() {
        assertEquals(360f, SafeAreaCalculator.pxToDp(1080, 3.0f), 0.01f)
        assertEquals(0f, SafeAreaCalculator.pxToDp(1080, 0f), 0.001f)
        assertEquals(0f, SafeAreaCalculator.pxToDp(1080, -2f), 0.001f)
    }

    @Test
    fun safeAreaCalculator_computeSafeAreaAndCoverage_mergesOverlappingInsets() {
        val safeArea = SafeAreaCalculator.computeSafeArea(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            statusBar = InsetEdges(top = 96),
            navBar = InsetEdges(bottom = 144),
            cutout = InsetEdges(top = 120, left = 0, right = 0, bottom = 0)
        )

        // Top inset should take max(statusBar.top=96, cutout.top=120) = 120
        assertEquals(0, safeArea.left)
        assertEquals(120, safeArea.top)
        assertEquals(1080, safeArea.right)
        assertEquals(2256, safeArea.bottom)
        assertEquals(1080, safeArea.width)
        assertEquals(2136, safeArea.height)

        val coverage = SafeAreaCalculator.computeSafeAreaCoveragePercent(1080, 2400, safeArea)
        assertEquals(89.0f, coverage, 0.01f)
    }

    @Test
    fun safeAreaCalculator_handlesZeroScreenAndExcessiveInsetsSafely() {
        val clamped = SafeAreaCalculator.computeSafeArea(
            screenWidthPx = 500,
            screenHeightPx = 500,
            statusBar = InsetEdges(top = 400),
            navBar = InsetEdges(bottom = 400),
            cutout = InsetEdges()
        )
        assertEquals(0, clamped.height)
        assertEquals(0f, SafeAreaCalculator.computeSafeAreaCoveragePercent(500, 500, clamped), 0.001f)
        assertEquals(0f, SafeAreaCalculator.computeSafeAreaCoveragePercent(0, 0, clamped), 0.001f)

        val rect = CutoutRectBounds(left = 400, top = 0, right = 680, bottom = 90)
        assertEquals(280, rect.width)
        assertEquals(90, rect.height)
    }
}
