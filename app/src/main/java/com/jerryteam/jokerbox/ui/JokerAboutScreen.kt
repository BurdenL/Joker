package com.jerryteam.jokerbox.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jerryteam.jokerbox.R
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.settings.JokerAppInfo
import com.jerryteam.jokerbox.settings.JokerAppInfoProvider
import com.jerryteam.jokerbox.settings.JokerSettingsFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JokerAboutScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var appInfo by remember { mutableStateOf<JokerAppInfo?>(null) }

    LaunchedEffect(Unit) {
        appInfo = JokerAppInfoProvider.loadAppInfo(context)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.joker_about_title)) },
                navigationIcon = {
                    JokerBackButton(onClick = onBack)
                },
                actions = {
                    TextButton(
                        onClick = {
                            appInfo?.let { info ->
                                val report = buildAppInfoReport(context, info)
                                copyToClipboard(
                                    context,
                                    "JokerAppInfo",
                                    report,
                                    context.getString(R.string.joker_copied_all_info_toast)
                                )
                            }
                        },
                        enabled = appInfo != null
                    ) {
                        Text(stringResource(R.string.joker_about_copy_info))
                    }
                }
            )
        }
    ) { innerPadding ->
        val info = appInfo
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // App Identity Header
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (info != null) {
                                Text(
                                    text = stringResource(
                                        R.string.joker_about_version_badge,
                                        info.versionName,
                                        info.versionCode
                                    ),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.joker_about_tagline),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Application Details Card
            if (info != null) {
                item {
                    val rows = listOf(
                        stringResource(R.string.joker_about_package_name) to info.packageName,
                        stringResource(R.string.joker_about_version_name) to info.versionName,
                        stringResource(R.string.joker_about_version_code) to info.versionCode.toString(),
                        stringResource(R.string.joker_about_sdk_versions) to stringResource(
                            R.string.joker_about_sdk_value,
                            info.targetSdk,
                            info.minSdk
                        ),
                        stringResource(R.string.joker_about_modules_count) to stringResource(
                            R.string.joker_about_modules_value,
                            info.moduleCount
                        ),
                        stringResource(R.string.joker_about_sha256) to info.signingSha256,
                        stringResource(R.string.joker_about_install_time) to
                            JokerSettingsFormatters.formatTimestamp(info.firstInstallTimeMillis),
                        stringResource(R.string.joker_about_update_time) to
                            JokerSettingsFormatters.formatTimestamp(info.lastUpdateTimeMillis)
                    )

                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.joker_about_section_app_info),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
                            )
                            rows.forEachIndexed { idx, (label, value) ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            copyToClipboard(
                                                context,
                                                label,
                                                value,
                                                context.getString(R.string.joker_copied_toast, label)
                                            )
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Monospace
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }

            // License & Repository Card
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.joker_about_section_legal),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Column {
                            Text(
                                text = stringResource(R.string.joker_about_license),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.joker_about_license_value),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Column {
                            Text(
                                text = stringResource(R.string.joker_about_copyright),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.joker_about_copyright_value),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        copyToClipboard(
                                            context,
                                            context.getString(R.string.joker_about_repo),
                                            JokerAppInfoProvider.REPOSITORY_URL,
                                            context.getString(
                                                R.string.joker_copied_toast,
                                                context.getString(R.string.joker_about_repo)
                                            )
                                        )
                                    }
                            ) {
                                Text(
                                    text = stringResource(R.string.joker_about_repo),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = JokerAppInfoProvider.REPOSITORY_URL,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(JokerAppInfoProvider.REPOSITORY_URL))
                                        )
                                    }.onFailure {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.joker_error_open_external_activity),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            ) {
                                Text(stringResource(R.string.joker_about_open_repo))
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Text(
                            text = stringResource(R.string.joker_about_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun buildAppInfoReport(context: Context, info: JokerAppInfo): String = buildString {
    appendLine("${context.getString(R.string.app_name)} v${info.versionName} (${info.versionCode})")
    appendLine("${context.getString(R.string.joker_about_package_name)}: ${info.packageName}")
    appendLine(
        "${context.getString(R.string.joker_about_sdk_versions)}: " +
            context.getString(R.string.joker_about_sdk_value, info.targetSdk, info.minSdk)
    )
    appendLine(
        "${context.getString(R.string.joker_about_modules_count)}: " +
            context.getString(R.string.joker_about_modules_value, info.moduleCount)
    )
    appendLine("${context.getString(R.string.joker_about_sha256)}: ${info.signingSha256}")
    appendLine("${context.getString(R.string.joker_about_license)}: ${context.getString(R.string.joker_about_license_value)}")
    appendLine("${context.getString(R.string.joker_about_repo)}: ${JokerAppInfoProvider.REPOSITORY_URL}")
}.trimEnd()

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
