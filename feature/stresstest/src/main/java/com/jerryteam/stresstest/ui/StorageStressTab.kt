package com.jerryteam.stresstest.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jerryteam.stresstest.R
import com.jerryteam.stresstest.engine.StorageErrorKind
import com.jerryteam.stresstest.engine.StorageSnapshot
import com.jerryteam.stresstest.engine.StorageStressController
import com.jerryteam.stresstest.engine.StorageWriteResult
import com.jerryteam.stresstest.engine.StressTestFormatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun StorageStressTab(
    controller: StorageStressController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var snapshot by remember { mutableStateOf(StorageSnapshot()) }
    var writeJob by remember { mutableStateOf<Job?>(null) }
    var writingTargetMb by remember { mutableIntStateOf(0) }
    var writeProgress by remember { mutableFloatStateOf(0f) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsWarning by remember { mutableStateOf(false) }

    val isWriting = writeJob?.isActive == true

    LaunchedEffect(controller) {
        snapshot = withContext(Dispatchers.IO) { controller.readSnapshot() }
    }

    fun startFill(mb: Int) {
        if (isWriting) return
        writingTargetMb = mb
        writeProgress = 0f
        statusMessage = null
        statusIsWarning = false

        writeJob = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    controller.createTempFileMb(mb) { p ->
                        withContext(Dispatchers.Main.immediate) {
                            writeProgress = p
                        }
                    }
                }
                snapshot = withContext(Dispatchers.IO) { controller.readSnapshot() }
                when (result) {
                    is StorageWriteResult.Created -> {
                        statusIsWarning = false
                        statusMessage = context.getString(
                            R.string.storage_status_created,
                            result.fileName,
                            StressTestFormatters.formatBytes(result.sizeBytes)
                        )
                    }
                    is StorageWriteResult.BlockedBySafetyCap -> {
                        statusIsWarning = true
                        statusMessage = context.getString(
                            R.string.storage_status_blocked_cap,
                            result.requestedMb,
                            StressTestFormatters.formatBytes(StressTestFormatters.SAFETY_RESERVE_BYTES),
                            StressTestFormatters.formatBytes(result.maxSafeBytes)
                        )
                    }
                    StorageWriteResult.Cancelled -> {
                        statusIsWarning = false
                        statusMessage = context.getString(R.string.storage_status_cancelled)
                    }
                    is StorageWriteResult.Failed -> {
                        statusIsWarning = true
                        val reasonText = when (result.kind) {
                            StorageErrorKind.CREATE_DIR_FAILED ->
                                context.getString(R.string.storage_error_create_dir)
                            StorageErrorKind.IO_FAILURE ->
                                result.detail?.takeIf { it.isNotBlank() }
                                    ?: context.getString(R.string.storage_error_io)
                        }
                        statusMessage = context.getString(R.string.storage_status_error, reasonText)
                    }
                }
            } catch (ce: CancellationException) {
                withContext(NonCancellable) {
                    val refreshed = withContext(Dispatchers.IO) { controller.readSnapshot() }
                    if (scope.isActive) {
                        snapshot = refreshed
                        statusIsWarning = false
                        statusMessage = context.getString(R.string.storage_status_cancelled)
                    }
                }
                if (!scope.isActive) throw ce
            } finally {
                writeJob = null
            }
        }
    }

    val usedFraction = StressTestFormatters.computeUsageFraction(
        snapshot.usedBytes,
        snapshot.totalBytes
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Storage overview card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.storage_overview_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(
                            R.string.storage_avail_total_format,
                            StressTestFormatters.formatBytes(snapshot.availableBytes),
                            StressTestFormatters.formatBytes(snapshot.totalBytes)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace
                    )
                    LinearProgressIndicator(
                        progress = { usedFraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    StressKeyValueRow(
                        label = stringResource(R.string.storage_safety_reserve_label),
                        value = StressTestFormatters.formatBytes(StressTestFormatters.SAFETY_RESERVE_BYTES)
                    )
                    StressKeyValueRow(
                        label = stringResource(R.string.storage_max_safe_label),
                        value = StressTestFormatters.formatBytes(snapshot.maxSafeAllocatableBytes)
                    )
                    StressKeyValueRow(
                        label = stringResource(R.string.storage_temp_used_label),
                        value = stringResource(
                            R.string.storage_temp_summary_format,
                            StressTestFormatters.formatBytes(snapshot.tempTotalBytes),
                            snapshot.tempFiles.size
                        )
                    )
                }
            }
        }

        // Filler controls card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.storage_controls_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.storage_controls_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { startFill(50) },
                            enabled = !isWriting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_fill_50mb))
                        }
                        Button(
                            onClick = { startFill(200) },
                            enabled = !isWriting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_fill_200mb))
                        }
                        Button(
                            onClick = { startFill(500) },
                            enabled = !isWriting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_fill_500mb))
                        }
                    }

                    if (isWriting) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.storage_writing_progress_format,
                                        writingTargetMb,
                                        (writeProgress * 100f).roundToInt()
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace
                                )
                                OutlinedButton(
                                    onClick = { writeJob?.cancel() }
                                ) {
                                    Text(stringResource(R.string.action_cancel_write))
                                }
                            }
                            LinearProgressIndicator(
                                progress = { writeProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    HorizontalDivider()

                    // Prominent Clean All Temp Files button
                    Button(
                        onClick = {
                            scope.launch {
                                val res = withContext(Dispatchers.IO) { controller.cleanAll() }
                                snapshot = withContext(Dispatchers.IO) { controller.readSnapshot() }
                                statusIsWarning = false
                                statusMessage = if (res.deletedCount > 0) {
                                    context.getString(
                                        R.string.storage_status_cleaned,
                                        res.deletedCount,
                                        StressTestFormatters.formatBytes(res.freedBytes)
                                    )
                                } else {
                                    context.getString(R.string.storage_status_already_clean)
                                }
                            }
                        },
                        enabled = !isWriting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_clean_all_temp))
                    }

                    statusMessage?.let { msg ->
                        Surface(
                            color = if (statusIsWarning) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (statusIsWarning) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Active temp files list
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.storage_files_list_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (snapshot.tempFiles.isEmpty()) {
                        Text(
                            text = stringResource(R.string.storage_files_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.tempFiles.forEachIndexed { index, fileInfo ->
                            if (index > 0) {
                                HorizontalDivider()
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fileInfo.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = StressTestFormatters.formatBytes(fileInfo.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                controller.deleteFile(fileInfo.name)
                                            }
                                            snapshot = withContext(Dispatchers.IO) {
                                                controller.readSnapshot()
                                            }
                                        }
                                    },
                                    enabled = !isWriting
                                ) {
                                    Text(stringResource(R.string.action_delete_file))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
