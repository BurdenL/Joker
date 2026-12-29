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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.jerryteam.stresstest.R
import com.jerryteam.stresstest.engine.MemoryAllocationResult
import com.jerryteam.stresstest.engine.MemorySnapshot
import com.jerryteam.stresstest.engine.MemoryStressController
import com.jerryteam.stresstest.engine.StressTestFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MemoryStressTab(
    controller: MemoryStressController
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var snapshot by remember { mutableStateOf(MemorySnapshot()) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsWarning by remember { mutableStateOf(false) }

    LaunchedEffect(controller, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                snapshot = withContext(Dispatchers.Default) {
                    controller.readSnapshot(context)
                }
                delay(1000L)
            }
        }
    }

    fun triggerAllocate(mb: Int) {
        if (isBusy) return
        isBusy = true
        statusIsWarning = false
        statusMessage = context.getString(R.string.memory_status_allocating, mb)
        scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    controller.allocateMb(mb)
                }
                snapshot = withContext(Dispatchers.Default) {
                    controller.readSnapshot(context)
                }
                when (result) {
                    is MemoryAllocationResult.Success -> {
                        statusIsWarning = false
                        statusMessage = context.getString(R.string.memory_status_allocated, result.allocatedMb)
                    }
                    is MemoryAllocationResult.OutOfMemory -> {
                        statusIsWarning = true
                        statusMessage = context.getString(R.string.memory_status_oom, result.requestedMb)
                    }
                    MemoryAllocationResult.Discarded -> {
                        statusIsWarning = false
                        statusMessage = null
                    }
                }
            } finally {
                isBusy = false
            }
        }
    }

    fun triggerRelease(releaseAllChunks: Boolean) {
        if (isBusy) return
        isBusy = true
        scope.launch {
            try {
                val freed = withContext(Dispatchers.Default) {
                    val bytes = if (releaseAllChunks) {
                        controller.releaseAll()
                    } else {
                        controller.releaseLast()
                    }
                    if (bytes > 0L) {
                        System.gc()
                    }
                    bytes
                }
                snapshot = withContext(Dispatchers.Default) {
                    controller.readSnapshot(context)
                }
                statusIsWarning = false
                statusMessage = if (freed > 0L) {
                    val resId = if (releaseAllChunks) {
                        R.string.memory_status_released_all
                    } else {
                        R.string.memory_status_released_last
                    }
                    context.getString(resId, StressTestFormatters.formatBytes(freed))
                } else {
                    context.getString(R.string.memory_status_nothing_to_release)
                }
            } finally {
                isBusy = false
            }
        }
    }

    val sysFraction = StressTestFormatters.computeUsageFraction(
        snapshot.systemUsedBytes,
        snapshot.systemTotalBytes
    )
    val heapFraction = StressTestFormatters.computeUsageFraction(
        snapshot.heapUsedBytes,
        snapshot.heapMaxBytes
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // System RAM Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.memory_system_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            color = if (snapshot.systemLowMemory) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (snapshot.systemLowMemory) R.string.memory_low_flag_yes
                                    else R.string.memory_low_flag_no
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (snapshot.systemLowMemory) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = stringResource(
                            R.string.memory_avail_total_format,
                            StressTestFormatters.formatBytes(snapshot.systemAvailBytes),
                            StressTestFormatters.formatBytes(snapshot.systemTotalBytes)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace
                    )

                    LinearProgressIndicator(
                        progress = { sysFraction },
                        modifier = Modifier.fillMaxWidth()
                    )

                    StressKeyValueRow(
                        label = stringResource(R.string.memory_low_flag_label),
                        value = stringResource(
                            if (snapshot.systemLowMemory) R.string.memory_low_flag_yes
                            else R.string.memory_low_flag_no
                        )
                    )
                    StressKeyValueRow(
                        label = stringResource(R.string.memory_threshold_label),
                        value = StressTestFormatters.formatBytes(snapshot.systemThresholdBytes)
                    )
                }
            }
        }

        // JVM Heap Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.memory_heap_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(
                            R.string.memory_used_max_format,
                            StressTestFormatters.formatBytes(snapshot.heapUsedBytes),
                            StressTestFormatters.formatBytes(snapshot.heapMaxBytes)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace
                    )
                    LinearProgressIndicator(
                        progress = { heapFraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    StressKeyValueRow(
                        label = stringResource(R.string.memory_allocated_heap_label),
                        value = StressTestFormatters.formatBytes(snapshot.heapCommittedBytes)
                    )
                }
            }
        }

        // Simulator Controls Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.memory_controls_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.memory_controls_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.memory_held_summary_format,
                            StressTestFormatters.formatBytes(snapshot.simulatorHeldBytes),
                            snapshot.simulatorChunkCount
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { triggerAllocate(16) },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_alloc_16mb))
                        }
                        Button(
                            onClick = { triggerAllocate(64) },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_alloc_64mb))
                        }
                        Button(
                            onClick = { triggerAllocate(128) },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_alloc_128mb))
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { triggerRelease(releaseAllChunks = false) },
                            enabled = !isBusy && snapshot.simulatorChunkCount > 0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_release_last))
                        }
                        Button(
                            onClick = { triggerRelease(releaseAllChunks = true) },
                            enabled = !isBusy && snapshot.simulatorChunkCount > 0,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_release_all))
                        }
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
    }
}

@Composable
internal fun StressKeyValueRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium
        )
    }
}
