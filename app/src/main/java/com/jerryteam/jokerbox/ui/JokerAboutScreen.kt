package com.jerryteam.jokerbox.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.jerryteam.jokerbox.ui.theme.JokerBlueEnd
import com.jerryteam.jokerbox.ui.theme.JokerCoral
import com.jerryteam.jokerbox.ui.theme.JokerCyan
import com.jerryteam.jokerbox.ui.theme.JokerGold
import com.jerryteam.jokerbox.ui.theme.JokerIndigoMid
import com.jerryteam.jokerbox.ui.theme.JokerIndigoStart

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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = stringResource(R.string.joker_about_title),
                        fontWeight = FontWeight.Bold
                    )
                },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Branded Hero Identity Header matching launcher icon gradient
            item {
                val heroGradient = Brush.linearGradient(
                    colors = listOf(JokerIndigoStart, JokerIndigoMid, JokerBlueEnd),
                    start = Offset.Zero,
                    end = Offset(900f, 500f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(heroGradient)
                ) {
                    // Subtle decorative orbs echoing the icon's 3 accent spheres
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 18.dp, y = (-20).dp)
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(JokerCyan.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-24).dp, y = 26.dp)
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(JokerCoral.copy(alpha = 0.18f))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = 120.dp, y = (-26).dp)
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(JokerGold.copy(alpha = 0.16f))
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher),
                                    contentDescription = stringResource(R.string.app_name),
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (info != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = Color.White.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.joker_about_version_badge,
                                            info.versionName,
                                            info.versionCode
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.joker_about_tagline),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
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

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = jokerCardContainerColor(),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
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
                                            .background(JokerIndigoStart)
                                    )
                                    Text(
                                        text = stringResource(R.string.joker_about_section_app_info),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.joker_about_tap_to_copy),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }

            // License & Repository Card
            item {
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    .background(JokerCyan)
                            )
                            Text(
                                text = stringResource(R.string.joker_about_section_legal),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(R.string.joker_about_tap_to_copy),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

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
                            FilledTonalButton(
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
