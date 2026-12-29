package com.jerryteam.stresstest.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jerryteam.stresstest.R
import com.jerryteam.stresstest.engine.StressTestFormatters
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class AwakeTimerOption(val minutes: Int?, val labelRes: Int) {
    MIN_15(15, R.string.timer_15m),
    MIN_30(30, R.string.timer_30m),
    MIN_60(60, R.string.timer_60m),
    UNLIMITED(null, R.string.timer_unlimited);

    val totalSeconds: Long?
        get() = minutes?.let { it.toLong() * 60L }
}

@Composable
fun KeepAwakeTab(
    isKeepAwake: Boolean,
    onKeepAwakeChange: (Boolean) -> Unit,
    useCustomBrightness: Boolean,
    onUseCustomBrightnessChange: (Boolean) -> Unit,
    brightnessPercent: Int,
    onBrightnessPercentChange: (Int) -> Unit,
    selectedTimer: AwakeTimerOption,
    onSelectTimer: (AwakeTimerOption) -> Unit,
    remainingSeconds: Long?,
    timerCompletedMessage: Boolean,
    oledProtectionEnabled: Boolean,
    onOledProtectionChange: (Boolean) -> Unit,
    onLaunchOledOverlay: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Master Keep Screen Awake card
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.awake_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                color = if (isKeepAwake) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isKeepAwake) R.string.awake_status_active
                                        else R.string.awake_status_inactive
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isKeepAwake) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        val keepAwakeDesc = stringResource(R.string.awake_switch_label)
                        Switch(
                            checked = isKeepAwake,
                            onCheckedChange = onKeepAwakeChange,
                            modifier = Modifier.semantics { contentDescription = keepAwakeDesc }
                        )
                    }

                    Text(
                        text = stringResource(R.string.awake_card_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isKeepAwake && remainingSeconds != null && selectedTimer.totalSeconds != null) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.awake_remaining_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = StressTestFormatters.formatCountdown(remainingSeconds),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val progress = (remainingSeconds.toFloat() / selectedTimer.totalSeconds!!.toFloat())
                            .coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (timerCompletedMessage) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.awake_timer_completed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Brightness card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.awake_brightness_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (useCustomBrightness) {
                                    stringResource(R.string.awake_brightness_custom, brightnessPercent)
                                } else {
                                    stringResource(R.string.awake_brightness_system_default)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val brightnessToggleDesc = stringResource(R.string.awake_brightness_manual_toggle)
                        Switch(
                            checked = useCustomBrightness,
                            onCheckedChange = onUseCustomBrightnessChange,
                            modifier = Modifier.semantics { contentDescription = brightnessToggleDesc }
                        )
                    }

                    Slider(
                        value = brightnessPercent.toFloat(),
                        onValueChange = { onBrightnessPercentChange(it.roundToInt().coerceIn(1, 100)) },
                        valueRange = 1f..100f,
                        enabled = useCustomBrightness,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Auto-stop timer card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.awake_timer_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AwakeTimerOption.entries.forEach { option ->
                            FilterChip(
                                selected = selectedTimer == option,
                                onClick = { onSelectTimer(option) },
                                label = { Text(stringResource(option.labelRes)) }
                            )
                        }
                    }
                }
            }
        }

        // OLED Burn-in protection card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.awake_oled_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        val oledSwitchDesc = stringResource(R.string.awake_oled_switch_label)
                        Switch(
                            checked = oledProtectionEnabled,
                            onCheckedChange = onOledProtectionChange,
                            modifier = Modifier.semantics { contentDescription = oledSwitchDesc }
                        )
                    }
                    Text(
                        text = stringResource(R.string.awake_oled_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onLaunchOledOverlay,
                        enabled = oledProtectionEnabled,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_enter_oled_overlay))
                    }
                }
            }
        }
    }
}

@Composable
fun OledBurnInOverlay(
    remainingSeconds: Long?,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    DisposableEffect(view) {
        val window = findActivity(context)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousBehavior = controller?.systemBarsBehavior
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            if (controller != null && previousBehavior != null) {
                controller.systemBarsBehavior = previousBehavior
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    var currentClock by remember { mutableStateOf(timeFormat.format(Date())) }
    var shiftStep by remember { mutableIntStateOf(0) }

    // Predefined safe anchor positions (normalized 0.15..0.85) so text shifts smoothly around the screen
    val anchorPositions = remember {
        listOf(
            0.50f to 0.25f,
            0.35f to 0.45f,
            0.65f to 0.60f,
            0.40f to 0.75f,
            0.60f to 0.35f,
            0.50f to 0.55f
        )
    }

    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            currentClock = timeFormat.format(Date())
            if (tick % 4 == 0) {
                shiftStep = (shiftStep + 1) % anchorPositions.size
            }
            tick++
            delay(1000L)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onDismiss)
    ) {
        val (nx, ny) = anchorPositions[shiftStep]
        val contentReserveX = with(density) { 180.dp.toPx() }
        val contentReserveY = with(density) { 120.dp.toPx() }
        val maxOffsetX = (constraints.maxWidth - contentReserveX).coerceAtLeast(0f)
        val maxOffsetY = (constraints.maxHeight - contentReserveY).coerceAtLeast(0f)
        val offsetX = ((nx - 0.5f) * maxOffsetX * 0.5f).roundToInt()
        val offsetY = ((ny - 0.5f) * maxOffsetY * 0.6f).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = currentClock,
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF9CA3AF)
                )
                Text(
                    text = stringResource(R.string.oled_overlay_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF6B7280)
                )
                Text(
                    text = if (remainingSeconds != null) {
                        stringResource(
                            R.string.oled_overlay_remaining,
                            StressTestFormatters.formatCountdown(remainingSeconds)
                        )
                    } else {
                        stringResource(R.string.oled_overlay_unlimited)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF6B7280)
                )
                Text(
                    text = stringResource(R.string.oled_overlay_exit_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF4B5563)
                )
            }
        }
    }
}
