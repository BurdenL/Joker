package com.jerryteam.notiflog.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jerryteam.notiflog.R
import com.jerryteam.notiflog.data.ExportLabels
import com.jerryteam.notiflog.data.NotificationLogProcessor
import com.jerryteam.notiflog.data.NotificationLogStore
import com.jerryteam.notiflog.data.NotificationRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotifLogScreen(
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val records by NotificationLogStore.records.collectAsState()

    var listenerEnabled by remember {
        mutableStateOf(isNotificationListenerEnabled(context))
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var hideOngoing by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        NotificationLogStore.initialize(context)
        listenerEnabled = isNotificationListenerEnabled(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = isNotificationListenerEnabled(context)
                NotificationLogStore.initialize(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val packageFilters = remember(records) {
        NotificationLogProcessor.extractPackageFilters(records)
    }

    LaunchedEffect(packageFilters, selectedPackage) {
        if (selectedPackage != null && packageFilters.none { it.packageName == selectedPackage }) {
            selectedPackage = null
        }
    }

    val filteredRecords = remember(records, searchQuery, selectedPackage, hideOngoing) {
        val base = NotificationLogProcessor.filterRecords(records, searchQuery, selectedPackage)
        if (hideOngoing) base.filterNot { it.isOngoing } else base
    }

    val exportLabels = rememberExportLabels()

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.dialog_clear_title)) },
            text = { Text(stringResource(R.string.dialog_clear_body, records.size)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        NotificationLogStore.clearAll(context)
                        selectedPackage = null
                        Toast.makeText(context, context.getString(R.string.toast_cleared), Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(stringResource(R.string.action_confirm_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.notiflog_action_cancel))
                }
            }
        )
    }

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
                        Text(stringResource(R.string.title_notif_log))
                        Text(
                            text = if (listenerEnabled) {
                                stringResource(
                                    R.string.status_listener_active,
                                    records.size,
                                    NotificationLogProcessor.MAX_RECORDS
                                )
                            } else {
                                stringResource(
                                    R.string.status_listener_inactive,
                                    records.size,
                                    NotificationLogProcessor.MAX_RECORDS
                                )
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (listenerEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!listenerEnabled) {
                item(key = "permission_banner") {
                    PermissionBanner(
                        onOpenSettings = { openNotificationListenerSettings(context) }
                    )
                }
            }

            item(key = "search_field") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.search_placeholder)) },
                    singleLine = true,
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        { JokerClearButton(onClick = { searchQuery = "" }) }
                    } else {
                        null
                    }
                )
            }

            item(key = "actions_bar") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val count = withContext(Dispatchers.IO) {
                                    NotificationLogStore.reload(context)
                                }
                                listenerEnabled = isNotificationListenerEnabled(context)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_refreshed, count),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    ) {
                        Text(stringResource(R.string.notiflog_action_refresh))
                    }

                    OutlinedButton(
                        onClick = {
                            if (filteredRecords.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_nothing_to_export),
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                val plainText = NotificationLogProcessor.formatAllPlainText(filteredRecords, exportLabels)
                                copyToClipboard(
                                    context = context,
                                    label = context.getString(R.string.clipboard_label_export_text),
                                    content = plainText,
                                    toastMessage = context.getString(R.string.toast_exported_text, filteredRecords.size)
                                )
                            }
                        }
                    ) {
                        Text(stringResource(R.string.action_export_text))
                    }

                    OutlinedButton(
                        onClick = {
                            if (filteredRecords.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_nothing_to_export),
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                val json = NotificationLogProcessor.formatAllJson(filteredRecords)
                                copyToClipboard(
                                    context = context,
                                    label = context.getString(R.string.clipboard_label_export_json),
                                    content = json,
                                    toastMessage = context.getString(R.string.toast_exported_json, filteredRecords.size)
                                )
                            }
                        }
                    ) {
                        Text(stringResource(R.string.action_export_json))
                    }

                    OutlinedButton(
                        enabled = records.isNotEmpty(),
                        onClick = { showClearDialog = true }
                    ) {
                        Text(stringResource(R.string.action_clear_all))
                    }

                    FilterChip(
                        selected = hideOngoing,
                        onClick = { hideOngoing = !hideOngoing },
                        label = { Text(stringResource(R.string.notiflog_filter_hide_ongoing)) }
                    )
                }
            }

            if (packageFilters.isNotEmpty()) {
                item(key = "package_filters") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "all_apps") {
                            FilterChip(
                                selected = selectedPackage == null,
                                onClick = { selectedPackage = null },
                                label = { Text(stringResource(R.string.filter_all_apps, records.size)) }
                            )
                        }
                        items(packageFilters, key = { it.packageName }) { option ->
                            FilterChip(
                                selected = selectedPackage == option.packageName,
                                onClick = {
                                    selectedPackage = if (selectedPackage == option.packageName) {
                                        null
                                    } else {
                                        option.packageName
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(R.string.filter_app_item, option.appName, option.count),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }

            item(key = "header_divider") {
                HorizontalDivider()
            }

            if (filteredRecords.isEmpty()) {
                item(key = "empty_state") {
                    EmptyStateCard(
                        listenerEnabled = listenerEnabled,
                        hasAnyRecords = records.isNotEmpty()
                    )
                }
            } else {
                items(filteredRecords, key = { it.id }) { record ->
                    NotificationCard(
                        record = record,
                        onCopyDetails = {
                            val formatted = NotificationLogProcessor.formatRecordPlainText(record, exportLabels)
                            copyToClipboard(
                                context = context,
                                label = context.getString(R.string.clipboard_label_details),
                                content = formatted,
                                toastMessage = context.getString(R.string.toast_copied_details)
                            )
                        },
                        onCopyBody = {
                            val bodyText = record.text.ifBlank { record.title }.ifBlank { record.packageName }
                            copyToClipboard(
                                context = context,
                                label = context.getString(R.string.clipboard_label_text),
                                content = bodyText,
                                toastMessage = context.getString(R.string.toast_copied_text)
                            )
                        },
                        onDelete = {
                            NotificationLogStore.deleteRecord(context, record.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionBanner(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.permission_banner_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.permission_banner_body),
                style = MaterialTheme.typography.bodySmall
            )
            Button(onClick = onOpenSettings) {
                Text(stringResource(R.string.action_open_settings))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun NotificationCard(
    record: NotificationRecord,
    onCopyDetails: () -> Unit,
    onCopyBody: () -> Unit,
    onDelete: () -> Unit
) {
    val formattedTime = remember(record.postTime) {
        NotificationLogProcessor.formatTimestamp(record.postTime)
    }
    var expanded by remember(record.id) { mutableStateOf(false) }
    var hasOverflow by remember(record.id, record.text) { mutableStateOf(false) }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onCopyDetails,
                onLongClick = onCopyBody
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = record.appName.ifBlank { record.packageName },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = record.packageName,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (record.channelId.isNotBlank() || record.category.isNotBlank() || record.isOngoing) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (record.channelId.isNotBlank()) {
                        MetaBadge(text = stringResource(R.string.badge_channel, record.channelId))
                    }
                    if (record.category.isNotBlank()) {
                        MetaBadge(text = stringResource(R.string.badge_category, record.category))
                    }
                    if (record.isOngoing) {
                        MetaBadge(
                            text = stringResource(R.string.badge_ongoing),
                            isHighlighted = true
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

            Text(
                text = record.title.ifBlank { stringResource(R.string.card_no_title) },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )

            Text(
                text = record.text.ifBlank { stringResource(R.string.card_no_text) },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layout ->
                    if (!expanded) {
                        hasOverflow = layout.hasVisualOverflow
                    }
                },
                color = if (record.text.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )

            if (hasOverflow || expanded) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                ) {
                    Text(
                        stringResource(
                            if (expanded) R.string.notiflog_action_collapse else R.string.notiflog_action_expand
                        )
                    )
                }
            }

            if (record.subText.isNotBlank()) {
                Text(
                    text = record.subText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.card_tap_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = onCopyBody) {
                        Text(stringResource(R.string.action_copy_body))
                    }
                    TextButton(onClick = onDelete) {
                        Text(
                            text = stringResource(R.string.notiflog_action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaBadge(
    text: String,
    isHighlighted: Boolean = false
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (isHighlighted) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (isHighlighted) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun EmptyStateCard(
    listenerEnabled: Boolean,
    hasAnyRecords: Boolean,
    modifier: Modifier = Modifier
) {
    val titleRes = when {
        !listenerEnabled && !hasAnyRecords -> R.string.empty_permission_off_title
        !hasAnyRecords -> R.string.empty_no_records_title
        else -> R.string.empty_no_matches_title
    }
    val bodyText = when {
        !listenerEnabled && !hasAnyRecords -> stringResource(R.string.empty_permission_off_body)
        !hasAnyRecords -> stringResource(R.string.empty_no_records_body, NotificationLogProcessor.MAX_RECORDS)
        else -> stringResource(R.string.empty_no_matches_body)
    }

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun rememberExportLabels(): ExportLabels {
    return ExportLabels(
        app = stringResource(R.string.export_label_app),
        packageName = stringResource(R.string.export_label_package),
        time = stringResource(R.string.export_label_time),
        channel = stringResource(R.string.export_label_channel),
        category = stringResource(R.string.export_label_category),
        ongoing = stringResource(R.string.export_label_ongoing),
        title = stringResource(R.string.export_label_title),
        text = stringResource(R.string.export_label_text),
        subText = stringResource(R.string.export_label_subtext),
        yes = stringResource(R.string.notiflog_value_yes),
        no = stringResource(R.string.notiflog_value_no),
        none = stringResource(R.string.notiflog_value_none)
    )
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}

private fun openNotificationListenerSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(
            context,
            context.getString(R.string.toast_settings_unavailable),
            Toast.LENGTH_SHORT
        ).show()
    }
}

private fun copyToClipboard(
    context: Context,
    label: String,
    content: String,
    toastMessage: String
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    try {
        clipboard.setPrimaryClip(ClipData.newPlainText(label, content))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    } catch (_: RuntimeException) {
        Toast.makeText(
            context,
            context.getString(R.string.notiflog_toast_copy_failed),
            Toast.LENGTH_SHORT
        ).show()
    }
}
