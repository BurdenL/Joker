package com.jerryteam.audiotest.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.roundToInt

class SpeakerToneEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val activeChannel = AtomicReference(AudioChannel.STEREO)
    private val activePreset = AtomicReference(TonePreset.HZ_1000)
    private val sessionCounter = AtomicLong(0L)
    private val playbackMutex = Mutex()

    private var savedMode: Int? = null
    private var savedSpeakerphoneOn: Boolean? = null
    private var routingModified = false
    private var activeFocusRequest: AudioFocusRequest? = null
    private var legacyFocusListener: AudioManager.OnAudioFocusChangeListener? = null

    fun hasEarpiece(): Boolean {
        val manager = audioManager ?: return false
        return runCatching {
            val outputDevices = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            if (outputDevices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }) {
                return@runCatching true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                manager.availableCommunicationDevices.any {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun updateChannel(channel: AudioChannel) {
        activeChannel.set(channel)
    }

    fun updatePreset(preset: TonePreset) {
        activePreset.set(preset)
    }

    suspend fun playToneLoop(
        route: OutputRoute,
        initialChannel: AudioChannel,
        initialPreset: TonePreset,
        onFrequencyUpdate: (Int) -> Unit
    ) {
        val mySession = sessionCounter.incrementAndGet()
        playbackMutex.withLock {
            withContext(Dispatchers.IO) {
                if (!isActive || sessionCounter.get() != mySession) return@withContext
                activeChannel.set(initialChannel)
                activePreset.set(initialPreset)

                val sampleRate = AudioMath.OUTPUT_SAMPLE_RATE
                val minBufBytes = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBufBytes <= 0) {
                    throw IllegalStateException("Unsupported AudioTrack configuration")
                }

                val chunkFrames = 2048
                val chunkBytes = chunkFrames * 2 * 2 // stereo * 16-bit
                val bufferSizeBytes = max(minBufBytes * 2, chunkBytes)

                var track: AudioTrack? = null
                try {
                    val usage = if (route == OutputRoute.EARPIECE) {
                        AudioAttributes.USAGE_VOICE_COMMUNICATION
                    } else {
                        AudioAttributes.USAGE_MEDIA
                    }
                    val contentType = if (route == OutputRoute.EARPIECE) {
                        AudioAttributes.CONTENT_TYPE_SPEECH
                    } else {
                        AudioAttributes.CONTENT_TYPE_MUSIC
                    }
                    val audioAttributes = AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(contentType)
                        .build()

                    requestTransientAudioFocus(audioAttributes)
                    applyOutputRoute(route)

                    track = AudioTrack.Builder()
                        .setAudioAttributes(audioAttributes)
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufferSizeBytes)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                    if (track.state != AudioTrack.STATE_INITIALIZED) {
                        throw IllegalStateException("AudioTrack failed to initialize")
                    }

                    track.play()

                    val pcmBuffer = ShortArray(chunkFrames * 2)
                    val totalSweepFrames = (sampleRate * AudioMath.SWEEP_DURATION_SECONDS).toLong()
                    var phase = 0.0
                    var sweepFrameIndex = 0L
                    var lastReportedHz = -1

                    while (isActive && sessionCounter.get() == mySession) {
                        val preset = activePreset.get()
                        val channel = activeChannel.get()
                        val fixedHz = preset.fixedFrequencyHz

                        val currentHz: Int
                        if (fixedHz != null) {
                            phase = AudioMath.fillStereoSineBuffer(
                                buffer = pcmBuffer,
                                frameCount = chunkFrames,
                                sampleRate = sampleRate,
                                frequencyHz = fixedHz,
                                phaseRad = phase,
                                channel = channel
                            )
                            currentHz = fixedHz.roundToInt()
                            sweepFrameIndex = 0L
                        } else {
                            val (newPhase, sweepHz) = AudioMath.fillStereoSweepBuffer(
                                buffer = pcmBuffer,
                                frameCount = chunkFrames,
                                sampleRate = sampleRate,
                                startFrameIndex = sweepFrameIndex,
                                totalSweepFrames = totalSweepFrames,
                                phaseRad = phase,
                                channel = channel
                            )
                            phase = newPhase
                            sweepFrameIndex = (sweepFrameIndex + chunkFrames) % totalSweepFrames
                            currentHz = sweepHz.roundToInt()
                        }

                        if (currentHz != lastReportedHz) {
                            lastReportedHz = currentHz
                            onFrequencyUpdate(currentHz)
                        }

                        val written = track.write(pcmBuffer, 0, pcmBuffer.size, AudioTrack.WRITE_BLOCKING)
                        if (written < 0) {
                            if (isActive && sessionCounter.get() == mySession) {
                                throw IllegalStateException("AudioTrack write failed ($written)")
                            }
                            break
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } finally {
                    track?.let { instance ->
                        runCatching {
                            if (instance.playState == AudioTrack.PLAYSTATE_PLAYING) {
                                instance.pause()
                                instance.flush()
                                instance.stop()
                            }
                        }
                        runCatching { instance.release() }
                    }
                    if (sessionCounter.get() == mySession) {
                        restoreOutputRoute()
                        abandonTransientAudioFocus()
                    }
                }
            }
        }
    }

    @Synchronized
    private fun requestTransientAudioFocus(attributes: AudioAttributes) {
        val manager = audioManager ?: return
        abandonTransientAudioFocus()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attributes)
                    .setOnAudioFocusChangeListener { }
                    .build()
                if (manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    activeFocusRequest = request
                }
            } else {
                val listener = AudioManager.OnAudioFocusChangeListener { }
                @Suppress("DEPRECATION")
                val granted = manager.requestAudioFocus(
                    listener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                if (granted) {
                    legacyFocusListener = listener
                }
            }
        }
    }

    @Synchronized
    private fun abandonTransientAudioFocus() {
        val manager = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
                activeFocusRequest = null
            } else {
                legacyFocusListener?.let {
                    @Suppress("DEPRECATION")
                    manager.abandonAudioFocus(it)
                }
                legacyFocusListener = null
            }
        }
    }

    @Synchronized
    private fun applyOutputRoute(route: OutputRoute) {
        val manager = audioManager ?: return
        if (route == OutputRoute.EARPIECE) {
            if (!routingModified) {
                savedMode = manager.mode
                @Suppress("DEPRECATION")
                savedSpeakerphoneOn = manager.isSpeakerphoneOn
                routingModified = true
            }
            runCatching {
                manager.mode = AudioManager.MODE_IN_COMMUNICATION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val earpiece = manager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                    if (earpiece != null) {
                        manager.setCommunicationDevice(earpiece)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    manager.isSpeakerphoneOn = false
                }
            }
        } else {
            restoreOutputRoute()
        }
    }

    @Synchronized
    fun restoreOutputRoute() {
        if (!routingModified) return
        val manager = audioManager
        if (manager != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    manager.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    manager.isSpeakerphoneOn = savedSpeakerphoneOn ?: false
                }
                manager.mode = savedMode ?: AudioManager.MODE_NORMAL
            }
        }
        routingModified = false
        savedMode = null
        savedSpeakerphoneOn = null
    }
}
