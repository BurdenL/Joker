package com.jerryteam.jokerbox.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.jerryteam.jokerbox.ui.theme.JokerBlueEnd
import com.jerryteam.jokerbox.ui.theme.JokerCoral
import com.jerryteam.jokerbox.ui.theme.JokerCyan
import com.jerryteam.jokerbox.ui.theme.JokerGold
import com.jerryteam.jokerbox.ui.theme.JokerIndigoStart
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = stringResource(R.string.joker_settings_title),
                        fontWeight = FontWeight.Bold
                    )
                },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance & Layout
            item {
                SettingsSectionCard(
                    title = stringResource(R.string.joker_settings_section_appearance),
                    accent = JokerIndigoStart
                ) {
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
                                SettingsFilterChip(
                                    selected = settings.themeMode == mode,
                                    label = stringResource(labelRes),
                                    onClick = { JokerPreferences.setThemeMode(context, mode) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.joker_settings_palette_label),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && settings.dynamicColor) {
                                        R.string.joker_settings_palette_overridden
                                    } else {
                                        R.string.joker_settings_palette_desc
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(
                                JokerIndigoStart,
                                JokerBlueEnd,
                                JokerCyan,
                                JokerGold,
                                JokerCoral
                            ).forEach { swatch ->
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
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
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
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
                                SettingsFilterChip(
                                    selected = settings.dashboardLayout == layout,
                                    label = stringResource(labelRes),
                                    onClick = { JokerPreferences.setDashboardLayout(context, layout) }
                                )
                            }
                        }
                    }
                }
            }

            // Language
            item {
                SettingsSectionCard(
                    title = stringResource(R.string.joker_settings_section_language),
                    accent = JokerCyan
                ) {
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
                            SettingsFilterChip(
                                selected = settings.appLanguage == lang,
                                label = stringResource(labelRes),
                                onClick = {
                                    if (settings.appLanguage != lang) {
                                        JokerPreferences.setAppLanguage(context, lang)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Storage & System Shortcuts
            item {
                SettingsSectionCard(
                    title = stringResource(R.string.joker_settings_section_storage_system),
                    accent = JokerCoral
                ) {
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
                        FilledTonalButton(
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
                            enabled = !isClearingCache && (cacheBytes ?: 0L) > 0L
                        ) {
                            Text(
                                stringResource(
                                    if (isClearingCache) R.string.joker_settings_clearing_cache
                                    else R.string.joker_settings_clear_cache
                                )
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

                    SettingsShortcutRow(
                        title = stringResource(R.string.joker_settings_open_app_info),
                        subtitle = stringResource(R.string.joker_settings_open_app_info_desc),
                        onClick = {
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
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

                    SettingsShortcutRow(
                        title = stringResource(R.string.joker_settings_open_notif_access),
                        subtitle = stringResource(R.string.joker_settings_open_notif_access_desc),
                        onClick = {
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
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    accent: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = jokerCardContainerColor(),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        label = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun SettingsShortcutRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
