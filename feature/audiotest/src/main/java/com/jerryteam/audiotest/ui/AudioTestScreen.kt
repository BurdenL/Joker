package com.jerryteam.audiotest.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jerryteam.audiotest.R
import com.jerryteam.audiotest.engine.AudioChannel
import com.jerryteam.audiotest.engine.AudioMath
import com.jerryteam.audiotest.engine.HapticsController
import com.jerryteam.audiotest.engine.LoopbackPhase
import com.jerryteam.audiotest.engine.MicRecorderEngine
import com.jerryteam.audiotest.engine.OutputRoute
import com.jerryteam.audiotest.engine.SpeakerToneEngine
import com.jerryteam.audiotest.engine.TonePreset
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

private enum class AudioTestTab(val titleRes: Int) {
    SPEAKER(R.string.audiotest_tab_speaker),
    HAPTICS(R.string.audiotest_tab_haptics),
    MIC(R.string.audiotest_tab_mic)
}

private enum class PendingMicAction {
    MONITOR,
    LOOPBACK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioTestScreen(onBack: (() -> Unit)? = null) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var channelName by rememberSaveable { mutableStateOf(AudioChannel.STEREO.name) }
    var routeName by rememberSaveable { mutableStateOf(OutputRoute.SPEAKER.name) }
    var presetName by rememberSaveable { mutableStateOf(TonePreset.HZ_1000.name) }
    val tabs = AudioTestTab.entries

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onBack != null) {
                        JokerBackButton(onClick = onBack)
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.audiotest_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.audiotest_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                text = stringResource(tab.titleRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            when (tabs[selectedTabIndex]) {
                AudioTestTab.SPEAKER -> SpeakerTab(
                    channelName = channelName,
                    onChannelNameChange = { channelName = it },
                    routeName = routeName,
                    onRouteNameChange = { routeName = it },
                    presetName = presetName,
                    onPresetNameChange = { presetName = it }
                )
                AudioTestTab.HAPTICS -> HapticsTab()
                AudioTestTab.MIC -> MicTab()
            }
        }
    }
}

@Composable
private fun rememberIsLifecycleStarted(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return isStarted
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeakerTab(
    channelName: String,
    onChannelNameChange: (String) -> Unit,
    routeName: String,
    onRouteNameChange: (String) -> Unit,
    presetName: String,
    onPresetNameChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLifecycleStarted = rememberIsLifecycleStarted()
    val toneEngine = remember(context) { SpeakerToneEngine(context) }

    var isPlaying by remember { mutableStateOf(false) }
    var activeFreqHz by remember { mutableIntStateOf(1000) }
    var playbackError by remember { mutableStateOf(false) }

    val channel = remember(channelName) {
        runCatching { AudioChannel.valueOf(channelName) }.getOrDefault(AudioChannel.STEREO)
    }
    val route = remember(routeName) {
        runCatching { OutputRoute.valueOf(routeName) }.getOrDefault(OutputRoute.SPEAKER)
    }
    val preset = remember(presetName) {
        runCatching { TonePreset.valueOf(presetName) }.getOrDefault(TonePreset.HZ_1000)
    }

    // Live updates while tone is playing without restarting AudioTrack
    LaunchedEffect(channel) {
        toneEngine.updateChannel(channel)
    }
    LaunchedEffect(preset) {
        toneEngine.updatePreset(preset)
        preset.fixedFrequencyHz?.let { activeFreqHz = it.roundToInt() }
    }

    // Stop playback automatically when app goes to background
    LaunchedEffect(isLifecycleStarted) {
        if (!isLifecycleStarted && isPlaying) {
            isPlaying = false
        }
    }

    // Restart AudioTrack cleanly when playback toggles or output route changes
    LaunchedEffect(isPlaying, route) {
        if (!isPlaying) return@LaunchedEffect
        playbackError = false
        try {
            toneEngine.playToneLoop(
                route = route,
                initialChannel = channel,
                initialPreset = preset,
                onFrequencyUpdate = { hz ->
                    scope.launch(Dispatchers.Main) {
                        activeFreqHz = hz
                    }
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            playbackError = true
            isPlaying = false
        }
    }

    DisposableEffect(toneEngine) {
        onDispose {
            toneEngine.restoreOutputRoute()
        }
    }

    val channelLabel = when (channel) {
        AudioChannel.LEFT -> stringResource(R.string.audiotest_channel_left)
        AudioChannel.RIGHT -> stringResource(R.string.audiotest_channel_right)
        AudioChannel.STEREO -> stringResource(R.string.audiotest_channel_stereo)
    }
    val routeLabel = when (route) {
        OutputRoute.SPEAKER -> stringResource(R.string.audiotest_route_speaker)
        OutputRoute.EARPIECE -> stringResource(R.string.audiotest_route_earpiece)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val statusText = when {
                        playbackError -> stringResource(R.string.audiotest_speaker_error)
                        !isPlaying -> stringResource(R.string.audiotest_speaker_status_idle)
                        preset == TonePreset.SWEEP -> stringResource(
                            R.string.audiotest_speaker_status_sweep,
                            activeFreqHz,
                            channelLabel,
                            routeLabel
                        )
                        else -> stringResource(
                            R.string.audiotest_speaker_status_playing,
                            activeFreqHz,
                            channelLabel,
                            routeLabel
                        )
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = if (isPlaying) FontFamily.Monospace else FontFamily.Default,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            playbackError -> MaterialTheme.colorScheme.error
                            isPlaying -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    Button(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier.fillMaxWidth(),
                        colors = if (isPlaying) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        }
                    ) {
                        Text(
                            stringResource(
                                if (isPlaying) R.string.audiotest_action_stop_tone
                                else R.string.audiotest_action_start_tone
                            )
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.audiotest_speaker_channel_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AudioChannel.entries.forEach { option ->
                            val labelRes = when (option) {
                                AudioChannel.LEFT -> R.string.audiotest_channel_left
                                AudioChannel.RIGHT -> R.string.audiotest_channel_right
                                AudioChannel.STEREO -> R.string.audiotest_channel_stereo
                            }
                            FilterChip(
                                selected = channel == option,
                                onClick = { onChannelNameChange(option.name) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    Text(
                        text = stringResource(R.string.audiotest_speaker_route_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutputRoute.entries.forEach { option ->
                            val labelRes = when (option) {
                                OutputRoute.SPEAKER -> R.string.audiotest_route_speaker
                                OutputRoute.EARPIECE -> R.string.audiotest_route_earpiece
                            }
                            FilterChip(
                                selected = route == option,
                                onClick = { onRouteNameChange(option.name) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    if (route == OutputRoute.EARPIECE) {
                        val earpieceAvailable = remember(toneEngine) { toneEngine.hasEarpiece() }
                        Text(
                            text = stringResource(
                                if (earpieceAvailable) R.string.audiotest_route_earpiece_hint
                                else R.string.audiotest_route_earpiece_unavailable
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (earpieceAvailable) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                        if (earpieceAvailable) {
                            Text(
                                text = stringResource(R.string.audiotest_route_earpiece_mono_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.audiotest_speaker_freq_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TonePreset.entries.forEach { option ->
                            val labelRes = when (option) {
                                TonePreset.HZ_250 -> R.string.audiotest_freq_250
                                TonePreset.HZ_440 -> R.string.audiotest_freq_440
                                TonePreset.HZ_1000 -> R.string.audiotest_freq_1000
                                TonePreset.HZ_4000 -> R.string.audiotest_freq_4000
                                TonePreset.HZ_8000 -> R.string.audiotest_freq_8000
                                TonePreset.SWEEP -> R.string.audiotest_freq_sweep
                            }
                            FilterChip(
                                selected = preset == option,
                                onClick = { onPresetNameChange(option.name) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HapticsTab() {
    val context = LocalContext.current
    val view = LocalView.current
    val controller = remember(context) { HapticsController(context) }
    val caps = controller.capabilities
    val feedbackDisabledMsg = stringResource(R.string.audiotest_haptics_feedback_disabled)

    fun notifyIfHapticDisabled(triggered: Boolean) {
        if (!triggered) {
            android.widget.Toast.makeText(context, feedbackDisabledMsg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(controller) {
        onDispose {
            controller.cancel()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.audiotest_haptics_cap_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider()
                    CapabilityRow(
                        label = stringResource(R.string.audiotest_haptics_has_vibrator),
                        value = stringResource(
                            if (caps.hasVibrator) R.string.audiotest_available
                            else R.string.audiotest_unavailable
                        )
                    )
                    CapabilityRow(
                        label = stringResource(R.string.audiotest_haptics_amplitude_control),
                        value = stringResource(
                            if (caps.hasAmplitudeControl) R.string.audiotest_supported
                            else R.string.audiotest_unsupported
                        )
                    )
                    CapabilityRow(
                        label = stringResource(R.string.audiotest_haptics_vibrator_count),
                        value = caps.vibratorCount.toString()
                    )
                    if (!caps.hasVibrator) {
                        Text(
                            text = stringResource(R.string.audiotest_haptics_no_vibrator_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.audiotest_haptics_patterns_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            enabled = caps.hasVibrator,
                            onClick = { controller.shortTap() }
                        ) {
                            Text(stringResource(R.string.audiotest_haptics_short_tap))
                        }
                        FilledTonalButton(
                            enabled = caps.hasVibrator,
                            onClick = { controller.doublePulse() }
                        ) {
                            Text(stringResource(R.string.audiotest_haptics_double_pulse))
                        }
                        FilledTonalButton(
                            enabled = caps.hasVibrator,
                            onClick = { controller.sosPattern() }
                        ) {
                            Text(stringResource(R.string.audiotest_haptics_sos))
                        }
                        OutlinedButton(
                            enabled = caps.hasVibrator,
                            onClick = { controller.cancel() }
                        ) {
                            Text(stringResource(R.string.audiotest_haptics_cancel))
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.audiotest_haptics_intensity_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!caps.hasAmplitudeControl && caps.hasVibrator) {
                        Text(
                            text = stringResource(R.string.audiotest_haptics_intensity_fallback_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = caps.hasVibrator,
                            onClick = { controller.testIntensity(255) }
                        ) {
                            Text(stringResource(R.string.audiotest_haptics_strong))
                        }
                        FilledTonalButton(
                            enabled = caps.hasVibrator,
                            onClick = { controller.testIntensity(128) }
                        ) {
                            Text(stringResource(R.string.audiotest_haptics_medium))
                        }
                        OutlinedButton(
                            enabled = caps.hasVibrator,
                            onClick = { controller.testIntensity(50) }
                        ) {
                            Text(stringResource(R.string.audiotest_haptics_light))
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.audiotest_haptics_system_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { notifyIfHapticDisabled(HapticsController.performClockTick(view)) }) {
                            Text(stringResource(R.string.audiotest_haptics_clock_tick))
                        }
                        OutlinedButton(onClick = { notifyIfHapticDisabled(HapticsController.performConfirm(view)) }) {
                            Text(stringResource(R.string.audiotest_haptics_confirm))
                        }
                        OutlinedButton(onClick = { notifyIfHapticDisabled(HapticsController.performReject(view)) }) {
                            Text(stringResource(R.string.audiotest_haptics_reject))
                        }
                        OutlinedButton(
                            onClick = {
                                notifyIfHapticDisabled(HapticsController.performLongPress(view))
                            }
                        ) {
                            Text(stringResource(R.string.audiotest_haptics_long_press))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MicTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLifecycleStarted = rememberIsLifecycleStarted()

    var permissionDenied by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingMicAction?>(null) }

    var isMonitoring by remember { mutableStateOf(false) }
    var loopbackPhase by remember { mutableStateOf(LoopbackPhase.IDLE) }
    var loopbackProgress by remember { mutableFloatStateOf(0f) }
    var recorderError by remember { mutableStateOf(false) }

    var currentRmsDb by remember { mutableDoubleStateOf(AudioMath.MIN_DBFS) }
    var peakDb by remember { mutableDoubleStateOf(AudioMath.MIN_DBFS) }
    var currentMeter by remember { mutableFloatStateOf(0f) }
    var waveformBars by remember { mutableStateOf(List(60) { 0f }) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var micSessionId by remember { mutableStateOf(0L) }

    fun stopAllMicWork() {
        micSessionId++
        activeJob?.cancel()
        activeJob = null
        isMonitoring = false
        currentMeter = 0f
        currentRmsDb = AudioMath.MIN_DBFS
        if (loopbackPhase == LoopbackPhase.RECORDING || loopbackPhase == LoopbackPhase.PLAYING) {
            loopbackPhase = LoopbackPhase.IDLE
            loopbackProgress = 0f
        }
    }

    fun pushMeterReading(rmsDb: Double, samplePeakDb: Double, level: Float) {
        currentRmsDb = rmsDb
        peakDb = max(peakDb, samplePeakDb)
        currentMeter = level
        waveformBars = (waveformBars.drop(1) + level)
    }

    fun startMonitor() {
        val previousJob = activeJob
        val mySession = ++micSessionId
        recorderError = false
        isMonitoring = true
        if (loopbackPhase == LoopbackPhase.RECORDING || loopbackPhase == LoopbackPhase.PLAYING) {
            loopbackPhase = LoopbackPhase.IDLE
            loopbackProgress = 0f
        }
        activeJob = scope.launch {
            previousJob?.cancelAndJoin()
            if (micSessionId != mySession) return@launch
            try {
                MicRecorderEngine.monitorMicrophone { reading ->
                    scope.launch(Dispatchers.Main) {
                        if (micSessionId == mySession) {
                            pushMeterReading(reading.rmsDbfs, reading.peakDbfs, reading.normalizedLevel)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                if (micSessionId == mySession) {
                    recorderError = true
                }
            } finally {
                if (micSessionId == mySession) {
                    isMonitoring = false
                }
            }
        }
    }

    fun startLoopback() {
        val previousJob = activeJob
        val mySession = ++micSessionId
        recorderError = false
        isMonitoring = false
        loopbackPhase = LoopbackPhase.RECORDING
        loopbackProgress = 0f
        activeJob = scope.launch {
            previousJob?.cancelAndJoin()
            if (micSessionId != mySession) return@launch
            try {
                MicRecorderEngine.runThreeSecondLoopback(
                    onProgress = { phase, progress ->
                        scope.launch(Dispatchers.Main) {
                            if (micSessionId == mySession) {
                                loopbackPhase = phase
                                loopbackProgress = progress
                            }
                        }
                    },
                    onReading = { reading ->
                        scope.launch(Dispatchers.Main) {
                            if (micSessionId == mySession) {
                                pushMeterReading(reading.rmsDbfs, reading.peakDbfs, reading.normalizedLevel)
                            }
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                if (micSessionId == mySession) {
                    recorderError = true
                    loopbackPhase = LoopbackPhase.IDLE
                    loopbackProgress = 0f
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDenied = !granted
        val action = pendingAction
        pendingAction = null
        if (granted && action != null) {
            when (action) {
                PendingMicAction.MONITOR -> startMonitor()
                PendingMicAction.LOOPBACK -> startLoopback()
            }
        }
    }

    fun requestAndRun(action: PendingMicAction) {
        val grantedNow = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (grantedNow) {
            permissionDenied = false
            when (action) {
                PendingMicAction.MONITOR -> startMonitor()
                PendingMicAction.LOOPBACK -> startLoopback()
            }
        } else {
            pendingAction = action
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(isLifecycleStarted) {
        if (!isLifecycleStarted) {
            stopAllMicWork()
        } else {
            val grantedNow = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (grantedNow) {
                permissionDenied = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopAllMicWork()
        }
    }

    val isLoopbackBusy = loopbackPhase == LoopbackPhase.RECORDING || loopbackPhase == LoopbackPhase.PLAYING

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = if (permissionDenied) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (permissionDenied) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (permissionDenied) R.string.audiotest_mic_permission_denied
                            else R.string.audiotest_mic_permission_hint
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (permissionDenied) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        ) {
                            Text(stringResource(R.string.audiotest_mic_open_settings))
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.audiotest_mic_meter_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = { peakDb = AudioMath.MIN_DBFS }) {
                            Text(stringResource(R.string.audiotest_mic_reset_peak))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.audiotest_mic_rms_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.audiotest_mic_db_value, currentRmsDb),
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.audiotest_mic_peak_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.audiotest_mic_db_value, peakDb),
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    DbLevelMeterBar(
                        level = currentMeter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    )

                    Text(
                        text = stringResource(R.string.audiotest_mic_waveform_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    WaveformBarChart(
                        bars = waveformBars,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )

                    if (recorderError) {
                        Text(
                            text = stringResource(R.string.audiotest_mic_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        enabled = !isLoopbackBusy,
                        onClick = {
                            if (isMonitoring) {
                                stopAllMicWork()
                            } else {
                                requestAndRun(PendingMicAction.MONITOR)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = if (isMonitoring) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        }
                    ) {
                        Text(
                            stringResource(
                                if (isMonitoring) R.string.audiotest_mic_stop_monitor
                                else R.string.audiotest_mic_start_monitor
                            )
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.audiotest_mic_loopback_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.audiotest_mic_loopback_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (loopbackPhase != LoopbackPhase.IDLE) {
                        val pct = (loopbackProgress * 100f).roundToInt().coerceIn(0, 100)
                        val phaseText = when (loopbackPhase) {
                            LoopbackPhase.RECORDING -> stringResource(R.string.audiotest_mic_status_recording, pct)
                            LoopbackPhase.PLAYING -> stringResource(R.string.audiotest_mic_status_playing, pct)
                            LoopbackPhase.COMPLETED -> stringResource(R.string.audiotest_mic_status_done)
                            LoopbackPhase.IDLE -> ""
                        }
                        Text(
                            text = phaseText,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { loopbackProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    FilledTonalButton(
                        onClick = {
                            if (isLoopbackBusy) {
                                stopAllMicWork()
                            } else {
                                requestAndRun(PendingMicAction.LOOPBACK)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                if (isLoopbackBusy) R.string.audiotest_mic_stop_loopback
                                else R.string.audiotest_mic_start_loopback
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DbLevelMeterBar(
    level: Float,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val lowColor = Color(0xFF10B981)
    val midColor = Color(0xFFF59E0B)
    val highColor = Color(0xFFEF4444)

    Canvas(modifier = modifier) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = radius)

        val clamped = level.coerceIn(0f, 1f)
        if (clamped > 0f) {
            val fillWidth = size.width * clamped
            val barColor = when {
                clamped >= 0.85f -> highColor
                clamped >= 0.60f -> midColor
                else -> lowColor
            }
            drawRoundRect(
                color = barColor,
                size = Size(fillWidth, size.height),
                cornerRadius = radius
            )
        }
    }
}

@Composable
private fun WaveformBarChart(
    bars: List<Float>,
    modifier: Modifier = Modifier
) {
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val barPrimary = MaterialTheme.colorScheme.primary
    val barPeak = Color(0xFFEF4444)
    val centerLine = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier) {
        drawRoundRect(
            color = bgColor,
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        val midY = size.height / 2f
        drawLine(
            color = centerLine,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )
        if (bars.isEmpty()) return@Canvas

        val padX = 6.dp.toPx()
        val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)
        val slotWidth = usableWidth / bars.size.toFloat()
        val barWidth = (slotWidth * 0.62f).coerceAtLeast(2f)
        val maxHalfHeight = (size.height * 0.44f).coerceAtLeast(2f)

        bars.forEachIndexed { index, value ->
            val clamped = value.coerceIn(0f, 1f)
            val halfH = max(2.dp.toPx(), clamped * maxHalfHeight)
            val x = padX + index * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = if (clamped >= 0.85f) barPeak else barPrimary,
                topLeft = Offset(x, midY - halfH),
                size = Size(barWidth, halfH * 2f),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun CapabilityRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium
        )
    }
}
