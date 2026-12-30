package com.jerryteam.medialab.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import com.jerryteam.medialab.R
import com.jerryteam.medialab.engine.CameraCapabilityInfo
import com.jerryteam.medialab.engine.CameraLensFacing
import com.jerryteam.medialab.engine.CodecCapabilityInfo
import com.jerryteam.medialab.engine.CodecFilter
import com.jerryteam.medialab.engine.DisplayHdrInfo
import com.jerryteam.medialab.engine.MediaLabCollector
import com.jerryteam.medialab.engine.MediaLabEngine
import com.jerryteam.medialab.engine.MediaLabSnapshot
import com.jerryteam.medialab.engine.WidevineDrmInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class MediaLabTab(val titleRes: Int) {
    CODECS(R.string.medialab_tab_codecs),
    DRM_HDR(R.string.medialab_tab_drm_hdr),
    CAMERAS(R.string.medialab_tab_cameras)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaLabScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf<MediaLabSnapshot?>(null) }

    LaunchedEffect(context) {
        snapshot = withContext(Dispatchers.IO) {
            MediaLabCollector.collectSnapshot(context)
        }
    }

    val tabs = MediaLabTab.entries
    val copiedMessage = stringResource(R.string.medialab_toast_report_copied)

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
                            text = stringResource(R.string.medialab_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.medialab_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    TextButton(
                        enabled = snapshot != null,
                        onClick = {
                            val current = snapshot ?: return@TextButton
                            val report = MediaLabEngine.buildTextReport(current)
                            copyToClipboard(context, "MediaLab Report", report, copiedMessage)
                        }
                    ) {
                        Text(stringResource(R.string.medialab_action_copy_report))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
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

            val currentSnapshot = snapshot
            if (currentSnapshot == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(R.string.medialab_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                when (tabs[selectedTabIndex]) {
                    MediaLabTab.CODECS -> CodecsTab(codecs = currentSnapshot.codecs)
                    MediaLabTab.DRM_HDR -> DrmAndHdrTab(
                        widevine = currentSnapshot.widevine,
                        hdr = currentSnapshot.hdr
                    )
                    MediaLabTab.CAMERAS -> CamerasTab(cameras = currentSnapshot.cameras)
                }
            }
        }
    }
}

@Composable
private fun CodecsTab(codecs: List<CodecCapabilityInfo>) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterName by rememberSaveable { mutableStateOf(CodecFilter.ALL.name) }
    val selectedFilter = remember(selectedFilterName) {
        runCatching { CodecFilter.valueOf(selectedFilterName) }.getOrDefault(CodecFilter.ALL)
    }

    val hwCount = remember(codecs) { codecs.count { it.isHardwareAccelerated } }
    val swCount = remember(codecs, hwCount) { codecs.size - hwCount }

    val filteredCodecs = remember(codecs, selectedFilter, searchQuery) {
        MediaLabEngine.filterCodecs(codecs, selectedFilter, searchQuery)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(
                        R.string.medialab_codecs_summary,
                        codecs.size,
                        hwCount,
                        swCount
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.medialab_codecs_search_hint)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            JokerClearButton(onClick = { searchQuery = "" })
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CodecFilter.entries.forEach { filter ->
                        val labelRes = when (filter) {
                            CodecFilter.ALL -> R.string.medialab_filter_all
                            CodecFilter.HARDWARE -> R.string.medialab_filter_hardware
                            CodecFilter.SOFTWARE -> R.string.medialab_filter_software
                            CodecFilter.VIDEO -> R.string.medialab_filter_video
                            CodecFilter.AUDIO -> R.string.medialab_filter_audio
                        }
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilterName = filter.name },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
            }
        }

        if (filteredCodecs.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.medialab_codecs_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            itemsIndexed(
                items = filteredCodecs,
                key = { idx, it -> "${idx}_${it.name}_${it.isEncoder}" }
            ) { _, codec ->
                CodecItemCard(codec = codec)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CodecItemCard(codec: CodecCapabilityInfo) {
    val maxRes = MediaLabEngine.formatResolution(codec.maxVideoWidth, codec.maxVideoHeight)

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = codec.name,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadge(
                    text = stringResource(
                        if (codec.isEncoder) R.string.medialab_badge_encoder
                        else R.string.medialab_badge_decoder
                    ),
                    containerColor = if (codec.isEncoder) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (codec.isEncoder) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )

                StatusBadge(
                    text = stringResource(
                        if (codec.isHardwareAccelerated) R.string.medialab_badge_hardware
                        else R.string.medialab_badge_software
                    ),
                    containerColor = if (codec.isHardwareAccelerated) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (codec.isHardwareAccelerated) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                if (codec.isVendor == true) {
                    StatusBadge(
                        text = stringResource(R.string.medialab_badge_vendor),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                if (codec.isVideo) {
                    StatusBadge(
                        text = stringResource(R.string.medialab_badge_video),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (codec.isAudio) {
                    StatusBadge(
                        text = stringResource(R.string.medialab_badge_audio),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            InfoRow(
                label = stringResource(R.string.medialab_codec_mimes),
                value = codec.mimeTypes.joinToString(", ").ifEmpty {
                    stringResource(R.string.medialab_not_available)
                },
                monospace = true
            )

            if (maxRes != null) {
                InfoRow(
                    label = stringResource(R.string.medialab_codec_max_res),
                    value = maxRes,
                    monospace = true
                )
            }

            if (codec.maxVideoFrameRate != null) {
                InfoRow(
                    label = stringResource(R.string.medialab_codec_max_fps),
                    value = stringResource(R.string.medialab_fps_value, codec.maxVideoFrameRate),
                    monospace = true
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrmAndHdrTab(
    widevine: WidevineDrmInfo,
    hdr: DisplayHdrInfo
) {
    val notAvailable = stringResource(R.string.medialab_not_available)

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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.medialab_drm_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusBadge(
                            text = stringResource(
                                if (widevine.supported) R.string.medialab_drm_supported
                                else R.string.medialab_drm_unsupported
                            ),
                            containerColor = if (widevine.supported) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            contentColor = if (widevine.supported) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                    }

                    HorizontalDivider()

                    if (!widevine.supported) {
                        Text(
                            text = widevine.errorMessage?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.medialab_drm_unavailable_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        InfoRow(
                            label = stringResource(R.string.medialab_drm_security_level),
                            value = widevine.securityLevel ?: notAvailable,
                            monospace = true
                        )
                        InfoRow(
                            label = stringResource(R.string.medialab_drm_vendor),
                            value = widevine.vendor ?: notAvailable
                        )
                        InfoRow(
                            label = stringResource(R.string.medialab_drm_version),
                            value = widevine.version ?: notAvailable,
                            monospace = true
                        )
                        InfoRow(
                            label = stringResource(R.string.medialab_drm_system_id),
                            value = widevine.systemId ?: notAvailable,
                            monospace = true
                        )
                        InfoRow(
                            label = stringResource(R.string.medialab_drm_max_hdcp),
                            value = widevine.maxHdcpLevel ?: notAvailable,
                            monospace = true
                        )
                        InfoRow(
                            label = stringResource(R.string.medialab_drm_connected_hdcp),
                            value = widevine.connectedHdcpLevel ?: notAvailable,
                            monospace = true
                        )
                        InfoRow(
                            label = stringResource(R.string.medialab_drm_algorithms),
                            value = widevine.algorithms ?: notAvailable,
                            monospace = true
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
                        text = stringResource(R.string.medialab_hdr_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    HorizontalDivider()

                    Text(
                        text = stringResource(R.string.medialab_hdr_supported_formats),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (hdr.supportedTypes.isEmpty()) {
                        Text(
                            text = stringResource(R.string.medialab_hdr_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            hdr.supportedTypes.forEach { hdrType ->
                                StatusBadge(
                                    text = MediaLabEngine.formatHdrTypeLabel(hdrType),
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    InfoRow(
                        label = stringResource(R.string.medialab_hdr_max_luminance),
                        value = hdr.maxLuminanceNits?.let {
                            stringResource(R.string.medialab_nits_value, it)
                        } ?: notAvailable,
                        monospace = true
                    )
                    InfoRow(
                        label = stringResource(R.string.medialab_hdr_avg_luminance),
                        value = hdr.maxAverageLuminanceNits?.let {
                            stringResource(R.string.medialab_nits_value, it)
                        } ?: notAvailable,
                        monospace = true
                    )
                    InfoRow(
                        label = stringResource(R.string.medialab_hdr_min_luminance),
                        value = hdr.minLuminanceNits?.let {
                            stringResource(R.string.medialab_nits_value, it)
                        } ?: notAvailable,
                        monospace = true
                    )
                }
            }
        }
    }
}

@Composable
private fun CamerasTab(cameras: List<CameraCapabilityInfo>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.medialab_cameras_summary, cameras.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (cameras.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.medialab_cameras_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(
                items = cameras,
                key = { it.cameraId }
            ) { camera ->
                CameraItemCard(camera = camera)
            }
        }
    }
}

@Composable
private fun CameraItemCard(camera: CameraCapabilityInfo) {
    val notAvailable = stringResource(R.string.medialab_not_available)
    val lensLabel = when (camera.lensFacing) {
        CameraLensFacing.FRONT -> stringResource(R.string.medialab_lens_front)
        CameraLensFacing.BACK -> stringResource(R.string.medialab_lens_back)
        CameraLensFacing.EXTERNAL -> stringResource(R.string.medialab_lens_external)
        CameraLensFacing.UNKNOWN -> stringResource(R.string.medialab_lens_unknown)
    }
    val hwLevelLabel = MediaLabEngine.formatHardwareLevelLabel(camera.hardwareLevel)
    val jpegRes = MediaLabEngine.formatResolution(camera.maxJpegWidth, camera.maxJpegHeight)
    val jpegMp = MediaLabEngine.formatMegapixels(camera.maxJpegWidth, camera.maxJpegHeight)
    val maxJpegDisplay = when {
        jpegRes != null && jpegMp != null -> "$jpegRes ($jpegMp)"
        jpegRes != null -> jpegRes
        else -> notAvailable
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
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
                Text(
                    text = stringResource(R.string.medialab_camera_id_title, camera.cameraId),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        text = lensLabel,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    StatusBadge(
                        text = hwLevelLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            HorizontalDivider()

            InfoRow(
                label = stringResource(R.string.medialab_camera_hw_level),
                value = hwLevelLabel,
                monospace = true
            )
            InfoRow(
                label = stringResource(R.string.medialab_camera_max_jpeg),
                value = maxJpegDisplay,
                monospace = true
            )
            InfoRow(
                label = stringResource(R.string.medialab_camera_pixel_array),
                value = MediaLabEngine.formatResolution(
                    camera.pixelArrayWidth,
                    camera.pixelArrayHeight
                ) ?: notAvailable,
                monospace = true
            )
            InfoRow(
                label = stringResource(R.string.medialab_camera_sensor_size),
                value = MediaLabEngine.formatSensorSize(
                    camera.sensorWidthMm,
                    camera.sensorHeightMm
                ) ?: notAvailable,
                monospace = true
            )
            InfoRow(
                label = stringResource(R.string.medialab_camera_focal_lengths),
                value = MediaLabEngine.formatFocalLengths(camera.focalLengthsMm) ?: notAvailable,
                monospace = true
            )
            InfoRow(
                label = stringResource(R.string.medialab_camera_apertures),
                value = MediaLabEngine.formatApertures(camera.apertures) ?: notAvailable,
                monospace = true
            )
            InfoRow(
                label = stringResource(R.string.medialab_camera_flash),
                value = stringResource(
                    if (camera.flashAvailable) R.string.medialab_yes else R.string.medialab_no
                )
            )
            InfoRow(
                label = stringResource(R.string.medialab_camera_ois),
                value = stringResource(
                    if (camera.oisSupported) R.string.medialab_supported_label
                    else R.string.medialab_unsupported_label
                )
            )
        }
    }
}

@Composable
private fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    monospace: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(0.42f)
                .padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f)
        )
    }
}

private fun copyToClipboard(
    context: Context,
    label: String,
    content: String,
    toastMessage: String
) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, content))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}
