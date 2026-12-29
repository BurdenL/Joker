package com.jerryteam.sensorlab.engine

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class CardinalDirection {
    N, NE, E, SE, S, SW, W, NW
}

object SensorMath {

    fun normalizeAzimuth(degrees: Float): Float {
        if (!degrees.isFinite()) return 0f
        val normalized = ((degrees % 360f) + 360f) % 360f
        return if (normalized >= 360f || normalized == -0f) 0f else normalized
    }

    fun azimuthToCardinal(degrees: Float): CardinalDirection {
        val normalized = normalizeAzimuth(degrees)
        val index = (((normalized + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
        return CardinalDirection.entries[index]
    }

    /**
     * Smooths angular transitions across the 0°/360° boundary using shortest-arc interpolation.
     */
    fun smoothAzimuth(currentDegrees: Float, targetDegrees: Float, alpha: Float = 0.18f): Float {
        if (!currentDegrees.isFinite()) return normalizeAzimuth(targetDegrees)
        if (!targetDegrees.isFinite()) return normalizeAzimuth(currentDegrees)
        val cur = normalizeAzimuth(currentDegrees)
        val target = normalizeAzimuth(targetDegrees)
        var delta = target - cur
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return normalizeAzimuth(cur + delta * alpha.coerceIn(0f, 1f))
    }

    fun clampTiltDegrees(degrees: Float, minDeg: Float = -90f, maxDeg: Float = 90f): Float {
        if (!degrees.isFinite()) return 0f
        return degrees.coerceIn(minDeg, maxDeg)
    }

    fun radiansToClampedTiltDegrees(radians: Float, minDeg: Float = -90f, maxDeg: Float = 90f): Float {
        if (!radians.isFinite()) return 0f
        val deg = (radians * 180.0 / PI).toFloat()
        return clampTiltDegrees(deg, minDeg, maxDeg)
    }

    /**
     * Computes pitch and roll in degrees from raw accelerometer gravity components (m/s^2).
     * Matches Android's SensorManager.getOrientation() sign conventions (pitch = asin(-Gy), roll = atan2(-Gx, Gz))
     * so fallback behavior matches fused orientation when magnetometer is unavailable.
     */
    fun tiltFromAccelerometer(ax: Float, ay: Float, az: Float): Pair<Float, Float> {
        if (!ax.isFinite() || !ay.isFinite() || !az.isFinite()) return 0f to 0f
        val pitchRad = atan2(-ay.toDouble(), sqrt((ax * ax + az * az).toDouble())).toFloat()
        val rollRad = atan2(-ax.toDouble(), sqrt((ay * ay + az * az).toDouble())).toFloat()
        return radiansToClampedTiltDegrees(pitchRad) to radiansToClampedTiltDegrees(rollRad)
    }

    fun normalizedBubbleOffset(tiltDegrees: Float, maxRangeDegrees: Float = 45f): Float {
        if (!tiltDegrees.isFinite() || !maxRangeDegrees.isFinite() || maxRangeDegrees <= 0f) return 0f
        return (tiltDegrees / maxRangeDegrees).coerceIn(-1f, 1f)
    }

    fun isLevel(pitchDegrees: Float, rollDegrees: Float, toleranceDegrees: Float = 1.5f): Boolean {
        if (!pitchDegrees.isFinite() || !rollDegrees.isFinite()) return false
        return abs(pitchDegrees) <= toleranceDegrees && abs(rollDegrees) <= toleranceDegrees
    }

    fun formatCoordinate(value: Double, decimals: Int = 6): String {
        if (!value.isFinite()) return "--"
        val safeDecimals = decimals.coerceIn(0, 8)
        return String.format(Locale.US, "%.${safeDecimals}f", value)
    }

    fun formatLatLonPair(latitude: Double, longitude: Double, decimals: Int = 6): String {
        return "${formatCoordinate(latitude, decimals)}, ${formatCoordinate(longitude, decimals)}"
    }

    fun formatSensorValue(value: Float): String {
        if (!value.isFinite()) return "--"
        val absVal = abs(value)
        return when {
            absVal == 0f -> "0.000"
            absVal >= 1000f -> String.format(Locale.US, "%.1f", value)
            absVal >= 100f -> String.format(Locale.US, "%.2f", value)
            absVal < 0.001f -> String.format(Locale.US, "%.5f", value)
            else -> String.format(Locale.US, "%.3f", value)
        }
    }

    fun polarToCartesian(
        centerX: Float,
        centerY: Float,
        radius: Float,
        angleDegreesFromNorth: Float
    ): Pair<Float, Float> {
        val rad = Math.toRadians((angleDegreesFromNorth - 90f).toDouble())
        val x = centerX + (radius * cos(rad)).toFloat()
        val y = centerY + (radius * sin(rad)).toFloat()
        return x to y
    }
}
