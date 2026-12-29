package com.jerryteam.sensorlab.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jerryteam.sensorlab.R
import com.jerryteam.sensorlab.engine.GnssSnapshot
import com.jerryteam.sensorlab.engine.GnssStatusState
import com.jerryteam.sensorlab.engine.SensorCatalog
import com.jerryteam.sensorlab.engine.SensorMath
import com.jerryteam.sensorlab.engine.SensorMetadata
import kotlin.math.max
import kotlin.math.min

private enum class SensorLabTab(val titleRes: Int) {
    SENSORS(R.string.tab_sensors),
    COMPASS_LEVEL(R.string.tab_compass_level),
    GNSS(R.string.tab_gnss)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorLabScreen(onBack: (() -> Unit)? = null) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = SensorLabTab.entries

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_sensor_lab)) },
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
                SensorLabTab.SENSORS -> SensorsTab()
                SensorLabTab.COMPASS_LEVEL -> CompassAndLevelTab()
                SensorLabTab.GNSS -> GnssTab()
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

@Composable
private fun SensorsTab() {
    val context = LocalContext.current
    val isLifecycleStarted = rememberIsLifecycleStarted()
    val allSensors = remember(context) { SensorCatalog.listSensors(context) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedSensorId by rememberSaveable { mutableStateOf<Int?>(null) }

    val filteredSensors = remember(allSensors, searchQuery, context) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            allSensors
        } else {
            allSensors.filter { item ->
                val typeName = SensorCatalog.typeDisplayName(context, item.type)
                item.name.contains(trimmed, ignoreCase = true) ||
                    item.vendor.contains(trimmed, ignoreCase = true) ||
                    typeName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    val selectedSensor = remember(allSensors, selectedSensorId) {
        allSensors.firstOrNull { it.id == selectedSensorId }
    }

    var latestValues by remember(selectedSensorId) { mutableStateOf<FloatArray?>(null) }
    var waveformHistory by remember(selectedSensorId) { mutableStateOf<List<FloatArray>>(emptyList()) }
    var registrationFailed by remember(selectedSensorId) { mutableStateOf(false) }

    DisposableEffect(context, selectedSensor, isLifecycleStarted) {
        val target = selectedSensor?.sensor
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (target == null || sensorManager == null || !isLifecycleStarted) {
            onDispose { }
        } else {
            val maxSamples = 80
            val ringBuffer = ArrayDeque<FloatArray>(maxSamples)
            var lastEmitMs = 0L
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastEmitMs < 40L && ringBuffer.isNotEmpty()) return
                    lastEmitMs = now
                    val copy = event.values.copyOf()
                    if (ringBuffer.size >= maxSamples) {
                        ringBuffer.removeFirst()
                    }
                    ringBuffer.addLast(copy)
                    latestValues = copy
                    waveformHistory = ringBuffer.toList()
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            val registered = sensorManager.registerListener(listener, target, SensorManager.SENSOR_DELAY_UI)
            registrationFailed = !registered
            onDispose {
                if (registered) {
                    sensorManager.unregisterListener(listener)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sensors_summary_count, allSensors.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.sensors_search_hint)) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        { JokerClearButton(onClick = { searchQuery = "" }) }
                    } else {
                        null
                    }
                )
            }
        }

        if (allSensors.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.sensors_empty),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else if (filteredSensors.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.sensors_no_match),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(filteredSensors, key = { it.id }) { item ->
                val isSelected = selectedSensorId == item.id
                SensorItemCard(
                    item = item,
                    typeName = SensorCatalog.typeDisplayName(context, item.type),
                    isMonitoring = isSelected,
                    registrationFailed = isSelected && registrationFailed,
                    liveValues = if (isSelected) latestValues else null,
                    waveformSamples = if (isSelected) waveformHistory else emptyList(),
                    onToggle = {
                        selectedSensorId = if (isSelected) null else item.id
                    }
                )
            }
        }
    }
}

@Composable
private fun SensorItemCard(
    item: SensorMetadata,
    typeName: String,
    isMonitoring: Boolean,
    registrationFailed: Boolean,
    liveValues: FloatArray?,
    waveformSamples: List<FloatArray>,
    onToggle: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = typeName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (isMonitoring) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.sensor_monitoring_badge),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        TextButton(onClick = onToggle) {
                            Text(stringResource(R.string.sensor_stop_monitoring))
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.sensor_tap_to_monitor),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SensorDetailRow(
                label = stringResource(R.string.sensor_vendor_label),
                value = item.vendor
            )
            SensorDetailRow(
                label = stringResource(R.string.sensor_type_label),
                value = "$typeName (#${item.type})"
            )
            SensorDetailRow(
                label = stringResource(R.string.sensor_power_label),
                value = stringResource(R.string.sensor_power_value, item.powerMa)
            )
            SensorDetailRow(
                label = stringResource(R.string.sensor_max_range_label),
                value = SensorMath.formatSensorValue(item.maxRange)
            )
            SensorDetailRow(
                label = stringResource(R.string.sensor_resolution_label),
                value = SensorMath.formatSensorValue(item.resolution)
            )

            if (isMonitoring) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = stringResource(R.string.sensor_live_values_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (registrationFailed) {
                    Text(
                        text = stringResource(R.string.sensorlab_register_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (liveValues == null || liveValues.isEmpty()) {
                    Text(
                        text = stringResource(R.string.sensor_waiting_samples),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val channelColors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary,
                        MaterialTheme.colorScheme.error
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        liveValues.forEachIndexed { idx, v ->
                            val axisLabel = when (idx) {
                                0 -> stringResource(R.string.sensor_axis_x)
                                1 -> stringResource(R.string.sensor_axis_y)
                                2 -> stringResource(R.string.sensor_axis_z)
                                else -> stringResource(R.string.sensor_axis_n, idx)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (idx < channelColors.size) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(channelColors[idx], CircleShape)
                                        )
                                    }
                                    Text(
                                        text = axisLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = SensorMath.formatSensorValue(v),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.sensor_waveform_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    SensorWaveformCanvas(
                        samples = waveformSamples,
                        channelColors = channelColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SensorWaveformCanvas(
    samples: List<FloatArray>,
    channelColors: List<Color>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bgColor
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Horizontal grid lines
            for (i in 0..4) {
                val y = h * (i / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (i == 2) 1.5f else 1f
                )
            }

            if (samples.size < 2) return@Canvas
            val channels = min(3, samples.maxOf { it.size })
            if (channels <= 0) return@Canvas

            var minVal = Float.POSITIVE_INFINITY
            var maxVal = Float.NEGATIVE_INFINITY
            for (sample in samples) {
                val limit = min(channels, sample.size)
                for (c in 0 until limit) {
                    val v = sample[c]
                    if (v.isFinite()) {
                        if (v < minVal) minVal = v
                        if (v > maxVal) maxVal = v
                    }
                }
            }
            if (!minVal.isFinite() || !maxVal.isFinite()) return@Canvas
            val span = max(maxVal - minVal, 0.5f)
            val padMin = minVal - span * 0.1f
            val padSpan = span * 1.2f

            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            for (c in 0 until channels) {
                val path = Path()
                var started = false
                samples.forEachIndexed { idx, sample ->
                    if (c < sample.size && sample[c].isFinite()) {
                        val x = idx * stepX
                        val normY = ((sample[c] - padMin) / padSpan).coerceIn(0f, 1f)
                        val y = h - (normY * h)
                        if (!started) {
                            path.moveTo(x, y)
                            started = true
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                }
                if (started) {
                    drawPath(
                        path = path,
                        color = channelColors[c],
                        style = Stroke(width = 3f, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

@Composable
private fun SensorDetailRow(
    label: String,
    value: String,
    valueMaxLines: Int = 1
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            maxLines = valueMaxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompassAndLevelTab() {
    val context = LocalContext.current
    val isLifecycleStarted = rememberIsLifecycleStarted()
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val accelerometer = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    val magnetometer = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    }

    val hasLevelHardware = accelerometer != null
    val hasCompassHardware = accelerometer != null && magnetometer != null

    var azimuthDegrees by remember { mutableFloatStateOf(0f) }
    var pitchDegrees by remember { mutableFloatStateOf(0f) }
    var rollDegrees by remember { mutableFloatStateOf(0f) }

    DisposableEffect(sensorManager, accelerometer, magnetometer, isLifecycleStarted) {
        if (sensorManager == null || accelerometer == null || !isLifecycleStarted) {
            onDispose { }
        } else {
            val gravity = FloatArray(3)
            val geomagnetic = FloatArray(3)
            val rotationMatrix = FloatArray(9)
            val inclinationMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            var hasGravity = false
            var hasGeomagnetic = false
            var smoothedAzimuth = 0f
            var smoothedPitch = 0f
            var smoothedRoll = 0f
            var lastEmitMs = 0L

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val alpha = 0.2f
                    when (event.sensor.type) {
                        Sensor.TYPE_ACCELEROMETER -> {
                            if (!hasGravity) {
                                System.arraycopy(event.values, 0, gravity, 0, 3)
                                hasGravity = true
                            } else {
                                for (i in 0..2) {
                                    gravity[i] += alpha * (event.values[i] - gravity[i])
                                }
                            }
                        }

                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            if (!hasGeomagnetic) {
                                System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                                hasGeomagnetic = true
                            } else {
                                for (i in 0..2) {
                                    geomagnetic[i] += alpha * (event.values[i] - geomagnetic[i])
                                }
                            }
                        }
                    }

                    val now = SystemClock.elapsedRealtime()
                    if (now - lastEmitMs < 33L) return
                    lastEmitMs = now

                    if (hasGravity && hasGeomagnetic &&
                        SensorManager.getRotationMatrix(rotationMatrix, inclinationMatrix, gravity, geomagnetic)
                    ) {
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        val rawAzimuth = SensorMath.normalizeAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                        val rawPitch = SensorMath.radiansToClampedTiltDegrees(orientation[1])
                        val rawRoll = SensorMath.radiansToClampedTiltDegrees(orientation[2])
                        smoothedAzimuth = SensorMath.smoothAzimuth(smoothedAzimuth, rawAzimuth, 0.22f)
                        smoothedPitch += 0.22f * (rawPitch - smoothedPitch)
                        smoothedRoll += 0.22f * (rawRoll - smoothedRoll)
                        azimuthDegrees = smoothedAzimuth
                        pitchDegrees = SensorMath.clampTiltDegrees(smoothedPitch)
                        rollDegrees = SensorMath.clampTiltDegrees(smoothedRoll)
                    } else if (hasGravity) {
                        val (rawPitch, rawRoll) = SensorMath.tiltFromAccelerometer(gravity[0], gravity[1], gravity[2])
                        smoothedPitch += 0.22f * (rawPitch - smoothedPitch)
                        smoothedRoll += 0.22f * (rawRoll - smoothedRoll)
                        pitchDegrees = SensorMath.clampTiltDegrees(smoothedPitch)
                        rollDegrees = SensorMath.clampTiltDegrees(smoothedRoll)
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            if (magnetometer != null) {
                sensorManager.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_UI)
            }

            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.compass_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!hasCompassHardware) {
                    Text(
                        text = stringResource(R.string.compass_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val cardinal = SensorMath.azimuthToCardinal(azimuthDegrees)
                    CompassDialCanvas(
                        azimuthDegrees = azimuthDegrees,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .aspectRatio(1f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.compass_azimuth_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.compass_degree_value, azimuthDegrees),
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.compass_direction_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(SensorCatalog.cardinalNameRes(cardinal)),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.level_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (hasLevelHardware) {
                        val balanced = SensorMath.isLevel(pitchDegrees, rollDegrees)
                        Surface(
                            color = if (balanced) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (balanced) R.string.level_status_balanced else R.string.level_status_tilted
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (!hasLevelHardware) {
                    Text(
                        text = stringResource(R.string.level_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    SpiritLevelCanvas(
                        pitchDegrees = pitchDegrees,
                        rollDegrees = rollDegrees,
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .aspectRatio(1f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.level_pitch_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.compass_degree_value, pitchDegrees),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.level_roll_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.compass_degree_value, rollDegrees),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompassDialCanvas(
    azimuthDegrees: Float,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val ringColor = MaterialTheme.colorScheme.outline
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val northColor = MaterialTheme.colorScheme.error
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val labelStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)

    val labelN = stringResource(R.string.compass_dial_n)
    val labelE = stringResource(R.string.compass_dial_e)
    val labelS = stringResource(R.string.compass_dial_s)
    val labelW = stringResource(R.string.compass_dial_w)

    val measuredCardinals = remember(
        textMeasurer,
        labelStyle,
        northColor,
        onSurfaceColor,
        labelN,
        labelE,
        labelS,
        labelW
    ) {
        listOf(
            0f to textMeasurer.measure(labelN, labelStyle.copy(color = northColor)),
            90f to textMeasurer.measure(labelE, labelStyle.copy(color = onSurfaceColor)),
            180f to textMeasurer.measure(labelS, labelStyle.copy(color = onSurfaceColor)),
            270f to textMeasurer.measure(labelW, labelStyle.copy(color = onSurfaceColor))
        )
    }

    Canvas(modifier = modifier) {
        val radius = min(size.width, size.height) * 0.44f
        val center = Offset(size.width / 2f, size.height / 2f)

        val ringStroke = 2.dp.toPx()
        val lubberOut = 7.dp.toPx()
        val lubberIn = 3.dp.toPx()
        val lubberStroke = 3.dp.toPx()
        val majorTickLen = 10.dp.toPx()
        val mediumTickLen = 7.dp.toPx()
        val minorTickLen = 4.dp.toPx()
        val majorTickStroke = 2.dp.toPx()
        val minorTickStroke = 1.dp.toPx()
        val needleHalfWidth = 6.dp.toPx()
        val centerDotRadius = 4.dp.toPx()

        // Outer dial ring
        drawCircle(
            color = ringColor,
            radius = radius,
            center = center,
            style = Stroke(width = ringStroke)
        )

        // Fixed top heading lubber marker
        drawLine(
            color = primaryColor,
            start = Offset(center.x, center.y - radius - lubberOut),
            end = Offset(center.x, center.y - radius + lubberIn),
            strokeWidth = lubberStroke,
            cap = StrokeCap.Round
        )

        // Rotating compass rose so North points to magnetic north
        rotate(degrees = -azimuthDegrees, pivot = center) {
            for (deg in 0 until 360 step 15) {
                val isMajor = deg % 90 == 0
                val isMedium = deg % 45 == 0
                val tickLength = when {
                    isMajor -> majorTickLen
                    isMedium -> mediumTickLen
                    else -> minorTickLen
                }
                val (outerX, outerY) = SensorMath.polarToCartesian(center.x, center.y, radius, deg.toFloat())
                val (innerX, innerY) = SensorMath.polarToCartesian(
                    center.x,
                    center.y,
                    radius - tickLength,
                    deg.toFloat()
                )
                drawLine(
                    color = if (deg == 0) northColor else tickColor,
                    start = Offset(innerX, innerY),
                    end = Offset(outerX, outerY),
                    strokeWidth = if (isMajor) majorTickStroke else minorTickStroke
                )
            }

            val maxLabelExtent = measuredCardinals.maxOf { (_, layout) ->
                max(layout.size.width, layout.size.height)
            }
            val labelRadius = (radius - majorTickLen - 6.dp.toPx() - maxLabelExtent / 2f)
                .coerceAtLeast(radius * 0.55f)
            measuredCardinals.forEach { (angle, layoutResult) ->
                val (tx, ty) = SensorMath.polarToCartesian(center.x, center.y, labelRadius, angle)
                drawText(
                    textLayoutResult = layoutResult,
                    topLeft = Offset(
                        tx - layoutResult.size.width / 2f,
                        ty - layoutResult.size.height / 2f
                    )
                )
            }

            // North needle
            val northNeedle = Path().apply {
                moveTo(center.x, center.y - radius * 0.52f)
                lineTo(center.x + needleHalfWidth, center.y)
                lineTo(center.x - needleHalfWidth, center.y)
                close()
            }
            drawPath(path = northNeedle, color = northColor)

            // South needle
            val southNeedle = Path().apply {
                moveTo(center.x, center.y + radius * 0.52f)
                lineTo(center.x + needleHalfWidth, center.y)
                lineTo(center.x - needleHalfWidth, center.y)
                close()
            }
            drawPath(path = southNeedle, color = ringColor)

            drawCircle(color = onSurfaceColor, radius = centerDotRadius, center = center)
        }
    }
}

@Composable
private fun SpiritLevelCanvas(
    pitchDegrees: Float,
    rollDegrees: Float,
    modifier: Modifier = Modifier
) {
    val ringColor = MaterialTheme.colorScheme.outline
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val levelColor = MaterialTheme.colorScheme.tertiary
    val tiltedColor = MaterialTheme.colorScheme.primary
    val balanced = SensorMath.isLevel(pitchDegrees, rollDegrees)

    Canvas(modifier = modifier) {
        val outerRadius = min(size.width, size.height) * 0.45f
        val center = Offset(size.width / 2f, size.height / 2f)
        val bubbleRadius = outerRadius * 0.16f
        val outerStroke = 2.dp.toPx()
        val innerStroke = 1.dp.toPx()
        val targetStroke = 1.5.dp.toPx()
        val targetPad = 3.dp.toPx()

        drawCircle(color = surfaceBg, radius = outerRadius, center = center)
        drawCircle(
            color = ringColor,
            radius = outerRadius,
            center = center,
            style = Stroke(width = outerStroke)
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.5f),
            radius = outerRadius * 0.55f,
            center = center,
            style = Stroke(width = innerStroke)
        )
        drawCircle(
            color = if (balanced) levelColor else ringColor,
            radius = bubbleRadius + targetPad,
            center = center,
            style = Stroke(width = targetStroke)
        )

        // Crosshairs
        drawLine(
            color = ringColor.copy(alpha = 0.45f),
            start = Offset(center.x - outerRadius, center.y),
            end = Offset(center.x + outerRadius, center.y),
            strokeWidth = innerStroke
        )
        drawLine(
            color = ringColor.copy(alpha = 0.45f),
            start = Offset(center.x, center.y - outerRadius),
            end = Offset(center.x, center.y + outerRadius),
            strokeWidth = innerStroke
        )

        val normX = SensorMath.normalizedBubbleOffset(rollDegrees, 45f)
        val normY = SensorMath.normalizedBubbleOffset(pitchDegrees, 45f)
        val maxTravel = (outerRadius - bubbleRadius - targetPad).coerceAtLeast(0f)
        val rawDx = normX * maxTravel
        val rawDy = normY * maxTravel
        val dist = kotlin.math.hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat()
        val scale = if (dist > maxTravel && dist > 0f) maxTravel / dist else 1f
        val bubbleCenter = Offset(center.x + rawDx * scale, center.y + rawDy * scale)

        drawCircle(
            color = if (balanced) levelColor else tiltedColor,
            radius = bubbleRadius,
            center = bubbleCenter
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.35f),
            radius = bubbleRadius * 0.38f,
            center = Offset(bubbleCenter.x - bubbleRadius * 0.25f, bubbleCenter.y - bubbleRadius * 0.25f)
        )
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun GnssTab() {
    val context = LocalContext.current
    val isLifecycleStarted = rememberIsLifecycleStarted()
    var snapshot by remember { mutableStateOf(GnssSnapshot()) }
    var trackingRequested by rememberSaveable { mutableStateOf(false) }

    fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (fineGranted) {
            trackingRequested = true
        } else {
            trackingRequested = false
            snapshot = GnssSnapshot(
                isTracking = false,
                status = GnssStatusState.PERMISSION_DENIED
            )
        }
    }

    DisposableEffect(context, trackingRequested, isLifecycleStarted) {
        if (!trackingRequested) {
            if (snapshot.isTracking) {
                snapshot = snapshot.copy(isTracking = false, status = GnssStatusState.IDLE)
            }
            onDispose { }
        } else if (!isLifecycleStarted) {
            onDispose { }
        } else if (!hasFineLocationPermission()) {
            trackingRequested = false
            snapshot = GnssSnapshot(isTracking = false, status = GnssStatusState.PERMISSION_DENIED)
            onDispose { }
        } else {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val hasGpsHardware = locationManager?.allProviders?.contains(LocationManager.GPS_PROVIDER) == true
            if (locationManager == null || !hasGpsHardware) {
                trackingRequested = false
                snapshot = GnssSnapshot(isTracking = false, status = GnssStatusState.HARDWARE_UNAVAILABLE)
                onDispose { }
            } else {
                val startedAtMs = SystemClock.elapsedRealtime()
                val gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                snapshot = GnssSnapshot(
                    isTracking = true,
                    status = if (gpsEnabled) GnssStatusState.SEARCHING else GnssStatusState.PROVIDER_DISABLED
                )

                val locationListener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        val elapsedSec = ((SystemClock.elapsedRealtime() - startedAtMs).coerceAtLeast(0L)) / 1000f
                        snapshot = snapshot.copy(
                            isTracking = true,
                            status = GnssStatusState.FIXED,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            altitudeMeters = if (location.hasAltitude()) location.altitude else null,
                            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                            speedMps = if (location.hasSpeed()) location.speed else null,
                            provider = location.provider,
                            ttffSeconds = snapshot.ttffSeconds ?: elapsedSec
                        )
                    }

                    override fun onProviderEnabled(provider: String) {
                        if (provider == LocationManager.GPS_PROVIDER && snapshot.latitude == null) {
                            snapshot = snapshot.copy(status = GnssStatusState.SEARCHING)
                        }
                    }

                    override fun onProviderDisabled(provider: String) {
                        if (provider == LocationManager.GPS_PROVIDER) {
                            snapshot = snapshot.copy(status = GnssStatusState.PROVIDER_DISABLED)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                }

                val gnssCallback = object : GnssStatus.Callback() {
                    override fun onFirstFix(ttffMillis: Int) {
                        if (ttffMillis >= 0) {
                            snapshot = snapshot.copy(ttffSeconds = ttffMillis / 1000f)
                        }
                    }

                    override fun onSatelliteStatusChanged(status: GnssStatus) {
                        val total = status.satelliteCount
                        var used = 0
                        for (i in 0 until total) {
                            if (status.usedInFix(i)) used++
                        }
                        snapshot = snapshot.copy(
                            satellitesVisible = total,
                            satellitesUsedInFix = used
                        )
                    }
                }

                try {
                    locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        1000L,
                        0f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        locationManager.registerGnssStatusCallback(context.mainExecutor, gnssCallback)
                    } else {
                        @Suppress("DEPRECATION")
                        locationManager.registerGnssStatusCallback(
                            gnssCallback,
                            Handler(Looper.getMainLooper())
                        )
                    }
                } catch (_: SecurityException) {
                    trackingRequested = false
                    snapshot = GnssSnapshot(isTracking = false, status = GnssStatusState.PERMISSION_DENIED)
                }

                onDispose {
                    runCatching { locationManager.removeUpdates(locationListener) }
                    runCatching { locationManager.unregisterGnssStatusCallback(gnssCallback) }
                }
            }
        }
    }

    val naText = stringResource(R.string.gnss_value_na)
    val copiedToast = stringResource(R.string.gnss_coords_copied)
    val clipLabel = stringResource(R.string.gnss_clipboard_label)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.gnss_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.gnss_permission_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            if (trackingRequested) {
                                trackingRequested = false
                                snapshot = snapshot.copy(isTracking = false, status = GnssStatusState.IDLE)
                            } else {
                                if (hasFineLocationPermission()) {
                                    trackingRequested = true
                                } else {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            }
                        }
                    ) {
                        Text(
                            stringResource(
                                if (trackingRequested) R.string.gnss_action_stop else R.string.gnss_action_start
                            )
                        )
                    }

                    val lat = snapshot.latitude
                    val lon = snapshot.longitude
                    OutlinedButton(
                        enabled = lat != null && lon != null,
                        onClick = {
                            if (lat != null && lon != null) {
                                val text = SensorMath.formatLatLonPair(lat, lon)
                                copyToClipboard(context, clipLabel, text)
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) {
                        Text(stringResource(R.string.gnss_action_copy_coords))
                    }
                }

                HorizontalDivider()

                SensorDetailRow(
                    label = stringResource(R.string.gnss_status_label),
                    value = stringResource(snapshot.status.labelRes),
                    valueMaxLines = 3
                )
                SensorDetailRow(
                    label = stringResource(R.string.gnss_satellites_label),
                    value = stringResource(
                        R.string.gnss_satellites_value,
                        snapshot.satellitesUsedInFix,
                        snapshot.satellitesVisible
                    )
                )
                SensorDetailRow(
                    label = stringResource(R.string.gnss_ttff_label),
                    value = snapshot.ttffSeconds?.let { stringResource(R.string.gnss_ttff_value, it) } ?: naText
                )
                SensorDetailRow(
                    label = stringResource(R.string.gnss_provider_label),
                    value = snapshot.provider ?: naText
                )
            }
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.gnss_coordinates_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                SensorDetailRow(
                    label = stringResource(R.string.gnss_latitude_label),
                    value = snapshot.latitude?.let { SensorMath.formatCoordinate(it) } ?: naText
                )
                SensorDetailRow(
                    label = stringResource(R.string.gnss_longitude_label),
                    value = snapshot.longitude?.let { SensorMath.formatCoordinate(it) } ?: naText
                )
                SensorDetailRow(
                    label = stringResource(R.string.gnss_altitude_label),
                    value = snapshot.altitudeMeters?.let { stringResource(R.string.gnss_meters_value, it) } ?: naText
                )
                SensorDetailRow(
                    label = stringResource(R.string.gnss_accuracy_label),
                    value = snapshot.accuracyMeters?.let { stringResource(R.string.gnss_meters_value, it) } ?: naText
                )
                SensorDetailRow(
                    label = stringResource(R.string.gnss_speed_label),
                    value = snapshot.speedMps?.let { stringResource(R.string.gnss_speed_value, it) } ?: naText
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
