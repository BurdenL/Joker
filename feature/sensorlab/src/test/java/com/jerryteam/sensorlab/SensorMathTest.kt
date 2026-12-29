package com.jerryteam.sensorlab

import com.jerryteam.sensorlab.engine.CardinalDirection
import com.jerryteam.sensorlab.engine.SensorMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class SensorMathTest {

    @Test
    fun normalizeAzimuth_handlesNegativeOverflowAndSpecialFloats() {
        assertEquals(0f, SensorMath.normalizeAzimuth(0f), 0.001f)
        assertEquals(0f, SensorMath.normalizeAzimuth(360f), 0.001f)
        assertEquals(270f, SensorMath.normalizeAzimuth(-90f), 0.001f)
        assertEquals(45f, SensorMath.normalizeAzimuth(405f), 0.001f)
        assertEquals(350f, SensorMath.normalizeAzimuth(-370f), 0.001f)
        assertEquals(0f, SensorMath.normalizeAzimuth(Float.NaN), 0.001f)
        assertEquals(0f, SensorMath.normalizeAzimuth(Float.POSITIVE_INFINITY), 0.001f)
    }

    @Test
    fun azimuthToCardinal_mapsAllEightSectorsAndBoundaries() {
        assertEquals(CardinalDirection.N, SensorMath.azimuthToCardinal(0f))
        assertEquals(CardinalDirection.N, SensorMath.azimuthToCardinal(22.4f))
        assertEquals(CardinalDirection.NE, SensorMath.azimuthToCardinal(22.5f))
        assertEquals(CardinalDirection.NE, SensorMath.azimuthToCardinal(45f))
        assertEquals(CardinalDirection.E, SensorMath.azimuthToCardinal(90f))
        assertEquals(CardinalDirection.SE, SensorMath.azimuthToCardinal(135f))
        assertEquals(CardinalDirection.S, SensorMath.azimuthToCardinal(180f))
        assertEquals(CardinalDirection.SW, SensorMath.azimuthToCardinal(225f))
        assertEquals(CardinalDirection.W, SensorMath.azimuthToCardinal(270f))
        assertEquals(CardinalDirection.NW, SensorMath.azimuthToCardinal(315f))
        assertEquals(CardinalDirection.N, SensorMath.azimuthToCardinal(337.6f))
        assertEquals(CardinalDirection.N, SensorMath.azimuthToCardinal(-10f))
    }

    @Test
    fun smoothAzimuth_wrapsShortestPathAcrossZero() {
        val smoothed = SensorMath.smoothAzimuth(355f, 5f, alpha = 0.5f)
        assertEquals(0f, smoothed, 0.01f)

        val smoothedBackward = SensorMath.smoothAzimuth(5f, 355f, alpha = 0.5f)
        assertEquals(0f, smoothedBackward, 0.01f)
    }

    @Test
    fun tiltClampingAndLevelDetection_workCorrectly() {
        assertEquals(90f, SensorMath.clampTiltDegrees(120f), 0.001f)
        assertEquals(-90f, SensorMath.clampTiltDegrees(-145f), 0.001f)
        assertEquals(0f, SensorMath.clampTiltDegrees(Float.NaN), 0.001f)

        assertEquals(45f, SensorMath.radiansToClampedTiltDegrees((PI / 4.0).toFloat()), 0.05f)
        assertEquals(-90f, SensorMath.radiansToClampedTiltDegrees((-PI).toFloat()), 0.05f)

        assertEquals(1f, SensorMath.normalizedBubbleOffset(60f, 45f), 0.001f)
        assertEquals(-1f, SensorMath.normalizedBubbleOffset(-60f, 45f), 0.001f)
        assertEquals(0.5f, SensorMath.normalizedBubbleOffset(22.5f, 45f), 0.001f)

        assertTrue(SensorMath.isLevel(0.8f, -1.2f, toleranceDegrees = 1.5f))
        assertFalse(SensorMath.isLevel(2.0f, 0.0f, toleranceDegrees = 1.5f))
        assertFalse(SensorMath.isLevel(Float.NaN, 0f))
    }

    @Test
    fun tiltFromAccelerometer_matchesAndroidOrientationSigns() {
        val (flatPitch, flatRoll) = SensorMath.tiltFromAccelerometer(0f, 0f, 9.81f)
        assertEquals(0f, flatPitch, 0.01f)
        assertEquals(0f, flatRoll, 0.01f)

        // Tilting top up (+Y gravity) yields negative pitch matching getOrientation()
        val (upPitch, _) = SensorMath.tiltFromAccelerometer(0f, 9.81f, 9.81f)
        assertEquals(-45f, upPitch, 0.1f)

        // Tilting left side up (+X gravity) yields negative roll matching atan2(-Gx, Gz)
        val (_, posXRoll) = SensorMath.tiltFromAccelerometer(9.81f, 0f, 9.81f)
        assertEquals(-45f, posXRoll, 0.1f)

        // Tilting right side up (-X gravity) yields positive roll
        val (_, negXRoll) = SensorMath.tiltFromAccelerometer(-9.81f, 0f, 9.81f)
        assertEquals(45f, negXRoll, 0.1f)
    }

    @Test
    fun formatCoordinateAndPair_formatDeterministically() {
        assertEquals("37.422000", SensorMath.formatCoordinate(37.422))
        assertEquals("-122.084000", SensorMath.formatCoordinate(-122.084))
        assertEquals("37.422000, -122.084000", SensorMath.formatLatLonPair(37.422, -122.084))
        assertEquals("--", SensorMath.formatCoordinate(Double.NaN))
    }
}
