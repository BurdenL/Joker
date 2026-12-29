package com.jerryteam.screentest.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jerryteam.screentest.R
import com.jerryteam.screentest.engine.SafeAreaSnapshot

private enum class ScreenTestTab(val titleRes: Int) {
    COLOR(R.string.tab_color_test),
    MULTI_TOUCH(R.string.tab_multi_touch),
    REFRESH_RATE(R.string.tab_refresh_rate),
    SAFE_AREA(R.string.tab_safe_area)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTestScreen(onBack: (() -> Unit)? = null) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var fullscreenColorStartIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var safeAreaOverlaySnapshot by remember { mutableStateOf<SafeAreaSnapshot?>(null) }

    val tabs = ScreenTestTab.entries

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.title_screen_test)) },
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
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    edgePadding = 12.dp
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { Text(stringResource(tab.titleRes)) }
                        )
                    }
                }

                when (tabs[selectedTabIndex]) {
                    ScreenTestTab.COLOR -> ColorTestTab(
                        onLaunchFullscreen = { startIdx ->
                            fullscreenColorStartIndex = startIdx
                        }
                    )
                    ScreenTestTab.MULTI_TOUCH -> MultiTouchTab()
                    ScreenTestTab.REFRESH_RATE -> RefreshRateTab()
                    ScreenTestTab.SAFE_AREA -> SafeAreaTab(
                        onShowFullscreenOverlay = { snap ->
                            safeAreaOverlaySnapshot = snap
                        }
                    )
                }
            }
        }

        fullscreenColorStartIndex?.let { startIndex ->
            FullscreenColorTestOverlay(
                initialIndex = startIndex,
                onExit = { fullscreenColorStartIndex = null }
            )
        }

        safeAreaOverlaySnapshot?.let { snap ->
            FullscreenSafeAreaOverlay(
                snapshot = snap,
                onDismiss = { safeAreaOverlaySnapshot = null }
            )
        }
    }
}
