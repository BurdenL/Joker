package com.jerryteam.testdata.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import com.jerryteam.testdata.R
import com.jerryteam.testdata.engine.CharsetKind
import com.jerryteam.testdata.engine.EdgeCaseKind
import com.jerryteam.testdata.engine.EdgeCasePayload
import com.jerryteam.testdata.engine.SnippetItem
import com.jerryteam.testdata.engine.SnippetStore
import com.jerryteam.testdata.engine.TestDataGenerator

private const val MAX_PREVIEW_CHARS = 512

private enum class TestDataTab(val titleRes: Int) {
    GENERATORS(R.string.testdata_tab_generators),
    SNIPPETS(R.string.testdata_tab_snippets)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestDataScreen(onBack: (() -> Unit)? = null) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = TestDataTab.entries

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
                        Text(stringResource(R.string.testdata_title))
                        Text(
                            text = stringResource(R.string.testdata_subtitle),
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
                TestDataTab.GENERATORS -> GeneratorsTab()
                TestDataTab.SNIPPETS -> SnippetsVaultTab()
            }
        }
    }
}

private data class BoundarySnapshot(
    val text: String = "",
    val utf8Bytes: Int = 0,
    val preview: String = "",
    val isTruncated: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneratorsTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedMsg = stringResource(R.string.testdata_copied)
    val savedMsg = stringResource(R.string.testdata_snippet_saved)

    var targetLength by rememberSaveable { mutableIntStateOf(64) }
    var customLengthText by rememberSaveable { mutableStateOf("64") }
    var charsetOrdinal by rememberSaveable { mutableIntStateOf(CharsetKind.ASCII_ALNUM.ordinal) }
    val selectedCharset = CharsetKind.entries[charsetOrdinal]
    var boundarySeed by remember { mutableIntStateOf(0) }

    var boundarySnapshot by remember { mutableStateOf(BoundarySnapshot()) }
    val boundaryOutput = boundarySnapshot.text

    LaunchedEffect(targetLength, selectedCharset, boundarySeed) {
        if (targetLength <= 0) {
            boundarySnapshot = BoundarySnapshot()
            return@LaunchedEffect
        }
        if (targetLength > 512) {
            delay(60)
        }
        boundarySnapshot = withContext(Dispatchers.Default) {
            val generated = TestDataGenerator.generateBoundaryString(targetLength, selectedCharset)
            val bytes = TestDataGenerator.utf8ByteCount(generated)
            val truncated = generated.length > MAX_PREVIEW_CHARS
            val preview = if (truncated) {
                TestDataGenerator.truncatePreviewSafely(generated, MAX_PREVIEW_CHARS) + "…"
            } else {
                generated
            }
            BoundarySnapshot(
                text = generated,
                utf8Bytes = bytes,
                preview = preview,
                isTruncated = truncated
            )
        }
    }

    var passwordLength by rememberSaveable { mutableIntStateOf(16) }
    var mockEmail by remember { mutableStateOf(TestDataGenerator.generateEmail()) }
    var mockMobile by remember { mutableStateOf(TestDataGenerator.generateTestMobile()) }
    var mockPassword by remember {
        mutableStateOf(TestDataGenerator.generateStrongPassword(passwordLength))
    }
    var mockUuid by remember { mutableStateOf(TestDataGenerator.generateUuidV4()) }
    var mockJsonUser by remember { mutableStateOf(TestDataGenerator.generateMockJsonUser()) }

    fun regenerateBoundary(newLen: Int = targetLength, newCharset: CharsetKind = selectedCharset) {
        val clamped = TestDataGenerator.clampLength(newLen)
        targetLength = clamped
        charsetOrdinal = newCharset.ordinal
        boundarySeed++
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section 1: Boundary String Generator
        item {
            SectionHeading(stringResource(R.string.testdata_section_boundary))
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.testdata_label_length_presets),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TestDataGenerator.LENGTH_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = targetLength == preset,
                                onClick = {
                                    customLengthText = preset.toString()
                                    regenerateBoundary(newLen = preset)
                                },
                                label = { Text(preset.toString()) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customLengthText,
                        onValueChange = { raw ->
                            val digitsOnly = raw.filter { it.isDigit() }.take(5)
                            customLengthText = digitsOnly
                            val parsed = digitsOnly.toIntOrNull()
                            if (parsed != null) {
                                val clamped = TestDataGenerator.clampLength(parsed)
                                if (clamped != parsed) {
                                    customLengthText = clamped.toString()
                                }
                                regenerateBoundary(newLen = clamped)
                            } else {
                                targetLength = 0
                            }
                        },
                        label = { Text(stringResource(R.string.testdata_label_custom_length)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = {
                            if (customLengthText.isNotEmpty()) {
                                JokerClearButton(onClick = {
                                    customLengthText = ""
                                    targetLength = 0
                                })
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.testdata_label_charset),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CharsetKind.entries.forEach { kind ->
                            FilterChip(
                                selected = selectedCharset == kind,
                                onClick = {
                                    charsetOrdinal = kind.ordinal
                                    regenerateBoundary(newCharset = kind)
                                },
                                label = { Text(stringResource(charsetLabelRes(kind))) }
                            )
                        }
                    }

                    val utf8Bytes = boundarySnapshot.utf8Bytes
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.testdata_stats_format,
                                boundaryOutput.length,
                                utf8Bytes
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    val previewText = boundarySnapshot.preview

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = previewText.ifEmpty { "—" },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (boundarySnapshot.isTruncated) {
                                Text(
                                    text = stringResource(
                                        R.string.testdata_truncated_preview_hint,
                                        (previewText.length - 1).coerceAtLeast(0),
                                        boundaryOutput.length
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { regenerateBoundary() }
                        ) {
                            Text(stringResource(R.string.testdata_action_regenerate))
                        }
                        FilledTonalButton(
                            onClick = {
                                val content = boundaryOutput
                                val titleLabel = "${context.getString(charsetLabelRes(selectedCharset))} ($targetLength)"
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        SnippetStore.add(context, titleLabel, content, "Boundary")
                                    }
                                    Toast.makeText(context, savedMsg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = boundaryOutput.isNotEmpty()
                        ) {
                            Text(stringResource(R.string.testdata_action_save_snippet))
                        }
                        Button(
                            onClick = {
                                copyText(context, "boundary_string", boundaryOutput, copiedMsg)
                            },
                            enabled = boundaryOutput.isNotEmpty()
                        ) {
                            Text(stringResource(R.string.testdata_action_copy))
                        }
                    }
                }
            }
        }

        // Section 2: Edge-Case Payloads
        item {
            SectionHeading(stringResource(R.string.testdata_section_edge_cases))
        }

        items(TestDataGenerator.EDGE_CASE_PAYLOADS, key = { it.kind.name }) { item ->
            EdgeCaseCard(
                item = item,
                onCopy = { copyText(context, item.kind.name, item.payload, copiedMsg) }
            )
        }

        // Section 3: Mock Identity & Secrets
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeading(stringResource(R.string.testdata_section_mock_identity))
                TextButton(
                    onClick = {
                        mockEmail = TestDataGenerator.generateEmail()
                        mockMobile = TestDataGenerator.generateTestMobile()
                        mockPassword = TestDataGenerator.generateStrongPassword(passwordLength)
                        mockUuid = TestDataGenerator.generateUuidV4()
                        mockJsonUser = TestDataGenerator.generateMockJsonUser()
                    }
                ) {
                    Text(stringResource(R.string.testdata_action_regenerate_all))
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MockValueRow(
                        label = stringResource(R.string.testdata_mock_email),
                        value = mockEmail,
                        onRegenerate = { mockEmail = TestDataGenerator.generateEmail() },
                        onCopy = { copyText(context, "mock_email", mockEmail, copiedMsg) }
                    )
                    HorizontalDivider()
                    MockValueRow(
                        label = stringResource(R.string.testdata_mock_mobile),
                        value = mockMobile,
                        onRegenerate = { mockMobile = TestDataGenerator.generateTestMobile() },
                        onCopy = { copyText(context, "mock_mobile", mockMobile, copiedMsg) }
                    )
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.testdata_mock_password),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TestDataGenerator.PASSWORD_LENGTHS.forEach { len ->
                                    FilterChip(
                                        selected = passwordLength == len,
                                        onClick = {
                                            passwordLength = len
                                            mockPassword =
                                                TestDataGenerator.generateStrongPassword(len)
                                        },
                                        label = { Text(len.toString()) }
                                    )
                                }
                            }
                        }
                        MockValueContent(
                            value = mockPassword,
                            onRegenerate = {
                                mockPassword =
                                    TestDataGenerator.generateStrongPassword(passwordLength)
                            },
                            onCopy = { copyText(context, "mock_password", mockPassword, copiedMsg) }
                        )
                    }
                    HorizontalDivider()
                    MockValueRow(
                        label = stringResource(R.string.testdata_mock_uuid),
                        value = mockUuid,
                        onRegenerate = { mockUuid = TestDataGenerator.generateUuidV4() },
                        onCopy = { copyText(context, "mock_uuid", mockUuid, copiedMsg) }
                    )
                    HorizontalDivider()
                    MockValueRow(
                        label = stringResource(R.string.testdata_mock_json_user),
                        value = mockJsonUser,
                        maxLines = 10,
                        onRegenerate = { mockJsonUser = TestDataGenerator.generateMockJsonUser() },
                        onCopy = { copyText(context, "mock_json_user", mockJsonUser, copiedMsg) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EdgeCaseCard(
    item: EdgeCasePayload,
    onCopy: () -> Unit
) {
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(edgeCaseTitleRes(item.kind)),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (item.isQaProbe) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.testdata_edge_sqli_xss_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(edgeCaseDescRes(item.kind)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.testdata_action_copy))
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        text = item.payload,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MockValueRow(
    label: String,
    value: String,
    maxLines: Int = 2,
    onRegenerate: () -> Unit,
    onCopy: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        MockValueContent(
            value = value,
            maxLines = maxLines,
            onRegenerate = onRegenerate,
            onCopy = onCopy
        )
    }
}

@Composable
private fun MockValueContent(
    value: String,
    maxLines: Int = 2,
    onRegenerate: () -> Unit,
    onCopy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(onClick = onRegenerate) {
            Text(stringResource(R.string.testdata_action_regenerate))
        }
        FilledTonalButton(onClick = onCopy) {
            Text(stringResource(R.string.testdata_action_copy))
        }
    }
}

@Composable
private fun SnippetsVaultTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedMsg = stringResource(R.string.testdata_copied)
    val savedMsg = stringResource(R.string.testdata_snippet_saved)
    val deletedMsg = stringResource(R.string.testdata_snippet_deleted)

    var snippets by remember { mutableStateOf<List<SnippetItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        snippets = withContext(Dispatchers.IO) { SnippetStore.load(context) }
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingSnippet by remember { mutableStateOf<SnippetItem?>(null) }
    var pendingDeleteSnippet by remember { mutableStateOf<SnippetItem?>(null) }

    val filtered = remember(snippets, searchQuery) {
        SnippetStore.filterSnippets(snippets, searchQuery)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.testdata_snippets_search_hint)) },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        JokerClearButton(onClick = { searchQuery = "" })
                    }
                },
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { showAddDialog = true }) {
                Text(stringResource(R.string.testdata_snippets_add))
            }
        }

        if (snippets.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.testdata_snippets_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.testdata_snippets_empty_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { showAddDialog = true }) {
                    Text(stringResource(R.string.testdata_snippets_add_first))
                }
            }
        } else if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.testdata_snippets_no_match),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    SnippetCard(
                        item = item,
                        onCopy = { copyText(context, item.title, item.value, copiedMsg) },
                        onTogglePin = {
                            scope.launch {
                                snippets = withContext(Dispatchers.IO) {
                                    SnippetStore.togglePin(context, item.id)
                                }
                            }
                        },
                        onEdit = { editingSnippet = item },
                        onDelete = { pendingDeleteSnippet = item }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        SnippetEditorDialog(
            initialItem = null,
            onDismiss = { showAddDialog = false },
            onSave = { title, value, category ->
                scope.launch {
                    snippets = withContext(Dispatchers.IO) {
                        SnippetStore.add(context, title, value, category)
                    }
                    showAddDialog = false
                    Toast.makeText(context, savedMsg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    editingSnippet?.let { target ->
        SnippetEditorDialog(
            initialItem = target,
            onDismiss = { editingSnippet = null },
            onSave = { title, value, category ->
                scope.launch {
                    snippets = withContext(Dispatchers.IO) {
                        SnippetStore.update(context, target.id, title, value, category)
                    }
                    editingSnippet = null
                    Toast.makeText(context, savedMsg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    pendingDeleteSnippet?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSnippet = null },
            title = { Text(stringResource(R.string.testdata_delete_confirm_title)) },
            text = {
                Text(stringResource(R.string.testdata_delete_confirm_message, target.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            snippets = withContext(Dispatchers.IO) {
                                SnippetStore.delete(context, target.id)
                            }
                            pendingDeleteSnippet = null
                            Toast.makeText(context, deletedMsg, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.testdata_snippets_action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSnippet = null }) {
                    Text(stringResource(R.string.testdata_dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun SnippetCard(
    item: SnippetItem,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.pinned) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.testdata_snippets_pinned),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (item.category.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                FilledTonalButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.testdata_action_copy))
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        text = item.value,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onTogglePin) {
                    Text(
                        stringResource(
                            if (item.pinned) {
                                R.string.testdata_snippets_action_unpin
                            } else {
                                R.string.testdata_snippets_action_pin
                            }
                        )
                    )
                }
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.testdata_snippets_action_edit))
                }
                TextButton(onClick = onDelete) {
                    Text(
                        text = stringResource(R.string.testdata_snippets_action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun SnippetEditorDialog(
    initialItem: SnippetItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, value: String, category: String) -> Unit
) {
    var title by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.title.orEmpty()) }
    var value by remember(initialItem?.id) { mutableStateOf(initialItem?.value.orEmpty()) }
    var category by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.category.orEmpty()) }
    var showError by rememberSaveable(initialItem?.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initialItem == null) R.string.testdata_dialog_add_title
                    else R.string.testdata_dialog_edit_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(200)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.testdata_dialog_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        value = it.take(16_384)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.testdata_dialog_field_value)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it.take(64) },
                    label = { Text(stringResource(R.string.testdata_dialog_field_category)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showError) {
                    Text(
                        text = stringResource(R.string.testdata_dialog_error_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank() || value.isEmpty()) {
                        showError = true
                    } else {
                        onSave(title, value, category)
                    }
                }
            ) {
                Text(stringResource(R.string.testdata_dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.testdata_dialog_cancel))
            }
        }
    )
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
}

private fun charsetLabelRes(kind: CharsetKind): Int = when (kind) {
    CharsetKind.ASCII_ALNUM -> R.string.testdata_charset_ascii_alnum
    CharsetKind.CJK -> R.string.testdata_charset_cjk
    CharsetKind.DIGITS -> R.string.testdata_charset_digits
    CharsetKind.EMOJI_ZWJ -> R.string.testdata_charset_emoji_zwj
    CharsetKind.SPECIAL_SYMBOLS -> R.string.testdata_charset_special
}

private fun edgeCaseTitleRes(kind: EdgeCaseKind): Int = when (kind) {
    EdgeCaseKind.MULTI_SCRIPT_RTL -> R.string.testdata_edge_multiscript_title
    EdgeCaseKind.EMOJI_ZWJ -> R.string.testdata_edge_emoji_title
    EdgeCaseKind.WHITESPACE_ZERO_WIDTH -> R.string.testdata_edge_whitespace_title
    EdgeCaseKind.ESCAPING_QUOTES -> R.string.testdata_edge_escaping_title
    EdgeCaseKind.SQL_XSS_PROBES -> R.string.testdata_edge_sqli_xss_title
    EdgeCaseKind.NUMERIC_EXTREMES -> R.string.testdata_edge_numeric_title
}

private fun edgeCaseDescRes(kind: EdgeCaseKind): Int = when (kind) {
    EdgeCaseKind.MULTI_SCRIPT_RTL -> R.string.testdata_edge_multiscript_desc
    EdgeCaseKind.EMOJI_ZWJ -> R.string.testdata_edge_emoji_desc
    EdgeCaseKind.WHITESPACE_ZERO_WIDTH -> R.string.testdata_edge_whitespace_desc
    EdgeCaseKind.ESCAPING_QUOTES -> R.string.testdata_edge_escaping_desc
    EdgeCaseKind.SQL_XSS_PROBES -> R.string.testdata_edge_sqli_xss_desc
    EdgeCaseKind.NUMERIC_EXTREMES -> R.string.testdata_edge_numeric_desc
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
        Toast.makeText(context, context.getString(R.string.testdata_copy_failed), Toast.LENGTH_SHORT).show()
    }
}
