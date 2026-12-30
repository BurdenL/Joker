package com.jerryteam.filehash.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jerryteam.filehash.R
import com.jerryteam.filehash.engine.FileContentPreview
import com.jerryteam.filehash.engine.FileHashRepository
import com.jerryteam.filehash.engine.FileHashUtils
import com.jerryteam.filehash.engine.HashAlgorithm
import com.jerryteam.filehash.engine.HashVerificationResult
import com.jerryteam.filehash.engine.MultiHashResult
import com.jerryteam.filehash.engine.SelectedFileMeta
import com.jerryteam.filehash.engine.UninstalledApkInfo
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class PreviewMode {
    TEXT,
    HEX
}

private object FileHashSessionCache {
    var fileMeta: SelectedFileMeta? = null
    var hashResult: MultiHashResult? = null
    var isApkTarget: Boolean = false
    var apkInfo: UninstalledApkInfo? = null
    var apkParseFailed: Boolean = false
    var apkErrorMessage: String? = null
    var preview: FileContentPreview? = null
    var previewError: String? = null

    fun clear() {
        fileMeta = null
        hashResult = null
        isApkTarget = false
        apkInfo = null
        apkParseFailed = false
        apkErrorMessage = null
        preview = null
        previewError = null
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FileHashScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var analysisJob by remember { mutableStateOf<Job?>(null) }
    var analysisToken by remember { mutableLongStateOf(0L) }

    var fileMeta by remember { mutableStateOf(FileHashSessionCache.fileMeta) }
    var isHashing by remember { mutableStateOf(false) }
    var bytesRead by remember { mutableLongStateOf(0L) }
    var totalBytesForProgress by remember { mutableLongStateOf(FileHashSessionCache.fileMeta?.sizeBytes ?: -1L) }
    var hashResult by remember { mutableStateOf(FileHashSessionCache.hashResult) }
    var hashCancelled by remember { mutableStateOf(false) }
    var hashError by remember { mutableStateOf<String?>(null) }

    var uppercase by rememberSaveable { mutableStateOf(false) }
    var expectedHash by rememberSaveable { mutableStateOf("") }

    var isApkTarget by remember { mutableStateOf(FileHashSessionCache.isApkTarget) }
    var isInspectingApk by remember { mutableStateOf(false) }
    var apkInfo by remember { mutableStateOf(FileHashSessionCache.apkInfo) }
    var apkParseFailed by remember { mutableStateOf(FileHashSessionCache.apkParseFailed) }
    var apkErrorMessage by remember { mutableStateOf(FileHashSessionCache.apkErrorMessage) }
    var permissionsExpanded by remember { mutableStateOf(false) }

    var isLoadingPreview by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(FileHashSessionCache.preview) }
    var previewError by remember { mutableStateOf(FileHashSessionCache.previewError) }
    var previewModeOrdinal by rememberSaveable { mutableIntStateOf(PreviewMode.TEXT.ordinal) }

    DisposableEffect(Unit) {
        onDispose {
            analysisJob?.cancel()
        }
    }

    fun resetState() {
        analysisToken += 1L
        analysisJob?.cancel()
        analysisJob = null
        FileHashSessionCache.clear()
        fileMeta = null
        isHashing = false
        bytesRead = 0L
        totalBytesForProgress = -1L
        hashResult = null
        hashCancelled = false
        hashError = null
        expectedHash = ""
        isApkTarget = false
        isInspectingApk = false
        apkInfo = null
        apkParseFailed = false
        apkErrorMessage = null
        permissionsExpanded = false
        isLoadingPreview = false
        preview = null
        previewError = null
    }

    fun analyzeUri(uri: Uri) {
        val token = ++analysisToken
        analysisJob?.cancel()
        FileHashSessionCache.clear()
        isHashing = true
        bytesRead = 0L
        totalBytesForProgress = -1L
        hashResult = null
        hashCancelled = false
        hashError = null
        isApkTarget = false
        isInspectingApk = false
        apkInfo = null
        apkParseFailed = false
        apkErrorMessage = null
        permissionsExpanded = false
        isLoadingPreview = true
        preview = null
        previewError = null

        analysisJob = scope.launch {
            try {
                val meta = FileHashRepository.queryFileMeta(context, uri)
                if (analysisToken != token) return@launch
                fileMeta = meta
                FileHashSessionCache.fileMeta = meta
                totalBytesForProgress = meta.sizeBytes ?: -1L
                val looksLikeApk = FileHashUtils.isApkFile(meta.displayName, meta.mimeType)
                isApkTarget = looksLikeApk
                FileHashSessionCache.isApkTarget = looksLikeApk

                // 1. Fast bounded content preview (up to 16 KB)
                try {
                    val loadedPreview = FileHashRepository.readContentPreview(context, uri)
                    if (analysisToken == token) {
                        preview = loadedPreview
                        FileHashSessionCache.preview = loadedPreview
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    if (analysisToken == token) {
                        val err = e.message ?: e.javaClass.simpleName
                        previewError = err
                        FileHashSessionCache.previewError = err
                    }
                } finally {
                    if (analysisToken == token) {
                        isLoadingPreview = false
                    }
                }

                // 2. Single-pass streaming hash calculation (64 KB buffer)
                try {
                    val computed = FileHashRepository.computeFileHashes(
                        context = context,
                        uri = uri,
                        knownSizeBytes = meta.sizeBytes,
                        onProgress = { read, total ->
                            if (analysisToken == token) {
                                bytesRead = read
                                if (total >= 0L) {
                                    totalBytesForProgress = total
                                }
                            }
                        }
                    )
                    if (analysisToken == token) {
                        hashResult = computed
                        FileHashSessionCache.hashResult = computed
                        if (meta.sizeBytes == null) {
                            val updatedMeta = meta.copy(sizeBytes = computed.bytesProcessed)
                            fileMeta = updatedMeta
                            FileHashSessionCache.fileMeta = updatedMeta
                        }
                    }
                } catch (ce: CancellationException) {
                    if (analysisToken == token) {
                        hashCancelled = true
                    }
                    throw ce
                } catch (e: Exception) {
                    if (analysisToken == token) {
                        hashError = e.message ?: e.javaClass.simpleName
                    }
                } finally {
                    if (analysisToken == token) {
                        isHashing = false
                    }
                }

                // 3. Automatic uninstalled .apk inspection
                if (looksLikeApk && analysisToken == token) {
                    isInspectingApk = true
                    try {
                        val parsed = FileHashRepository.inspectUninstalledApk(context, uri)
                        if (analysisToken == token) {
                            apkInfo = parsed
                            apkParseFailed = parsed == null
                            apkErrorMessage = null
                            FileHashSessionCache.apkInfo = parsed
                            FileHashSessionCache.apkParseFailed = parsed == null
                            FileHashSessionCache.apkErrorMessage = null
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        if (analysisToken == token) {
                            val err = e.message ?: e.javaClass.simpleName
                            apkParseFailed = true
                            apkErrorMessage = err
                            FileHashSessionCache.apkParseFailed = true
                            FileHashSessionCache.apkErrorMessage = err
                        }
                    } finally {
                        if (analysisToken == token) {
                            isInspectingApk = false
                        }
                    }
                }
            } catch (_: CancellationException) {
                if (analysisToken == token) {
                    isHashing = false
                    isLoadingPreview = false
                    isInspectingApk = false
                }
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            analyzeUri(pickedUri)
        }
    }

    fun launchFilePicker() {
        runCatching {
            openDocumentLauncher.launch(arrayOf("*/*"))
        }.onFailure {
            Toast.makeText(
                context,
                context.getString(R.string.filehash_picker_unavailable),
                Toast.LENGTH_SHORT
            ).show()
        }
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
                        Text(stringResource(R.string.filehash_title))
                        Text(
                            text = stringResource(R.string.filehash_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (fileMeta != null) {
                        TextButton(
                            onClick = { launchFilePicker() }
                        ) {
                            Text(stringResource(R.string.filehash_action_pick_another))
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val currentMeta = fileMeta
            if (currentMeta == null) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.filehash_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.filehash_empty_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { launchFilePicker() }
                            ) {
                                Text(stringResource(R.string.filehash_action_pick_file))
                            }
                        }
                    }
                }
                return@LazyColumn
            }

            // 1. File Overview Card
            item {
                val unknownText = stringResource(R.string.filehash_value_unknown)
                val sizeDisplay = currentMeta.sizeBytes?.let { bytes ->
                    if (bytes >= 1024L) {
                        stringResource(
                            R.string.filehash_meta_size_with_exact,
                            FileHashUtils.formatBytes(bytes),
                            FileHashUtils.formatExactBytes(bytes)
                        )
                    } else {
                        FileHashUtils.formatExactBytes(bytes)
                    }
                } ?: unknownText
                val modifiedDisplay = currentMeta.lastModifiedMillis
                    ?.let { FileHashUtils.formatTimestamp(it) }
                    ?.ifEmpty { unknownText }
                    ?: unknownText

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.filehash_overview_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = { resetState() }) {
                                Text(stringResource(R.string.filehash_action_clear))
                            }
                        }
                        HorizontalDivider()
                        KeyValueInfoRow(
                            label = stringResource(R.string.filehash_meta_name),
                            value = currentMeta.displayName,
                            onClick = { copyToClipboard(context, currentMeta.displayName) }
                        )
                        KeyValueInfoRow(
                            label = stringResource(R.string.filehash_meta_size),
                            value = sizeDisplay,
                            onClick = { copyToClipboard(context, sizeDisplay) }
                        )
                        KeyValueInfoRow(
                            label = stringResource(R.string.filehash_meta_mime),
                            value = currentMeta.mimeType ?: unknownText,
                            onClick = {
                                currentMeta.mimeType?.let { copyToClipboard(context, it) }
                            }
                        )
                        KeyValueInfoRow(
                            label = stringResource(R.string.filehash_meta_modified),
                            value = modifiedDisplay,
                            onClick = {
                                if (modifiedDisplay != unknownText) {
                                    copyToClipboard(context, modifiedDisplay)
                                }
                            }
                        )
                    }
                }
            }

            // 2. Streaming Hash Verification Card
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.filehash_hashes_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isHashing) {
                                TextButton(
                                    onClick = {
                                        analysisJob?.cancel()
                                        isHashing = false
                                        hashCancelled = true
                                    }
                                ) {
                                    Text(stringResource(R.string.filehash_action_cancel))
                                }
                            } else if (hashResult != null) {
                                TextButton(
                                    onClick = {
                                        val res = hashResult ?: return@TextButton
                                        val summary = HashAlgorithm.entries.joinToString("\n") { algo ->
                                            "${algo.displayName}: ${res.valueFor(algo, uppercase)}"
                                        }
                                        copyToClipboard(context, summary)
                                    }
                                ) {
                                    Text(stringResource(R.string.filehash_action_copy_all))
                                }
                            }
                        }

                        if (isHashing) {
                            val knownTotal = totalBytesForProgress
                            if (knownTotal > 0L) {
                                val fraction = (bytesRead.toFloat() / knownTotal.toFloat()).coerceIn(0f, 1f)
                                val pct = (fraction * 100f).toInt().coerceIn(0, 100)
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = stringResource(
                                        R.string.filehash_hashing_progress,
                                        FileHashUtils.formatBytes(bytesRead),
                                        FileHashUtils.formatBytes(knownTotal),
                                        pct
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = stringResource(
                                        R.string.filehash_hashing_progress_unknown,
                                        FileHashUtils.formatBytes(bytesRead)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (hashCancelled) {
                            Text(
                                text = stringResource(R.string.filehash_hashing_cancelled),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (hashError != null) {
                            Text(
                                text = stringResource(R.string.filehash_hashing_error, hashError.orEmpty()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        val computedHashes = hashResult
                        if (computedHashes != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = uppercase,
                                    onClick = { uppercase = !uppercase },
                                    label = { Text(stringResource(R.string.filehash_toggle_uppercase)) }
                                )
                                Text(
                                    text = stringResource(R.string.filehash_tap_to_copy),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HashAlgorithm.entries.forEachIndexed { idx, algo ->
                                val labelRes = when (algo) {
                                    HashAlgorithm.MD5 -> R.string.filehash_hash_md5
                                    HashAlgorithm.SHA1 -> R.string.filehash_hash_sha1
                                    HashAlgorithm.SHA256 -> R.string.filehash_hash_sha256
                                    HashAlgorithm.SHA512 -> R.string.filehash_hash_sha512
                                }
                                val value = computedHashes.valueFor(algo, uppercase)
                                KeyValueInfoRow(
                                    label = stringResource(labelRes),
                                    value = value,
                                    onClick = { copyToClipboard(context, value) }
                                )
                                if (idx < HashAlgorithm.entries.lastIndex) {
                                    HorizontalDivider()
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(2.dp))

                            OutlinedTextField(
                                value = expectedHash,
                                onValueChange = { expectedHash = it.take(512) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.filehash_verify_label)) },
                                placeholder = { Text(stringResource(R.string.filehash_verify_hint)) },
                                singleLine = true,
                                textStyle = monoTextStyle(),
                                trailingIcon = if (expectedHash.isNotEmpty()) {
                                    { JokerClearButton(onClick = { expectedHash = "" }) }
                                } else {
                                    null
                                }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val verification = remember(expectedHash, computedHashes) {
                                    FileHashUtils.verifyExpectedHash(expectedHash, computedHashes)
                                }
                                when (verification) {
                                    is HashVerificationResult.Empty -> Spacer(modifier = Modifier.height(1.dp))
                                    is HashVerificationResult.Matched -> {
                                        StatusBadge(
                                            text = stringResource(
                                                R.string.filehash_verify_match,
                                                verification.algorithm.displayName
                                            ),
                                            containerColor = Color(0xFFDCFCE7),
                                            contentColor = Color(0xFF166534)
                                        )
                                    }

                                    is HashVerificationResult.Mismatched -> {
                                        StatusBadge(
                                            text = stringResource(R.string.filehash_verify_mismatch),
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        readFromClipboard(context)?.let { expectedHash = it.trim().take(512) }
                                    }
                                ) {
                                    Text(stringResource(R.string.filehash_action_paste))
                                }
                            }
                        }
                    }
                }
            }

            // 3. Uninstalled .apk Analyzer Card (auto-shown for APK files)
            if (isApkTarget) {
                item {
                    UninstalledApkCard(
                        isLoading = isInspectingApk,
                        parseFailed = apkParseFailed,
                        errorMessage = apkErrorMessage,
                        apkInfo = apkInfo,
                        permissionsExpanded = permissionsExpanded,
                        onTogglePermissions = { permissionsExpanded = !permissionsExpanded },
                        onCopy = { value -> copyToClipboard(context, value) }
                    )
                }
            }

            // 4. Content Preview Card (Text 16 KB / Hex Dump 4 KB)
            item {
                val previewMode = PreviewMode.entries[previewModeOrdinal]
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.filehash_preview_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val activeContent = when (previewMode) {
                                PreviewMode.TEXT -> preview?.textPreview.orEmpty()
                                PreviewMode.HEX -> preview?.hexDump.orEmpty()
                            }
                            TextButton(
                                enabled = activeContent.isNotEmpty(),
                                onClick = { copyToClipboard(context, activeContent) }
                            ) {
                                Text(stringResource(R.string.filehash_action_copy))
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = previewMode == PreviewMode.TEXT,
                                onClick = { previewModeOrdinal = PreviewMode.TEXT.ordinal },
                                label = { Text(stringResource(R.string.filehash_preview_tab_text)) }
                            )
                            FilterChip(
                                selected = previewMode == PreviewMode.HEX,
                                onClick = { previewModeOrdinal = PreviewMode.HEX.ordinal },
                                label = { Text(stringResource(R.string.filehash_preview_tab_hex)) }
                            )
                        }

                        HorizontalDivider()

                        when {
                            isLoadingPreview -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = stringResource(R.string.filehash_preview_loading),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            previewError != null -> {
                                Text(
                                    text = stringResource(
                                        R.string.filehash_preview_error,
                                        previewError.orEmpty()
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            preview == null -> {
                                if (hashCancelled) {
                                    Text(
                                        text = stringResource(R.string.filehash_hashing_cancelled),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            preview?.previewBytesRead == 0 -> {
                                Text(
                                    text = stringResource(R.string.filehash_preview_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            else -> {
                                val loaded = preview ?: return@Column
                                val showTruncatedNote = when (previewMode) {
                                    PreviewMode.TEXT -> loaded.truncatedForText
                                    PreviewMode.HEX -> loaded.truncatedForHex
                                }
                                if (showTruncatedNote) {
                                    Text(
                                        text = stringResource(
                                            if (previewMode == PreviewMode.TEXT) {
                                                R.string.filehash_preview_truncated_text
                                            } else {
                                                R.string.filehash_preview_truncated_hex
                                            }
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val bodyText = when (previewMode) {
                                    PreviewMode.TEXT -> loaded.textPreview
                                    PreviewMode.HEX -> loaded.hexDump
                                }
                                val baseModifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp)
                                    .verticalScroll(rememberScrollState())
                                val previewModifier = if (previewMode == PreviewMode.HEX) {
                                    baseModifier.horizontalScroll(rememberScrollState())
                                } else {
                                    baseModifier
                                }
                                Box(modifier = previewModifier) {
                                    SelectionContainer {
                                        Text(
                                            text = bodyText,
                                            style = monoTextStyle()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UninstalledApkCard(
    isLoading: Boolean,
    parseFailed: Boolean,
    errorMessage: String?,
    apkInfo: UninstalledApkInfo?,
    permissionsExpanded: Boolean,
    onTogglePermissions: () -> Unit,
    onCopy: (String) -> Unit
) {
    val unknownText = stringResource(R.string.filehash_value_unknown)

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.filehash_apk_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider()

            when {
                isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.filehash_apk_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                parseFailed || apkInfo == null -> {
                    Text(
                        text = if (errorMessage != null) {
                            stringResource(R.string.filehash_apk_io_error, errorMessage)
                        } else {
                            stringResource(R.string.filehash_apk_parse_error)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                else -> {
                    val versionDisplay = buildString {
                        append(apkInfo.versionName.ifBlank { unknownText })
                        append(" (")
                        append(apkInfo.versionCode)
                        append(')')
                    }
                    val sdkDisplay = stringResource(
                        R.string.filehash_apk_sdk_value,
                        apkInfo.minSdk?.toString() ?: unknownText,
                        apkInfo.targetSdk?.toString() ?: unknownText
                    )

                    KeyValueInfoRow(
                        label = stringResource(R.string.filehash_apk_app_label),
                        value = apkInfo.appLabel,
                        onClick = { onCopy(apkInfo.appLabel) }
                    )
                    KeyValueInfoRow(
                        label = stringResource(R.string.filehash_apk_package_name),
                        value = apkInfo.packageName,
                        onClick = { onCopy(apkInfo.packageName) }
                    )
                    KeyValueInfoRow(
                        label = stringResource(R.string.filehash_apk_version),
                        value = versionDisplay,
                        onClick = { onCopy(versionDisplay) }
                    )
                    KeyValueInfoRow(
                        label = stringResource(R.string.filehash_apk_sdk),
                        value = sdkDisplay,
                        onClick = { onCopy(sdkDisplay) }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    Text(
                        text = stringResource(
                            R.string.filehash_apk_signatures_title,
                            apkInfo.signatures.size
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (apkInfo.signatures.isEmpty()) {
                        Text(
                            text = stringResource(R.string.filehash_apk_signatures_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        apkInfo.signatures.forEach { cert ->
                            Text(
                                text = stringResource(R.string.filehash_apk_cert_title, cert.index),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            KeyValueInfoRow(
                                label = stringResource(R.string.filehash_hash_md5),
                                value = cert.md5,
                                onClick = { onCopy(cert.md5) }
                            )
                            KeyValueInfoRow(
                                label = stringResource(R.string.filehash_hash_sha1),
                                value = cert.sha1,
                                onClick = { onCopy(cert.sha1) }
                            )
                            KeyValueInfoRow(
                                label = stringResource(R.string.filehash_hash_sha256),
                                value = cert.sha256,
                                onClick = { onCopy(cert.sha256) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.filehash_apk_permissions_title,
                                apkInfo.requestedPermissions.size
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (apkInfo.requestedPermissions.size > 6) {
                            TextButton(onClick = onTogglePermissions) {
                                Text(
                                    text = if (permissionsExpanded) {
                                        stringResource(R.string.filehash_apk_permissions_collapse)
                                    } else {
                                        stringResource(
                                            R.string.filehash_apk_permissions_expand,
                                            apkInfo.requestedPermissions.size
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (apkInfo.requestedPermissions.isEmpty()) {
                        Text(
                            text = stringResource(R.string.filehash_apk_permissions_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val visiblePerms = if (permissionsExpanded) {
                            apkInfo.requestedPermissions
                        } else {
                            apkInfo.requestedPermissions.take(6)
                        }
                        visiblePerms.forEach { perm ->
                            Text(
                                text = "• $perm",
                                style = monoTextStyle(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onCopy(perm) }
                                    .padding(vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyValueInfoRow(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = monoTextStyle()
        )
    }
}

@Composable
private fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun monoTextStyle(): TextStyle {
    return TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp,
        lineHeight = 19.sp
    )
}

private fun readFromClipboard(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val pasted = runCatching {
        val clip = clipboard.primaryClip ?: return@runCatching null
        if (clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(context)?.toString()
        } else {
            null
        }
    }.getOrNull()
    if (pasted.isNullOrEmpty()) {
        Toast.makeText(
            context,
            context.getString(R.string.filehash_clipboard_empty),
            Toast.LENGTH_SHORT
        ).show()
        return null
    }
    return pasted
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    try {
        clipboard.setPrimaryClip(
            ClipData.newPlainText(context.getString(R.string.filehash_clipboard_label), text)
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(
                context,
                context.getString(R.string.filehash_toast_copied),
                Toast.LENGTH_SHORT
            ).show()
        }
    } catch (_: RuntimeException) {
        Toast.makeText(
            context,
            context.getString(R.string.filehash_toast_copy_failed),
            Toast.LENGTH_SHORT
        ).show()
    }
}
