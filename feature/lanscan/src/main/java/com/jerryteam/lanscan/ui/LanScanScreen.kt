package com.jerryteam.lanscan.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.nsd.NsdManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import com.jerryteam.lanscan.R
import com.jerryteam.lanscan.engine.LanHostResult
import com.jerryteam.lanscan.engine.LanScanProgress
import com.jerryteam.lanscan.engine.LanScanUtils
import com.jerryteam.lanscan.engine.LanScannerEngine
import com.jerryteam.lanscan.engine.LocalLanInfo
import com.jerryteam.lanscan.engine.MdnsDiscoveryController
import com.jerryteam.lanscan.engine.MdnsServiceItem
import com.jerryteam.lanscan.engine.PortRangeResult
import com.jerryteam.lanscan.engine.PortScanProgress
import com.jerryteam.lanscan.engine.PortScanResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LanScanTab(val titleRes: Int) {
    LAN(R.string.lanscan_tab_lan),
    PORT(R.string.lanscan_tab_port),
    MDNS(R.string.lanscan_tab_mdns)
}

private enum class PortScanMode {
    COMMON_DEV,
    CUSTOM_RANGE
}

private class LanScanSessionState {
    // LAN scan state
    var localLanInfo by mutableStateOf<LocalLanInfo?>(null)
    var lanScanJob by mutableStateOf<Job?>(null)
    var lanScanToken: Long = 0L
    var lanProgress by mutableStateOf(LanScanProgress(0, 254))
    var lanResults by mutableStateOf<List<LanHostResult>>(emptyList())
    var lanHasScanned by mutableStateOf(false)
    var lanScanningPrefix by mutableStateOf<String?>(null)
    var lanError by mutableStateOf<String?>(null)

    // Port scan state
    var portScanJob by mutableStateOf<Job?>(null)
    var portScanToken: Long = 0L
    var portProgress by mutableStateOf(PortScanProgress(0, 0))
    var portResults by mutableStateOf<List<PortScanResult>>(emptyList())
    var portHasScanned by mutableStateOf(false)
    var portError by mutableStateOf<String?>(null)

    // mDNS state
    var mdnsDiscovering by mutableStateOf(false)
    var mdnsServices by mutableStateOf<List<MdnsServiceItem>>(emptyList())
    var mdnsErrorCode by mutableStateOf<Int?>(null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanScanScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session = remember { LanScanSessionState() }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var subnetInput by rememberSaveable { mutableStateOf("") }
    var portTargetHost by rememberSaveable { mutableStateOf("") }
    var portModeIndex by rememberSaveable { mutableIntStateOf(0) }
    var customStartPort by rememberSaveable { mutableStateOf("8000") }
    var customEndPort by rememberSaveable { mutableStateOf("8100") }
    var selectedMdnsType by rememberSaveable {
        mutableStateOf(MdnsDiscoveryController.PRESET_SERVICE_TYPES.first())
    }

    val mdnsController = remember(context) {
        MdnsDiscoveryController(
            context = context,
            onServicesChanged = { list -> session.mdnsServices = list },
            onStateChanged = { active -> session.mdnsDiscovering = active },
            onError = { code -> session.mdnsErrorCode = code }
        )
    }

    fun refreshLocalNetwork(overwriteInputs: Boolean) {
        scope.launch {
            val detected = withContext(Dispatchers.IO) {
                LanScannerEngine.detectLocalLanInfo(context)
            }
            session.localLanInfo = detected
            if (detected != null) {
                if (overwriteInputs || subnetInput.isBlank()) {
                    subnetInput = detected.subnetPrefix
                }
                if (portTargetHost.isBlank()) {
                    portTargetHost = "${detected.subnetPrefix}.1"
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshLocalNetwork(overwriteInputs = false)
    }

    DisposableEffect(Unit) {
        onDispose {
            session.lanScanJob?.cancel()
            session.portScanJob?.cancel()
            mdnsController.stop()
        }
    }

    fun openPortScanFor(host: String) {
        session.portScanToken++
        session.portScanJob?.cancel()
        session.portScanJob = null
        session.portResults = emptyList()
        session.portProgress = PortScanProgress(0, 0)
        session.portHasScanned = false
        session.portError = null
        portTargetHost = host
        selectedTabIndex = LanScanTab.PORT.ordinal
    }

    val tabs = LanScanTab.entries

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
                        Text(stringResource(R.string.lanscan_title))
                        Text(
                            text = stringResource(R.string.lanscan_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                        text = { Text(stringResource(tab.titleRes)) }
                    )
                }
            }

            when (tabs[selectedTabIndex]) {
                LanScanTab.LAN -> LanHostScanTab(
                    session = session,
                    subnetInput = subnetInput,
                    onSubnetInputChange = {
                        subnetInput = it
                        session.lanError = null
                    },
                    onRefreshLocal = { refreshLocalNetwork(overwriteInputs = true) },
                    onStartScan = {
                        val prefix = LanScanUtils.parseSubnetPrefix(subnetInput)
                        if (prefix == null) {
                            session.lanError = context.getString(R.string.lanscan_error_invalid_subnet)
                            return@LanHostScanTab
                        }
                        val myToken = ++session.lanScanToken
                        session.lanScanJob?.cancel()
                        session.lanError = null
                        session.lanResults = emptyList()
                        session.lanHasScanned = true
                        session.lanProgress = LanScanProgress(0, 254)
                        session.lanScanningPrefix = prefix
                        val foundMap = LinkedHashMap<String, LanHostResult>()

                        session.lanScanJob = scope.launch {
                            try {
                                LanScannerEngine.scanLanSubnet(
                                    subnetPrefix = prefix,
                                    localIp = session.localLanInfo?.ipAddress,
                                    onProgress = { progress ->
                                        withContext(Dispatchers.Main) {
                                            if (session.lanScanToken == myToken &&
                                                progress.scanned >= session.lanProgress.scanned
                                            ) {
                                                session.lanProgress = progress
                                            }
                                        }
                                    },
                                    onHostFound = { host ->
                                        withContext(Dispatchers.Main) {
                                            if (session.lanScanToken == myToken) {
                                                foundMap[host.ip] = host
                                                session.lanResults = LanScanUtils.sortByIp(
                                                    foundMap.values.toList()
                                                ) { it.ip }
                                            }
                                        }
                                    }
                                )
                            } catch (_: CancellationException) {
                                // Cancelled by user
                            } finally {
                                if (session.lanScanToken == myToken) {
                                    session.lanScanJob = null
                                    session.lanScanningPrefix = null
                                }
                            }
                        }
                    },
                    onCancelScan = {
                        session.lanScanToken++
                        session.lanScanJob?.cancel()
                        session.lanScanJob = null
                        session.lanScanningPrefix = null
                    },
                    onOpenPortScan = { ip -> openPortScanFor(ip) },
                    onCopy = { value -> copyText(context, value) }
                )

                LanScanTab.PORT -> PortScanTab(
                    session = session,
                    targetHost = portTargetHost,
                    onTargetHostChange = {
                        portTargetHost = it
                        session.portError = null
                    },
                    mode = if (portModeIndex == 0) PortScanMode.COMMON_DEV else PortScanMode.CUSTOM_RANGE,
                    onModeChange = { mode ->
                        portModeIndex = if (mode == PortScanMode.COMMON_DEV) 0 else 1
                        session.portError = null
                    },
                    startPortText = customStartPort,
                    onStartPortChange = {
                        customStartPort = it.filter { ch -> ch.isDigit() }.take(5)
                        session.portError = null
                    },
                    endPortText = customEndPort,
                    onEndPortChange = {
                        customEndPort = it.filter { ch -> ch.isDigit() }.take(5)
                        session.portError = null
                    },
                    onStartScan = {
                        val host = LanScanUtils.sanitizeHostInput(portTargetHost)
                        if (host == null) {
                            session.portError = context.getString(R.string.lanscan_error_invalid_host)
                            return@PortScanTab
                        }
                        val ports = if (portModeIndex == 0) {
                            LanScanUtils.COMMON_DEV_PORTS
                        } else {
                            when (val parsed = LanScanUtils.parsePortRange(customStartPort, customEndPort)) {
                                is PortRangeResult.Valid -> parsed.ports
                                is PortRangeResult.Invalid -> {
                                    session.portError = when (parsed.reason) {
                                        PortRangeResult.ErrorReason.EMPTY ->
                                            context.getString(R.string.lanscan_error_port_empty)
                                        PortRangeResult.ErrorReason.INVALID_FORMAT ->
                                            context.getString(R.string.lanscan_error_port_format)
                                        PortRangeResult.ErrorReason.OUT_OF_RANGE ->
                                            context.getString(R.string.lanscan_error_port_range)
                                        PortRangeResult.ErrorReason.INVERTED_RANGE ->
                                            context.getString(R.string.lanscan_error_port_inverted)
                                        PortRangeResult.ErrorReason.TOO_LARGE ->
                                            context.getString(
                                                R.string.lanscan_error_port_too_large,
                                                LanScanUtils.MAX_CUSTOM_PORT_RANGE
                                            )
                                    }
                                    return@PortScanTab
                                }
                            }
                        }

                        val myToken = ++session.portScanToken
                        session.portScanJob?.cancel()
                        session.portError = null
                        session.portResults = emptyList()
                        session.portHasScanned = false
                        session.portProgress = PortScanProgress(0, ports.size)
                        val openList = mutableListOf<PortScanResult>()

                        session.portScanJob = scope.launch {
                            try {
                                val resolved = LanScannerEngine.scanPorts(
                                    host = host,
                                    ports = ports,
                                    onProgress = { progress ->
                                        withContext(Dispatchers.Main) {
                                            if (session.portScanToken == myToken &&
                                                progress.scanned >= session.portProgress.scanned
                                            ) {
                                                session.portProgress = progress
                                            }
                                        }
                                    },
                                    onPortOpen = { result ->
                                        withContext(Dispatchers.Main) {
                                            if (session.portScanToken == myToken) {
                                                openList.add(result)
                                                session.portResults = openList.sortedBy { it.port }
                                            }
                                        }
                                    }
                                )
                                if (session.portScanToken == myToken) {
                                    if (resolved) {
                                        session.portHasScanned = true
                                    } else {
                                        session.portProgress = PortScanProgress(0, 0)
                                        session.portError = context.getString(
                                            R.string.lanscan_error_host_unresolved,
                                            host
                                        )
                                    }
                                }
                            } catch (_: CancellationException) {
                                // Cancelled by user
                            } finally {
                                if (session.portScanToken == myToken) {
                                    session.portScanJob = null
                                }
                            }
                        }
                    },
                    onCancelScan = {
                        session.portScanToken++
                        session.portScanJob?.cancel()
                        session.portScanJob = null
                    },
                    onCopy = { value -> copyText(context, value) }
                )

                LanScanTab.MDNS -> MdnsDiscoveryTab(
                    session = session,
                    selectedType = selectedMdnsType,
                    onSelectType = { newType ->
                        selectedMdnsType = newType
                        session.mdnsErrorCode = null
                        if (session.mdnsDiscovering) {
                            mdnsController.start(newType)
                        }
                    },
                    onStartDiscovery = {
                        val trimmedType = selectedMdnsType.trim()
                        if (trimmedType.isEmpty()) {
                            session.mdnsErrorCode = -2
                        } else {
                            session.mdnsErrorCode = null
                            mdnsController.start(trimmedType)
                        }
                    },
                    onStopDiscovery = {
                        mdnsController.stop()
                    },
                    onOpenPortScan = { hostIp -> openPortScanFor(hostIp) },
                    onCopy = { value -> copyText(context, value) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanHostScanTab(
    session: LanScanSessionState,
    subnetInput: String,
    onSubnetInputChange: (String) -> Unit,
    onRefreshLocal: () -> Unit,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onOpenPortScan: (String) -> Unit,
    onCopy: (String) -> Unit
) {
    val isScanning = session.lanScanJob != null
    val localInfo = session.localLanInfo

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.lanscan_local_network_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = onRefreshLocal,
                            enabled = !isScanning
                        ) {
                            Text(stringResource(R.string.lanscan_action_refresh))
                        }
                    }

                    if (localInfo != null) {
                        Text(
                            text = stringResource(R.string.lanscan_local_ip_label, localInfo.ipAddress),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = stringResource(R.string.lanscan_interface_label, localInfo.interfaceName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.lanscan_no_lan_detected),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedTextField(
                        value = subnetInput,
                        onValueChange = onSubnetInputChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isScanning,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (!isScanning) onStartScan() }),
                        label = { Text(stringResource(R.string.lanscan_subnet_input_label)) },
                        placeholder = { Text(stringResource(R.string.lanscan_subnet_input_hint)) },
                        trailingIcon = {
                            if (subnetInput.isNotEmpty() && !isScanning) {
                                JokerClearButton(onClick = { onSubnetInputChange("") })
                            }
                        }
                    )

                    session.lanError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isScanning) {
                            OutlinedButton(
                                onClick = onCancelScan,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.lanscan_action_cancel))
                            }
                        } else {
                            Button(
                                onClick = onStartScan,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.lanscan_action_scan))
                            }
                        }
                    }

                    if (isScanning || session.lanProgress.scanned > 0) {
                        val fraction = if (session.lanProgress.total > 0) {
                            session.lanProgress.scanned.toFloat() / session.lanProgress.total.toFloat()
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.lanscan_progress_hosts,
                                    session.lanProgress.scanned,
                                    session.lanProgress.total
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    R.string.lanscan_hosts_found_summary,
                                    session.lanResults.size
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val scanningPrefix = session.lanScanningPrefix
                        if (isScanning && scanningPrefix != null) {
                            Text(
                                text = stringResource(R.string.lanscan_scanning_lan_status, scanningPrefix),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (session.lanResults.isEmpty() && !isScanning) {
            item {
                val emptyMsg = if (session.lanHasScanned && session.lanError == null) {
                    stringResource(R.string.lanscan_no_lan_hosts_found)
                } else {
                    stringResource(R.string.lanscan_empty_lan_results)
                }
                Text(
                    text = emptyMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
        } else if (session.lanResults.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.lanscan_tap_host_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(session.lanResults, key = { it.ip }) { host ->
                LanHostCard(
                    host = host,
                    onCopy = { onCopy(host.ip) },
                    onOpenPortScan = { onOpenPortScan(host.ip) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanHostCard(
    host: LanHostResult,
    onCopy: () -> Unit,
    onOpenPortScan: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = host.ip,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    if (host.isLocalDevice) {
                        StatusBadge(
                            text = stringResource(R.string.lanscan_badge_this_device),
                            isHighlight = false
                        )
                    }
                }
                StatusBadge(
                    text = stringResource(R.string.lanscan_latency_ms, host.latencyMs),
                    isHighlight = false
                )
            }

            if (!host.hostname.isNullOrBlank()) {
                Text(
                    text = host.hostname,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (host.openPorts.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        host.openPorts.forEach { port ->
                            val isAdb = port == LanScanUtils.ADB_PORT
                            val label = if (isAdb) {
                                stringResource(R.string.lanscan_port_adb_chip)
                            } else {
                                val svc = LanScanUtils.serviceNameForPort(port)
                                if (svc.isNotEmpty()) "$port $svc" else port.toString()
                            }
                            StatusBadge(text = label, isHighlight = isAdb)
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = onOpenPortScan) {
                    Text(stringResource(R.string.lanscan_action_port_scan))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortScanTab(
    session: LanScanSessionState,
    targetHost: String,
    onTargetHostChange: (String) -> Unit,
    mode: PortScanMode,
    onModeChange: (PortScanMode) -> Unit,
    startPortText: String,
    onStartPortChange: (String) -> Unit,
    endPortText: String,
    onEndPortChange: (String) -> Unit,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onCopy: (String) -> Unit
) {
    val isScanning = session.portScanJob != null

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
                    OutlinedTextField(
                        value = targetHost,
                        onValueChange = onTargetHostChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isScanning,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (!isScanning) onStartScan() }),
                        label = { Text(stringResource(R.string.lanscan_port_host_label)) },
                        placeholder = { Text(stringResource(R.string.lanscan_port_host_hint)) },
                        trailingIcon = {
                            if (targetHost.isNotEmpty() && !isScanning) {
                                JokerClearButton(onClick = { onTargetHostChange("") })
                            }
                        }
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = mode == PortScanMode.COMMON_DEV,
                            onClick = { if (!isScanning) onModeChange(PortScanMode.COMMON_DEV) },
                            label = { Text(stringResource(R.string.lanscan_port_mode_common)) }
                        )
                        FilterChip(
                            selected = mode == PortScanMode.CUSTOM_RANGE,
                            onClick = { if (!isScanning) onModeChange(PortScanMode.CUSTOM_RANGE) },
                            label = { Text(stringResource(R.string.lanscan_port_mode_custom)) }
                        )
                    }

                    if (mode == PortScanMode.COMMON_DEV) {
                        Text(
                            text = stringResource(R.string.lanscan_port_common_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = startPortText,
                                onValueChange = onStartPortChange,
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                enabled = !isScanning,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                label = { Text(stringResource(R.string.lanscan_port_start_label)) }
                            )
                            OutlinedTextField(
                                value = endPortText,
                                onValueChange = onEndPortChange,
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                enabled = !isScanning,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                label = { Text(stringResource(R.string.lanscan_port_end_label)) }
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.lanscan_port_custom_hint,
                                LanScanUtils.MAX_CUSTOM_PORT_RANGE
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    session.portError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (isScanning) {
                        OutlinedButton(
                            onClick = onCancelScan,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.lanscan_action_cancel))
                        }
                    } else {
                        Button(
                            onClick = onStartScan,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.lanscan_action_scan))
                        }
                    }

                    if (isScanning || session.portProgress.total > 0) {
                        val fraction = if (session.portProgress.total > 0) {
                            session.portProgress.scanned.toFloat() / session.portProgress.total.toFloat()
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.lanscan_progress_ports,
                                    session.portProgress.scanned,
                                    session.portProgress.total
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    R.string.lanscan_open_ports_summary,
                                    session.portResults.size
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        if (session.portResults.isEmpty() && !isScanning && session.portError == null) {
            item {
                val emptyText = if (session.portHasScanned) {
                    stringResource(R.string.lanscan_no_open_ports_found)
                } else {
                    stringResource(R.string.lanscan_empty_port_results)
                }
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
        } else if (session.portResults.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.lanscan_tap_port_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(session.portResults, key = { "${it.host}:${it.port}" }) { item ->
                val endpoint = "${item.host}:${item.port}"
                val isAdb = item.port == LanScanUtils.ADB_PORT
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCopy(endpoint) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = item.port.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                if (item.serviceName.isNotEmpty()) {
                                    StatusBadge(
                                        text = item.serviceName,
                                        isHighlight = isAdb
                                    )
                                }
                            }
                            Text(
                                text = endpoint,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(
                            text = stringResource(R.string.lanscan_latency_ms, item.latencyMs),
                            isHighlight = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MdnsDiscoveryTab(
    session: LanScanSessionState,
    selectedType: String,
    onSelectType: (String) -> Unit,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onOpenPortScan: (String) -> Unit,
    onCopy: (String) -> Unit
) {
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
                        text = stringResource(R.string.lanscan_mdns_service_type_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MdnsDiscoveryController.PRESET_SERVICE_TYPES.forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { onSelectType(type) },
                                label = {
                                    Text(
                                        text = type,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = selectedType,
                        onValueChange = onSelectType,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !session.mdnsDiscovering,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (!session.mdnsDiscovering) onStartDiscovery() }),
                        label = { Text(stringResource(R.string.lanscan_mdns_custom_type_label)) },
                        placeholder = { Text(stringResource(R.string.lanscan_mdns_custom_type_hint)) },
                        trailingIcon = {
                            if (selectedType.isNotEmpty() && !session.mdnsDiscovering) {
                                JokerClearButton(onClick = { onSelectType("") })
                            }
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (session.mdnsDiscovering) {
                            OutlinedButton(
                                onClick = onStopDiscovery,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.lanscan_action_stop_discovery))
                            }
                        } else {
                            Button(
                                onClick = onStartDiscovery,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.lanscan_action_start_discovery))
                            }
                        }
                    }

                    if (session.mdnsDiscovering) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.lanscan_mdns_discovering_status,
                                    selectedType
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(
                                    R.string.lanscan_mdns_services_count,
                                    session.mdnsServices.size
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.lanscan_mdns_idle_status),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    session.mdnsErrorCode?.let { code ->
                        val reasonRes = when (code) {
                            -1 -> R.string.lanscan_mdns_err_unavailable
                            -2 -> R.string.lanscan_mdns_err_start_failed
                            NsdManager.FAILURE_INTERNAL_ERROR -> R.string.lanscan_mdns_err_internal
                            NsdManager.FAILURE_ALREADY_ACTIVE -> R.string.lanscan_mdns_err_already_active
                            NsdManager.FAILURE_MAX_LIMIT -> R.string.lanscan_mdns_err_max_limit
                            else -> null
                        }
                        Text(
                            text = if (reasonRes != null) {
                                stringResource(
                                    R.string.lanscan_mdns_error_readable,
                                    stringResource(reasonRes),
                                    code
                                )
                            } else {
                                stringResource(R.string.lanscan_mdns_error_code, code)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (session.mdnsServices.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.lanscan_mdns_empty_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
        } else {
            item {
                Text(
                    text = stringResource(R.string.lanscan_mdns_tap_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(session.mdnsServices, key = { it.key }) { service ->
                val resolvedEndpoint = if (service.hostAddress != null && service.port != null) {
                    "${service.hostAddress}:${service.port}"
                } else {
                    service.hostAddress
                }
                val copyValue = resolvedEndpoint ?: service.serviceName

                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCopy(copyValue) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = service.serviceName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (service.hostAddress != null) {
                                TextButton(onClick = { onOpenPortScan(service.hostAddress) }) {
                                    Text(stringResource(R.string.lanscan_action_port_scan))
                                }
                            }
                        }

                        Text(
                            text = service.serviceType,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = resolvedEndpoint ?: stringResource(
                                if (session.mdnsDiscovering) R.string.lanscan_mdns_resolving
                                else R.string.lanscan_mdns_unresolved
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = if (resolvedEndpoint != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )

                        if (service.attributes.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            val attrSummary = service.attributes.entries
                                .take(4)
                                .joinToString("  •  ") { (k, v) -> "$k=$v" }
                            Text(
                                text = attrSummary,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(
    text: String,
    isHighlight: Boolean
) {
    val containerColor = if (isHighlight) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (isHighlight) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (isHighlight) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("lanscan", text))
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
        Toast.makeText(
            context,
            context.getString(R.string.lanscan_copied_toast, text),
            Toast.LENGTH_SHORT
        ).show()
    }
}
