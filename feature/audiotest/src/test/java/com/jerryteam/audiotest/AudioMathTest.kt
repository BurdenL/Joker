package com.jerryteam.audiotest

import com.jerryteam.audiotest.engine.AudioChannel
import com.jerryteam.audiotest.engine.AudioMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class AudioMathTest {

    @Test
    fun fillStereoSineBuffer_isolatesLeftRightAndStereoChannels() {
        val frames = 128
        val leftBuf = ShortArray(frames * 2)
        AudioMath.fillStereoSineBuffer(
            buffer = leftBuf,
            frameCount = frames,
            sampleRate = 44100,
            frequencyHz = 1000.0,
            phaseRad = 0.0,
            channel = AudioChannel.LEFT,
            amplitude = 0.8
        )
        var leftNonZero = 0
        for (i in 0 until frames) {
            if (leftBuf[i * 2] != 0.toShort()) leftNonZero++
            assertEquals("Right sample must be zero in LEFT mode", 0.toShort(), leftBuf[i * 2 + 1])
        }
        assertTrue(leftNonZero > frames / 2)

        val rightBuf = ShortArray(frames * 2)
        AudioMath.fillStereoSineBuffer(
            buffer = rightBuf,
            frameCount = frames,
            sampleRate = 44100,
            frequencyHz = 1000.0,
            phaseRad = 0.0,
            channel = AudioChannel.RIGHT,
            amplitude = 0.8
        )
        var rightNonZero = 0
        for (i in 0 until frames) {
            assertEquals("Left sample must be zero in RIGHT mode", 0.toShort(), rightBuf[i * 2])
            if (rightBuf[i * 2 + 1] != 0.toShort()) rightNonZero++
        }
        assertTrue(rightNonZero > frames / 2)

        val stereoBuf = ShortArray(frames * 2)
        AudioMath.fillStereoSineBuffer(
            buffer = stereoBuf,
            frameCount = frames,
            sampleRate = 44100,
            frequencyHz = 1000.0,
            phaseRad = 0.0,
            channel = AudioChannel.STEREO,
            amplitude = 0.8
        )
        for (i in 0 until frames) {
            assertEquals(stereoBuf[i * 2], stereoBuf[i * 2 + 1])
        }
    }

    @Test
    fun fillStereoSineBuffer_maintainsPhaseContinuityAcrossChunks() {
        val sampleRate = 44100
        val freq = 440.0
        val fullBuf = ShortArray(200 * 2)
        AudioMath.fillStereoSineBuffer(
            buffer = fullBuf,
            frameCount = 200,
            sampleRate = sampleRate,
            frequencyHz = freq,
            phaseRad = 0.0,
            channel = AudioChannel.STEREO,
            amplitude = 0.7
        )

        val chunkA = ShortArray(100 * 2)
        val chunkB = ShortArray(100 * 2)
        val phaseAfterA = AudioMath.fillStereoSineBuffer(
            buffer = chunkA,
            frameCount = 100,
            sampleRate = sampleRate,
            frequencyHz = freq,
            phaseRad = 0.0,
            channel = AudioChannel.STEREO,
            amplitude = 0.7
        )
        AudioMath.fillStereoSineBuffer(
            buffer = chunkB,
            frameCount = 100,
            sampleRate = sampleRate,
            frequencyHz = freq,
            phaseRad = phaseAfterA,
            channel = AudioChannel.STEREO,
            amplitude = 0.7
        )

        for (i in 0 until 100) {
            assertTrue(
                "Sample mismatch at chunkB[$i]",
                abs(fullBuf[(100 + i) * 2] - chunkB[i * 2]) <= 1
            )
        }
    }

    @Test
    fun calculateRmsAndPeakDbfs_matchReferenceSignals() {
        val silence = ShortArray(256)
        assertEquals(0.0, AudioMath.calculateRms(silence), 1e-6)
        assertEquals(AudioMath.MIN_DBFS, AudioMath.calculateRmsDbfs(silence), 1e-6)
        assertEquals(AudioMath.MIN_DBFS, AudioMath.calculatePeakDbfs(silence), 1e-6)
        assertEquals(AudioMath.MIN_DBFS, AudioMath.calculateRmsDbfs(ShortArray(0)), 1e-6)

        // Full-scale square wave -> ~0 dBFS
        val square = ShortArray(256) { if (it % 2 == 0) Short.MAX_VALUE else (-Short.MAX_VALUE).toShort() }
        assertEquals(0.0, AudioMath.calculateRmsDbfs(square), 0.05)
        assertEquals(0.0, AudioMath.calculatePeakDbfs(square), 0.05)

        // Full-scale sine wave -> RMS = 1/sqrt(2) ≈ -3.01 dBFS, Peak ≈ 0 dBFS
        val sineFull = ShortArray(1600) { i ->
            (sin(2.0 * PI * 1000.0 * i / 16000.0) * Short.MAX_VALUE).roundToInt().toShort()
        }
        assertEquals(-3.01, AudioMath.calculateRmsDbfs(sineFull), 0.1)
        assertEquals(0.0, AudioMath.calculatePeakDbfs(sineFull), 0.1)

        // Half-amplitude sine wave -> 6.02 dB lower (~-9.03 dBFS)
        val sineHalf = ShortArray(1600) { i ->
            (sin(2.0 * PI * 1000.0 * i / 16000.0) * (Short.MAX_VALUE * 0.5)).roundToInt().toShort()
        }
        assertEquals(-9.03, AudioMath.calculateRmsDbfs(sineHalf), 0.1)
    }

    @Test
    fun interpolateSweepFrequency_isLogarithmicMonotonicAndClamped() {
        assertEquals(200.0, AudioMath.interpolateSweepFrequency(0.0), 1e-6)
        assertEquals(4000.0, AudioMath.interpolateSweepFrequency(1.0), 1e-6)
        assertEquals(200.0, AudioMath.interpolateSweepFrequency(-0.5), 1e-6)
        assertEquals(4000.0, AudioMath.interpolateSweepFrequency(1.5), 1e-6)
        assertEquals(200.0, AudioMath.interpolateSweepFrequency(Double.NaN), 1e-6)

        // Geometric midpoint of 200 Hz and 4000 Hz = sqrt(800000) ≈ 894.427 Hz
        assertEquals(sqrt(200.0 * 4000.0), AudioMath.interpolateSweepFrequency(0.5), 0.01)

        var prev = AudioMath.interpolateSweepFrequency(0.0)
        for (step in 1..20) {
            val freq = AudioMath.interpolateSweepFrequency(step / 20.0)
            assertTrue("Sweep must increase monotonically", freq > prev)
            prev = freq
        }
    }

    @Test
    fun fillStereoSweepBuffer_respectsChannelAndAdvancesFrequency() {
        val frames = 1024
        val buf = ShortArray(frames * 2)
        val (_, endFreq) = AudioMath.fillStereoSweepBuffer(
            buffer = buf,
            frameCount = frames,
            sampleRate = 44100,
            startFrameIndex = 0L,
            totalSweepFrames = 44100L * 4L,
            phaseRad = 0.0,
            channel = AudioChannel.LEFT
        )
        assertTrue(endFreq > AudioMath.SWEEP_START_HZ)
        assertTrue(endFreq < AudioMath.SWEEP_END_HZ)
        for (i in 0 until frames) {
            assertEquals(0.toShort(), buf[i * 2 + 1])
        }
    }

    @Test
    fun normalizeDbfsToMeter_mapsFloorAndCeilingCleanly() {
        assertEquals(0f, AudioMath.normalizeDbfsToMeter(-96.0), 1e-4f)
        assertEquals(0f, AudioMath.normalizeDbfsToMeter(-60.0), 1e-4f)
        assertEquals(0.5f, AudioMath.normalizeDbfsToMeter(-30.0), 1e-4f)
        assertEquals(1f, AudioMath.normalizeDbfsToMeter(0.0), 1e-4f)
        assertEquals(0f, AudioMath.normalizeDbfsToMeter(Double.NaN), 1e-4f)
    }
}
