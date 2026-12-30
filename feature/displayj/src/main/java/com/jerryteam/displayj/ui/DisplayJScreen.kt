package com.jerryteam.displayj.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jerryteam.displayj.R
import com.jerryteam.displayj.label.DeviceQuickFields
import com.jerryteam.displayj.label.GaidProvider
import com.jerryteam.displayj.label.LabelAdbCommandBuilder
import com.jerryteam.displayj.label.LabelApplier
import com.jerryteam.displayj.label.LabelColor
import com.jerryteam.displayj.label.LabelConfig
import com.jerryteam.displayj.label.LabelNotifier
import com.jerryteam.displayj.label.LabelPosition
import com.jerryteam.displayj.label.LabelStore
import com.jerryteam.displayj.label.QrCodeGenerator
import com.jerryteam.displayj.label.WallpaperTarget
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplayJScreen(onBack: (() -> Unit)? = null) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.displayj_title)) },
                navigationIcon = {
                    if (onBack != null) {
                        JokerBackButton(onClick = onBack)
                    }
                }
            )
        }
    ) { innerPadding ->
        LabelScreen(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabelScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val initial = remember { LabelStore.loadConfig(context) ?: LabelConfig() }

    var title by rememberSaveable { mutableStateOf(initial.title) }
    var body by rememberSaveable { mutableStateOf(initial.body) }
    var colorKey by rememberSaveable { mutableStateOf(initial.color.storageValue) }
    var positionKey by rememberSaveable { mutableStateOf(initial.position.storageValue) }
    var targetKey by rememberSaveable { mutableStateOf(initial.wallpaperTarget.storageValue) }
    var applyWallpaper by rememberSaveable { mutableStateOf(initial.applyWallpaper) }
    var showNotification by rememberSaveable { mutableStateOf(initial.showNotification) }
    var includeQrCode by rememberSaveable { mutableStateOf(initial.includeQrCode) }
    var adbReceiverEnabled by remember { mutableStateOf(LabelStore.isAdbReceiverEnabled(context)) }
    var notifAllowed by remember { mutableStateOf(LabelNotifier.hasNotificationPermission(context)) }
    var lastSyncedStored by remember { mutableStateOf(LabelStore.loadConfig(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifAllowed = LabelNotifier.hasNotificationPermission(context)
                adbReceiverEnabled = LabelStore.isAdbReceiverEnabled(context)
                val stored = LabelStore.loadConfig(context)
                if (stored != lastSyncedStored) {
                    lastSyncedStored = stored
                    val target = stored ?: LabelConfig()
                    title = target.title
                    body = target.body
                    colorKey = target.color.storageValue
                    positionKey = target.position.storageValue
                    targetKey = target.wallpaperTarget.storageValue
                    applyWallpaper = target.applyWallpaper
                    showNotification = target.showNotification
                    includeQrCode = target.includeQrCode
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var pendingApply by remember { mutableStateOf<LabelConfig?>(null) }
    var isFetchingGaid by remember { mutableStateOf(false) }
    var isApplying by remember { mutableStateOf(false) }

    val currentConfig = LabelConfig(
        title = title,
        body = body,
        color = LabelColor.fromStorage(colorKey),
        position = LabelPosition.fromStorage(positionKey),
        wallpaperTarget = WallpaperTarget.fromStorage(targetKey),
        applyWallpaper = applyWallpaper,
        showNotification = showNotification,
        includeQrCode = includeQrCode
    )

    fun launchApply(config: LabelConfig) {
        if (isApplying) return
        coroutineScope.launch {
            isApplying = true
            try {
                when (val result = LabelApplier.applyAsync(context, config)) {
                    is LabelApplier.ApplyResult.Success -> {
                        lastSyncedStored = LabelStore.loadConfig(context)
                        notifAllowed = LabelNotifier.hasNotificationPermission(context)
                        val msg = when {
                            result.wallpaperError != null && result.notificationShown ->
                                context.getString(R.string.displayj_apply_notif_only_wallpaper_failed, result.wallpaperError)
                            result.wallpaperApplied && result.notificationShown ->
                                context.getString(R.string.apply_success)
                            result.wallpaperApplied && result.notificationPermissionDenied ->
                                context.getString(R.string.apply_wallpaper_only)
                            result.wallpaperApplied ->
                                context.getString(R.string.displayj_apply_wallpaper_done)
                            result.notificationShown ->
                                context.getString(R.string.displayj_apply_notif_done)
                            result.notificationPermissionDenied ->
                                context.getString(R.string.displayj_apply_notif_denied)
                            else ->
                                context.getString(R.string.apply_failed, result.wallpaperError ?: "Unknown")
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                    is LabelApplier.ApplyResult.Failure -> {
                        Toast.makeText(
                            context,
                            context.getString(R.string.apply_failed, result.message),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } finally {
                isApplying = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        notifAllowed = LabelNotifier.hasNotificationPermission(context)
        pendingApply?.let { launchApply(it) }
        pendingApply = null
    }

    val adbSetCommand = remember(currentConfig, context.packageName) {
        LabelAdbCommandBuilder.buildSetCommand(context.packageName, currentConfig)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live WYSIWYG Wallpaper Preview (only shown when Wallpaper delivery is enabled)
        if (applyWallpaper) {
            WallpaperPreviewCard(config = currentConfig)
        }

        // Section 1: Structured Content + Quick-Fill Chips
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.displayj_section_content),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(LabelConfig.MAX_TITLE_LENGTH) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.displayj_headline_hint)) },
                    supportingText = {
                        Text("${title.length}/${LabelConfig.MAX_TITLE_LENGTH}")
                    },
                    singleLine = true,
                    trailingIcon = if (title.isNotEmpty()) {
                        { JokerClearButton(onClick = { title = "" }) }
                    } else {
                        null
                    }
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(LabelConfig.MAX_BODY_LENGTH) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.displayj_details_hint)) },
                    supportingText = {
                        val qrByteSuffix = if (includeQrCode) {
                            val bytes = currentConfig.sanitized().fullText().toByteArray(Charsets.UTF_8).size
                            " · QR $bytes/${QrCodeGenerator.MAX_QR_PAYLOAD_BYTES} B"
                        } else {
                            ""
                        }
                        Text("${body.length}/${LabelConfig.MAX_BODY_LENGTH}$qrByteSuffix")
                    },
                    minLines = 3,
                    maxLines = 6,
                    trailingIcon = if (body.isNotEmpty()) {
                        { JokerClearButton(onClick = { body = "" }) }
                    } else {
                        null
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.displayj_quick_fill_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                body = DeviceQuickFields.appendLineIfMissing(body, DeviceQuickFields.deviceModel())
                                    .take(LabelConfig.MAX_BODY_LENGTH)
                            },
                            enabled = !isApplying,
                            label = { Text(stringResource(R.string.displayj_chip_model)) }
                        )
                        AssistChip(
                            onClick = {
                                body = DeviceQuickFields.appendLineIfMissing(body, DeviceQuickFields.androidVersion())
                                    .take(LabelConfig.MAX_BODY_LENGTH)
                            },
                            enabled = !isApplying,
                            label = { Text(stringResource(R.string.displayj_chip_android)) }
                        )
                        AssistChip(
                            onClick = {
                                coroutineScope.launch {
                                    val ip = withContext(Dispatchers.IO) { DeviceQuickFields.lanIpAddress() }
                                    if (ip != null) {
                                        body = DeviceQuickFields.appendLineIfMissing(body, "IP: $ip")
                                            .take(LabelConfig.MAX_BODY_LENGTH)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.displayj_ip_unavailable),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            enabled = !isApplying,
                            label = { Text(stringResource(R.string.displayj_chip_ip)) }
                        )
                        AssistChip(
                            onClick = {
                                val androidId = DeviceQuickFields.androidId(context)
                                if (androidId != null) {
                                    body = DeviceQuickFields.appendLineIfMissing(body, "ID: $androidId")
                                        .take(LabelConfig.MAX_BODY_LENGTH)
                                } else {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.displayj_android_id_unavailable),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            enabled = !isApplying,
                            label = { Text(stringResource(R.string.displayj_chip_android_id)) }
                        )
                        AssistChip(
                            onClick = {
                                isFetchingGaid = true
                                coroutineScope.launch {
                                    try {
                                        when (val result = GaidProvider.fetch(context)) {
                                            is GaidProvider.Result.Success -> {
                                                body = DeviceQuickFields.appendLineIfMissing(body, result.gaid)
                                                    .take(LabelConfig.MAX_BODY_LENGTH)
                                            }
                                            is GaidProvider.Result.Failure -> {
                                                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } finally {
                                        isFetchingGaid = false
                                    }
                                }
                            },
                            enabled = !isFetchingGaid && !isApplying,
                            label = {
                                Text(
                                    stringResource(
                                        if (isFetchingGaid) R.string.gaid_fetching else R.string.displayj_chip_gaid
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }

        // Section 2: Style, Background Color, Vertical Alignment & QR Code
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.displayj_section_style),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.displayj_color_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LabelColor.entries.forEach { swatch ->
                            val selected = currentConfig.color == swatch
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .semantics { contentDescription = swatch.storageValue }
                                    .clickable { colorKey = swatch.storageValue },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(swatch.argbHex))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.displayj_position_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val posOptions = listOf(
                            LabelPosition.TOP to R.string.displayj_pos_top,
                            LabelPosition.CENTER to R.string.displayj_pos_center,
                            LabelPosition.BOTTOM to R.string.displayj_pos_bottom
                        )
                        posOptions.forEach { (pos, labelRes) ->
                            FilterChip(
                                selected = currentConfig.position == pos,
                                onClick = { positionKey = pos.storageValue },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.displayj_qr_toggle),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = stringResource(R.string.displayj_qr_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = includeQrCode,
                        onCheckedChange = { includeQrCode = it }
                    )
                }

                if (includeQrCode) {
                    val qrBytes = remember(title, body) {
                        currentConfig.sanitized().fullText().toByteArray(Charsets.UTF_8).size
                    }
                    if (qrBytes > QrCodeGenerator.MAX_QR_PAYLOAD_BYTES) {
                        Text(
                            text = stringResource(
                                R.string.displayj_qr_truncated_warning,
                                QrCodeGenerator.MAX_QR_PAYLOAD_BYTES,
                                qrBytes
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Section 3: Delivery Targets (Wallpaper Target & Ongoing Notification)
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.displayj_section_delivery),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.displayj_apply_wallpaper_toggle),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = stringResource(R.string.displayj_apply_wallpaper_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = applyWallpaper,
                        onCheckedChange = { applyWallpaper = it }
                    )
                }

                if (applyWallpaper) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.displayj_target_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val targetOptions = listOf(
                                WallpaperTarget.HOME_AND_LOCK to R.string.displayj_target_both,
                                WallpaperTarget.LOCK_ONLY to R.string.displayj_target_lock,
                                WallpaperTarget.HOME_ONLY to R.string.displayj_target_home
                            )
                            targetOptions.forEach { (target, labelRes) ->
                                FilterChip(
                                    selected = currentConfig.wallpaperTarget == target,
                                    onClick = { targetKey = target.storageValue },
                                    label = { Text(stringResource(labelRes)) }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.displayj_show_notif_toggle),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = stringResource(R.string.displayj_show_notif_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showNotification,
                        onCheckedChange = {
                            showNotification = it
                            notifAllowed = LabelNotifier.hasNotificationPermission(context)
                        }
                    )
                }

                if (showNotification && !notifAllowed) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.displayj_notif_disabled_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            OutlinedButton(
                                onClick = { openNotificationSettings(context) }
                            ) {
                                Text(stringResource(R.string.displayj_open_notif_settings))
                            }
                        }
                    }
                }
            }
        }

        // Primary Apply & Clear Buttons
        Button(
            onClick = {
                val clean = currentConfig.sanitized()
                if (!clean.hasContent()) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.apply_empty_error),
                        Toast.LENGTH_SHORT
                    ).show()
                    return@Button
                }
                if (!clean.applyWallpaper && !clean.showNotification) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.displayj_no_target_error),
                        Toast.LENGTH_SHORT
                    ).show()
                    return@Button
                }
                if (clean.showNotification &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !LabelNotifier.hasNotificationPermission(context)
                ) {
                    pendingApply = clean
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    launchApply(clean)
                }
            },
            enabled = !isApplying,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(if (isApplying) R.string.apply_applying else R.string.apply_button))
        }

        TextButton(
            onClick = {
                LabelNotifier.cancel(context)
                LabelStore.clear(context)
                lastSyncedStored = null
                val defaults = LabelConfig()
                title = defaults.title
                body = defaults.body
                colorKey = defaults.color.storageValue
                positionKey = defaults.position.storageValue
                targetKey = defaults.wallpaperTarget.storageValue
                applyWallpaper = defaults.applyWallpaper
                showNotification = defaults.showNotification
                includeQrCode = defaults.includeQrCode
                Toast.makeText(
                    context,
                    context.getString(R.string.displayj_clear_success),
                    Toast.LENGTH_SHORT
                ).show()
            },
            enabled = !isApplying,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.displayj_clear_button))
        }

        // Section 4: Batch Automation (ADB)
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.displayj_section_adb),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.displayj_adb_receiver_toggle),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = stringResource(R.string.displayj_adb_receiver_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = adbReceiverEnabled,
                        onCheckedChange = { enabled ->
                            adbReceiverEnabled = enabled
                            LabelStore.setAdbReceiverEnabled(context, enabled)
                        }
                    )
                }
                Text(
                    text = stringResource(R.string.displayj_adb_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = adbSetCommand,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        ),
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = {
                            copyAdbText(context, adbSetCommand)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.displayj_adb_copy_set))
                    }
                    OutlinedButton(
                        onClick = {
                            copyAdbText(
                                context,
                                LabelAdbCommandBuilder.buildClearCommand(context.packageName)
                            )
                        }
                    ) {
                        Text(stringResource(R.string.displayj_adb_copy_clear))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun WallpaperPreviewCard(config: LabelConfig) {
    val clean = config.sanitized()
    val previewTitle = clean.title.ifEmpty {
        if (clean.body.isEmpty()) stringResource(R.string.displayj_preview_placeholder_title) else ""
    }
    val previewBody = clean.body.ifEmpty {
        if (clean.title.isEmpty()) stringResource(R.string.displayj_preview_placeholder_body) else ""
    }
    val qrPayload = clean.fullText().ifEmpty {
        stringResource(R.string.displayj_preview_placeholder_title)
    }
    val qrMatrix = remember(config.includeQrCode, qrPayload) {
        if (config.includeQrCode) QrCodeGenerator.encode(qrPayload) else null
    }

    val verticalArrangement = when (config.position) {
        LabelPosition.TOP -> Arrangement.Top
        LabelPosition.CENTER -> Arrangement.Center
        LabelPosition.BOTTOM -> Arrangement.Bottom
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.displayj_preview_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = currentDensity.density, fontScale = 1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(config.color.argbHex),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(168.dp)
                        .height(276.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 22.dp),
                        verticalArrangement = verticalArrangement,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (previewTitle.isNotEmpty()) {
                            Text(
                                text = previewTitle,
                                color = Color.White,
                                fontSize = 19.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (previewTitle.isNotEmpty() && previewBody.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        if (previewBody.isNotEmpty()) {
                            Text(
                                text = previewBody,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (qrMatrix != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            QrPreviewBox(
                                matrix = qrMatrix,
                                modifier = Modifier.size(66.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrPreviewBox(
    matrix: QrCodeGenerator.QrMatrix,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.White,
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
        ) {
            val moduleSize = size.minDimension / matrix.size.toFloat()
            val darkColor = Color(0xFF111827)
            for (y in 0 until matrix.size) {
                for (x in 0 until matrix.size) {
                    if (matrix.get(x, y)) {
                        drawRect(
                            color = darkColor,
                            topLeft = Offset(x * moduleSize, y * moduleSize),
                            size = Size(moduleSize + 0.5f, moduleSize + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

private fun copyAdbText(context: Context, command: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    runCatching {
        clipboard.setPrimaryClip(ClipData.newPlainText("DisplayJ_ADB", command))
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(
            context,
            context.getString(R.string.displayj_adb_copied_toast),
            Toast.LENGTH_SHORT
        ).show()
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
