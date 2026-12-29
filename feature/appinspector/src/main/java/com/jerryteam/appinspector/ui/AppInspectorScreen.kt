package com.jerryteam.appinspector.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jerryteam.appinspector.R
import com.jerryteam.appinspector.inspector.AppDetail
import com.jerryteam.appinspector.inspector.AppFilter
import com.jerryteam.appinspector.inspector.AppInspectorFormatters
import com.jerryteam.appinspector.inspector.AppInspectorRepository
import com.jerryteam.appinspector.inspector.AppSummary
import com.jerryteam.appinspector.inspector.SignatureFingerprint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

private enum class AppSortOrder(val labelRes: Int) {
    NAME(R.string.appinspector_sort_name),
    APK_SIZE(R.string.appinspector_sort_size),
    UPDATED_TIME(R.string.appinspector_sort_updated)
}

@Composable
fun AppInspectorScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var allApps by remember { mutableStateOf<List<AppSummary>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterName by rememberSaveable { mutableStateOf(AppFilter.ALL.name) }
    val selectedFilter = remember(selectedFilterName) {
        AppFilter.entries.firstOrNull { it.name == selectedFilterName } ?: AppFilter.ALL
    }
    var selectedSortName by rememberSaveable { mutableStateOf(AppSortOrder.NAME.name) }
    val selectedSort = remember(selectedSortName) {
        AppSortOrder.entries.firstOrNull { it.name == selectedSortName } ?: AppSortOrder.NAME
    }

    var selectedPackageName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSummary by remember { mutableStateOf<AppSummary?>(null) }
    var selectedDetail by remember { mutableStateOf<AppDetail?>(null) }
    var isLoadingDetail by remember { mutableStateOf(false) }
    var detailJob by remember { mutableStateOf<Job?>(null) }

    fun closeDetail() {
        detailJob?.cancel()
        detailJob = null
        selectedPackageName = null
        selectedSummary = null
        selectedDetail = null
        isLoadingDetail = false
    }

    fun openDetail(summary: AppSummary) {
        detailJob?.cancel()
        selectedPackageName = summary.packageName
        selectedSummary = summary
        selectedDetail = null
        isLoadingDetail = true
        val job = scope.launch {
            try {
                val loaded = AppInspectorRepository.loadAppDetail(context, summary)
                if (selectedPackageName == summary.packageName) {
                    selectedDetail = loaded
                }
            } finally {
                if (selectedPackageName == summary.packageName) {
                    isLoadingDetail = false
                }
            }
        }
        detailJob = job
    }

    fun reloadApps() {
        scope.launch {
            isLoadingApps = true
            try {
                allApps = AppInspectorRepository.loadInstalledApps(context)
            } finally {
                isLoadingApps = false
            }
        }
    }

    LaunchedEffect(Unit) {
        isLoadingApps = true
        try {
            allApps = AppInspectorRepository.loadInstalledApps(context)
        } finally {
            isLoadingApps = false
        }
    }

    // Restore selected app detail after configuration change (e.g. rotation)
    LaunchedEffect(allApps, selectedPackageName) {
        val targetPkg = selectedPackageName ?: return@LaunchedEffect
        if (selectedSummary?.packageName == targetPkg) return@LaunchedEffect
        val matched = allApps.firstOrNull { it.packageName == targetPkg }
        if (matched != null) {
            openDetail(matched)
        } else if (!isLoadingApps && allApps.isNotEmpty()) {
            selectedPackageName = null
        }
    }

    val currentSummary = selectedSummary
    if (currentSummary != null) {
        BackHandler {
            closeDetail()
        }
        AppDetailScreen(
            summary = currentSummary,
            detail = selectedDetail,
            isLoading = isLoadingDetail,
            onBack = { closeDetail() },
            onRefresh = { openDetail(currentSummary) }
        )
    } else {
        AppListScreen(
            allApps = allApps,
            isLoading = isLoadingApps,
            listState = listState,
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            selectedFilter = selectedFilter,
            onFilterSelected = { selectedFilterName = it.name },
            selectedSort = selectedSort,
            onSortSelected = { selectedSortName = it.name },
            onRefresh = { reloadApps() },
            onAppClick = { openDetail(it) },
            onBack = onBack
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AppListScreen(
    allApps: List<AppSummary>,
    isLoading: Boolean,
    listState: LazyListState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedFilter: AppFilter,
    onFilterSelected: (AppFilter) -> Unit,
    selectedSort: AppSortOrder,
    onSortSelected: (AppSortOrder) -> Unit,
    onRefresh: () -> Unit,
    onAppClick: (AppSummary) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val userCount = remember(allApps) { allApps.count { !it.isSystemApp } }
    val systemCount = remember(allApps) { allApps.count { it.isSystemApp } }
    val filteredApps = remember(allApps, searchQuery, selectedFilter, selectedSort) {
        val filtered = AppInspectorFormatters.filterApps(allApps, searchQuery, selectedFilter)
        when (selectedSort) {
            AppSortOrder.NAME -> filtered.sortedWith(
                compareBy<AppSummary> { it.appName.lowercase(Locale.getDefault()) }
                    .thenBy { it.packageName }
            )
            AppSortOrder.APK_SIZE -> filtered.sortedWith(
                compareByDescending<AppSummary> { it.apkSizeBytes }
                    .thenBy { it.appName.lowercase(Locale.getDefault()) }
            )
            AppSortOrder.UPDATED_TIME -> filtered.sortedWith(
                compareByDescending<AppSummary> { it.lastUpdateTime }
                    .thenBy { it.appName.lowercase(Locale.getDefault()) }
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_app_inspector)) },
                navigationIcon = {
                    if (onBack != null) {
                        JokerBackButton(onClick = onBack)
                    }
                },
                actions = {
                    TextButton(onClick = onRefresh, enabled = !isLoading) {
                        Text(stringResource(R.string.appinspector_action_refresh))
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
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.search_apps_label)) },
                    singleLine = true,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            TextButton(onClick = { onSearchQueryChange("") }) {
                                Text(stringResource(R.string.appinspector_action_clear))
                            }
                        }
                    }
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == AppFilter.ALL,
                        onClick = { onFilterSelected(AppFilter.ALL) },
                        label = { Text(stringResource(R.string.filter_all, allApps.size)) }
                    )
                    FilterChip(
                        selected = selectedFilter == AppFilter.USER,
                        onClick = { onFilterSelected(AppFilter.USER) },
                        label = { Text(stringResource(R.string.filter_user, userCount)) }
                    )
                    FilterChip(
                        selected = selectedFilter == AppFilter.SYSTEM,
                        onClick = { onFilterSelected(AppFilter.SYSTEM) },
                        label = { Text(stringResource(R.string.filter_system, systemCount)) }
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppSortOrder.entries.forEach { order ->
                        FilterChip(
                            selected = selectedSort == order,
                            onClick = { onSortSelected(order) },
                            label = { Text(stringResource(order.labelRes)) }
                        )
                    }
                }

                if (!isLoading) {
                    Text(
                        text = stringResource(
                            R.string.apps_count_summary,
                            filteredApps.size,
                            allApps.size
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            when {
                isLoading && allApps.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.loading_apps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                filteredApps.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.empty_apps_list),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            AppSummaryCard(app = app, onClick = { onAppClick(app) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSummaryCard(
    app: AppSummary,
    onClick: () -> Unit
) {
    val unknown = stringResource(R.string.appinspector_value_unknown)
    val versionLabel = app.versionName.ifBlank { unknown }
    val sizeLabel = AppInspectorFormatters.formatApkSize(app.apkSizeBytes)

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = if (app.isSystemApp) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = stringResource(
                            if (app.isSystemApp) R.string.badge_system else R.string.badge_user
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (app.isSystemApp) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = stringResource(
                    R.string.list_item_meta,
                    versionLabel,
                    app.versionCode,
                    sizeLabel
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AppDetailScreen(
    summary: AppSummary,
    detail: AppDetail?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExportingApk by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    JokerBackButton(onClick = onBack)
                },
                title = {
                    Text(
                        text = summary.appName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    TextButton(onClick = onRefresh, enabled = !isLoading) {
                        Text(stringResource(R.string.appinspector_action_refresh))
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
            if (isLoading || isExportingApk) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.loading_detail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                detail == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.error_load_detail, summary.packageName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(onClick = onRefresh) {
                                    Text(stringResource(R.string.appinspector_action_retry))
                                }
                                OutlinedButton(onClick = onBack) {
                                    Text(stringResource(R.string.action_back))
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            QuickActionsCard(
                                detail = detail,
                                isExportingApk = isExportingApk,
                                onCopyReport = {
                                    val report = AppInspectorRepository.buildFullReport(context, detail)
                                    copyToClipboard(
                                        context = context,
                                        label = detail.summary.packageName,
                                        value = report,
                                        toastMessage = context.getString(R.string.toast_copied_report)
                                    )
                                },
                                onOpenSystemInfo = { openSystemAppInfo(context, detail.summary.packageName) },
                                onLaunchApp = { launchInstalledApp(context, detail.summary.packageName) },
                                onShareApk = {
                                    if (!isExportingApk) {
                                        isExportingApk = true
                                        scope.launch {
                                            val uri = try {
                                                AppInspectorRepository.prepareApkForSharing(
                                                    context,
                                                    detail.summary
                                                )
                                            } finally {
                                                isExportingApk = false
                                            }
                                            if (uri == null) {
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.toast_apk_export_failed),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                shareApkUri(context, detail.summary.appName, uri)
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        item {
                            OverviewCard(detail = detail)
                        }

                        item {
                            SignaturesCard(signatures = detail.signatures)
                        }

                        item {
                            ExportedComponentsCard(detail = detail)
                        }

                        item {
                            PermissionsCard(
                                declaredPermissions = detail.declaredPermissions,
                                requestedPermissions = detail.requestedPermissions
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickActionsCard(
    detail: AppDetail,
    isExportingApk: Boolean,
    onCopyReport: () -> Unit,
    onOpenSystemInfo: () -> Unit,
    onLaunchApp: () -> Unit,
    onShareApk: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.section_quick_actions),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onCopyReport) {
                    Text(stringResource(R.string.appinspector_action_copy_report))
                }
                OutlinedButton(onClick = onOpenSystemInfo) {
                    Text(stringResource(R.string.action_system_app_info))
                }
                OutlinedButton(
                    onClick = onLaunchApp,
                    enabled = detail.canLaunch
                ) {
                    Text(stringResource(R.string.action_launch_app))
                }
                OutlinedButton(
                    onClick = onShareApk,
                    enabled = !isExportingApk && detail.summary.sourceDir.isNotBlank()
                ) {
                    Text(
                        stringResource(
                            if (isExportingApk) R.string.action_sharing_apk else R.string.action_share_apk
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewCard(detail: AppDetail) {
    val context = LocalContext.current
    val summary = detail.summary
    val unknown = stringResource(R.string.appinspector_value_unknown)
    val installTime = AppInspectorFormatters.formatTimestamp(detail.firstInstallTime).ifEmpty { unknown }
    val updateTime = AppInspectorFormatters.formatTimestamp(summary.lastUpdateTime).ifEmpty { unknown }
    val appType = stringResource(
        if (summary.isSystemApp) R.string.value_app_type_system else R.string.value_app_type_user
    )

    val rows = listOf(
        Triple(stringResource(R.string.label_app_name), summary.appName, false),
        Triple(stringResource(R.string.label_package_name), summary.packageName, true),
        Triple(stringResource(R.string.label_version_name), summary.versionName.ifBlank { unknown }, false),
        Triple(stringResource(R.string.label_version_code), summary.versionCode.toString(), true),
        Triple(stringResource(R.string.label_min_sdk), stringResource(R.string.value_api_level, summary.minSdk), false),
        Triple(stringResource(R.string.label_target_sdk), stringResource(R.string.value_api_level, summary.targetSdk), false),
        Triple(stringResource(R.string.label_apk_size), AppInspectorFormatters.formatApkSize(summary.apkSizeBytes), false),
        Triple(stringResource(R.string.label_app_type), appType, false),
        Triple(stringResource(R.string.label_first_install_time), installTime, true),
        Triple(stringResource(R.string.label_last_update_time), updateTime, true),
        Triple(stringResource(R.string.label_source_dir), summary.sourceDir.ifBlank { unknown }, true)
    )

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SectionCardHeader(
                title = stringResource(R.string.section_overview),
                subtitle = stringResource(R.string.appinspector_tap_to_copy_hint)
            )
            rows.forEachIndexed { index, (label, value, mono) ->
                if (index > 0) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
                CopyableKeyValueRow(
                    label = label,
                    value = value,
                    monospace = mono,
                    onClick = {
                        copyToClipboard(
                            context = context,
                            label = label,
                            value = value,
                            toastMessage = context.getString(R.string.toast_copied_item, label)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun SignaturesCard(signatures: List<SignatureFingerprint>) {
    val context = LocalContext.current

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SectionCardHeader(
                title = stringResource(R.string.section_signatures, signatures.size),
                subtitle = stringResource(R.string.appinspector_tap_to_copy_hint)
            )
            if (signatures.isEmpty()) {
                Text(
                    text = stringResource(R.string.signatures_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                signatures.forEachIndexed { index, sig ->
                    if (index > 0) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                    Text(
                        text = stringResource(R.string.signature_cert_title, sig.index),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                    )
                    val md5Label = stringResource(R.string.signature_md5)
                    val sha1Label = stringResource(R.string.signature_sha1)
                    val sha256Label = stringResource(R.string.signature_sha256)

                    CopyableKeyValueRow(
                        label = md5Label,
                        value = sig.md5,
                        monospace = true,
                        onClick = {
                            copyToClipboard(
                                context,
                                md5Label,
                                sig.md5,
                                context.getString(R.string.toast_copied_item, md5Label)
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    CopyableKeyValueRow(
                        label = sha1Label,
                        value = sig.sha1,
                        monospace = true,
                        onClick = {
                            copyToClipboard(
                                context,
                                sha1Label,
                                sig.sha1,
                                context.getString(R.string.toast_copied_item, sha1Label)
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    CopyableKeyValueRow(
                        label = sha256Label,
                        value = sig.sha256,
                        monospace = true,
                        onClick = {
                            copyToClipboard(
                                context,
                                sha256Label,
                                sig.sha256,
                                context.getString(R.string.toast_copied_item, sha256Label)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportedComponentsCard(detail: AppDetail) {
    val exported = detail.exportedComponents

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SectionCardHeader(
                title = stringResource(R.string.section_exported_components, exported.totalCount),
                subtitle = if (exported.totalCount > 0) stringResource(R.string.appinspector_tap_to_copy_hint) else null
            )

            if (exported.totalCount == 0) {
                Text(
                    text = stringResource(R.string.components_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                ExpandableStringListSection(
                    title = stringResource(R.string.component_activities, exported.activities.size),
                    items = exported.activities
                )
                ExpandableStringListSection(
                    title = stringResource(R.string.component_services, exported.services.size),
                    items = exported.services
                )
                ExpandableStringListSection(
                    title = stringResource(R.string.component_receivers, exported.receivers.size),
                    items = exported.receivers
                )
                ExpandableStringListSection(
                    title = stringResource(R.string.component_providers, exported.providers.size),
                    items = exported.providers
                )
            }
        }
    }
}

@Composable
private fun PermissionsCard(
    declaredPermissions: List<String>,
    requestedPermissions: List<String>
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SectionCardHeader(
                title = stringResource(R.string.section_permissions),
                subtitle = stringResource(R.string.appinspector_tap_to_copy_hint)
            )
            ExpandableStringListSection(
                title = stringResource(R.string.permissions_declared, declaredPermissions.size),
                items = declaredPermissions,
                showEmptyPlaceholder = true
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            ExpandableStringListSection(
                title = stringResource(R.string.permissions_requested, requestedPermissions.size),
                items = requestedPermissions,
                showEmptyPlaceholder = true
            )
        }
    }
}

@Composable
private fun ExpandableStringListSection(
    title: String,
    items: List<String>,
    showEmptyPlaceholder: Boolean = false
) {
    if (items.isEmpty() && !showEmptyPlaceholder) return

    val context = LocalContext.current
    var expanded by remember(items) { mutableStateOf(false) }
    val previewLimit = 8
    val visibleItems = if (expanded || items.size <= previewLimit) items else items.take(previewLimit)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.secondary
        )

        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.permissions_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            visibleItems.forEach { entry ->
                Text(
                    text = entry,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            copyToClipboard(
                                context = context,
                                label = title,
                                value = entry,
                                toastMessage = context.getString(R.string.toast_copied_item, entry)
                            )
                        }
                        .padding(vertical = 3.dp)
                )
            }
            if (items.size > previewLimit) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = if (expanded) {
                            stringResource(R.string.action_collapse)
                        } else {
                            stringResource(R.string.action_show_all, items.size)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCardHeader(
    title: String,
    subtitle: String? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CopyableKeyValueRow(
    label: String,
    value: String,
    monospace: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
        )
    }
}

private fun copyToClipboard(
    context: Context,
    label: String,
    value: String,
    toastMessage: String
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }
}

private fun openSystemAppInfo(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(
                context,
                context.getString(R.string.toast_settings_failed),
                Toast.LENGTH_SHORT
            ).show()
        }
}

private fun launchInstalledApp(context: Context, packageName: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launchIntent == null) {
        Toast.makeText(
            context,
            context.getString(R.string.toast_launch_unavailable),
            Toast.LENGTH_SHORT
        ).show()
        return
    }
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(launchIntent) }
        .onFailure { err ->
            Toast.makeText(
                context,
                context.getString(R.string.toast_launch_failed, err.localizedMessage ?: packageName),
                Toast.LENGTH_SHORT
            ).show()
        }
}

private fun shareApkUri(context: Context, appName: String, uri: Uri) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.android.package-archive"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(
        sendIntent,
        context.getString(R.string.share_apk_chooser_title, appName)
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
        .onFailure {
            Toast.makeText(
                context,
                context.getString(R.string.toast_apk_export_failed),
                Toast.LENGTH_SHORT
            ).show()
        }
}
