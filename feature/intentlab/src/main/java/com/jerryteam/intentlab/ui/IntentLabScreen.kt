package com.jerryteam.intentlab.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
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
import com.jerryteam.intentlab.R
import com.jerryteam.intentlab.engine.ExtraType
import com.jerryteam.intentlab.engine.IntentExtra
import com.jerryteam.intentlab.engine.IntentHistoryStore
import com.jerryteam.intentlab.engine.IntentLabEngine
import com.jerryteam.intentlab.engine.IntentLauncher
import com.jerryteam.intentlab.engine.IntentSpec
import com.jerryteam.intentlab.engine.LaunchOutcome
import com.jerryteam.intentlab.engine.ParsedExtraValue
import com.jerryteam.intentlab.engine.ResolvedActivityItem
import com.jerryteam.intentlab.engine.SavedIntentRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ExtrasListSaver = listSaver<List<IntentExtra>, String>(
    save = { list ->
        list.flatMap { extra -> listOf(extra.key, extra.type.name, extra.value) }
    },
    restore = { flat ->
        flat.chunked(3).mapNotNull { chunk ->
            if (chunk.size == 3) {
                IntentExtra(
                    key = chunk[0],
                    type = ExtraType.fromStoredName(chunk[1]),
                    value = chunk[2]
                )
            } else {
                null
            }
        }
    }
)

private enum class IntentLabTab(val titleRes: Int) {
    BUILDER(R.string.tab_builder),
    HISTORY(R.string.tab_history_favorites)
}

private enum class RecordFilter {
    ALL,
    FAVORITES,
    HISTORY
}

private data class FeedbackBanner(
    val message: String,
    val isError: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntentLabScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = IntentLabTab.entries

    var action by rememberSaveable { mutableStateOf(Intent.ACTION_VIEW) }
    var dataUri by rememberSaveable { mutableStateOf("") }
    var mimeType by rememberSaveable { mutableStateOf("") }
    var packageName by rememberSaveable { mutableStateOf("") }
    var className by rememberSaveable { mutableStateOf("") }
    var extras by rememberSaveable(stateSaver = ExtrasListSaver) {
        mutableStateOf<List<IntentExtra>>(emptyList())
    }

    var matchingApps by remember { mutableStateOf<List<ResolvedActivityItem>?>(null) }
    var feedbackBanner by remember { mutableStateOf<FeedbackBanner?>(null) }
    var records by remember { mutableStateOf<List<SavedIntentRecord>>(emptyList()) }
    var showSaveDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        records = withContext(Dispatchers.IO) {
            IntentHistoryStore.loadRecords(context)
        }
    }

    val currentSpec = remember(action, dataUri, mimeType, packageName, className, extras) {
        IntentSpec(
            action = action,
            dataUri = dataUri,
            mimeType = mimeType,
            packageName = packageName,
            className = className,
            extras = extras
        )
    }

    fun applySpec(spec: IntentSpec) {
        action = spec.action
        dataUri = spec.dataUri
        mimeType = spec.mimeType
        packageName = spec.packageName
        className = spec.className
        extras = spec.extras
        matchingApps = null
        feedbackBanner = null
    }

    fun performLaunch(spec: IntentSpec) {
        val fallbackLabel = context.getString(R.string.default_record_label)
        val outcome = IntentLauncher.launchIntent(context, spec)
        scope.launch {
            records = withContext(Dispatchers.IO) {
                IntentHistoryStore.recordLaunch(context, spec, fallbackLabel)
            }
        }

        feedbackBanner = when (outcome) {
            is LaunchOutcome.Success -> {
                val msg = if (outcome.skippedInvalidKeys.isNotEmpty()) {
                    context.getString(R.string.status_launch_success) + "\n" +
                        context.getString(
                            R.string.status_invalid_extras,
                            outcome.skippedInvalidKeys.joinToString(", ")
                        )
                } else {
                    context.getString(R.string.status_launch_success)
                }
                FeedbackBanner(message = msg, isError = false)
            }
            is LaunchOutcome.NotFound -> FeedbackBanner(
                message = context.getString(R.string.status_launch_not_found),
                isError = true
            )
            is LaunchOutcome.SecurityError -> FeedbackBanner(
                message = context.getString(R.string.status_launch_security_error, outcome.message),
                isError = true
            )
            is LaunchOutcome.GeneralError -> FeedbackBanner(
                message = context.getString(R.string.status_launch_error, outcome.message),
                isError = true
            )
        }
    }

    if (showSaveDialog) {
        SaveFavoriteDialog(
            initialLabel = IntentLabEngine.deriveRecordLabel(
                currentSpec,
                stringResource(R.string.default_record_label)
            ),
            onDismiss = { showSaveDialog = false },
            onSave = { label ->
                val specSnapshot = currentSpec
                val fallbackLabel = context.getString(R.string.default_record_label)
                showSaveDialog = false
                scope.launch {
                    records = withContext(Dispatchers.IO) {
                        IntentHistoryStore.saveFavorite(
                            context = context,
                            spec = specSnapshot,
                            label = label,
                            fallbackLabel = fallbackLabel
                        )
                    }
                    Toast.makeText(
                        context,
                        context.getString(R.string.toast_saved_favorite),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_intent_lab)) },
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
                        text = { Text(stringResource(tab.titleRes)) }
                    )
                }
            }

            when (tabs[selectedTabIndex]) {
                IntentLabTab.BUILDER -> BuilderTab(
                    spec = currentSpec,
                    onActionChange = { action = it; matchingApps = null },
                    onDataUriChange = { dataUri = it; matchingApps = null },
                    onMimeTypeChange = { mimeType = it; matchingApps = null },
                    onPackageNameChange = { packageName = it; matchingApps = null },
                    onClassNameChange = { className = it; matchingApps = null },
                    onExtrasChange = { extras = it; matchingApps = null },
                    onApplyPreset = { applySpec(it) },
                    onQueryApps = {
                        val specSnapshot = currentSpec
                        scope.launch {
                            matchingApps = withContext(Dispatchers.IO) {
                                IntentLauncher.queryMatchingActivities(context, specSnapshot)
                            }
                        }
                    },
                    onLaunch = { performLaunch(currentSpec) },
                    onSaveFavorite = { showSaveDialog = true },
                    onReset = { applySpec(IntentSpec()) },
                    matchingApps = matchingApps,
                    onSelectMatchingApp = { resolved ->
                        packageName = resolved.packageName
                        className = resolved.activityName
                        Toast.makeText(
                            context,
                            context.getString(R.string.toast_target_filled),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    feedbackBanner = feedbackBanner,
                    onDismissFeedback = { feedbackBanner = null }
                )

                IntentLabTab.HISTORY -> HistoryAndFavoritesTab(
                    records = records,
                    onLoad = { record ->
                        applySpec(record.spec)
                        selectedTabIndex = 0
                        Toast.makeText(
                            context,
                            context.getString(R.string.toast_loaded_builder),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onLaunch = { record ->
                        applySpec(record.spec)
                        performLaunch(record.spec)
                        selectedTabIndex = 0
                    },
                    onToggleFavorite = { record ->
                        scope.launch {
                            records = withContext(Dispatchers.IO) {
                                IntentHistoryStore.toggleFavorite(context, record.id)
                            }
                        }
                    },
                    onDelete = { record ->
                        scope.launch {
                            records = withContext(Dispatchers.IO) {
                                IntentHistoryStore.deleteRecord(context, record.id)
                            }
                        }
                    },
                    onClearHistory = {
                        scope.launch {
                            records = withContext(Dispatchers.IO) {
                                IntentHistoryStore.clearHistory(context)
                            }
                            Toast.makeText(
                                context,
                                context.getString(R.string.toast_history_cleared),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuilderTab(
    spec: IntentSpec,
    onActionChange: (String) -> Unit,
    onDataUriChange: (String) -> Unit,
    onMimeTypeChange: (String) -> Unit,
    onPackageNameChange: (String) -> Unit,
    onClassNameChange: (String) -> Unit,
    onExtrasChange: (List<IntentExtra>) -> Unit,
    onApplyPreset: (IntentSpec) -> Unit,
    onQueryApps: () -> Unit,
    onLaunch: () -> Unit,
    onSaveFavorite: () -> Unit,
    onReset: () -> Unit,
    matchingApps: List<ResolvedActivityItem>?,
    onSelectMatchingApp: (ResolvedActivityItem) -> Unit,
    feedbackBanner: FeedbackBanner?,
    onDismissFeedback: () -> Unit
) {
    val context = LocalContext.current
    val adbCommand = remember(spec) { IntentLabEngine.buildAdbCommand(spec) }
    val listState = rememberLazyListState()

    LaunchedEffect(matchingApps) {
        if (matchingApps != null) {
            listState.animateScrollToItem(4)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (feedbackBanner != null) {
            Surface(
                color = if (feedbackBanner.isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feedbackBanner.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (feedbackBanner.isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.weight(1f)
                    )
                    JokerClearButton(onClick = onDismissFeedback)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.section_presets),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                onApplyPreset(
                                    IntentSpec(
                                        action = Intent.ACTION_VIEW,
                                        dataUri = "https://example.com"
                                    )
                                )
                            },
                            label = { Text(stringResource(R.string.preset_view)) }
                        )
                        AssistChip(
                            onClick = {
                                onApplyPreset(
                                    IntentSpec(
                                        action = Intent.ACTION_SEND,
                                        mimeType = "text/plain",
                                        extras = listOf(
                                            IntentExtra(
                                                key = Intent.EXTRA_TEXT,
                                                type = ExtraType.STRING,
                                                value = "Hello from Intent Lab"
                                            )
                                        )
                                    )
                                )
                            },
                            label = { Text(stringResource(R.string.preset_send)) }
                        )
                        AssistChip(
                            onClick = {
                                onApplyPreset(
                                    IntentSpec(
                                        action = Intent.ACTION_DIAL,
                                        dataUri = "tel:10086"
                                    )
                                )
                            },
                            label = { Text(stringResource(R.string.preset_dial)) }
                        )
                        AssistChip(
                            onClick = {
                                onApplyPreset(
                                    IntentSpec(action = Settings.ACTION_SETTINGS)
                                )
                            },
                            label = { Text(stringResource(R.string.preset_settings)) }
                        )
                        AssistChip(
                            onClick = {
                                onApplyPreset(
                                    IntentSpec(
                                        action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        dataUri = "package:${context.packageName}"
                                    )
                                )
                            },
                            label = { Text(stringResource(R.string.preset_app_details)) }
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
                        text = stringResource(R.string.section_intent_fields),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = spec.action,
                        onValueChange = onActionChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.field_action_label)) },
                        placeholder = { Text(stringResource(R.string.field_action_placeholder)) },
                        trailingIcon = if (spec.action.isNotEmpty()) {
                            { JokerClearButton(onClick = { onActionChange("") }) }
                        } else {
                            null
                        },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = spec.dataUri,
                        onValueChange = onDataUriChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.field_data_uri_label)) },
                        placeholder = { Text(stringResource(R.string.field_data_uri_placeholder)) },
                        trailingIcon = if (spec.dataUri.isNotEmpty()) {
                            { JokerClearButton(onClick = { onDataUriChange("") }) }
                        } else {
                            null
                        },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = spec.mimeType,
                        onValueChange = onMimeTypeChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.field_mime_type_label)) },
                        placeholder = { Text(stringResource(R.string.field_mime_type_placeholder)) },
                        trailingIcon = if (spec.mimeType.isNotEmpty()) {
                            { JokerClearButton(onClick = { onMimeTypeChange("") }) }
                        } else {
                            null
                        },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = spec.packageName,
                        onValueChange = onPackageNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.field_package_label)) },
                        placeholder = { Text(stringResource(R.string.field_package_placeholder)) },
                        trailingIcon = if (spec.packageName.isNotEmpty()) {
                            { JokerClearButton(onClick = { onPackageNameChange("") }) }
                        } else {
                            null
                        },
                        singleLine = true
                    )

                    val classMissingPackage = spec.className.isNotBlank() && spec.packageName.isBlank()
                    OutlinedTextField(
                        value = spec.className,
                        onValueChange = onClassNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.field_class_label)) },
                        placeholder = { Text(stringResource(R.string.field_class_placeholder)) },
                        trailingIcon = if (spec.className.isNotEmpty()) {
                            { JokerClearButton(onClick = { onClassNameChange("") }) }
                        } else {
                            null
                        },
                        isError = classMissingPackage,
                        supportingText = if (classMissingPackage) {
                            { Text(stringResource(R.string.intentlab_error_class_requires_package)) }
                        } else {
                            null
                        },
                        singleLine = true
                    )
                }
            }
        }

        item {
            ExtrasEditorCard(
                extras = spec.extras,
                onExtrasChange = onExtrasChange
            )
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(onClick = onLaunch) {
                            Text(stringResource(R.string.action_launch_intent))
                        }
                        OutlinedButton(onClick = onQueryApps) {
                            Text(stringResource(R.string.action_query_apps))
                        }
                        OutlinedButton(onClick = onSaveFavorite) {
                            Text(stringResource(R.string.action_save_favorite))
                        }
                        TextButton(onClick = onReset) {
                            Text(stringResource(R.string.action_reset))
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.section_adb_command),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = {
                                copyToClipboard(
                                    context = context,
                                    label = "adb",
                                    value = adbCommand,
                                    toastMessage = context.getString(R.string.toast_copied_adb)
                                )
                            }
                        ) {
                            Text(stringResource(R.string.action_copy_adb))
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = adbCommand,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        if (matchingApps != null) {
            item {
                MatchingAppsCard(
                    apps = matchingApps,
                    onSelectApp = onSelectMatchingApp
                )
            }
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtrasEditorCard(
    extras: List<IntentExtra>,
    onExtrasChange: (List<IntentExtra>) -> Unit
) {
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
                    text = stringResource(R.string.section_extras, extras.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = { onExtrasChange(extras + IntentExtra()) }
                ) {
                    Text(stringResource(R.string.action_add_extra))
                }
            }

            if (extras.isEmpty()) {
                Text(
                    text = stringResource(R.string.extra_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                extras.forEachIndexed { index, extra ->
                    if (index > 0) {
                        HorizontalDivider()
                    }
                    val parsed = IntentLabEngine.parseExtraValue(extra)
                    val shouldValidate = extra.value.isNotEmpty() || extra.key.isNotBlank()
                    val invalidMessage = when {
                        !shouldValidate -> null
                        parsed is ParsedExtraValue.Invalid && parsed.type == ExtraType.INT ->
                            stringResource(R.string.extra_invalid_int)
                        parsed is ParsedExtraValue.Invalid && parsed.type == ExtraType.BOOLEAN ->
                            stringResource(R.string.extra_invalid_boolean)
                        else -> null
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ExtraType.entries.forEach { type ->
                                    val labelRes = when (type) {
                                        ExtraType.STRING -> R.string.extra_type_string
                                        ExtraType.INT -> R.string.extra_type_int
                                        ExtraType.BOOLEAN -> R.string.extra_type_boolean
                                    }
                                    FilterChip(
                                        selected = extra.type == type,
                                        onClick = {
                                            val updated = extras.toMutableList()
                                            val nextValue = if (type == ExtraType.BOOLEAN &&
                                                !extra.value.equals("true", ignoreCase = true) &&
                                                !extra.value.equals("false", ignoreCase = true)
                                            ) {
                                                "true"
                                            } else {
                                                extra.value
                                            }
                                            updated[index] = extra.copy(type = type, value = nextValue)
                                            onExtrasChange(updated)
                                        },
                                        label = { Text(stringResource(labelRes)) }
                                    )
                                }
                            }

                            TextButton(
                                onClick = {
                                    val updated = extras.toMutableList()
                                    updated.removeAt(index)
                                    onExtrasChange(updated)
                                }
                            ) {
                                Text(stringResource(R.string.action_remove))
                            }
                        }

                        OutlinedTextField(
                            value = extra.key,
                            onValueChange = { newKey ->
                                val updated = extras.toMutableList()
                                updated[index] = extra.copy(key = newKey)
                                onExtrasChange(updated)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.extra_key_label)) },
                            singleLine = true
                        )

                        if (extra.type == ExtraType.BOOLEAN) {
                            val isTrueSelected = extra.value.trim().equals("true", ignoreCase = true) ||
                                extra.value.trim() == "1"
                            val isFalseSelected = extra.value.trim().equals("false", ignoreCase = true) ||
                                extra.value.trim() == "0"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.extra_value_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilterChip(
                                    selected = isTrueSelected,
                                    onClick = {
                                        val updated = extras.toMutableList()
                                        updated[index] = extra.copy(value = "true")
                                        onExtrasChange(updated)
                                    },
                                    label = { Text("true") }
                                )
                                FilterChip(
                                    selected = isFalseSelected,
                                    onClick = {
                                        val updated = extras.toMutableList()
                                        updated[index] = extra.copy(value = "false")
                                        onExtrasChange(updated)
                                    },
                                    label = { Text("false") }
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = extra.value,
                                onValueChange = { newValue ->
                                    val updated = extras.toMutableList()
                                    updated[index] = extra.copy(value = newValue)
                                    onExtrasChange(updated)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.extra_value_label)) },
                                isError = invalidMessage != null,
                                supportingText = invalidMessage?.let { msg -> { Text(msg) } },
                                singleLine = true
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchingAppsCard(
    apps: List<ResolvedActivityItem>,
    onSelectApp: (ResolvedActivityItem) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.section_matching_apps, apps.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (apps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.matching_apps_tap_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (apps.isEmpty()) {
                Text(
                    text = stringResource(R.string.matching_apps_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                apps.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectApp(item) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.appLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = item.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = item.activityName,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryAndFavoritesTab(
    records: List<SavedIntentRecord>,
    onLoad: (SavedIntentRecord) -> Unit,
    onLaunch: (SavedIntentRecord) -> Unit,
    onToggleFavorite: (SavedIntentRecord) -> Unit,
    onDelete: (SavedIntentRecord) -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    var filterName by rememberSaveable { mutableStateOf(RecordFilter.ALL.name) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    val selectedFilter = remember(filterName) {
        RecordFilter.entries.firstOrNull { it.name == filterName } ?: RecordFilter.ALL
    }

    val favoritesCount = remember(records) { records.count { it.isFavorite } }
    val historyCount = remember(records) { records.count { !it.isFavorite } }
    val filteredRecords = remember(records, selectedFilter) {
        when (selectedFilter) {
            RecordFilter.ALL -> records
            RecordFilter.FAVORITES -> records.filter { it.isFavorite }
            RecordFilter.HISTORY -> records.filterNot { it.isFavorite }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(stringResource(R.string.intentlab_dialog_clear_history_title)) },
            text = { Text(stringResource(R.string.intentlab_dialog_clear_history_body, historyCount)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_history),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.intentlab_action_cancel))
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == RecordFilter.ALL,
                    onClick = { filterName = RecordFilter.ALL.name },
                    label = { Text(stringResource(R.string.filter_records_all, records.size)) }
                )
                FilterChip(
                    selected = selectedFilter == RecordFilter.FAVORITES,
                    onClick = { filterName = RecordFilter.FAVORITES.name },
                    label = { Text(stringResource(R.string.filter_records_favorites, favoritesCount)) }
                )
                FilterChip(
                    selected = selectedFilter == RecordFilter.HISTORY,
                    onClick = { filterName = RecordFilter.HISTORY.name },
                    label = { Text(stringResource(R.string.filter_records_history, historyCount)) }
                )
            }
            if (historyCount > 0) {
                TextButton(onClick = { showClearHistoryDialog = true }) {
                    Text(stringResource(R.string.action_clear_history))
                }
            }
        }

        HorizontalDivider()

        if (filteredRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.records_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredRecords, key = { it.id }) { record ->
                    SavedIntentRecordCard(
                        record = record,
                        onLoad = { onLoad(record) },
                        onLaunch = { onLaunch(record) },
                        onToggleFavorite = { onToggleFavorite(record) },
                        onCopyAdb = {
                            val cmd = IntentLabEngine.buildAdbCommand(record.spec)
                            copyToClipboard(
                                context = context,
                                label = "adb",
                                value = cmd,
                                toastMessage = context.getString(R.string.toast_copied_adb)
                            )
                        },
                        onDelete = { onDelete(record) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedIntentRecordCard(
    record: SavedIntentRecord,
    onLoad: () -> Unit,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCopyAdb: () -> Unit,
    onDelete: () -> Unit
) {
    val spec = record.spec
    val timestampText = remember(record.timestampMillis) {
        IntentLabEngine.formatTimestamp(record.timestampMillis)
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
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
                    text = record.label.ifBlank { stringResource(R.string.default_record_label) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = if (record.isFavorite) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = stringResource(
                            if (record.isFavorite) {
                                R.string.record_badge_favorite
                            } else {
                                R.string.record_badge_history
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (record.isFavorite) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (spec.action.isNotBlank()) {
                Text(
                    text = stringResource(R.string.record_action_label, spec.action),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (spec.dataUri.isNotBlank()) {
                Text(
                    text = stringResource(R.string.record_data_label, spec.dataUri),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (spec.mimeType.isNotBlank()) {
                Text(
                    text = stringResource(R.string.record_mime_label, spec.mimeType),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
            val componentDesc = listOf(spec.packageName, spec.className)
                .filter { it.isNotBlank() }
                .joinToString("/")
            if (componentDesc.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.record_component_label, componentDesc),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (spec.extras.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.record_extras_count, spec.extras.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (timestampText.isNotEmpty()) {
                Text(
                    text = timestampText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                TextButton(onClick = onLoad) {
                    Text(stringResource(R.string.action_load_builder))
                }
                TextButton(onClick = onLaunch) {
                    Text(stringResource(R.string.action_launch_intent))
                }
                TextButton(onClick = onToggleFavorite) {
                    Text(
                        stringResource(
                            if (record.isFavorite) {
                                R.string.action_unpin_favorite
                            } else {
                                R.string.action_pin_favorite
                            }
                        )
                    )
                }
                TextButton(onClick = onCopyAdb) {
                    Text(stringResource(R.string.action_copy_adb))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.action_delete))
                }
            }
        }
    }
}

@Composable
private fun SaveFavoriteDialog(
    initialLabel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var label by rememberSaveable { mutableStateOf(initialLabel) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_save_favorite_title)) },
        text = {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.dialog_save_favorite_label)) },
                placeholder = { Text(stringResource(R.string.dialog_save_favorite_placeholder)) },
                singleLine = true
            )
        },
        confirmButton = {
            Button(onClick = { onSave(label) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.intentlab_action_cancel))
            }
        }
    )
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
