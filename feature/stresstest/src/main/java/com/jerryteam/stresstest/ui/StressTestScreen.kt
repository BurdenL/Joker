package com.jerryteam.stresstest.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jerryteam.stresstest.R
import com.jerryteam.stresstest.engine.MemoryStressController
import com.jerryteam.stresstest.engine.StorageStressController
import kotlinx.coroutines.delay

private enum class StressTestTab(val titleRes: Int) {
    KEEP_AWAKE(R.string.tab_keep_awake),
    MEMORY(R.string.tab_memory),
    STORAGE(R.string.tab_storage)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StressTestScreen(
    memoryController: MemoryStressController,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val storageController = remember(context) { StorageStressController(context) }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    // Keep Screen Awake state hoisted across tabs so awake session persists while inspecting RAM/Storage
    var isKeepAwake by rememberSaveable { mutableStateOf(false) }
    var useCustomBrightness by rememberSaveable { mutableStateOf(false) }
    var brightnessPercent by rememberSaveable { mutableIntStateOf(50) }
    var selectedTimerOrdinal by rememberSaveable { mutableIntStateOf(AwakeTimerOption.UNLIMITED.ordinal) }
    var remainingSeconds by rememberSaveable { mutableStateOf<Long?>(null) }
    var timerCompletedNotice by rememberSaveable { mutableStateOf(false) }
    var oledProtectionEnabled by rememberSaveable { mutableStateOf(false) }
    var showOledOverlay by rememberSaveable { mutableStateOf(false) }

    val selectedTimer = AwakeTimerOption.entries[selectedTimerOrdinal.coerceIn(0, AwakeTimerOption.entries.lastIndex)]

    // Apply & clean up FLAG_KEEP_SCREEN_ON
    DisposableEffect(isKeepAwake) {
        val window = findActivity(context)?.window
        if (isKeepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Release stress RAM chunks when leaving the Stress Test screen
    DisposableEffect(memoryController) {
        onDispose {
            memoryController.releaseAll()
        }
    }

    // Apply window brightness override without resetting on every slider drag tick
    LaunchedEffect(useCustomBrightness, brightnessPercent) {
        val window = findActivity(context)?.window ?: return@LaunchedEffect
        val attrs = window.attributes
        attrs.screenBrightness = if (useCustomBrightness) {
            (brightnessPercent.coerceIn(1, 100) / 100f)
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attrs
    }

    // Restore system brightness only when leaving StressTestScreen
    DisposableEffect(Unit) {
        val window = findActivity(context)?.window
        onDispose {
            if (window != null) {
                val attrs = window.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = attrs
            }
        }
    }

    // Auto-stop countdown timer loop (preserves remainingSeconds across rotation)
    LaunchedEffect(isKeepAwake, selectedTimer) {
        if (!isKeepAwake) {
            remainingSeconds = null
            return@LaunchedEffect
        }
        val initialSeconds = selectedTimer.totalSeconds
        if (initialSeconds == null) {
            remainingSeconds = null
            return@LaunchedEffect
        }
        val resumed = remainingSeconds
        var left = if (resumed != null && resumed in 1L..initialSeconds) resumed else initialSeconds
        remainingSeconds = left
        while (left > 0L) {
            delay(1000L)
            left--
            remainingSeconds = left
        }
        // Auto-stop when countdown hits zero
        isKeepAwake = false
        showOledOverlay = false
        useCustomBrightness = false
        timerCompletedNotice = true
    }

    val tabs = StressTestTab.entries

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.title_stress_test)) },
                    navigationIcon = {
                        if (onBack != null) {
                            JokerBackButton(onClick = onBack)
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
                            text = { Text(stringResource(tab.titleRes)) }
                        )
                    }
                }

                when (tabs[selectedTabIndex]) {
                    StressTestTab.KEEP_AWAKE -> KeepAwakeTab(
                        isKeepAwake = isKeepAwake,
                        onKeepAwakeChange = { enabled ->
                            isKeepAwake = enabled
                            if (enabled) {
                                timerCompletedNotice = false
                            } else {
                                remainingSeconds = null
                                showOledOverlay = false
                            }
                        },
                        useCustomBrightness = useCustomBrightness,
                        onUseCustomBrightnessChange = { useCustomBrightness = it },
                        brightnessPercent = brightnessPercent,
                        onBrightnessPercentChange = { brightnessPercent = it },
                        selectedTimer = selectedTimer,
                        onSelectTimer = { option ->
                            if (selectedTimerOrdinal != option.ordinal) {
                                remainingSeconds = null
                            }
                            selectedTimerOrdinal = option.ordinal
                            timerCompletedNotice = false
                        },
                        remainingSeconds = remainingSeconds,
                        timerCompletedMessage = timerCompletedNotice,
                        oledProtectionEnabled = oledProtectionEnabled,
                        onOledProtectionChange = { enabled ->
                            oledProtectionEnabled = enabled
                            if (!enabled) {
                                showOledOverlay = false
                            }
                        },
                        onLaunchOledOverlay = {
                            if (!isKeepAwake) {
                                isKeepAwake = true
                                timerCompletedNotice = false
                            }
                            showOledOverlay = true
                        }
                    )

                    StressTestTab.MEMORY -> MemoryStressTab(controller = memoryController)
                    StressTestTab.STORAGE -> StorageStressTab(controller = storageController)
                }
            }
        }

        if (showOledOverlay) {
            OledBurnInOverlay(
                remainingSeconds = remainingSeconds,
                onDismiss = { showOledOverlay = false }
            )
        }
    }
}

internal fun findActivity(context: Context): Activity? {
    var current: Context? = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
