package com.jerryteam.nettest.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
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
import com.jerryteam.nettest.R
import com.jerryteam.nettest.engine.ConnectivityProber
import com.jerryteam.nettest.engine.DnsAndPublicIpProber
import com.jerryteam.nettest.engine.DnsLookupResult
import com.jerryteam.nettest.engine.DownloadSpeedTester
import com.jerryteam.nettest.engine.EnvItem
import com.jerryteam.nettest.engine.HttpFailureReason
import com.jerryteam.nettest.engine.HttpProbeResult
import com.jerryteam.nettest.engine.NetTestFormatters
import com.jerryteam.nettest.engine.NetworkEnvironmentCollector
import com.jerryteam.nettest.engine.PingFailureReason
import com.jerryteam.nettest.engine.PingResult
import com.jerryteam.nettest.engine.PublicIpFailureReason
import com.jerryteam.nettest.engine.PublicIpResult
import com.jerryteam.nettest.engine.SpeedProgress
import com.jerryteam.nettest.engine.SpeedTestFailureReason
import com.jerryteam.nettest.engine.SpeedTestOutcome
import com.jerryteam.nettest.engine.TcpProbeResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

private enum class NetTestTab(val titleRes: Int) {
    ENVIRONMENT(R.string.tab_environment),
    CONNECTIVITY(R.string.tab_connectivity),
    DNS_IP(R.string.tab_dns_ip),
    SPEED(R.string.tab_speed)
}

private class NetTestSessionState {
    // Environment
    var envItems by mutableStateOf<List<EnvItem>>(emptyList())
    var envLoading by mutableStateOf(true)
    var envLoadedOnce by mutableStateOf(false)

    // Connectivity
    var pingJob by mutableStateOf<Job?>(null)
    var pingResult by mutableStateOf<PingResult?>(null)
    var tcpJob by mutableStateOf<Job?>(null)
    var tcpResult by mutableStateOf<TcpProbeResult?>(null)
    var httpJob by mutableStateOf<Job?>(null)
    var httpResult by mutableStateOf<HttpProbeResult?>(null)

    // DNS & Public IP
    var dnsJob by mutableStateOf<Job?>(null)
    var dnsResult by mutableStateOf<DnsLookupResult?>(null)
    var publicIpJob by mutableStateOf<Job?>(null)
    var publicIpResult by mutableStateOf<PublicIpResult?>(null)

    // Speed Test
    var speedProgress by mutableStateOf(SpeedProgress())
    var speedOutcome by mutableStateOf<SpeedTestOutcome?>(null)
    var speedJob by mutableStateOf<Job?>(null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetTestScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session = remember { NetTestSessionState() }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var pingHost by rememberSaveable { mutableStateOf("1.1.1.1") }
    var pingCountText by rememberSaveable { mutableStateOf("4") }
    var tcpHost by rememberSaveable { mutableStateOf("1.1.1.1") }
    var tcpPortText by rememberSaveable { mutableStateOf("443") }
    var httpUrl by rememberSaveable { mutableStateOf("https://www.cloudflare.com") }
    var domain by rememberSaveable { mutableStateOf("www.cloudflare.com") }
    var testUrl by rememberSaveable { mutableStateOf(DownloadSpeedTester.PRESET_URL_10MB) }

    val tabs = NetTestTab.entries

    LaunchedEffect(Unit) {
        if (!session.envLoadedOnce) {
            session.envLoading = true
            try {
                session.envItems = NetworkEnvironmentCollector.collect(context)
                session.envLoadedOnce = true
            } finally {
                session.envLoading = false
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_net_test)) },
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
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = { Text(stringResource(tab.titleRes)) }
                    )
                }
            }

            when (tabs[selectedTabIndex]) {
                NetTestTab.ENVIRONMENT -> EnvironmentTab(
                    scope = scope,
                    session = session
                )
                NetTestTab.CONNECTIVITY -> ConnectivityTab(
                    scope = scope,
                    session = session,
                    pingHost = pingHost,
                    onPingHostChange = { pingHost = it },
                    pingCountText = pingCountText,
                    onPingCountChange = { pingCountText = it },
                    tcpHost = tcpHost,
                    onTcpHostChange = { tcpHost = it },
                    tcpPortText = tcpPortText,
                    onTcpPortChange = { tcpPortText = it },
                    httpUrl = httpUrl,
                    onHttpUrlChange = { httpUrl = it }
                )
                NetTestTab.DNS_IP -> DnsPublicIpTab(
                    scope = scope,
                    session = session,
                    domain = domain,
                    onDomainChange = { domain = it }
                )
                NetTestTab.SPEED -> SpeedTestTab(
                    scope = scope,
                    session = session,
                    testUrl = testUrl,
                    onTestUrlChange = { testUrl = it }
                )
            }
        }
    }
}

@Composable
private fun EnvironmentTab(
    scope: CoroutineScope,
    session: NetTestSessionState
) {
    val context = LocalContext.current
    val items = session.envItems
    val isLoading = session.envLoading

    fun reload() {
        scope.launch {
            session.envLoading = true
            try {
                session.envItems = NetworkEnvironmentCollector.collect(context)
                session.envLoadedOnce = true
            } finally {
                session.envLoading = false
            }
        }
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
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.env_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            TextButton(onClick = { reload() }, enabled = !isLoading) {
                                Text(stringResource(R.string.nettest_action_refresh))
                            }
                            TextButton(
                                onClick = {
                                    val report = items.joinToString("\n") { "${it.key}: ${it.value}" }
                                    copyToClipboard(
                                        context,
                                        "NetworkEnvironment",
                                        report,
                                        context.getString(R.string.nettest_copied_all_toast)
                                    )
                                },
                                enabled = items.isNotEmpty()
                            ) {
                                Text(stringResource(R.string.nettest_action_copy_all))
                            }
                        }
                    }

                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Text(
                        text = stringResource(R.string.nettest_tap_to_copy_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    items.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        CopyableKeyValueRow(
                            label = item.key,
                            value = item.value,
                            onCopy = {
                                copyToClipboard(
                                    context,
                                    item.key,
                                    item.value,
                                    context.getString(R.string.copied_toast, item.key)
                                )
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectivityTab(
    scope: CoroutineScope,
    session: NetTestSessionState,
    pingHost: String,
    onPingHostChange: (String) -> Unit,
    pingCountText: String,
    onPingCountChange: (String) -> Unit,
    tcpHost: String,
    onTcpHostChange: (String) -> Unit,
    tcpPortText: String,
    onTcpPortChange: (String) -> Unit,
    httpUrl: String,
    onHttpUrlChange: (String) -> Unit
) {
    val context = LocalContext.current

    val pingJob = session.pingJob
    val pingResult = session.pingResult
    val isTcpTesting = session.tcpJob != null
    val tcpResult = session.tcpResult
    val isHttpTesting = session.httpJob != null
    val httpResult = session.httpResult

    val quickHosts = listOf("1.1.1.1", "8.8.8.8", "www.google.com", "www.baidu.com")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ICMP Ping Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.conn_ping_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickHosts.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    onPingHostChange(preset)
                                    onTcpHostChange(preset)
                                },
                                label = { Text(preset) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pingHost,
                            onValueChange = onPingHostChange,
                            label = { Text(stringResource(R.string.conn_host_label)) },
                            singleLine = true,
                            trailingIcon = if (pingHost.isNotEmpty()) {
                                { JokerClearButton(onClick = { onPingHostChange("") }) }
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pingCountText,
                            onValueChange = { onPingCountChange(it.filter(Char::isDigit).take(2)) },
                            label = { Text(stringResource(R.string.conn_ping_count_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(88.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val safeHost = NetTestFormatters.sanitizeHost(pingHost)
                                if (safeHost == null) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.error_invalid_host),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                val count = pingCountText.toIntOrNull()?.coerceIn(1, 10) ?: 4
                                session.pingJob?.cancel()
                                session.pingResult = null
                                session.pingJob = scope.launch {
                                    try {
                                        session.pingResult = ConnectivityProber.runPing(safeHost, count)
                                    } finally {
                                        session.pingJob = null
                                    }
                                }
                            },
                            enabled = pingJob == null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(
                                    if (pingJob != null) R.string.action_testing else R.string.conn_ping_run
                                )
                            )
                        }
                        if (pingJob != null) {
                            OutlinedButton(onClick = {
                                session.pingJob?.cancel()
                                session.pingJob = null
                            }) {
                                Text(stringResource(R.string.action_stop))
                            }
                        }
                    }

                    if (pingJob != null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    when (val result = pingResult) {
                        is PingResult.Success -> {
                            val summary = stringResource(
                                R.string.conn_ping_summary,
                                result.stats.transmitted,
                                result.stats.received,
                                NetTestFormatters.formatPercent(result.stats.lossPercent)
                            )
                            val rtt = stringResource(
                                R.string.conn_ping_rtt,
                                NetTestFormatters.formatLatencyMs(result.stats.minMs),
                                NetTestFormatters.formatLatencyMs(result.stats.avgMs),
                                NetTestFormatters.formatLatencyMs(result.stats.maxMs)
                            )
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = rtt,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                            )
                            Text(
                                text = result.rawOutput,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable {
                                    copyToClipboard(
                                        context,
                                        "Ping",
                                        result.rawOutput,
                                        context.getString(R.string.copied_toast, "Ping")
                                    )
                                }
                            )
                        }
                        is PingResult.Failure -> {
                            val reasonText = when (result.reason) {
                                PingFailureReason.NO_OUTPUT -> stringResource(R.string.nettest_error_no_ping_output)
                                PingFailureReason.EXCEPTION -> result.detail
                            }
                            Text(
                                text = stringResource(R.string.conn_ping_failed, reasonText),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }

        // TCP Port Probe Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.conn_tcp_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = tcpHost,
                            onValueChange = onTcpHostChange,
                            label = { Text(stringResource(R.string.conn_host_label)) },
                            singleLine = true,
                            trailingIcon = if (tcpHost.isNotEmpty()) {
                                { JokerClearButton(onClick = { onTcpHostChange("") }) }
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tcpPortText,
                            onValueChange = { onTcpPortChange(it.filter(Char::isDigit).take(5)) },
                            label = { Text(stringResource(R.string.conn_port_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(104.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val safeHost = NetTestFormatters.sanitizeHost(tcpHost)
                                if (safeHost == null) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.error_invalid_host),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                val port = tcpPortText.toIntOrNull()
                                if (port == null || port !in 1..65535) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.error_invalid_port),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                session.tcpJob?.cancel()
                                session.tcpJob = scope.launch {
                                    try {
                                        session.tcpResult = ConnectivityProber.probeTcp(safeHost, port)
                                    } finally {
                                        session.tcpJob = null
                                    }
                                }
                            },
                            enabled = !isTcpTesting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(
                                    if (isTcpTesting) R.string.action_testing else R.string.conn_tcp_run
                                )
                            )
                        }
                        if (isTcpTesting) {
                            OutlinedButton(onClick = {
                                session.tcpJob?.cancel()
                                session.tcpJob = null
                            }) {
                                Text(stringResource(R.string.action_stop))
                            }
                        }
                    }

                    if (isTcpTesting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    when (val result = tcpResult) {
                        is TcpProbeResult.Success -> {
                            val text = stringResource(
                                R.string.conn_tcp_success,
                                result.target,
                                NetTestFormatters.formatLatencyMs(result.latencyMs)
                            )
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        copyToClipboard(
                                            context,
                                            "TCP",
                                            text,
                                            context.getString(R.string.copied_toast, result.target)
                                        )
                                    }
                            )
                        }
                        is TcpProbeResult.Failure -> {
                            val text = stringResource(R.string.conn_tcp_failed, result.target, result.message)
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        copyToClipboard(
                                            context,
                                            "TCP",
                                            text,
                                            context.getString(R.string.copied_toast, result.target)
                                        )
                                    }
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }

        // HTTP(S) Probe Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.conn_http_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = httpUrl,
                        onValueChange = onHttpUrlChange,
                        label = { Text(stringResource(R.string.conn_url_label)) },
                        singleLine = true,
                        trailingIcon = if (httpUrl.isNotEmpty()) {
                            { JokerClearButton(onClick = { onHttpUrlChange("") }) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val normalized = NetTestFormatters.normalizeHttpUrl(httpUrl)
                                if (normalized == null) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.error_invalid_url),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                onHttpUrlChange(normalized)
                                session.httpJob?.cancel()
                                session.httpJob = scope.launch {
                                    try {
                                        session.httpResult = ConnectivityProber.probeHttp(normalized)
                                    } finally {
                                        session.httpJob = null
                                    }
                                }
                            },
                            enabled = !isHttpTesting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(
                                    if (isHttpTesting) R.string.action_testing else R.string.conn_http_run
                                )
                            )
                        }
                        if (isHttpTesting) {
                            OutlinedButton(onClick = {
                                session.httpJob?.cancel()
                                session.httpJob = null
                            }) {
                                Text(stringResource(R.string.action_stop))
                            }
                        }
                    }

                    if (isHttpTesting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    when (val result = httpResult) {
                        is HttpProbeResult.Success -> {
                            val unknown = stringResource(R.string.nettest_value_unknown)
                            val rows = listOf(
                                stringResource(R.string.conn_http_status) to
                                    "${result.statusCode} ${result.responseMessage}".trim(),
                                stringResource(R.string.conn_http_ttfb) to
                                    NetTestFormatters.formatLatencyMs(result.ttfbMs),
                                stringResource(R.string.conn_http_total) to
                                    NetTestFormatters.formatLatencyMs(result.totalMs),
                                stringResource(R.string.conn_http_final_url) to result.finalUrl,
                                stringResource(R.string.conn_http_content_type) to
                                    (result.contentType?.ifBlank { unknown } ?: unknown),
                                stringResource(R.string.conn_http_content_length) to
                                    if (result.contentLength >= 0L) NetTestFormatters.formatBytes(result.contentLength) else unknown
                            )
                            rows.forEachIndexed { idx, (label, value) ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                CopyableKeyValueRow(
                                    label = label,
                                    value = value,
                                    horizontalPadding = 0.dp,
                                    onCopy = {
                                        copyToClipboard(
                                            context,
                                            label,
                                            value,
                                            context.getString(R.string.copied_toast, label)
                                        )
                                    }
                                )
                            }
                        }
                        is HttpProbeResult.Failure -> {
                            val reasonText = when (result.reason) {
                                HttpFailureReason.TOO_MANY_REDIRECTS ->
                                    stringResource(R.string.nettest_error_too_many_redirects)
                                HttpFailureReason.INVALID_REDIRECT ->
                                    stringResource(R.string.nettest_error_invalid_redirect, result.detail)
                                HttpFailureReason.EXCEPTION -> result.detail
                            }
                            Text(
                                text = stringResource(R.string.conn_http_failed, reasonText),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun DnsPublicIpTab(
    scope: CoroutineScope,
    session: NetTestSessionState,
    domain: String,
    onDomainChange: (String) -> Unit
) {
    val context = LocalContext.current

    val isResolving = session.dnsJob != null
    val dnsResult = session.dnsResult
    val isDetectingIp = session.publicIpJob != null
    val publicIpResult = session.publicIpResult

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // DNS Resolution Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.dns_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = domain,
                        onValueChange = onDomainChange,
                        label = { Text(stringResource(R.string.dns_domain_label)) },
                        singleLine = true,
                        trailingIcon = if (domain.isNotEmpty()) {
                            { JokerClearButton(onClick = { onDomainChange("") }) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val safeHost = NetTestFormatters.sanitizeHost(domain)
                                if (safeHost == null) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.error_invalid_host),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                onDomainChange(safeHost)
                                session.dnsJob?.cancel()
                                session.dnsJob = scope.launch {
                                    try {
                                        session.dnsResult = DnsAndPublicIpProber.resolveDns(safeHost)
                                    } finally {
                                        session.dnsJob = null
                                    }
                                }
                            },
                            enabled = !isResolving,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(if (isResolving) R.string.action_testing else R.string.dns_run)
                            )
                        }
                        if (isResolving) {
                            OutlinedButton(onClick = {
                                session.dnsJob?.cancel()
                                session.dnsJob = null
                            }) {
                                Text(stringResource(R.string.action_stop))
                            }
                        }
                    }

                    if (isResolving) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    when (val result = dnsResult) {
                        is DnsLookupResult.Success -> {
                            val none = stringResource(R.string.nettest_value_none)
                            val rows = listOf(
                                stringResource(R.string.dns_latency) to
                                    NetTestFormatters.formatLatencyMs(result.latencyMs),
                                stringResource(R.string.dns_ipv4_records) to
                                    result.ipv4.ifEmpty { listOf(none) }.joinToString("\n"),
                                stringResource(R.string.dns_ipv6_records) to
                                    result.ipv6.ifEmpty { listOf(none) }.joinToString("\n")
                            )
                            rows.forEachIndexed { idx, (label, value) ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                CopyableKeyValueRow(
                                    label = label,
                                    value = value,
                                    horizontalPadding = 0.dp,
                                    onCopy = {
                                        copyToClipboard(
                                            context,
                                            label,
                                            value,
                                            context.getString(R.string.copied_toast, label)
                                        )
                                    }
                                )
                            }
                        }
                        is DnsLookupResult.Failure -> {
                            Text(
                                text = stringResource(R.string.dns_failed, result.message),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }

        // Public IP Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.public_ip_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                session.publicIpJob?.cancel()
                                session.publicIpJob = scope.launch {
                                    try {
                                        session.publicIpResult = DnsAndPublicIpProber.detectPublicIp()
                                    } finally {
                                        session.publicIpJob = null
                                    }
                                }
                            },
                            enabled = !isDetectingIp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(
                                    if (isDetectingIp) R.string.action_testing else R.string.public_ip_run
                                )
                            )
                        }
                        if (isDetectingIp) {
                            OutlinedButton(onClick = {
                                session.publicIpJob?.cancel()
                                session.publicIpJob = null
                            }) {
                                Text(stringResource(R.string.action_stop))
                            }
                        }
                    }

                    if (isDetectingIp) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    when (val result = publicIpResult) {
                        is PublicIpResult.Success -> {
                            val rows = listOf(
                                stringResource(R.string.public_ip_address) to result.ip,
                                stringResource(R.string.public_ip_source) to result.endpoint,
                                stringResource(R.string.public_ip_latency) to
                                    NetTestFormatters.formatLatencyMs(result.latencyMs)
                            )
                            rows.forEachIndexed { idx, (label, value) ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                CopyableKeyValueRow(
                                    label = label,
                                    value = value,
                                    horizontalPadding = 0.dp,
                                    onCopy = {
                                        copyToClipboard(
                                            context,
                                            label,
                                            value,
                                            context.getString(R.string.copied_toast, label)
                                        )
                                    }
                                )
                            }
                        }
                        is PublicIpResult.Failure -> {
                            val reasonText = when (result.reason) {
                                PublicIpFailureReason.UNAVAILABLE ->
                                    stringResource(R.string.nettest_error_public_ip_unavailable)
                                PublicIpFailureReason.UNEXPECTED_RESPONSE ->
                                    stringResource(R.string.nettest_error_public_ip_unexpected, result.endpoint)
                                PublicIpFailureReason.HTTP_ERROR ->
                                    stringResource(R.string.nettest_error_public_ip_http, result.httpCode, result.endpoint)
                                PublicIpFailureReason.EXCEPTION -> result.detail
                            }
                            Text(
                                text = stringResource(R.string.public_ip_failed, reasonText),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedTestTab(
    scope: CoroutineScope,
    session: NetTestSessionState,
    testUrl: String,
    onTestUrlChange: (String) -> Unit
) {
    val context = LocalContext.current

    val progress = session.speedProgress
    val outcome = session.speedOutcome
    val isRunning = session.speedJob != null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.speed_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = stringResource(R.string.speed_presets_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { onTestUrlChange(DownloadSpeedTester.PRESET_URL_10MB) },
                            enabled = !isRunning,
                            label = { Text(stringResource(R.string.speed_preset_10mb)) }
                        )
                        AssistChip(
                            onClick = { onTestUrlChange(DownloadSpeedTester.PRESET_URL_25MB) },
                            enabled = !isRunning,
                            label = { Text(stringResource(R.string.speed_preset_25mb)) }
                        )
                    }

                    OutlinedTextField(
                        value = testUrl,
                        onValueChange = onTestUrlChange,
                        label = { Text(stringResource(R.string.speed_url_label)) },
                        singleLine = true,
                        enabled = !isRunning,
                        trailingIcon = if (!isRunning && testUrl.isNotEmpty()) {
                            { JokerClearButton(onClick = { onTestUrlChange("") }) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val normalized = NetTestFormatters.normalizeHttpUrl(testUrl)
                                if (normalized == null) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.error_invalid_url),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                onTestUrlChange(normalized)
                                session.speedProgress = SpeedProgress()
                                session.speedOutcome = null
                                session.speedJob = scope.launch {
                                    try {
                                        val result = DownloadSpeedTester.runDownloadTest(
                                            urlString = normalized,
                                            onProgress = { session.speedProgress = it }
                                        )
                                        session.speedOutcome = result
                                    } finally {
                                        session.speedJob = null
                                    }
                                }
                            },
                            enabled = !isRunning,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(if (isRunning) R.string.action_testing else R.string.action_start)
                            )
                        }

                        if (isRunning) {
                            OutlinedButton(
                                onClick = {
                                    session.speedJob?.cancel()
                                    session.speedJob = null
                                    session.speedOutcome = SpeedTestOutcome.Cancelled(session.speedProgress)
                                }
                            ) {
                                Text(stringResource(R.string.action_stop))
                            }
                        }
                    }

                    if (isRunning) {
                        if (progress.totalBytes > 0L) {
                            val fraction = (progress.downloadedBytes.toFloat() / progress.totalBytes.toFloat())
                                .coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }

                    val statusText = when {
                        isRunning -> stringResource(R.string.speed_status_running)
                        outcome is SpeedTestOutcome.Completed -> stringResource(R.string.speed_status_completed)
                        outcome is SpeedTestOutcome.Cancelled -> stringResource(R.string.speed_status_cancelled)
                        outcome is SpeedTestOutcome.Failed -> {
                            val fail = outcome
                            val reasonText = when (fail.reason) {
                                SpeedTestFailureReason.HTTP_ERROR ->
                                    stringResource(R.string.nettest_error_http_status, fail.httpCode, fail.detail).trim()
                                SpeedTestFailureReason.TOO_MANY_REDIRECTS ->
                                    stringResource(R.string.nettest_error_too_many_redirects)
                                SpeedTestFailureReason.INVALID_REDIRECT ->
                                    stringResource(R.string.nettest_error_invalid_redirect, fail.detail)
                                SpeedTestFailureReason.EXCEPTION -> fail.detail
                            }
                            stringResource(R.string.speed_status_failed, reasonText)
                        }
                        else -> stringResource(R.string.speed_status_idle)
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (outcome is SpeedTestOutcome.Failed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    val downloadedText = if (progress.totalBytes > 0L) {
                        "${NetTestFormatters.formatBytes(progress.downloadedBytes)} / ${NetTestFormatters.formatBytes(progress.totalBytes)}"
                    } else {
                        NetTestFormatters.formatBytes(progress.downloadedBytes)
                    }

                    val elapsedText = String.format(Locale.US, "%.2f s", progress.elapsedMs / 1000.0)

                    val metrics = listOf(
                        stringResource(R.string.speed_current) to
                            "${NetTestFormatters.formatSpeedMbps(progress.currentBytesPerSec)} (${NetTestFormatters.formatBytesPerSec(progress.currentBytesPerSec)})",
                        stringResource(R.string.speed_average) to
                            "${NetTestFormatters.formatSpeedMbps(progress.averageBytesPerSec)} (${NetTestFormatters.formatBytesPerSec(progress.averageBytesPerSec)})",
                        stringResource(R.string.speed_peak) to
                            "${NetTestFormatters.formatSpeedMbps(progress.peakBytesPerSec)} (${NetTestFormatters.formatBytesPerSec(progress.peakBytesPerSec)})",
                        stringResource(R.string.speed_downloaded) to downloadedText,
                        stringResource(R.string.speed_elapsed) to elapsedText
                    )

                    metrics.forEachIndexed { idx, (label, value) ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        CopyableKeyValueRow(
                            label = label,
                            value = value,
                            horizontalPadding = 0.dp,
                            onCopy = {
                                copyToClipboard(
                                    context,
                                    label,
                                    value,
                                    context.getString(R.string.copied_toast, label)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyableKeyValueRow(
    label: String,
    value: String,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    onCopy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
            .padding(horizontal = horizontalPadding, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun copyToClipboard(
    context: Context,
    label: String,
    text: String,
    toastMessage: String
) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }
}
