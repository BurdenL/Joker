package com.jerryteam.audiotest.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class AudioChannel {
    LEFT,
    RIGHT,
    STEREO
}

enum class OutputRoute {
    SPEAKER,
    EARPIECE
}

enum class TonePreset(val fixedFrequencyHz: Double?) {
    HZ_250(250.0),
    HZ_440(440.0),
    HZ_1000(1000.0),
    HZ_4000(4000.0),
    HZ_8000(8000.0),
    SWEEP(null)
}

object AudioMath {

    const val OUTPUT_SAMPLE_RATE = 44100
    const val INPUT_SAMPLE_RATE = 16000
    const val SWEEP_START_HZ = 200.0
    const val SWEEP_END_HZ = 4000.0
    const val SWEEP_DURATION_SECONDS = 4.0
    const val MIN_DBFS = -96.0
    private const val TWO_PI = 2.0 * PI

    /**
     * Logarithmically interpolates sweep frequency for progress in [0.0, 1.0].
     */
    fun interpolateSweepFrequency(
        progress: Double,
        startHz: Double = SWEEP_START_HZ,
        endHz: Double = SWEEP_END_HZ
    ): Double {
        if (!progress.isFinite()) return startHz
        val clamped = progress.coerceIn(0.0, 1.0)
        if (startHz <= 0.0 || endHz <= 0.0) {
            return startHz + (endHz - startHz) * clamped
        }
        return startHz * (endHz / startHz).pow(clamped)
    }

    /**
     * Fills an interleaved 16-bit PCM stereo buffer (L, R, L, R...) with a continuous-phase sine wave.
     *
     * @return updated phase in radians within [0, 2*PI).
     */
    fun fillStereoSineBuffer(
        buffer: ShortArray,
        frameCount: Int,
        sampleRate: Int,
        frequencyHz: Double,
        phaseRad: Double,
        channel: AudioChannel,
        amplitude: Double = 0.7
    ): Double {
        require(frameCount >= 0) { "frameCount must be non-negative" }
        require(buffer.size >= frameCount * 2) { "Stereo buffer too small for frameCount" }
        require(sampleRate > 0) { "sampleRate must be positive" }

        val clampedAmp = amplitude.coerceIn(0.0, 1.0)
        val scale = Short.MAX_VALUE * clampedAmp
        val phaseStep = TWO_PI * frequencyHz / sampleRate.toDouble()
        var phase = normalizePhase(phaseRad)

        for (i in 0 until frameCount) {
            val sample = (sin(phase) * scale).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            val idx = i * 2
            when (channel) {
                AudioChannel.LEFT -> {
                    buffer[idx] = sample
                    buffer[idx + 1] = 0
                }
                AudioChannel.RIGHT -> {
                    buffer[idx] = 0
                    buffer[idx + 1] = sample
                }
                AudioChannel.STEREO -> {
                    buffer[idx] = sample
                    buffer[idx + 1] = sample
                }
            }
            phase += phaseStep
            if (phase >= TWO_PI) {
                phase -= TWO_PI
            }
        }
        return phase
    }

    /**
     * Fills an interleaved 16-bit PCM stereo buffer with a continuous logarithmic sweep (chirp).
     *
     * @return Pair of (updatedPhaseRad, lastInstantaneousFrequencyHz).
     */
    fun fillStereoSweepBuffer(
        buffer: ShortArray,
        frameCount: Int,
        sampleRate: Int,
        startFrameIndex: Long,
        totalSweepFrames: Long,
        phaseRad: Double,
        channel: AudioChannel,
        startHz: Double = SWEEP_START_HZ,
        endHz: Double = SWEEP_END_HZ,
        amplitude: Double = 0.7
    ): Pair<Double, Double> {
        require(frameCount >= 0) { "frameCount must be non-negative" }
        require(buffer.size >= frameCount * 2) { "Stereo buffer too small for frameCount" }
        require(sampleRate > 0) { "sampleRate must be positive" }
        require(totalSweepFrames > 0L) { "totalSweepFrames must be positive" }

        val clampedAmp = amplitude.coerceIn(0.0, 1.0)
        val scale = Short.MAX_VALUE * clampedAmp
        var phase = normalizePhase(phaseRad)
        var currentFreq = startHz

        for (i in 0 until frameCount) {
            val cycleFrame = ((startFrameIndex + i) % totalSweepFrames + totalSweepFrames) % totalSweepFrames
            val progress = cycleFrame.toDouble() / totalSweepFrames.toDouble()
            currentFreq = interpolateSweepFrequency(progress, startHz, endHz)

            val sample = (sin(phase) * scale).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            val idx = i * 2
            when (channel) {
                AudioChannel.LEFT -> {
                    buffer[idx] = sample
                    buffer[idx + 1] = 0
                }
                AudioChannel.RIGHT -> {
                    buffer[idx] = 0
                    buffer[idx + 1] = sample
                }
                AudioChannel.STEREO -> {
                    buffer[idx] = sample
                    buffer[idx + 1] = sample
                }
            }
            phase += TWO_PI * currentFreq / sampleRate.toDouble()
            if (phase >= TWO_PI) {
                phase -= TWO_PI
            }
        }
        return phase to currentFreq
    }

    /**
     * Normalized RMS amplitude in [0.0, 1.0] for 16-bit signed PCM samples.
     */
    fun calculateRms(samples: ShortArray, length: Int = samples.size): Double {
        val count = length.coerceIn(0, samples.size)
        if (count == 0) return 0.0
        var sumSquares = 0.0
        for (i in 0 until count) {
            val normalized = samples[i].toDouble() / 32768.0
            sumSquares += normalized * normalized
        }
        return sqrt(sumSquares / count.toDouble()).coerceIn(0.0, 1.0)
    }

    /**
     * Calculates RMS level in dBFS clamped to [MIN_DBFS, 0.0].
     */
    fun calculateRmsDbfs(samples: ShortArray, length: Int = samples.size): Double {
        val rms = calculateRms(samples, length)
        if (rms <= 0.0) return MIN_DBFS
        return (20.0 * log10(rms)).coerceIn(MIN_DBFS, 0.0)
    }

    /**
     * Calculates peak sample level in dBFS clamped to [MIN_DBFS, 0.0].
     */
    fun calculatePeakDbfs(samples: ShortArray, length: Int = samples.size): Double {
        val count = length.coerceIn(0, samples.size)
        if (count == 0) return MIN_DBFS
        var peak = 0
        for (i in 0 until count) {
            val mag = abs(samples[i].toInt())
            if (mag > peak) peak = mag
        }
        if (peak == 0) return MIN_DBFS
        val normalized = (peak.toDouble() / 32768.0).coerceAtMost(1.0)
        return (20.0 * log10(normalized)).coerceIn(MIN_DBFS, 0.0)
    }

    /**
     * Maps a dBFS value onto [0f, 1f] for visual meter & waveform bars.
     */
    fun normalizeDbfsToMeter(dbfs: Double, floorDb: Double = -60.0): Float {
        if (!dbfs.isFinite() || floorDb >= 0.0) return 0f
        val clamped = dbfs.coerceIn(floorDb, 0.0)
        return ((clamped - floorDb) / (0.0 - floorDb)).toFloat().coerceIn(0f, 1f)
    }

    private fun normalizePhase(phaseRad: Double): Double {
        if (!phaseRad.isFinite()) return 0.0
        val mod = phaseRad % TWO_PI
        return if (mod < 0.0) mod + TWO_PI else mod
    }
}
