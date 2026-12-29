package com.jerryteam.joker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jerryteam.appinspector.ui.AppInspectorScreen
import com.jerryteam.devcodec.ui.DevCodecScreen
import com.jerryteam.deviceinfo.ui.DeviceInfoScreen
import com.jerryteam.displayj.ui.DisplayJScreen
import com.jerryteam.intentlab.ui.IntentLabScreen
import com.jerryteam.joker.R
import com.jerryteam.joker.core.ui.JokerClearButton
import com.jerryteam.joker.core.ui.JokerMoreButton
import com.jerryteam.joker.settings.DashboardLayout
import com.jerryteam.joker.settings.JokerPreferences
import com.jerryteam.lanbridge.engine.LanBridgeRuntime
import com.jerryteam.lanbridge.engine.ServerStatus
import com.jerryteam.lanbridge.ui.LanBridgeScreen
import com.jerryteam.nettest.ui.NetTestScreen
import com.jerryteam.notiflog.ui.NotifLogScreen
import com.jerryteam.screentest.ui.ScreenTestScreen
import com.jerryteam.sensorlab.ui.SensorLabScreen
import com.jerryteam.stresstest.engine.MemoryStressController
import com.jerryteam.stresstest.ui.StressTestScreen

private const val ROUTE_SETTINGS = "__settings__"
private const val ROUTE_ABOUT = "__about__"

@Composable
fun JokerApp(
    memoryController: MemoryStressController
) {
    var activeRoute by rememberSaveable { mutableStateOf<String?>(null) }
    val navigateBack: () -> Unit = { activeRoute = null }

    when (activeRoute) {
        ROUTE_SETTINGS -> {
            BackHandler(onBack = navigateBack)
            JokerSettingsScreen(onBack = navigateBack)
        }
        ROUTE_ABOUT -> {
            BackHandler(onBack = navigateBack)
            JokerAboutScreen(onBack = navigateBack)
        }
        else -> {
            val activeTool = JokerTool.entries.firstOrNull { it.id == activeRoute }
            if (activeTool != null) {
                BackHandler(onBack = navigateBack)
                when (activeTool) {
                    JokerTool.DISPLAYJ -> DisplayJScreen(onBack = navigateBack)
                    JokerTool.DEVICE_INFO -> DeviceInfoScreen(onBack = navigateBack)
                    JokerTool.NET_TEST -> NetTestScreen(onBack = navigateBack)
                    JokerTool.APP_INSPECTOR -> AppInspectorScreen(onBack = navigateBack)
                    JokerTool.INTENT_LAB -> IntentLabScreen(onBack = navigateBack)
                    JokerTool.SCREEN_TEST -> ScreenTestScreen(onBack = navigateBack)
                    JokerTool.STRESS_TEST -> StressTestScreen(
                        memoryController = memoryController,
                        onBack = navigateBack
                    )
                    JokerTool.SENSOR_LAB -> SensorLabScreen(onBack = navigateBack)
                    JokerTool.LAN_BRIDGE -> LanBridgeScreen(onBack = navigateBack)
                    JokerTool.NOTIF_LOG -> NotifLogScreen(onBack = navigateBack)
                    JokerTool.DEV_CODEC -> DevCodecScreen(onBack = navigateBack)
                }
            } else {
                JokerDashboardScreen(
                    onToolClick = { tool -> activeRoute = tool.id },
                    onOpenSettings = { activeRoute = ROUTE_SETTINGS },
                    onOpenAbout = { activeRoute = ROUTE_ABOUT }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JokerDashboardScreen(
    onToolClick: (JokerTool) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val context = LocalContext.current
    val settings by JokerPreferences.state.collectAsState()
    val lanBridgeStatus by LanBridgeRuntime.status.collectAsState()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }

    val filteredTools = JokerTool.filter(
        query = searchQuery,
        titleOf = { context.getString(it.titleRes) },
        descOf = { context.getString(it.descRes) }
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.joker_subtitle, JokerTool.entries.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Box {
                        JokerMoreButton(onClick = { menuExpanded = true })
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.joker_menu_settings)) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.joker_menu_about)) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenAbout()
                                }
                            )
                        }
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
            val runningLan = lanBridgeStatus as? ServerStatus.Running
            if (runningLan != null) {
                val endpoint = runningLan.ipAddress?.let { "http://$it:${runningLan.port}" }
                    ?: ":${runningLan.port}"
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.joker_lanbridge_running_banner, endpoint),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onToolClick(JokerTool.LAN_BRIDGE) }) {
                            Text(stringResource(R.string.joker_lanbridge_action_open))
                        }
                        TextButton(onClick = { LanBridgeRuntime.stopIfRunning() }) {
                            Text(stringResource(R.string.joker_lanbridge_action_stop))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(stringResource(R.string.joker_search_hint)) },
                singleLine = true,
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    { JokerClearButton(onClick = { searchQuery = "" }) }
                } else {
                    null
                }
            )

            if (filteredTools.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.joker_empty_search),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val columns = settings.dashboardLayout.columns
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredTools, key = { it.id }) { tool ->
                        if (settings.dashboardLayout == DashboardLayout.ONE_COLUMN) {
                            ToolListRowCard(
                                tool = tool,
                                onClick = { onToolClick(tool) }
                            )
                        } else {
                            ToolGridCard(
                                tool = tool,
                                onClick = { onToolClick(tool) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolGridCard(
    tool: JokerTool,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Image(
                painter = painterResource(tool.iconRes),
                contentDescription = stringResource(tool.titleRes),
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(tool.titleRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(tool.descRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToolListRowCard(
    tool: JokerTool,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(tool.iconRes),
                contentDescription = stringResource(tool.titleRes),
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(tool.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(tool.descRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
