package com.jerryteam.screentest.ui

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.Display
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jerryteam.screentest.R
import com.jerryteam.screentest.engine.DisplayInfoCollector
import com.jerryteam.screentest.engine.FrameRateAnalyzer
import com.jerryteam.screentest.engine.FrameRateSnapshot
import kotlin.math.abs

@Composable
fun RefreshRateTab() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hardwareInfo by remember(context) {
        mutableStateOf(DisplayInfoCollector.collectDisplayHardwareInfo(context))
    }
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

    // Listen to DisplayManager for live LTPO / VRR refresh-rate & mode updates
    DisposableEffect(context, isStarted) {
        if (!isStarted) {
            onDispose { }
        } else {
            hardwareInfo = DisplayInfoCollector.collectDisplayHardwareInfo(context)
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            if (dm == null) {
                onDispose { }
            } else {
                val listener = object : DisplayManager.DisplayListener {
                    override fun onDisplayAdded(displayId: Int) = Unit
                    override fun onDisplayRemoved(displayId: Int) = Unit
                    override fun onDisplayChanged(displayId: Int) {
                        if (displayId == Display.DEFAULT_DISPLAY) {
                            hardwareInfo = DisplayInfoCollector.collectDisplayHardwareInfo(context)
                        }
                    }
                }
                dm.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
                onDispose {
                    dm.unregisterDisplayListener(listener)
                }
            }
        }
    }

    val targetHz = if (hardwareInfo.currentRefreshRate > 0f) {
        hardwareInfo.currentRefreshRate.toDouble()
    } else {
        60.0
    }
    val analyzer = remember(targetHz) { FrameRateAnalyzer(windowSize = 60, targetRefreshRateHz = targetHz) }
    var fpsSnapshot by remember { mutableStateOf(FrameRateSnapshot()) }
    var barPosition by remember { mutableFloatStateOf(0f) }

    DisposableEffect(analyzer, isStarted) {
        if (!isStarted) {
            onDispose { }
        } else {
            val choreographer = Choreographer.getInstance()
            var lastStatsPushNanos = 0L
            var lastMotionNanos = -1L
            var phase = 0f

            val callback = object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    val snap = analyzer.onFrame(frameTimeNanos)

                    if (lastMotionNanos >= 0L) {
                        val deltaSec = ((frameTimeNanos - lastMotionNanos) / 1_000_000_000.0)
                            .toFloat()
                            .coerceIn(0f, 0.1f)
                        // Ping-pong phase in [0, 2) -> triangle wave [0, 1]
                        phase = (phase + deltaSec * 0.9f) % 2f
                        barPosition = 1f - abs(phase - 1f)
                    }
                    lastMotionNanos = frameTimeNanos

                    if (frameTimeNanos - lastStatsPushNanos >= 120_000_000L || lastStatsPushNanos == 0L) {
                        fpsSnapshot = snap
                        lastStatsPushNanos = frameTimeNanos
                    }

                    choreographer.postFrameCallback(this)
                }
            }

            choreographer.postFrameCallback(callback)
            onDispose {
                choreographer.removeFrameCallback(callback)
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val tickColor = MaterialTheme.colorScheme.outlineVariant

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live FPS & frame time card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.fps_live_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = {
                                analyzer.reset()
                                fpsSnapshot = FrameRateSnapshot()
                            }
                        ) {
                            Text(stringResource(R.string.action_reset_stats))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(
                            label = stringResource(R.string.fps_current_label),
                            value = if (fpsSnapshot.sampleCount > 0) {
                                stringResource(R.string.fps_value_format, fpsSnapshot.currentFps)
                            } else {
                                stringResource(R.string.fps_placeholder)
                            },
                            highlight = true,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = stringResource(R.string.fps_frame_time_label),
                            value = if (fpsSnapshot.sampleCount > 0) {
                                stringResource(R.string.frame_time_ms_format, fpsSnapshot.averageFrameTimeMs)
                            } else {
                                stringResource(R.string.fps_placeholder)
                            },
                            highlight = false,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SmallMetric(
                            label = stringResource(R.string.fps_min_label),
                            value = if (fpsSnapshot.sampleCount > 0) {
                                stringResource(R.string.fps_value_format, fpsSnapshot.minFps)
                            } else {
                                stringResource(R.string.fps_placeholder)
                            }
                        )
                        SmallMetric(
                            label = stringResource(R.string.fps_max_label),
                            value = if (fpsSnapshot.sampleCount > 0) {
                                stringResource(R.string.fps_value_format, fpsSnapshot.maxFps)
                            } else {
                                stringResource(R.string.fps_placeholder)
                            }
                        )
                        SmallMetric(
                            label = stringResource(R.string.fps_dropped_label),
                            value = fpsSnapshot.droppedFrames.toString()
                        )
                    }
                }
            }
        }

        // Smoothness scrolling jank bar
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.jank_bar_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.jank_bar_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        drawRect(color = trackColor)

                        // Reference vertical ticks to highlight motion regularity
                        val tickCount = 12
                        val step = size.width / tickCount
                        for (i in 1 until tickCount) {
                            val x = i * step
                            drawLine(
                                color = tickColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val barWidth = 44.dp.toPx()
                        val travel = (size.width - barWidth).coerceAtLeast(0f)
                        val barLeft = travel * barPosition
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(barLeft, 8.dp.toPx()),
                            size = Size(barWidth, size.height - 16.dp.toPx()),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }
                }
            }
        }

        // Display refresh rate & supported modes
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.display_modes_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    KeyValueRow(
                        label = stringResource(R.string.display_current_rate_label),
                        value = if (hardwareInfo.currentRefreshRate > 0f) {
                            stringResource(R.string.display_rate_hz_format, hardwareInfo.currentRefreshRate)
                        } else {
                            stringResource(R.string.display_unavailable)
                        }
                    )

                    KeyValueRow(
                        label = stringResource(R.string.display_active_mode_label),
                        value = hardwareInfo.activeMode?.let { mode ->
                            stringResource(
                                R.string.display_mode_format,
                                mode.physicalWidth,
                                mode.physicalHeight,
                                mode.refreshRate
                            )
                        } ?: stringResource(R.string.display_unavailable)
                    )

                    HorizontalDivider()

                    Text(
                        text = stringResource(R.string.display_supported_modes_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (hardwareInfo.supportedModes.isEmpty()) {
                        Text(
                            text = stringResource(R.string.display_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        hardwareInfo.supportedModes.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.display_mode_format,
                                        mode.physicalWidth,
                                        mode.physicalHeight,
                                        mode.refreshRate
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (mode.isActive) FontWeight.Bold else FontWeight.Normal
                                )
                                if (mode.isActive) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.display_mode_active_tag),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = if (highlight) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun SmallMetric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
internal fun KeyValueRow(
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
