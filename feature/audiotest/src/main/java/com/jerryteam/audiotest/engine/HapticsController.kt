package com.jerryteam.audiotest.engine

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

data class VibratorCapabilities(
    val hasVibrator: Boolean,
    val hasAmplitudeControl: Boolean,
    val vibratorCount: Int
)

class HapticsController(context: Context) {

    private val appContext = context.applicationContext

    private val vibrator: Vibrator? = resolveVibrator(appContext)

    val capabilities: VibratorCapabilities = queryCapabilities(appContext, vibrator)

    fun shortTap() {
        vibrateOneShot(durationMs = 30L, amplitude = DEFAULT_AMPLITUDE_VALUE)
    }

    fun doublePulse() {
        vibrateWaveform(longArrayOf(0L, 55L, 90L, 55L))
    }

    fun sosPattern() {
        // Morse SOS: ... --- ...
        val pattern = longArrayOf(
            0L,
            100L, 100L, 100L, 100L, 100L,
            260L,
            300L, 100L, 300L, 100L, 300L,
            260L,
            100L, 100L, 100L, 100L, 100L
        )
        vibrateWaveform(pattern)
    }

    fun testIntensity(amplitude: Int) {
        val clamped = amplitude.coerceIn(1, 255)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && capabilities.hasAmplitudeControl) {
            vibrateOneShot(durationMs = 180L, amplitude = clamped)
        } else {
            // Fallback duration mapping when hardware amplitude control is unavailable
            val fallbackDuration = when {
                clamped >= 200 -> 200L
                clamped >= 100 -> 110L
                else -> 45L
            }
            vibrateOneShot(durationMs = fallbackDuration, amplitude = DEFAULT_AMPLITUDE_VALUE)
        }
    }

    fun cancel() {
        runCatching { vibrator?.cancel() }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        if (!capabilities.hasVibrator) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createOneShot(durationMs, amplitude)
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        }
    }

    private fun vibrateWaveform(timings: LongArray) {
        val vib = vibrator ?: return
        if (!capabilities.hasVibrator) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(timings, -1)
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(timings, -1)
            }
        }
    }

    companion object {
        private val DEFAULT_AMPLITUDE_VALUE: Int
            get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                VibrationEffect.DEFAULT_AMPLITUDE
            } else {
                -1
            }

        private fun resolveVibrator(context: Context): Vibrator? {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }

        private fun queryCapabilities(context: Context, vibrator: Vibrator?): VibratorCapabilities {
            val hasVib = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)
            val hasAmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)
            } else {
                false
            }
            val count = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                runCatching { manager?.vibratorIds?.size ?: 0 }.getOrDefault(if (hasVib) 1 else 0)
            } else {
                if (hasVib) 1 else 0
            }
            return VibratorCapabilities(
                hasVibrator = hasVib,
                hasAmplitudeControl = hasAmp,
                vibratorCount = count
            )
        }

        fun performClockTick(view: View): Boolean {
            return view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }

        fun performLongPress(view: View): Boolean {
            return view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }

        fun performConfirm(view: View): Boolean {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            return view.performHapticFeedback(constant)
        }

        fun performReject(view: View): Boolean {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            return view.performHapticFeedback(constant)
        }
    }
}
