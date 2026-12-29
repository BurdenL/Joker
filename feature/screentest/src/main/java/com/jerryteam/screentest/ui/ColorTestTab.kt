package com.jerryteam.screentest.ui

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jerryteam.screentest.R
import com.jerryteam.screentest.engine.DisplayInfoCollector
import kotlinx.coroutines.delay

enum class ColorTestPattern(val labelRes: Int) {
    RED(R.string.pattern_red),
    GREEN(R.string.pattern_green),
    BLUE(R.string.pattern_blue),
    WHITE(R.string.pattern_white),
    BLACK(R.string.pattern_black),
    GRAY_50(R.string.pattern_gray50),
    RGB_GRADIENT(R.string.pattern_rgb_gradient),
    COLOR_BARS(R.string.pattern_color_bars)
}

@Composable
fun ColorTestTab(
    onLaunchFullscreen: (startIndex: Int) -> Unit
) {
    val patterns = ColorTestPattern.entries

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.color_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.color_card_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onLaunchFullscreen(0) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_start_fullscreen))
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.color_patterns_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        val rows = patterns.chunked(2)
        items(rows.size) { rowIndex ->
            val pair = rows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { pattern ->
                    val index = patterns.indexOf(pattern)
                    ElevatedCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onLaunchFullscreen(index) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            ColorPatternCanvas(
                                pattern = pattern,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(pattern.labelRes),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun FullscreenColorTestOverlay(
    initialIndex: Int,
    onExit: () -> Unit
) {
    val patterns = ColorTestPattern.entries
    var currentIndex by rememberSaveable(initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, patterns.lastIndex))
    }
    var showHint by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val view = LocalView.current

    BackHandler(onBack = onExit)

    DisposableEffect(view) {
        val window = DisplayInfoCollector.findActivity(context)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousBehavior = controller?.systemBarsBehavior
        val previousCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && window != null) {
            window.attributes.layoutInDisplayCutoutMode
        } else {
            null
        }

        if (window != null) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val desiredCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                if (previousCutoutMode != desiredCutoutMode) {
                    val attrs = window.attributes
                    attrs.layoutInDisplayCutoutMode = desiredCutoutMode
                    window.attributes = attrs
                }
            }
        }

        onDispose {
            if (controller != null && previousBehavior != null) {
                controller.systemBarsBehavior = previousBehavior
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && window != null && previousCutoutMode != null) {
                val attrs = window.attributes
                attrs.layoutInDisplayCutoutMode = previousCutoutMode
                window.attributes = attrs
            }
        }
    }

    LaunchedEffect(currentIndex) {
        showHint = true
        delay(2200L)
        showHint = false
    }

    val currentPattern = patterns[currentIndex]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(patterns.size) {
                detectTapGestures(
                    onTap = {
                        currentIndex = (currentIndex + 1) % patterns.size
                    },
                    onLongPress = {
                        onExit()
                    }
                )
            }
    ) {
        ColorPatternCanvas(
            pattern = currentPattern,
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = showHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp, start = 24.dp, end = 24.dp)
        ) {
            Surface(
                color = Color(0xCC111827),
                contentColor = Color.White,
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.fullscreen_pattern_indicator,
                            currentIndex + 1,
                            patterns.size,
                            stringResource(currentPattern.labelRes)
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.fullscreen_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE5E7EB)
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorPatternCanvas(
    pattern: ColorTestPattern,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        when (pattern) {
            ColorTestPattern.RED -> drawRect(Color(0xFFFF0000))
            ColorTestPattern.GREEN -> drawRect(Color(0xFF00FF00))
            ColorTestPattern.BLUE -> drawRect(Color(0xFF0000FF))
            ColorTestPattern.WHITE -> drawRect(Color.White)
            ColorTestPattern.BLACK -> drawRect(Color.Black)
            ColorTestPattern.GRAY_50 -> drawRect(Color(0xFF808080))
            ColorTestPattern.RGB_GRADIENT -> {
                val bandHeight = size.height / 4f
                val bands = listOf(
                    listOf(Color.Black, Color(0xFFFF0000)),
                    listOf(Color.Black, Color(0xFF00FF00)),
                    listOf(Color.Black, Color(0xFF0000FF)),
                    listOf(Color.Black, Color.White)
                )
                bands.forEachIndexed { idx, colors ->
                    drawRect(
                        brush = Brush.horizontalGradient(colors),
                        topLeft = Offset(0f, idx * bandHeight),
                        size = Size(size.width, bandHeight + 1f)
                    )
                }
            }
            ColorTestPattern.COLOR_BARS -> {
                val barColors = listOf(
                    Color.White,
                    Color(0xFFFFFF00),
                    Color(0xFF00FFFF),
                    Color(0xFF00FF00),
                    Color(0xFFFF00FF),
                    Color(0xFFFF0000),
                    Color(0xFF0000FF),
                    Color.Black
                )
                val barWidth = size.width / barColors.size
                barColors.forEachIndexed { idx, color ->
                    drawRect(
                        color = color,
                        topLeft = Offset(idx * barWidth, 0f),
                        size = Size(barWidth + 1f, size.height)
                    )
                }
            }
        }
    }
}
