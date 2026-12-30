package com.jerryteam.qrbox.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import com.jerryteam.qrbox.R
import com.jerryteam.qrbox.engine.ParsedQrPayload
import com.jerryteam.qrbox.engine.QrBoxEncoder
import com.jerryteam.qrbox.engine.QrEccLevel
import com.jerryteam.qrbox.engine.QrHistoryEntry
import com.jerryteam.qrbox.engine.QrHistoryStore
import com.jerryteam.qrbox.engine.QrMatrix
import com.jerryteam.qrbox.engine.QrPayloadCodec
import com.jerryteam.qrbox.engine.QrPngExporter
import com.jerryteam.qrbox.engine.WifiSecurity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class QrBoxTab(val titleRes: Int) {
    GENERATE(R.string.qrbox_tab_generate),
    PARSE(R.string.qrbox_tab_parse),
    HISTORY(R.string.qrbox_tab_history)
}

private enum class QrTemplateMode(val titleRes: Int) {
    TEXT(R.string.qrbox_template_text),
    WIFI(R.string.qrbox_template_wifi),
    CONTACT(R.string.qrbox_template_contact),
    DEEPLINK(R.string.qrbox_template_deeplink)
}

private data class QrColorPreset(
    val argb: Long,
    val labelRes: Int
)

private val QR_COLOR_PRESETS = listOf(
    QrColorPreset(0xFF111827L, R.string.qrbox_color_black),
    QrColorPreset(0xFF343AB8L, R.string.qrbox_color_indigo),
    QrColorPreset(0xFF0D6E4EL, R.string.qrbox_color_emerald),
    QrColorPreset(0xFFBE123CL, R.string.qrbox_color_coral)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrBoxScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = QrBoxTab.entries

    // Shared Generate state so History can reload directly into Generate tab
    var templateOrdinal by rememberSaveable { mutableIntStateOf(QrTemplateMode.TEXT.ordinal) }
    var textPayload by remember { mutableStateOf("https://github.com/jerryteam") }

    var wifiSsid by rememberSaveable { mutableStateOf("") }
    var wifiPassword by rememberSaveable { mutableStateOf("") }
    var wifiSecOrdinal by rememberSaveable { mutableIntStateOf(WifiSecurity.WPA.ordinal) }
    var wifiHidden by rememberSaveable { mutableStateOf(false) }

    var contactName by rememberSaveable { mutableStateOf("") }
    var contactPhone by rememberSaveable { mutableStateOf("") }
    var contactEmail by rememberSaveable { mutableStateOf("") }

    var deepLinkUri by remember { mutableStateOf("") }

    var eccOrdinal by rememberSaveable { mutableIntStateOf(QrEccLevel.M.ordinal) }
    var selectedColorIndex by rememberSaveable { mutableIntStateOf(0) }

    var historyEntries by remember { mutableStateOf(QrHistoryStore.load(context)) }
    val reloadedMsg = stringResource(R.string.qrbox_reloaded_from_history)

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
                        Text(stringResource(R.string.qrbox_title))
                        Text(
                            text = stringResource(R.string.qrbox_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                QrBoxTab.GENERATE -> GenerateTab(
                    templateMode = QrTemplateMode.entries[templateOrdinal],
                    onTemplateChange = { templateOrdinal = it.ordinal },
                    textPayload = textPayload,
                    onTextPayloadChange = { textPayload = it },
                    wifiSsid = wifiSsid,
                    onWifiSsidChange = { wifiSsid = it },
                    wifiPassword = wifiPassword,
                    onWifiPasswordChange = { wifiPassword = it },
                    wifiSecurity = WifiSecurity.entries[wifiSecOrdinal],
                    onWifiSecurityChange = { wifiSecOrdinal = it.ordinal },
                    wifiHidden = wifiHidden,
                    onWifiHiddenChange = { wifiHidden = it },
                    contactName = contactName,
                    onContactNameChange = { contactName = it },
                    contactPhone = contactPhone,
                    onContactPhoneChange = { contactPhone = it },
                    contactEmail = contactEmail,
                    onContactEmailChange = { contactEmail = it },
                    deepLinkUri = deepLinkUri,
                    onDeepLinkUriChange = { deepLinkUri = it },
                    eccLevel = QrEccLevel.entries[eccOrdinal],
                    onEccLevelChange = { eccOrdinal = it.ordinal },
                    selectedColorIndex = selectedColorIndex,
                    onColorIndexChange = { selectedColorIndex = it },
                    onSaveHistory = { payload, templateKind, ecc, colorArgb ->
                        historyEntries = QrHistoryStore.save(
                            context = context,
                            payload = payload,
                            templateKind = templateKind,
                            eccLevel = ecc,
                            colorArgb = colorArgb
                        )
                    }
                )

                QrBoxTab.PARSE -> ParseTab(
                    onLoadIntoGenerate = { raw ->
                        val parsed = QrPayloadCodec.parsePayload(raw)
                        when (parsed) {
                            is ParsedQrPayload.Wifi -> {
                                templateOrdinal = QrTemplateMode.WIFI.ordinal
                                wifiSsid = parsed.ssid
                                wifiPassword = parsed.password
                                wifiSecOrdinal = when (parsed.security.uppercase(Locale.US)) {
                                    "WEP" -> WifiSecurity.WEP.ordinal
                                    "NOPASS", "NONE" -> WifiSecurity.NONE.ordinal
                                    else -> WifiSecurity.WPA.ordinal
                                }
                                wifiHidden = parsed.hidden
                            }
                            is ParsedQrPayload.Contact -> {
                                templateOrdinal = QrTemplateMode.CONTACT.ordinal
                                contactName = parsed.name
                                contactPhone = parsed.phone
                                contactEmail = parsed.email
                            }
                            is ParsedQrPayload.UriLink -> {
                                if (!parsed.isHttp) {
                                    templateOrdinal = QrTemplateMode.DEEPLINK.ordinal
                                    deepLinkUri = raw
                                } else {
                                    templateOrdinal = QrTemplateMode.TEXT.ordinal
                                    textPayload = raw
                                }
                            }
                            else -> {
                                templateOrdinal = QrTemplateMode.TEXT.ordinal
                                textPayload = raw
                            }
                        }
                        selectedTabIndex = QrBoxTab.GENERATE.ordinal
                        Toast.makeText(context, reloadedMsg, Toast.LENGTH_SHORT).show()
                    }
                )

                QrBoxTab.HISTORY -> HistoryTab(
                    entries = historyEntries,
                    onSelectEntry = { entry ->
                        eccOrdinal = entry.eccLevel.ordinal
                        val colorIdx = QR_COLOR_PRESETS.indexOfFirst { it.argb == entry.colorArgb }
                        selectedColorIndex = if (colorIdx >= 0) colorIdx else 0
                        val parsed = QrPayloadCodec.parsePayload(entry.payload)
                        when {
                            entry.templateKind == QrTemplateMode.WIFI.name && parsed is ParsedQrPayload.Wifi -> {
                                templateOrdinal = QrTemplateMode.WIFI.ordinal
                                wifiSsid = parsed.ssid
                                wifiPassword = parsed.password
                                wifiSecOrdinal = when (parsed.security.uppercase(Locale.US)) {
                                    "WEP" -> WifiSecurity.WEP.ordinal
                                    "NOPASS", "NONE" -> WifiSecurity.NONE.ordinal
                                    else -> WifiSecurity.WPA.ordinal
                                }
                                wifiHidden = parsed.hidden
                            }
                            entry.templateKind == QrTemplateMode.CONTACT.name && parsed is ParsedQrPayload.Contact -> {
                                templateOrdinal = QrTemplateMode.CONTACT.ordinal
                                contactName = parsed.name
                                contactPhone = parsed.phone
                                contactEmail = parsed.email
                            }
                            entry.templateKind == QrTemplateMode.DEEPLINK.name -> {
                                templateOrdinal = QrTemplateMode.DEEPLINK.ordinal
                                deepLinkUri = entry.payload
                            }
                            else -> {
                                templateOrdinal = QrTemplateMode.TEXT.ordinal
                                textPayload = entry.payload
                            }
                        }
                        selectedTabIndex = QrBoxTab.GENERATE.ordinal
                        Toast.makeText(context, reloadedMsg, Toast.LENGTH_SHORT).show()
                    },
                    onDeleteEntry = { id ->
                        historyEntries = QrHistoryStore.delete(context, id)
                    },
                    onClearAll = {
                        historyEntries = QrHistoryStore.clearAll(context)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenerateTab(
    templateMode: QrTemplateMode,
    onTemplateChange: (QrTemplateMode) -> Unit,
    textPayload: String,
    onTextPayloadChange: (String) -> Unit,
    wifiSsid: String,
    onWifiSsidChange: (String) -> Unit,
    wifiPassword: String,
    onWifiPasswordChange: (String) -> Unit,
    wifiSecurity: WifiSecurity,
    onWifiSecurityChange: (WifiSecurity) -> Unit,
    wifiHidden: Boolean,
    onWifiHiddenChange: (Boolean) -> Unit,
    contactName: String,
    onContactNameChange: (String) -> Unit,
    contactPhone: String,
    onContactPhoneChange: (String) -> Unit,
    contactEmail: String,
    onContactEmailChange: (String) -> Unit,
    deepLinkUri: String,
    onDeepLinkUriChange: (String) -> Unit,
    eccLevel: QrEccLevel,
    onEccLevelChange: (QrEccLevel) -> Unit,
    selectedColorIndex: Int,
    onColorIndexChange: (Int) -> Unit,
    onSaveHistory: (String, String, QrEccLevel, Long) -> Unit
) {
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.qrbox_copied)
    val savedMsg = stringResource(R.string.qrbox_saved_to_history)
    val shareTitle = stringResource(R.string.qrbox_share_chooser_title)
    val shareFailedMsg = stringResource(R.string.qrbox_share_failed)
    val uriFailedMsg = stringResource(R.string.qrbox_uri_open_failed)

    val activePayload = remember(
        templateMode,
        textPayload,
        wifiSsid,
        wifiPassword,
        wifiSecurity,
        wifiHidden,
        contactName,
        contactPhone,
        contactEmail,
        deepLinkUri
    ) {
        when (templateMode) {
            QrTemplateMode.TEXT -> textPayload
            QrTemplateMode.WIFI -> QrPayloadCodec.formatWifiPayload(
                ssid = wifiSsid,
                password = wifiPassword,
                security = wifiSecurity,
                hidden = wifiHidden
            )
            QrTemplateMode.CONTACT -> QrPayloadCodec.formatMeCardPayload(
                name = contactName,
                phone = contactPhone,
                email = contactEmail
            )
            QrTemplateMode.DEEPLINK -> deepLinkUri.trim()
        }
    }

    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }
    var qrMatrix by remember { mutableStateOf<QrMatrix?>(null) }

    LaunchedEffect(activePayload, eccLevel) {
        if (activePayload.isEmpty()) {
            qrMatrix = null
        } else {
            delay(50)
            qrMatrix = withContext(Dispatchers.Default) {
                QrBoxEncoder.encode(activePayload, eccLevel)
            }
        }
    }

    val colorPreset = QR_COLOR_PRESETS[selectedColorIndex.coerceIn(0, QR_COLOR_PRESETS.lastIndex)]
    val fgColor = Color(colorPreset.argb)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Template mode chips
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QrTemplateMode.entries.forEach { mode ->
                    FilterChip(
                        selected = templateMode == mode,
                        onClick = { onTemplateChange(mode) },
                        label = { Text(stringResource(mode.titleRes)) }
                    )
                }
            }
        }

        // Dynamic template input card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (templateMode) {
                        QrTemplateMode.TEXT -> {
                            OutlinedTextField(
                                value = textPayload,
                                onValueChange = onTextPayloadChange,
                                label = { Text(stringResource(R.string.qrbox_field_text_label)) },
                                placeholder = { Text(stringResource(R.string.qrbox_field_text_hint)) },
                                minLines = 2,
                                maxLines = 5,
                                trailingIcon = {
                                    if (textPayload.isNotEmpty()) {
                                        JokerClearButton(onClick = { onTextPayloadChange("") })
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        QrTemplateMode.WIFI -> {
                            OutlinedTextField(
                                value = wifiSsid,
                                onValueChange = onWifiSsidChange,
                                label = { Text(stringResource(R.string.qrbox_field_wifi_ssid)) },
                                singleLine = true,
                                trailingIcon = {
                                    if (wifiSsid.isNotEmpty()) {
                                        JokerClearButton(onClick = { onWifiSsidChange("") })
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (wifiSecurity != WifiSecurity.NONE) {
                                OutlinedTextField(
                                    value = wifiPassword,
                                    onValueChange = onWifiPasswordChange,
                                    label = { Text(stringResource(R.string.qrbox_field_wifi_password)) },
                                    singleLine = true,
                                    trailingIcon = {
                                        if (wifiPassword.isNotEmpty()) {
                                            JokerClearButton(onClick = { onWifiPasswordChange("") })
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                text = stringResource(R.string.qrbox_field_wifi_security),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                WifiSecurity.entries.forEach { sec ->
                                    FilterChip(
                                        selected = wifiSecurity == sec,
                                        onClick = {
                                            onWifiSecurityChange(sec)
                                            if (sec == WifiSecurity.NONE) {
                                                onWifiPasswordChange("")
                                            }
                                        },
                                        label = {
                                            Text(
                                                stringResource(
                                                    when (sec) {
                                                        WifiSecurity.WPA -> R.string.qrbox_wifi_sec_wpa
                                                        WifiSecurity.WEP -> R.string.qrbox_wifi_sec_wep
                                                        WifiSecurity.NONE -> R.string.qrbox_wifi_sec_none
                                                    }
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.qrbox_field_wifi_hidden),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Switch(
                                    checked = wifiHidden,
                                    onCheckedChange = onWifiHiddenChange
                                )
                            }
                        }

                        QrTemplateMode.CONTACT -> {
                            OutlinedTextField(
                                value = contactName,
                                onValueChange = onContactNameChange,
                                label = { Text(stringResource(R.string.qrbox_field_contact_name)) },
                                singleLine = true,
                                trailingIcon = {
                                    if (contactName.isNotEmpty()) {
                                        JokerClearButton(onClick = { onContactNameChange("") })
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactPhone,
                                onValueChange = onContactPhoneChange,
                                label = { Text(stringResource(R.string.qrbox_field_contact_phone)) },
                                singleLine = true,
                                trailingIcon = {
                                    if (contactPhone.isNotEmpty()) {
                                        JokerClearButton(onClick = { onContactPhoneChange("") })
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactEmail,
                                onValueChange = onContactEmailChange,
                                label = { Text(stringResource(R.string.qrbox_field_contact_email)) },
                                singleLine = true,
                                trailingIcon = {
                                    if (contactEmail.isNotEmpty()) {
                                        JokerClearButton(onClick = { onContactEmailChange("") })
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        QrTemplateMode.DEEPLINK -> {
                            OutlinedTextField(
                                value = deepLinkUri,
                                onValueChange = onDeepLinkUriChange,
                                label = { Text(stringResource(R.string.qrbox_field_deeplink_label)) },
                                placeholder = { Text(stringResource(R.string.qrbox_field_deeplink_hint)) },
                                singleLine = true,
                                trailingIcon = {
                                    if (deepLinkUri.isNotEmpty()) {
                                        JokerClearButton(onClick = { onDeepLinkUriChange("") })
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                FilledTonalButton(
                                    onClick = { openUriSafely(context, deepLinkUri.trim(), uriFailedMsg) },
                                    enabled = deepLinkUri.isNotBlank()
                                ) {
                                    Text(stringResource(R.string.qrbox_action_test_uri))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live QR preview card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val currentQr = qrMatrix
                    if (currentQr != null) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .widthIn(max = 260.dp)
                                .fillMaxWidth(0.8f)
                                .aspectRatio(1f)
                        ) {
                            QrMatrixCanvas(
                                qrMatrix = currentQr,
                                foregroundColor = fgColor,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp)
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MetadataPill(stringResource(R.string.qrbox_meta_version, currentQr.version))
                            MetadataPill(stringResource(R.string.qrbox_meta_matrix, currentQr.size))
                            MetadataPill(stringResource(R.string.qrbox_meta_bytes, currentQr.encodedByteCount))
                        }

                        if (currentQr.wasTruncated) {
                            Text(
                                text = stringResource(
                                    R.string.qrbox_truncated_notice,
                                    currentQr.eccLevel.name,
                                    currentQr.encodedByteCount,
                                    currentQr.originalByteCount
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.qrbox_preview_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Style Controls: ECC + Color swatches
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.qrbox_label_ecc),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        QrEccLevel.entries.forEach { level ->
                            FilterChip(
                                selected = eccLevel == level,
                                onClick = { onEccLevelChange(level) },
                                label = {
                                    Text(
                                        stringResource(
                                            when (level) {
                                                QrEccLevel.L -> R.string.qrbox_ecc_l
                                                QrEccLevel.M -> R.string.qrbox_ecc_m
                                                QrEccLevel.Q -> R.string.qrbox_ecc_q
                                                QrEccLevel.H -> R.string.qrbox_ecc_h
                                            }
                                        )
                                    )
                                }
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.qrbox_label_color),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QR_COLOR_PRESETS.forEachIndexed { idx, preset ->
                            val isSelected = idx == selectedColorIndex
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onColorIndexChange(idx) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.argb))
                                            .border(1.dp, Color.White, CircleShape)
                                    )
                                    Text(
                                        text = stringResource(preset.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Actions: primary Share PNG + secondary Copy & Save row (prevents 360dp truncation)
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val matrix = qrMatrix ?: return@Button
                        if (isExporting) return@Button
                        scope.launch {
                            isExporting = true
                            try {
                                val result = QrPngExporter.exportAndSharePng(
                                    context = context,
                                    qrMatrix = matrix,
                                    foregroundArgb = colorPreset.argb.toInt(),
                                    chooserTitle = shareTitle
                                )
                                if (result.isFailure) {
                                    Toast.makeText(context, shareFailedMsg, Toast.LENGTH_SHORT).show()
                                }
                            } finally {
                                isExporting = false
                            }
                        }
                    },
                    enabled = qrMatrix != null && !isExporting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.qrbox_action_share_png))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyText(context, "qr_payload", activePayload, copiedMsg) },
                        enabled = activePayload.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.qrbox_action_copy_payload),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            onSaveHistory(activePayload, templateMode.name, eccLevel, colorPreset.argb)
                            Toast.makeText(context, savedMsg, Toast.LENGTH_SHORT).show()
                        },
                        enabled = activePayload.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.qrbox_action_save_history),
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
private fun QrMatrixCanvas(
    qrMatrix: QrMatrix,
    foregroundColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val quietZone = 4
        val totalModules = qrMatrix.size + quietZone * 2
        val cellSize = minOf(size.width, size.height) / totalModules
        val qrDrawSize = cellSize * totalModules
        val originX = (size.width - qrDrawSize) / 2f
        val originY = (size.height - qrDrawSize) / 2f

        drawRect(
            color = Color.White,
            topLeft = Offset(originX, originY),
            size = Size(qrDrawSize, qrDrawSize)
        )

        // Slight +0.35px overlap avoids sub-pixel hairline seams on fractional densities
        val moduleSize = Size(cellSize + 0.35f, cellSize + 0.35f)
        for (r in 0 until qrMatrix.size) {
            val y = originY + (r + quietZone) * cellSize
            for (c in 0 until qrMatrix.size) {
                if (qrMatrix.get(r, c)) {
                    val x = originX + (c + quietZone) * cellSize
                    drawRect(
                        color = foregroundColor,
                        topLeft = Offset(x, y),
                        size = moduleSize
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataPill(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParseTab(
    onLoadIntoGenerate: (String) -> Unit
) {
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.qrbox_copied)
    val clipboardEmptyMsg = stringResource(R.string.qrbox_clipboard_empty)
    val uriFailedMsg = stringResource(R.string.qrbox_uri_open_failed)

    var rawInput by remember { mutableStateOf("") }
    val parsed = remember(rawInput) {
        if (rawInput.isBlank()) null else QrPayloadCodec.parsePayload(rawInput)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = rawInput,
                onValueChange = { rawInput = it },
                label = { Text(stringResource(R.string.qrbox_parse_input_label)) },
                placeholder = { Text(stringResource(R.string.qrbox_parse_input_hint)) },
                minLines = 3,
                maxLines = 7,
                trailingIcon = {
                    if (rawInput.isNotEmpty()) {
                        JokerClearButton(onClick = { rawInput = "" })
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val pasted = readFromClipboard(context)
                        if (pasted.isNullOrEmpty()) {
                            Toast.makeText(context, clipboardEmptyMsg, Toast.LENGTH_SHORT).show()
                        } else {
                            rawInput = pasted
                        }
                    }
                ) {
                    Text(stringResource(R.string.qrbox_action_paste))
                }
                FilledTonalButton(
                    onClick = { onLoadIntoGenerate(rawInput.trim()) },
                    enabled = rawInput.isNotBlank()
                ) {
                    Text(stringResource(R.string.qrbox_action_load_generate))
                }
                OutlinedButton(
                    onClick = { copyText(context, "parsed_qr", rawInput, copiedMsg) },
                    enabled = rawInput.isNotEmpty()
                ) {
                    Text(stringResource(R.string.qrbox_action_copy))
                }
            }
        }

        item {
            if (parsed == null) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.qrbox_parse_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                ParsedPayloadCard(
                    parsed = parsed,
                    onCopyValue = { label, value -> copyText(context, label, value, copiedMsg) },
                    onOpenUri = { uri -> openUriSafely(context, uri, uriFailedMsg) }
                )
            }
        }
    }
}

@Composable
private fun ParsedPayloadCard(
    parsed: ParsedQrPayload,
    onCopyValue: (String, String) -> Unit,
    onOpenUri: (String) -> Unit
) {
    val typeLabel = when (parsed) {
        is ParsedQrPayload.Wifi -> stringResource(R.string.qrbox_type_wifi)
        is ParsedQrPayload.Contact -> "${stringResource(R.string.qrbox_type_contact)} (${parsed.format})"
        is ParsedQrPayload.UriLink -> if (parsed.isHttp) {
            stringResource(R.string.qrbox_type_url)
        } else {
            stringResource(R.string.qrbox_type_deeplink)
        }
        is ParsedQrPayload.MailTo -> stringResource(R.string.qrbox_type_mailto)
        is ParsedQrPayload.Telephone -> stringResource(R.string.qrbox_type_tel)
        is ParsedQrPayload.Geo -> stringResource(R.string.qrbox_type_geo)
        is ParsedQrPayload.JsonContent -> stringResource(R.string.qrbox_type_json)
        is ParsedQrPayload.PlainText -> stringResource(R.string.qrbox_type_text)
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            when (parsed) {
                is ParsedQrPayload.Wifi -> {
                    ParsedFieldRow(
                        label = stringResource(R.string.qrbox_field_wifi_ssid),
                        value = parsed.ssid,
                        onCopy = { onCopyValue("wifi_ssid", parsed.ssid) }
                    )
                    if (parsed.password.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_field_wifi_password),
                            value = parsed.password,
                            onCopy = { onCopyValue("wifi_password", parsed.password) }
                        )
                    }
                    ParsedFieldRow(
                        label = stringResource(R.string.qrbox_field_wifi_security),
                        value = parsed.security
                    )
                    ParsedFieldRow(
                        label = stringResource(R.string.qrbox_field_wifi_hidden),
                        value = stringResource(
                            if (parsed.hidden) R.string.qrbox_parse_field_yes else R.string.qrbox_parse_field_no
                        )
                    )
                }

                is ParsedQrPayload.Contact -> {
                    if (parsed.name.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_field_contact_name),
                            value = parsed.name,
                            onCopy = { onCopyValue("contact_name", parsed.name) }
                        )
                    }
                    if (parsed.phone.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_field_contact_phone),
                            value = parsed.phone,
                            onCopy = { onCopyValue("contact_phone", parsed.phone) }
                        )
                    }
                    if (parsed.email.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_field_contact_email),
                            value = parsed.email,
                            onCopy = { onCopyValue("contact_email", parsed.email) }
                        )
                    }
                    if (parsed.org.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_field_contact_org),
                            value = parsed.org,
                            onCopy = { onCopyValue("contact_org", parsed.org) }
                        )
                    }
                }

                is ParsedQrPayload.UriLink -> {
                    ParsedFieldRow(
                        label = stringResource(R.string.qrbox_parse_field_scheme),
                        value = parsed.scheme
                    )
                    if (parsed.host.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_parse_field_host),
                            value = parsed.host,
                            onCopy = { onCopyValue("uri_host", parsed.host) }
                        )
                    }
                    if (parsed.path.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_parse_field_path),
                            value = parsed.path,
                            onCopy = { onCopyValue("uri_path", parsed.path) }
                        )
                    }
                    if (parsed.queryParams.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = stringResource(R.string.qrbox_parse_field_query_params),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        parsed.queryParams.forEach { (k, v) ->
                            ParsedFieldRow(
                                label = k,
                                value = v,
                                onCopy = { onCopyValue(k, v) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { onOpenUri(parsed.rawUri) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.qrbox_action_open_uri))
                    }
                }

                is ParsedQrPayload.MailTo -> {
                    ParsedFieldRow(
                        label = stringResource(R.string.qrbox_parse_field_email_to),
                        value = parsed.address,
                        onCopy = { onCopyValue("email_to", parsed.address) }
                    )
                    if (parsed.subject.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_parse_field_email_subject),
                            value = parsed.subject,
                            onCopy = { onCopyValue("email_subject", parsed.subject) }
                        )
                    }
                    if (parsed.body.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_parse_field_email_body),
                            value = parsed.body,
                            onCopy = { onCopyValue("email_body", parsed.body) }
                        )
                    }
                    Button(
                        onClick = { onOpenUri(parsed.rawUri) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.qrbox_action_open))
                    }
                }

                is ParsedQrPayload.Telephone -> {
                    ParsedFieldRow(
                        label = stringResource(R.string.qrbox_parse_field_phone),
                        value = parsed.number,
                        onCopy = { onCopyValue("phone", parsed.number) }
                    )
                    Button(
                        onClick = { onOpenUri(parsed.rawUri) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.qrbox_action_open))
                    }
                }

                is ParsedQrPayload.Geo -> {
                    ParsedFieldRow(
                        label = stringResource(R.string.qrbox_parse_field_lat),
                        value = parsed.latitude,
                        onCopy = { onCopyValue("lat", parsed.latitude) }
                    )
                    ParsedFieldRow(
                        label = stringResource(R.string.qrbox_parse_field_lng),
                        value = parsed.longitude,
                        onCopy = { onCopyValue("lng", parsed.longitude) }
                    )
                    if (parsed.query.isNotEmpty()) {
                        ParsedFieldRow(
                            label = stringResource(R.string.qrbox_parse_field_geo_query),
                            value = parsed.query,
                            onCopy = { onCopyValue("geo_query", parsed.query) }
                        )
                    }
                    Button(
                        onClick = { onOpenUri(parsed.rawUri) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.qrbox_action_open))
                    }
                }

                is ParsedQrPayload.JsonContent -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = parsed.prettyJson,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(onClick = { onCopyValue("json", parsed.prettyJson) }) {
                            Text(stringResource(R.string.qrbox_action_copy))
                        }
                    }
                }

                is ParsedQrPayload.PlainText -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = parsed.text,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParsedFieldRow(
    label: String,
    value: String,
    onCopy: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SelectionContainer {
                Text(
                    text = value.ifEmpty { "—" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        if (onCopy != null && value.isNotEmpty()) {
            TextButton(onClick = onCopy) {
                Text(stringResource(R.string.qrbox_action_copy))
            }
        }
    }
}

@Composable
private fun HistoryTab(
    entries: List<QrHistoryEntry>,
    onSelectEntry: (QrHistoryEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.qrbox_copied)
    var showClearConfirm by remember { mutableStateOf(false) }

    if (entries.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.qrbox_history_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.qrbox_history_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(
                    R.string.qrbox_history_count,
                    entries.size,
                    QrHistoryStore.MAX_HISTORY_ENTRIES
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { showClearConfirm = true }) {
                Text(
                    text = stringResource(R.string.qrbox_action_clear_all),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text(stringResource(R.string.qrbox_clear_history_title)) },
                text = { Text(stringResource(R.string.qrbox_clear_history_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showClearConfirm = false
                            onClearAll()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.qrbox_action_clear_all),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text(stringResource(R.string.qrbox_action_cancel))
                    }
                }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(entries, key = { it.id }) { entry ->
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectEntry(entry) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(entry.colorArgb))
                                )
                                MetadataPill("ECC ${entry.eccLevel.name}")
                                Text(
                                    text = formatHistoryTime(entry.savedAtMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stringResource(R.string.qrbox_history_tap_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = entry.payload,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { copyText(context, "qr_history", entry.payload, copiedMsg) }
                            ) {
                                Text(stringResource(R.string.qrbox_action_copy))
                            }
                            TextButton(onClick = { onDeleteEntry(entry.id) }) {
                                Text(
                                    text = stringResource(R.string.qrbox_action_delete),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyText(context: Context, label: String, text: String, toastMessage: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val ok = runCatching {
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }.isSuccess
    if (ok) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    } else {
        Toast.makeText(context, context.getString(R.string.qrbox_copy_failed), Toast.LENGTH_SHORT).show()
    }
}

private fun readFromClipboard(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    return runCatching {
        val clip = clipboard.primaryClip ?: return@runCatching null
        if (clip.itemCount <= 0) return@runCatching null
        clip.getItemAt(0).coerceToText(context)?.toString()
    }.getOrNull()
}

private fun openUriSafely(context: Context, uriString: String, failedMessage: String) {
    if (uriString.isBlank()) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show() }
}

private fun formatHistoryTime(millis: Long): String {
    if (millis <= 0L) return ""
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    return sdf.format(Date(millis))
}
