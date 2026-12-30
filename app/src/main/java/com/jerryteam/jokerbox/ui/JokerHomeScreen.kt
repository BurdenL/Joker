package com.jerryteam.jokerbox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jerryteam.appinspector.ui.AppInspectorScreen
import com.jerryteam.audiotest.ui.AudioTestScreen
import com.jerryteam.devcodec.ui.DevCodecScreen
import com.jerryteam.deviceinfo.ui.DeviceInfoScreen
import com.jerryteam.displayj.ui.DisplayJScreen
import com.jerryteam.filehash.ui.FileHashScreen
import com.jerryteam.intentlab.ui.IntentLabScreen
import com.jerryteam.jokerbox.R
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import com.jerryteam.jokerbox.core.ui.JokerMoreButton
import com.jerryteam.jokerbox.settings.DashboardLayout
import com.jerryteam.jokerbox.settings.JokerPreferences
import com.jerryteam.jokerbox.ui.theme.JokerCoral
import com.jerryteam.jokerbox.ui.theme.JokerCyan
import com.jerryteam.jokerbox.ui.theme.JokerGold
import com.jerryteam.jokerbox.ui.theme.JokerIndigoStart
import com.jerryteam.lanbridge.engine.LanBridgeRuntime
import com.jerryteam.lanbridge.engine.ServerStatus
import com.jerryteam.lanbridge.ui.LanBridgeScreen
import com.jerryteam.lanscan.ui.LanScanScreen
import com.jerryteam.medialab.ui.MediaLabScreen
import com.jerryteam.nettest.ui.NetTestScreen
import com.jerryteam.notiflog.ui.NotifLogScreen
import com.jerryteam.qrbox.ui.QrBoxScreen
import com.jerryteam.regexdiff.ui.RegexDiffScreen
import com.jerryteam.screentest.ui.ScreenTestScreen
import com.jerryteam.sensorlab.ui.SensorLabScreen
import com.jerryteam.stresstest.engine.MemoryStressController
import com.jerryteam.stresstest.ui.StressTestScreen
import com.jerryteam.testdata.ui.TestDataScreen
import com.jerryteam.webviewlab.ui.WebViewLabScreen

private const val ROUTE_DASHBOARD = "__dashboard__"
private const val ROUTE_SETTINGS = "__settings__"
private const val ROUTE_ABOUT = "__about__"

@Composable
fun JokerApp(
    memoryController: MemoryStressController
) {
    val context = LocalContext.current
    val saveableStateHolder = rememberSaveableStateHolder()
    var activeRoute by rememberSaveable { mutableStateOf<String?>(null) }
    val navigateBack: () -> Unit = { activeRoute = null }

    if (activeRoute != null) {
        BackHandler(onBack = navigateBack)
    }

    AnimatedContent(
        targetState = activeRoute,
        transitionSpec = {
            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
        },
        label = "joker_route_transition"
    ) { route ->
        when (route) {
            ROUTE_SETTINGS -> JokerSettingsScreen(onBack = navigateBack)
            ROUTE_ABOUT -> JokerAboutScreen(onBack = navigateBack)
            else -> {
                val activeTool = route?.let { JokerTool.byId(it) }
                if (activeTool != null) {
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
                        JokerTool.MEDIA_LAB -> MediaLabScreen(onBack = navigateBack)
                        JokerTool.AUDIO_TEST -> AudioTestScreen(onBack = navigateBack)
                        JokerTool.LAN_SCAN -> LanScanScreen(onBack = navigateBack)
                        JokerTool.WEBVIEW_LAB -> WebViewLabScreen(onBack = navigateBack)
                        JokerTool.REGEX_DIFF -> RegexDiffScreen(onBack = navigateBack)
                        JokerTool.FILE_HASH -> FileHashScreen(onBack = navigateBack)
                        JokerTool.TEST_DATA -> TestDataScreen(onBack = navigateBack)
                        JokerTool.QR_BOX -> QrBoxScreen(onBack = navigateBack)
                    }
                } else {
                    saveableStateHolder.SaveableStateProvider(ROUTE_DASHBOARD) {
                        JokerDashboardScreen(
                            onToolClick = { tool ->
                                JokerPreferences.recordToolUsed(context, tool.id)
                                activeRoute = tool.id
                            },
                            onOpenSettings = { activeRoute = ROUTE_SETTINGS },
                            onOpenAbout = { activeRoute = ROUTE_ABOUT }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun jokerCardContainerColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() > 0.5f) {
        scheme.surfaceContainerLowest
    } else {
        scheme.surfaceContainer
    }
}

private fun categoryAccentColor(category: ToolCategory): Color = when (category) {
    ToolCategory.ALL -> JokerIndigoStart
    ToolCategory.DEVICE -> JokerGold
    ToolCategory.NETWORK -> JokerCyan
    ToolCategory.DEBUG -> JokerCoral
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
    var selectedCategoryName by rememberSaveable { mutableStateOf(ToolCategory.ALL.name) }
    var menuExpanded by remember { mutableStateOf(false) }

    val selectedCategory = ToolCategory.entries.firstOrNull { it.name == selectedCategoryName }
        ?: ToolCategory.ALL

    val filteredTools = JokerTool.filter(
        query = searchQuery,
        category = selectedCategory,
        titleOf = { context.getString(it.titleRes) },
        descOf = { context.getString(it.descRes) }
    )

    val recentTools = remember(settings.recentToolIds) {
        settings.recentToolIds.mapNotNull { JokerTool.byId(it) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = JokerTool.entries.size.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.joker_subtitle, JokerTool.entries.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    val isGrid = settings.dashboardLayout == DashboardLayout.TWO_COLUMNS
                    FilledTonalIconButton(
                        onClick = {
                            val next = if (isGrid) {
                                DashboardLayout.ONE_COLUMN
                            } else {
                                DashboardLayout.TWO_COLUMNS
                            }
                            JokerPreferences.setDashboardLayout(context, next)
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isGrid) R.drawable.ic_joker_list else R.drawable.ic_joker_grid
                            ),
                            contentDescription = stringResource(R.string.joker_action_toggle_layout),
                            modifier = Modifier.size(20.dp)
                        )
                    }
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
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            val runningLan = lanBridgeStatus as? ServerStatus.Running
            if (runningLan != null) {
                val endpoint = runningLan.ipAddress?.let { "http://$it:${runningLan.port}" }
                    ?: ":${runningLan.port}"
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(JokerCyan)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.joker_lanbridge_running_banner, endpoint),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { onToolClick(JokerTool.LAN_BRIDGE) }) {
                                Text(stringResource(R.string.joker_lanbridge_action_open))
                            }
                            TextButton(onClick = { LanBridgeRuntime.stopIfRunning() }) {
                                Text(stringResource(R.string.joker_lanbridge_action_stop))
                            }
                        }
                    }
                }
            }

            ModernSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = stringResource(R.string.joker_search_hint),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(ToolCategory.entries) { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategoryName = category.name },
                        shape = RoundedCornerShape(14.dp),
                        leadingIcon = if (category != ToolCategory.ALL) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(categoryAccentColor(category))
                                )
                            }
                        } else {
                            null
                        },
                        label = {
                            Text(
                                text = stringResource(category.labelRes),
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = jokerCardContainerColor()
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        )
                    )
                }
            }

            if (filteredTools.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.joker_empty_search),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (searchQuery.isNotEmpty() || selectedCategory != ToolCategory.ALL) {
                            FilledTonalButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedCategoryName = ToolCategory.ALL.name
                                }
                            ) {
                                Text(stringResource(R.string.joker_reset_filters))
                            }
                        }
                    }
                }
            } else {
                val columns = settings.dashboardLayout.columns
                val showRecent = recentTools.isNotEmpty() &&
                    searchQuery.isBlank() &&
                    selectedCategory == ToolCategory.ALL

                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showRecent) {
                        item(
                            key = "__recent_strip__",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            RecentToolsStrip(
                                tools = recentTools,
                                onToolClick = onToolClick
                            )
                        }
                    }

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
private fun ModernSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    Surface(
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(25.dp),
        color = jokerCardContainerColor(),
        border = BorderStroke(
            width = 1.dp,
            color = if (query.isNotEmpty()) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_joker_search),
                contentDescription = null,
                tint = if (query.isNotEmpty()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                JokerClearButton(onClick = { onQueryChange("") })
            }
        }
    }
}

@Composable
private fun RecentToolsStrip(
    tools: List<JokerTool>,
    onToolClick: (JokerTool) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.joker_recent_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(tools, key = { "recent_${it.id}" }) { tool ->
                Surface(
                    onClick = { onToolClick(tool) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Image(
                            painter = painterResource(tool.iconRes),
                            contentDescription = null,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Text(
                            text = stringResource(tool.titleRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
    val accent = categoryAccentColor(tool.category)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = jokerCardContainerColor(),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = accent.copy(alpha = 0.12f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(tool.iconRes),
                            contentDescription = stringResource(tool.titleRes),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.85f))
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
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
    val accent = categoryAccentColor(tool.category)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = jokerCardContainerColor(),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = accent.copy(alpha = 0.12f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(tool.iconRes),
                        contentDescription = stringResource(tool.titleRes),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(tool.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.85f))
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(tool.descRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_joker_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
