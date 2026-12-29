package com.jerryteam.lanbridge.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.jerryteam.lanbridge.R
import com.jerryteam.lanbridge.engine.LanBridgeRuntime
import com.jerryteam.lanbridge.engine.LanBridgeServer
import com.jerryteam.lanbridge.engine.LanBridgeUtils
import com.jerryteam.lanbridge.engine.ServerStatus
import com.jerryteam.lanbridge.engine.SharedFileItem
import com.jerryteam.lanbridge.engine.TransferLogAction
import com.jerryteam.lanbridge.engine.TransferLogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LanBridgeTab(val titleRes: Int) {
    BRIDGE(R.string.tab_bridge),
    FILES(R.string.tab_files),
    LOGS(R.string.tab_logs)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanBridgeScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val server = remember(context) { LanBridgeRuntime.get(context) }
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = LanBridgeTab.entries

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_lan_bridge)) },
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
                LanBridgeTab.BRIDGE -> BridgeControlTab(server = server)
                LanBridgeTab.FILES -> FilesTab(server = server)
                LanBridgeTab.LOGS -> LogsTab(server = server)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BridgeControlTab(server: LanBridgeServer) {
    val context = LocalContext.current
    val status by server.status.collectAsState()
    val sharedText by server.sharedText.collectAsState()
    val pinPair by server.pinState.collectAsState()
    val (pinEnabled, pinCode) = pinPair

    var portInput by rememberSaveable { mutableStateOf("8080") }
    var editorText by rememberSaveable { mutableStateOf(sharedText) }

    LaunchedEffect(sharedText) {
        editorText = sharedText
    }

    LaunchedEffect(status) {
        val current = status
        if (current is ServerStatus.Running) {
            portInput = current.port.toString()
        }
    }

    val isRunning = status is ServerStatus.Running
    val invalidPortMsg = stringResource(R.string.server_invalid_port)
    val urlCopiedMsg = stringResource(R.string.server_url_copied)
    val urlClipLabel = stringResource(R.string.server_url_clip_label)
    val textUpdatedMsg = stringResource(R.string.text_updated_toast)
    val textCopiedMsg = stringResource(R.string.text_copied_toast)
    val clipEmptyMsg = stringResource(R.string.text_clipboard_empty)
    val textClipLabel = stringResource(R.string.text_clip_label)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.security_lan_warning),
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.server_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    StatusBadge(status = status)
                }

                OutlinedTextField(
                    value = portInput,
                    onValueChange = { input ->
                        if (input.length <= 5 && input.all { it.isDigit() }) {
                            portInput = input
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isRunning,
                    singleLine = true,
                    label = { Text(stringResource(R.string.server_port_label)) },
                    placeholder = { Text(stringResource(R.string.server_port_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.server_pin_toggle_label),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = pinEnabled,
                        onCheckedChange = { server.setPinEnabled(it) }
                    )
                }

                if (pinEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.server_pin_value_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = pinCode,
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(onClick = { server.regeneratePin() }) {
                            Text(stringResource(R.string.server_pin_regenerate))
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (isRunning) {
                                server.stop()
                            } else {
                                val parsed = portInput.toIntOrNull()
                                if (parsed == null || parsed !in 1024..65535) {
                                    Toast.makeText(context, invalidPortMsg, Toast.LENGTH_SHORT).show()
                                } else {
                                    server.start(parsed)
                                }
                            }
                        }
                    ) {
                        Text(
                            stringResource(
                                if (isRunning) R.string.server_action_stop else R.string.server_action_start
                            )
                        )
                    }

                    if (status is ServerStatus.Running) {
                        val runningStatus = status as ServerStatus.Running
                        val ip = runningStatus.ipAddress
                        val url = ip?.let { "http://$it:${runningStatus.port}" }
                        OutlinedButton(
                            enabled = url != null,
                            onClick = {
                                if (url != null) {
                                    copyToClipboard(context, urlClipLabel, url)
                                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                        Toast.makeText(context, urlCopiedMsg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        ) {
                            Text(stringResource(R.string.server_action_copy_url))
                        }
                        TextButton(onClick = { server.refreshIpAddress() }) {
                            Text(stringResource(R.string.server_action_refresh_ip))
                        }
                    }
                }

                if (status is ServerStatus.Running) {
                    val runningStatus = status as ServerStatus.Running
                    val ip = runningStatus.ipAddress
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.server_url_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ip != null) {
                        Text(
                            text = "http://$ip:${runningStatus.port}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.server_open_browser_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.server_no_lan_ip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else if (status is ServerStatus.Error) {
                    val errorStatus = status as ServerStatus.Error
                    HorizontalDivider()
                    Text(
                        text = if (errorStatus.detail.isNotBlank()) {
                            stringResource(R.string.lanbridge_server_error_detail, errorStatus.detail)
                        } else {
                            stringResource(R.string.server_status_error)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.text_board_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = editorText,
                    onValueChange = { editorText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8,
                    placeholder = { Text(stringResource(R.string.text_board_hint)) }
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            server.updateTextFromPhone(editorText)
                            Toast.makeText(context, textUpdatedMsg, Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text(stringResource(R.string.text_action_send))
                    }
                    OutlinedButton(
                        onClick = {
                            val pasted = readFromClipboard(context)
                            if (pasted.isNullOrEmpty()) {
                                Toast.makeText(context, clipEmptyMsg, Toast.LENGTH_SHORT).show()
                            } else {
                                editorText = pasted
                                server.updateTextFromPhone(pasted)
                                Toast.makeText(context, textUpdatedMsg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text(stringResource(R.string.text_action_paste))
                    }
                    OutlinedButton(
                        enabled = editorText.isNotEmpty(),
                        onClick = {
                            copyToClipboard(context, textClipLabel, editorText)
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                Toast.makeText(context, textCopiedMsg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text(stringResource(R.string.text_action_copy))
                    }
                    TextButton(
                        enabled = editorText.isNotEmpty(),
                        onClick = {
                            editorText = ""
                            server.updateTextFromPhone("")
                        }
                    ) {
                        Text(stringResource(R.string.text_action_clear))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(status: ServerStatus) {
    val label = when (status) {
        ServerStatus.Stopped -> stringResource(R.string.server_status_stopped)
        is ServerStatus.Running -> {
            if (status.fallbackUsed) {
                stringResource(R.string.server_status_running_fallback, status.port)
            } else {
                stringResource(R.string.server_status_running)
            }
        }
        is ServerStatus.Error -> stringResource(R.string.server_status_error)
    }
    val containerColor = when (status) {
        is ServerStatus.Running -> MaterialTheme.colorScheme.primaryContainer
        is ServerStatus.Error -> MaterialTheme.colorScheme.errorContainer
        ServerStatus.Stopped -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val textColor = when (status) {
        is ServerStatus.Running -> MaterialTheme.colorScheme.onPrimaryContainer
        is ServerStatus.Error -> MaterialTheme.colorScheme.onErrorContainer
        ServerStatus.Stopped -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(color = containerColor, shape = RoundedCornerShape(999.dp)) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}

@Composable
private fun FilesTab(server: LanBridgeServer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val files by server.files.collectAsState()
    var isImporting by remember { mutableStateOf(false) }
    var pendingDeleteFile by remember { mutableStateOf<SharedFileItem?>(null) }

    val addFailedMsg = stringResource(R.string.files_add_failed_toast)
    val openNoAppMsg = stringResource(R.string.files_open_no_app)

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null || isImporting) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            try {
                val importedName = withContext(Dispatchers.IO) {
                    val displayName = resolveDocumentDisplayName(context, uri) ?: "file.bin"
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        server.importLocalFile(displayName, stream)
                    }
                }
                if (importedName != null) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.files_added_toast, importedName),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(context, addFailedMsg, Toast.LENGTH_SHORT).show()
                }
            } finally {
                isImporting = false
            }
        }
    }

    pendingDeleteFile?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFile = null },
            title = { Text(stringResource(R.string.lanbridge_delete_dialog_title)) },
            text = { Text(stringResource(R.string.lanbridge_delete_dialog_body, target.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteFile = null
                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) {
                                server.deleteFileByName(target.name)
                            }
                            if (deleted) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.files_deleted_toast, target.name),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.files_action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFile = null }) {
                    Text(stringResource(R.string.lanbridge_action_cancel))
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.files_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.files_count_summary, files.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { documentPicker.launch(arrayOf("*/*")) },
                            enabled = !isImporting
                        ) {
                            Text(
                                stringResource(
                                    if (isImporting) R.string.lanbridge_files_importing else R.string.files_action_add
                                )
                            )
                        }
                    }
                    if (isImporting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (files.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.files_empty),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(files, key = { it.name }) { item ->
                FileEntryCard(
                    item = item,
                    onOpen = {
                        val file = LanBridgeUtils.resolveSafeFile(server.storageDir, item.name)
                        if (file != null && file.exists()) {
                            openFileWithIntent(context, file, openNoAppMsg)
                        }
                    },
                    onDelete = {
                        pendingDeleteFile = item
                    }
                )
            }
        }
    }
}

@Composable
private fun FileEntryCard(
    item: SharedFileItem,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = remember(item.lastModifiedMs) { formatTimestamp(item.lastModifiedMs) }
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${LanBridgeUtils.formatByteSize(item.sizeBytes)} · $timeText",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpen) {
                    Text(stringResource(R.string.files_action_open))
                }
                TextButton(onClick = onDelete) {
                    Text(
                        text = stringResource(R.string.files_action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun LogsTab(server: LanBridgeServer) {
    val logs by server.logs.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.logs_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    enabled = logs.isNotEmpty(),
                    onClick = { server.clearLogs() }
                ) {
                    Text(stringResource(R.string.logs_action_clear))
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.logs_empty),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(logs, key = { it.id }) { entry ->
                LogEntryCard(entry = entry)
            }
        }
    }
}

@Composable
private fun LogEntryCard(entry: TransferLogEntry) {
    val timeText = remember(entry.timestampMs) { formatTimeOnly(entry.timestampMs) }
    val message = when (entry.action) {
        TransferLogAction.SERVER_STARTED -> stringResource(R.string.log_server_started, entry.detail)
        TransferLogAction.SERVER_STOPPED -> stringResource(R.string.log_server_stopped)
        TransferLogAction.TEXT_RECEIVED -> stringResource(R.string.log_text_received, entry.detail)
        TransferLogAction.TEXT_UPDATED -> stringResource(R.string.log_text_updated, entry.detail)
        TransferLogAction.FILE_UPLOADED -> stringResource(R.string.log_file_uploaded, entry.detail)
        TransferLogAction.FILE_DOWNLOADED -> stringResource(R.string.log_file_downloaded, entry.detail)
        TransferLogAction.FILE_DELETED -> stringResource(R.string.log_file_deleted, entry.detail)
        TransferLogAction.FILE_ADDED_LOCAL -> stringResource(R.string.log_file_added_local, entry.detail)
        TransferLogAction.AUTH_FAILED -> stringResource(R.string.log_auth_failed, entry.detail)
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun readFromClipboard(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

private fun resolveDocumentDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
                return cursor.getString(idx)
            }
        }
    }
    return uri.lastPathSegment
}

private fun openFileWithIntent(context: Context, file: File, noAppMessage: String) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val mime = LanBridgeUtils.guessMimeType(file.name).substringBefore(';')
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, noAppMessage, Toast.LENGTH_SHORT).show() }
}

private fun formatTimestamp(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    return sdf.format(Date(millis))
}

private fun formatTimeOnly(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm:ss", Locale.US)
    return sdf.format(Date(millis))
}
