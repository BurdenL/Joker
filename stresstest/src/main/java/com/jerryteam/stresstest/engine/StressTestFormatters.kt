package com.jerryteam.stresstest.engine

import java.util.Locale
import kotlin.math.max

/**
 * Pure Kotlin formatting and safety calculation helpers for stress testing.
 */
object StressTestFormatters {

    const val BYTES_PER_KB: Long = 1024L
    const val BYTES_PER_MB: Long = 1024L * 1024L
    const val BYTES_PER_GB: Long = 1024L * 1024L * 1024L

    /** Always leave at least 100 MB of free space on device storage. */
    const val SAFETY_RESERVE_BYTES: Long = 100L * BYTES_PER_MB

    fun formatBytes(bytes: Long): String {
        val safe = max(0L, bytes)
        return when {
            safe >= BYTES_PER_GB -> String.format(Locale.US, "%.2f GB", safe.toDouble() / BYTES_PER_GB)
            safe >= BYTES_PER_MB -> String.format(Locale.US, "%.1f MB", safe.toDouble() / BYTES_PER_MB)
            safe >= BYTES_PER_KB -> String.format(Locale.US, "%.1f KB", safe.toDouble() / BYTES_PER_KB)
            else -> "$safe B"
        }
    }

    /**
     * Computes the maximum number of bytes that may be safely allocated on storage
     * without infringing on [reserveBytes] (defaults to 100 MB).
     */
    fun maxAllocatableBytes(
        availableBytes: Long,
        reserveBytes: Long = SAFETY_RESERVE_BYTES
    ): Long {
        val safeAvailable = max(0L, availableBytes)
        val safeReserve = max(0L, reserveBytes)
        return max(0L, safeAvailable - safeReserve)
    }

    fun canAllocateStorage(
        requestedBytes: Long,
        availableBytes: Long,
        reserveBytes: Long = SAFETY_RESERVE_BYTES
    ): Boolean {
        if (requestedBytes <= 0L) return false
        return requestedBytes <= maxAllocatableBytes(availableBytes, reserveBytes)
    }

    /**
     * Formats countdown seconds as MM:SS (< 1 hour) or HH:MM:SS (>= 1 hour).
     */
    fun formatCountdown(totalSeconds: Long): String {
        val clamped = max(0L, totalSeconds)
        val hours = clamped / 3600L
        val minutes = (clamped % 3600L) / 60L
        val seconds = clamped % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun computeUsageFraction(usedBytes: Long, totalBytes: Long): Float {
        if (totalBytes <= 0L) return 0f
        return (usedBytes.toDouble() / totalBytes.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
    }
}
