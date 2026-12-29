package com.jerryteam.screentest.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jerryteam.screentest.R
import com.jerryteam.screentest.engine.DisplayInfoCollector
import com.jerryteam.screentest.engine.InsetEdges
import com.jerryteam.screentest.engine.SafeAreaCalculator
import com.jerryteam.screentest.engine.SafeAreaSnapshot
import kotlin.math.min

private val StatusBarOverlayColor = Color(0x803B82F6)
private val NavBarOverlayColor = Color(0x8010B981)
private val CutoutOverlayColor = Color(0xCCEF4444)
private val SafeAreaBorderColor = Color(0xFF22C55E)

@Composable
fun SafeAreaTab(
    onShowFullscreenOverlay: (SafeAreaSnapshot) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val configuration = LocalConfiguration.current

    // Trigger recollection whenever any inset edge or configuration changes (including landscape)
    val statusKey = InsetEdges(
        left = WindowInsets.statusBars.getLeft(density, layoutDirection),
        top = WindowInsets.statusBars.getTop(density),
        right = WindowInsets.statusBars.getRight(density, layoutDirection),
        bottom = WindowInsets.statusBars.getBottom(density)
    )
    val navKey = InsetEdges(
        left = WindowInsets.navigationBars.getLeft(density, layoutDirection),
        top = WindowInsets.navigationBars.getTop(density),
        right = WindowInsets.navigationBars.getRight(density, layoutDirection),
        bottom = WindowInsets.navigationBars.getBottom(density)
    )
    val cutoutKey = InsetEdges(
        left = WindowInsets.displayCutout.getLeft(density, layoutDirection),
        top = WindowInsets.displayCutout.getTop(density),
        right = WindowInsets.displayCutout.getRight(density, layoutDirection),
        bottom = WindowInsets.displayCutout.getBottom(density)
    )

    var snapshot by remember {
        mutableStateOf(DisplayInfoCollector.collectSafeAreaSnapshot(context, view))
    }

    LaunchedEffect(statusKey, navKey, cutoutKey, configuration.orientation) {
        snapshot = DisplayInfoCollector.collectSafeAreaSnapshot(context, view)
    }

    val d = snapshot.density

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                val updated = DisplayInfoCollector.collectSafeAreaSnapshot(context, view)
                if (updated != snapshot) {
                    snapshot = updated
                }
            },
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Visual Preview & Actions Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.safe_area_visual_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.safe_area_visual_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Proportional Device Diagram
                    SafeAreaDiagram(
                        snapshot = snapshot,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )

                    // Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LegendChip(StatusBarOverlayColor, stringResource(R.string.legend_status_bar))
                        LegendChip(NavBarOverlayColor, stringResource(R.string.legend_nav_bar))
                        LegendChip(CutoutOverlayColor, stringResource(R.string.legend_cutout))
                        LegendChip(SafeAreaBorderColor, stringResource(R.string.legend_safe_area))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onShowFullscreenOverlay(snapshot) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_show_overlay))
                        }
                        OutlinedButton(
                            onClick = {
                                val report = DisplayInfoCollector.formatSafeAreaReport(context, snapshot)
                                val clipboard =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        ?: return@OutlinedButton
                                runCatching {
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText(
                                            context.getString(R.string.report_clipboard_label),
                                            report
                                        )
                                    )
                                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.toast_report_copied),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.screentest_action_copy_report))
                        }
                    }
                }
            }
        }

        // Window & Density
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.safe_area_screen_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    KeyValueRow(
                        label = stringResource(R.string.label_dimensions),
                        value = stringResource(
                            R.string.size_px_dp_format,
                            snapshot.windowWidthPx,
                            snapshot.windowHeightPx,
                            SafeAreaCalculator.pxToDp(snapshot.windowWidthPx, d),
                            SafeAreaCalculator.pxToDp(snapshot.windowHeightPx, d)
                        )
                    )
                    KeyValueRow(
                        label = stringResource(R.string.label_density),
                        value = stringResource(R.string.density_format, snapshot.density, snapshot.densityDpi)
                    )
                }
            }
        }

        // Usable Safe Area
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.safe_area_usable_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    KeyValueRow(
                        label = stringResource(R.string.label_safe_bounds),
                        value = stringResource(
                            R.string.bounds_px_format,
                            snapshot.safeArea.left,
                            snapshot.safeArea.top,
                            snapshot.safeArea.right,
                            snapshot.safeArea.bottom
                        )
                    )
                    KeyValueRow(
                        label = stringResource(R.string.label_safe_size),
                        value = stringResource(
                            R.string.size_px_dp_format,
                            snapshot.safeArea.width,
                            snapshot.safeArea.height,
                            SafeAreaCalculator.pxToDp(snapshot.safeArea.width, d),
                            SafeAreaCalculator.pxToDp(snapshot.safeArea.height, d)
                        )
                    )
                    KeyValueRow(
                        label = stringResource(R.string.label_safe_coverage),
                        value = stringResource(R.string.percent_format, snapshot.coveragePercent)
                    )
                }
            }
        }

        // Status Bar Insets
        item {
            InsetSectionCard(
                title = stringResource(R.string.safe_area_status_bar_title),
                edges = snapshot.statusBar,
                density = d
            )
        }

        // Navigation Bar Insets
        item {
            InsetSectionCard(
                title = stringResource(R.string.safe_area_nav_bar_title),
                edges = snapshot.navBar,
                density = d
            )
        }

        // Display Cutout Insets & Bounding Rects
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.safe_area_cutout_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    InsetEdgesRows(edges = snapshot.cutout, density = d)

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.label_cutout_rects),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!snapshot.cutoutSupported) {
                        Text(
                            text = stringResource(R.string.cutout_unsupported_api),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (snapshot.cutoutRects.isEmpty()) {
                        Text(
                            text = stringResource(R.string.cutout_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.cutoutRects.forEachIndexed { idx, rect ->
                            Text(
                                text = stringResource(
                                    R.string.cutout_rect_item_format,
                                    idx + 1,
                                    rect.left,
                                    rect.top,
                                    rect.right,
                                    rect.bottom,
                                    rect.width,
                                    rect.height
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsetSectionCard(
    title: String,
    edges: InsetEdges,
    density: Float
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            InsetEdgesRows(edges = edges, density = density)
        }
    }
}

@Composable
private fun InsetEdgesRows(
    edges: InsetEdges,
    density: Float
) {
    KeyValueRow(
        label = stringResource(R.string.label_insets_top),
        value = stringResource(R.string.px_dp_format, edges.top, SafeAreaCalculator.pxToDp(edges.top, density))
    )
    KeyValueRow(
        label = stringResource(R.string.label_insets_bottom),
        value = stringResource(R.string.px_dp_format, edges.bottom, SafeAreaCalculator.pxToDp(edges.bottom, density))
    )
    KeyValueRow(
        label = stringResource(R.string.label_insets_left),
        value = stringResource(R.string.px_dp_format, edges.left, SafeAreaCalculator.pxToDp(edges.left, density))
    )
    KeyValueRow(
        label = stringResource(R.string.label_insets_right),
        value = stringResource(R.string.px_dp_format, edges.right, SafeAreaCalculator.pxToDp(edges.right, density))
    )
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SafeAreaDiagram(
    snapshot: SafeAreaSnapshot,
    modifier: Modifier = Modifier
) {
    val bgColor = MaterialTheme.colorScheme.surfaceVariant
    val frameColor = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
    ) {
        val screenW = snapshot.windowWidthPx.coerceAtLeast(1).toFloat()
        val screenH = snapshot.windowHeightPx.coerceAtLeast(1).toFloat()
        val pad = 12.dp.toPx()
        val scale = min((size.width - pad * 2f) / screenW, (size.height - pad * 2f) / screenH)
        val drawW = screenW * scale
        val drawH = screenH * scale
        val originX = (size.width - drawW) / 2f
        val originY = (size.height - drawH) / 2f

        // Screen surface
        drawRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(originX, originY),
            size = Size(drawW, drawH)
        )

        // Status bar bands
        drawInsetBands(snapshot.statusBar, originX, originY, drawW, drawH, scale, StatusBarOverlayColor)
        // Nav bar bands
        drawInsetBands(snapshot.navBar, originX, originY, drawW, drawH, scale, NavBarOverlayColor)

        // Cutout bounding rects
        snapshot.cutoutRects.forEach { r ->
            drawRect(
                color = CutoutOverlayColor,
                topLeft = Offset(originX + r.left * scale, originY + r.top * scale),
                size = Size(r.width * scale, r.height * scale)
            )
        }

        // Safe area dashed boundary
        val safe = snapshot.safeArea
        drawRect(
            color = SafeAreaBorderColor,
            topLeft = Offset(originX + safe.left * scale, originY + safe.top * scale),
            size = Size(safe.width * scale, safe.height * scale),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
            )
        )

        // Outer screen frame
        drawRect(
            color = frameColor,
            topLeft = Offset(originX, originY),
            size = Size(drawW, drawH),
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawInsetBands(
    edges: InsetEdges,
    originX: Float,
    originY: Float,
    drawW: Float,
    drawH: Float,
    scale: Float,
    color: Color
) {
    if (edges.top > 0) {
        drawRect(
            color = color,
            topLeft = Offset(originX, originY),
            size = Size(drawW, edges.top * scale)
        )
    }
    if (edges.bottom > 0) {
        val h = edges.bottom * scale
        drawRect(
            color = color,
            topLeft = Offset(originX, originY + drawH - h),
            size = Size(drawW, h)
        )
    }
    if (edges.left > 0) {
        drawRect(
            color = color,
            topLeft = Offset(originX, originY),
            size = Size(edges.left * scale, drawH)
        )
    }
    if (edges.right > 0) {
        val w = edges.right * scale
        drawRect(
            color = color,
            topLeft = Offset(originX + drawW - w, originY),
            size = Size(w, drawH)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawScaledInsetBands(
    edges: InsetEdges,
    scaleX: Float,
    scaleY: Float,
    color: Color
) {
    if (edges.top > 0) {
        drawRect(
            color = color,
            topLeft = Offset.Zero,
            size = Size(size.width, edges.top * scaleY)
        )
    }
    if (edges.bottom > 0) {
        val h = edges.bottom * scaleY
        drawRect(
            color = color,
            topLeft = Offset(0f, size.height - h),
            size = Size(size.width, h)
        )
    }
    if (edges.left > 0) {
        drawRect(
            color = color,
            topLeft = Offset.Zero,
            size = Size(edges.left * scaleX, size.height)
        )
    }
    if (edges.right > 0) {
        val w = edges.right * scaleX
        drawRect(
            color = color,
            topLeft = Offset(size.width - w, 0f),
            size = Size(w, size.height)
        )
    }
}

@Composable
fun FullscreenSafeAreaOverlay(
    snapshot: SafeAreaSnapshot,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD90B1120))
            .clickable(onClick = onDismiss)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scaleX = size.width / snapshot.windowWidthPx.coerceAtLeast(1).toFloat()
            val scaleY = size.height / snapshot.windowHeightPx.coerceAtLeast(1).toFloat()

            // Status bar (all 4 edges for portrait & landscape)
            drawScaledInsetBands(snapshot.statusBar, scaleX, scaleY, StatusBarOverlayColor)
            // Nav bar (all 4 edges for portrait & landscape)
            drawScaledInsetBands(snapshot.navBar, scaleX, scaleY, NavBarOverlayColor)
            // Cutout rects
            snapshot.cutoutRects.forEach { r ->
                drawRect(
                    color = CutoutOverlayColor,
                    topLeft = Offset(r.left * scaleX, r.top * scaleY),
                    size = Size(r.width * scaleX, r.height * scaleY)
                )
            }
            // Safe area rectangle
            val safe = snapshot.safeArea
            drawRect(
                color = SafeAreaBorderColor,
                topLeft = Offset(safe.left * scaleX, safe.top * scaleY),
                size = Size(safe.width * scaleX, safe.height * scaleY),
                style = Stroke(
                    width = 3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f)
                )
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            color = Color(0xE6111827),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.safe_area_usable_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(
                        R.string.size_px_dp_format,
                        snapshot.safeArea.width,
                        snapshot.safeArea.height,
                        SafeAreaCalculator.pxToDp(snapshot.safeArea.width, snapshot.density),
                        SafeAreaCalculator.pxToDp(snapshot.safeArea.height, snapshot.density)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    color = SafeAreaBorderColor
                )
                Text(
                    text = stringResource(R.string.overlay_exit_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }
    }
}
