package com.jerryteam.jokerbox.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.jerryteam.jokerbox.R
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.settings.AppLanguage
import com.jerryteam.jokerbox.settings.DashboardLayout
import com.jerryteam.jokerbox.settings.JokerAppInfoProvider
import com.jerryteam.jokerbox.settings.JokerPreferences
import com.jerryteam.jokerbox.settings.JokerSettingsFormatters
import com.jerryteam.jokerbox.settings.ThemeMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JokerSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by JokerPreferences.state.collectAsState()

    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    var isClearingCache by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cacheBytes = JokerAppInfoProvider.calculateCacheSizeBytes(context)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.joker_settings_title)) },
                navigationIcon = {
                    JokerBackButton(onClick = onBack)
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Appearance & Layout
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.joker_settings_section_appearance),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.joker_settings_theme_mode),
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val themeOptions = listOf(
                                    ThemeMode.SYSTEM to R.string.joker_theme_system,
                                    ThemeMode.LIGHT to R.string.joker_theme_light,
                                    ThemeMode.DARK to R.string.joker_theme_dark
                                )
                                themeOptions.forEach { (mode, labelRes) ->
                                    FilterChip(
                                        selected = settings.themeMode == mode,
                                        onClick = { JokerPreferences.setThemeMode(context, mode) },
                                        label = { Text(stringResource(labelRes)) }
                                    )
                                }
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = stringResource(R.string.joker_settings_dynamic_color),
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = stringResource(R.string.joker_settings_dynamic_color_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.dynamicColor,
                                    onCheckedChange = { JokerPreferences.setDynamicColor(context, it) }
                                )
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.joker_settings_layout),
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val layoutOptions = listOf(
                                    DashboardLayout.TWO_COLUMNS to R.string.joker_layout_two_columns,
                                    DashboardLayout.ONE_COLUMN to R.string.joker_layout_one_column
                                )
                                layoutOptions.forEach { (layout, labelRes) ->
                                    FilterChip(
                                        selected = settings.dashboardLayout == layout,
                                        onClick = { JokerPreferences.setDashboardLayout(context, layout) },
                                        label = { Text(stringResource(labelRes)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Language
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.joker_settings_section_language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.joker_settings_language_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val langOptions = listOf(
                                AppLanguage.SYSTEM to R.string.joker_lang_system,
                                AppLanguage.ENGLISH to R.string.joker_lang_en,
                                AppLanguage.ZH_CN to R.string.joker_lang_zh_cn,
                                AppLanguage.ZH_TW to R.string.joker_lang_zh_tw
                            )
                            langOptions.forEach { (lang, labelRes) ->
                                FilterChip(
                                    selected = settings.appLanguage == lang,
                                    onClick = {
                                        if (settings.appLanguage != lang) {
                                            JokerPreferences.setAppLanguage(context, lang)
                                        }
                                    },
                                    label = { Text(stringResource(labelRes)) }
                                )
                            }
                        }
                    }
                }
            }

            // Storage & System Shortcuts
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.joker_settings_section_storage_system),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.joker_settings_cache_size),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = cacheBytes?.let { JokerSettingsFormatters.formatBytes(it) }
                                        ?: stringResource(R.string.joker_settings_cache_calculating),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isClearingCache = true
                                        try {
                                            val cleared = JokerAppInfoProvider.clearAppCache(context)
                                            cacheBytes = JokerAppInfoProvider.calculateCacheSizeBytes(context)
                                            Toast.makeText(
                                                context,
                                                context.getString(
                                                    R.string.joker_settings_cache_cleared,
                                                    JokerSettingsFormatters.formatBytes(cleared)
                                                ),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } finally {
                                            isClearingCache = false
                                        }
                                    }
                                },
                                enabled = !isClearingCache
                            ) {
                                Text(stringResource(R.string.joker_settings_clear_cache))
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    runCatching { context.startActivity(intent) }.onFailure {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.joker_error_open_external_activity),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.joker_settings_open_app_info),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.joker_settings_open_app_info_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        )
                                    }.onFailure {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.joker_error_open_external_activity),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.joker_settings_open_notif_access),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.joker_settings_open_notif_access_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
