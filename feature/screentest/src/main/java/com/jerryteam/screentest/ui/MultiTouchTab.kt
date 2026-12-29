package com.jerryteam.screentest.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jerryteam.screentest.R
import kotlin.math.max
import kotlin.math.roundToInt

private data class ActivePointer(
    val id: Long,
    val displayNumber: Int,
    val position: Offset,
    val color: Color
)

private data class TouchTrail(
    val points: List<Offset>,
    val color: Color
)

private data class MultiTouchState(
    val activePointers: Map<Long, ActivePointer> = emptyMap(),
    val trails: Map<Long, TouchTrail> = emptyMap(),
    val maxSimultaneous: Int = 0
)

private val PointerPalette = listOf(
    Color(0xFFEF4444), // Red
    Color(0xFF22C55E), // Green
    Color(0xFF3B82F6), // Blue
    Color(0xFFF59E0B), // Amber
    Color(0xFFA855F7), // Purple
    Color(0xFF06B6D4), // Cyan
    Color(0xFFEC4899), // Pink
    Color(0xFF84CC16), // Lime
    Color(0xFFF97316), // Orange
    Color(0xFF14B8A6)  // Teal
)

private const val MAX_TRAIL_POINTS = 64
private const val MAX_STORED_TRAILS = 16

@Composable
fun MultiTouchTab() {
    var state by remember { mutableStateOf(MultiTouchState()) }
    var clearNonce by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val density = LocalDensity.current

    val labelTextPaint = remember(density) {
        Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 12.dp.toPx() }
            typeface = Typeface.MONOSPACE
            color = android.graphics.Color.WHITE
        }
    }
    val labelBgPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = 0xCC111827.toInt()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column {
                        Text(
                            text = stringResource(R.string.touch_active_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = state.activePointers.size.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.touch_max_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = state.maxSimultaneous.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        state = MultiTouchState()
                        clearNonce++
                    }
                ) {
                    Text(stringResource(R.string.screentest_action_clear))
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0F172A))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            if (state.activePointers.isEmpty() && state.trails.isEmpty()) {
                Text(
                    text = stringResource(R.string.touch_canvas_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp)
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(clearNonce) {
                        var nextColorIndex = 0
                        val idToDisplay = mutableMapOf<Long, Pair<Int, Color>>()
                        val activeMap = linkedMapOf<Long, ActivePointer>()
                        val trailMap = linkedMapOf<Long, TouchTrail>()

                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()

                                for (change in event.changes) {
                                    val pid = change.id.value
                                    val pos = change.position

                                    if (change.pressed) {
                                        val (displayNum, color) = idToDisplay.getOrPut(pid) {
                                            val idx = nextColorIndex++
                                            val assignedColor =
                                                PointerPalette[idx % PointerPalette.size]
                                            (idx % PointerPalette.size + 1) to assignedColor
                                        }
                                        activeMap[pid] = ActivePointer(
                                            id = pid,
                                            displayNumber = displayNum,
                                            position = pos,
                                            color = color
                                        )
                                        val existing = trailMap[pid]?.points.orEmpty()
                                        val updatedPoints = if (existing.size >= MAX_TRAIL_POINTS) {
                                            existing.drop(existing.size - MAX_TRAIL_POINTS + 1) + pos
                                        } else {
                                            existing + pos
                                        }
                                        trailMap.remove(pid)
                                        trailMap[pid] = TouchTrail(
                                            points = updatedPoints,
                                            color = color
                                        )
                                        while (trailMap.size > MAX_STORED_TRAILS) {
                                            val oldestInactive = trailMap.keys.firstOrNull { !activeMap.containsKey(it) }
                                                ?: break
                                            trailMap.remove(oldestInactive)
                                        }
                                    } else {
                                        activeMap.remove(pid)
                                        idToDisplay.remove(pid)
                                    }
                                    change.consume()
                                }

                                val newMax = max(state.maxSimultaneous, activeMap.size)
                                state = MultiTouchState(
                                    activePointers = LinkedHashMap(activeMap),
                                    trails = LinkedHashMap(trailMap),
                                    maxSimultaneous = newMax
                                )
                            }
                        }
                    }
            ) {
                // Draw subtle grid
                val gridStep = 48.dp.toPx()
                val gridColor = Color(0xFF1E293B)
                var gx = gridStep
                while (gx < size.width) {
                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    gx += gridStep
                }
                var gy = gridStep
                while (gy < size.height) {
                    drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    gy += gridStep
                }

                // Draw trails
                state.trails.values.forEach { trail ->
                    if (trail.points.size >= 2) {
                        val path = Path().apply {
                            moveTo(trail.points.first().x, trail.points.first().y)
                            for (i in 1 until trail.points.size) {
                                lineTo(trail.points[i].x, trail.points[i].y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = trail.color.copy(alpha = 0.55f),
                            style = Stroke(
                                width = 4.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                // Draw active pointers with crosshairs, circles, and coordinate labels
                val outerRadius = 38.dp.toPx()
                val innerRadius = 10.dp.toPx()
                val labelPadH = 8.dp.toPx()
                val labelPadV = 4.dp.toPx()

                state.activePointers.values.forEach { pointer ->
                    val p = pointer.position
                    // Crosshairs
                    drawLine(
                        color = pointer.color.copy(alpha = 0.5f),
                        start = Offset(0f, p.y),
                        end = Offset(size.width, p.y),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawLine(
                        color = pointer.color.copy(alpha = 0.5f),
                        start = Offset(p.x, 0f),
                        end = Offset(p.x, size.height),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    // Outer ring & center dot
                    drawCircle(
                        color = pointer.color.copy(alpha = 0.22f),
                        radius = outerRadius,
                        center = p
                    )
                    drawCircle(
                        color = pointer.color,
                        radius = outerRadius,
                        center = p,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = innerRadius,
                        center = p
                    )

                    // Coordinate pill above touch point
                    val label = context.getString(
                        R.string.touch_pointer_label,
                        pointer.displayNumber,
                        p.x.roundToInt(),
                        p.y.roundToInt()
                    )
                    val textWidth = labelTextPaint.measureText(label)
                    val fm = labelTextPaint.fontMetrics
                    val textHeight = fm.descent - fm.ascent
                    val boxWidth = textWidth + labelPadH * 2f
                    val boxHeight = textHeight + labelPadV * 2f
                    val boxLeft = (p.x - boxWidth / 2f).coerceIn(8f, max(8f, size.width - boxWidth - 8f))
                    val preferredTop = p.y - outerRadius - boxHeight - 10.dp.toPx()
                    val boxTop = if (preferredTop >= 8f) preferredTop else p.y + outerRadius + 10.dp.toPx()

                    labelTextPaint.color = pointer.color.toArgb()
                    drawContext.canvas.nativeCanvas.apply {
                        drawRoundRect(
                            boxLeft,
                            boxTop,
                            boxLeft + boxWidth,
                            boxTop + boxHeight,
                            12f,
                            12f,
                            labelBgPaint
                        )
                        drawText(
                            label,
                            boxLeft + labelPadH,
                            boxTop + labelPadV - fm.ascent,
                            labelTextPaint
                        )
                    }
                }
            }
        }
    }
}
