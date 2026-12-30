package com.jerryteam.audiotest.engine

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

data class MicMeterReading(
    val rmsDbfs: Double,
    val peakDbfs: Double,
    val normalizedLevel: Float
)

enum class LoopbackPhase {
    IDLE,
    RECORDING,
    PLAYING,
    COMPLETED
}

object MicRecorderEngine {

    private const val LOOPBACK_DURATION_SECONDS = 3

    /**
     * Streams live 16 kHz mono PCM samples from the microphone until cancelled.
     * Caller MUST verify RECORD_AUDIO permission before calling.
     */
    @SuppressLint("MissingPermission")
    suspend fun monitorMicrophone(
        onReading: (MicMeterReading) -> Unit
    ) = withContext(Dispatchers.IO) {
        val sampleRate = AudioMath.INPUT_SAMPLE_RATE
        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            throw IllegalStateException("Unsupported AudioRecord configuration")
        }

        val chunkSamples = 800 // 50ms at 16kHz (~20 updates/sec)
        val bufferSizeBytes = max(minBufBytes * 2, chunkSamples * 2)

        var recorder: AudioRecord? = null
        try {
            recorder = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSizeBytes)
                .build()

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("AudioRecord failed to initialize")
            }

            recorder.startRecording()
            val readBuffer = ShortArray(chunkSamples)

            while (isActive) {
                val readCount = recorder.read(readBuffer, 0, readBuffer.size)
                if (readCount > 0) {
                    val rmsDb = AudioMath.calculateRmsDbfs(readBuffer, readCount)
                    val peakDb = AudioMath.calculatePeakDbfs(readBuffer, readCount)
                    val level = AudioMath.normalizeDbfsToMeter(rmsDb)
                    onReading(
                        MicMeterReading(
                            rmsDbfs = rmsDb,
                            peakDbfs = peakDb,
                            normalizedLevel = level
                        )
                    )
                } else if (readCount < 0) {
                    if (isActive) {
                        throw IllegalStateException("AudioRecord read failed ($readCount)")
                    }
                    break
                }
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            recorder?.let { instance ->
                runCatching {
                    if (instance.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        instance.stop()
                    }
                }
                runCatching { instance.release() }
            }
        }
    }

    /**
     * Records 3 seconds of 16 kHz mono audio into memory and plays it back via AudioTrack.
     * Caller MUST verify RECORD_AUDIO permission before calling.
     */
    @SuppressLint("MissingPermission")
    suspend fun runThreeSecondLoopback(
        onProgress: (LoopbackPhase, Float) -> Unit,
        onReading: (MicMeterReading) -> Unit
    ) = withContext(Dispatchers.IO) {
        val sampleRate = AudioMath.INPUT_SAMPLE_RATE
        val totalSamples = sampleRate * LOOPBACK_DURATION_SECONDS
        val captured = ShortArray(totalSamples)
        var capturedCount = 0

        // Phase 1: Record into RAM ShortArray
        val minRecBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minRecBuf <= 0) {
            throw IllegalStateException("Unsupported AudioRecord configuration")
        }

        val chunkSamples = 800
        val recBufBytes = max(minRecBuf * 2, chunkSamples * 2)
        var recorder: AudioRecord? = null
        try {
            onProgress(LoopbackPhase.RECORDING, 0f)
            recorder = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build()
                )
                .setBufferSizeInBytes(recBufBytes)
                .build()

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("AudioRecord failed to initialize")
            }

            recorder.startRecording()
            val tempBuf = ShortArray(chunkSamples)

            while (isActive && capturedCount < totalSamples) {
                val remaining = totalSamples - capturedCount
                val toRead = min(tempBuf.size, remaining)
                val readCount = recorder.read(tempBuf, 0, toRead)
                if (readCount > 0) {
                    tempBuf.copyInto(captured, destinationOffset = capturedCount, startIndex = 0, endIndex = readCount)
                    capturedCount += readCount

                    val rmsDb = AudioMath.calculateRmsDbfs(tempBuf, readCount)
                    val peakDb = AudioMath.calculatePeakDbfs(tempBuf, readCount)
                    onReading(
                        MicMeterReading(
                            rmsDbfs = rmsDb,
                            peakDbfs = peakDb,
                            normalizedLevel = AudioMath.normalizeDbfsToMeter(rmsDb)
                        )
                    )
                    onProgress(
                        LoopbackPhase.RECORDING,
                        (capturedCount.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f)
                    )
                } else if (readCount < 0) {
                    if (isActive) {
                        throw IllegalStateException("AudioRecord read failed ($readCount)")
                    }
                    break
                }
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            recorder?.let { instance ->
                runCatching {
                    if (instance.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        instance.stop()
                    }
                }
                runCatching { instance.release() }
            }
        }

        if (!isActive || capturedCount <= 0) {
            onProgress(LoopbackPhase.IDLE, 0f)
            return@withContext
        }

        // Phase 2: Play back from RAM ShortArray
        val minPlayBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minPlayBuf <= 0) {
            throw IllegalStateException("Unsupported AudioTrack playback configuration")
        }

        val playBufBytes = max(minPlayBuf * 2, chunkSamples * 2)
        var track: AudioTrack? = null
        var completedNormally = false
        try {
            onProgress(LoopbackPhase.PLAYING, 0f)
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(playBufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                throw IllegalStateException("AudioTrack failed to initialize")
            }

            track.play()

            var offset = 0
            while (isActive && offset < capturedCount) {
                val count = min(chunkSamples, capturedCount - offset)
                val written = track.write(captured, offset, count, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) {
                    if (isActive) {
                        throw IllegalStateException("AudioTrack write failed ($written)")
                    }
                    break
                }
                offset += written
                onProgress(
                    LoopbackPhase.PLAYING,
                    (offset.toFloat() / capturedCount.toFloat()).coerceIn(0f, 1f)
                )
            }

            if (isActive && offset >= capturedCount) {
                // Allow AudioFlinger's buffered tail (~150-300ms) to finish draining before release
                runCatching { track.stop() }
                val drainDeadlineMs = System.currentTimeMillis() + 600L
                while (isActive && System.currentTimeMillis() < drainDeadlineMs) {
                    val head = runCatching { track.playbackHeadPosition }.getOrDefault(capturedCount)
                    if (head >= capturedCount) break
                    delay(25L)
                }
                completedNormally = true
                if (isActive) {
                    onProgress(LoopbackPhase.COMPLETED, 1f)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            track?.let { instance ->
                if (!completedNormally) {
                    runCatching {
                        if (instance.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            instance.pause()
                            instance.flush()
                            instance.stop()
                        }
                    }
                }
                runCatching { instance.release() }
            }
        }
    }
}
