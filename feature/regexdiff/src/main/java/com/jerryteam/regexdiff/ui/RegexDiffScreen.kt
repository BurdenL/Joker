package com.jerryteam.regexdiff.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import com.jerryteam.regexdiff.R
import com.jerryteam.regexdiff.engine.DiffLine
import com.jerryteam.regexdiff.engine.DiffLineType
import com.jerryteam.regexdiff.engine.RegexEngine
import com.jerryteam.regexdiff.engine.RegexExecutionResult
import com.jerryteam.regexdiff.engine.RegexFlags
import com.jerryteam.regexdiff.engine.RegexMatchItem
import com.jerryteam.regexdiff.engine.RegexPresetKey
import com.jerryteam.regexdiff.engine.TextDiffEngine

private enum class RegexDiffTab(val titleRes: Int) {
    REGEX(R.string.regexdiff_tab_regex),
    TEXT_DIFF(R.string.regexdiff_tab_diff)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegexDiffScreen(onBack: (() -> Unit)? = null) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = RegexDiffTab.entries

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
                        Text(stringResource(R.string.regexdiff_title))
                        Text(
                            text = stringResource(R.string.regexdiff_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                RegexDiffTab.REGEX -> RegexTesterTab()
                RegexDiffTab.TEXT_DIFF -> TextDiffTab()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegexTesterTab() {
    val context = LocalContext.current
    var pattern by rememberSaveable { mutableStateOf("") }
    var testText by rememberSaveable { mutableStateOf("") }
    var replacement by rememberSaveable { mutableStateOf("") }
    var ignoreCase by rememberSaveable { mutableStateOf(false) }
    var multiline by rememberSaveable { mutableStateOf(false) }
    var dotMatchesAll by rememberSaveable { mutableStateOf(false) }
    var previewRemoval by rememberSaveable { mutableStateOf(false) }

    val shouldComputeReplacement = replacement.isNotEmpty() || previewRemoval
    var resultState by remember { mutableStateOf<RegexExecutionResult>(RegexExecutionResult.EmptyPattern) }

    LaunchedEffect(
        pattern,
        testText,
        replacement,
        ignoreCase,
        multiline,
        dotMatchesAll,
        shouldComputeReplacement
    ) {
        if (pattern.isEmpty()) {
            resultState = RegexExecutionResult.EmptyPattern
            return@LaunchedEffect
        }
        delay(100L)
        resultState = withContext(Dispatchers.Default) {
            RegexEngine.evaluate(
                patternText = pattern,
                inputText = testText,
                flags = RegexFlags(
                    ignoreCase = ignoreCase,
                    multiline = multiline,
                    dotMatchesAll = dotMatchesAll
                ),
                replacementText = if (shouldComputeReplacement) replacement else null
            )
        }
    }
    val result = resultState

    val highlightPrimaryBg = MaterialTheme.colorScheme.primaryContainer
    val highlightPrimaryFg = MaterialTheme.colorScheme.onPrimaryContainer
    val highlightAltBg = MaterialTheme.colorScheme.tertiaryContainer
    val highlightAltFg = MaterialTheme.colorScheme.onTertiaryContainer

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = pattern,
                onValueChange = { pattern = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.regexdiff_pattern_label)) },
                placeholder = { Text(stringResource(R.string.regexdiff_pattern_hint)) },
                singleLine = true,
                textStyle = monoTextStyle(),
                trailingIcon = if (pattern.isNotEmpty()) {
                    { JokerClearButton(onClick = { pattern = "" }) }
                } else {
                    null
                }
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = ignoreCase,
                    onClick = { ignoreCase = !ignoreCase },
                    label = { Text(stringResource(R.string.regexdiff_flag_ignore_case)) }
                )
                FilterChip(
                    selected = multiline,
                    onClick = { multiline = !multiline },
                    label = { Text(stringResource(R.string.regexdiff_flag_multiline)) }
                )
                FilterChip(
                    selected = dotMatchesAll,
                    onClick = { dotMatchesAll = !dotMatchesAll },
                    label = { Text(stringResource(R.string.regexdiff_flag_dot_all)) }
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.regexdiff_presets_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(RegexPresetKey.entries) { preset ->
                        SuggestionChip(
                            onClick = {
                                val isSampleTestText = testText.isBlank() ||
                                    RegexPresetKey.entries.any { it.sampleText == testText }
                                val isSampleReplacement = replacement.isBlank() ||
                                    RegexPresetKey.entries.any { it.sampleReplacement == replacement }
                                pattern = preset.pattern
                                if (isSampleTestText) {
                                    testText = preset.sampleText
                                }
                                if (isSampleReplacement) {
                                    replacement = preset.sampleReplacement
                                }
                            },
                            label = { Text(stringResource(presetLabelRes(preset))) }
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.regexdiff_test_text_label)) },
                placeholder = { Text(stringResource(R.string.regexdiff_test_text_hint)) },
                minLines = 4,
                maxLines = 8,
                textStyle = monoTextStyle()
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = {
                        readFromClipboard(context)?.let { testText = it }
                    }
                ) {
                    Text(stringResource(R.string.regexdiff_action_paste))
                }
                TextButton(
                    enabled = testText.isNotEmpty(),
                    onClick = { testText = "" }
                ) {
                    Text(stringResource(R.string.regexdiff_action_clear))
                }
                TextButton(
                    onClick = {
                        val samplePreset = RegexPresetKey.EMAIL
                        pattern = samplePreset.pattern
                        testText = samplePreset.sampleText
                        replacement = samplePreset.sampleReplacement
                    }
                ) {
                    Text(stringResource(R.string.regexdiff_action_sample))
                }
                TextButton(
                    enabled = pattern.isNotEmpty() || testText.isNotEmpty() || replacement.isNotEmpty(),
                    onClick = {
                        pattern = ""
                        testText = ""
                        replacement = ""
                        previewRemoval = false
                    }
                ) {
                    Text(stringResource(R.string.regexdiff_action_clear))
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = replacement,
                    onValueChange = { replacement = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.regexdiff_replacement_label)) },
                    placeholder = { Text(stringResource(R.string.regexdiff_replacement_hint)) },
                    singleLine = true,
                    textStyle = monoTextStyle(),
                    trailingIcon = if (replacement.isNotEmpty()) {
                        { JokerClearButton(onClick = { replacement = "" }) }
                    } else {
                        null
                    }
                )
                if (replacement.isEmpty() && pattern.isNotEmpty() && testText.isNotEmpty()) {
                    FilterChip(
                        selected = previewRemoval,
                        onClick = { previewRemoval = !previewRemoval },
                        label = { Text(stringResource(R.string.regexdiff_preview_remove_matches)) }
                    )
                }
            }
        }

        when (result) {
            is RegexExecutionResult.EmptyPattern -> Unit

            is RegexExecutionResult.SyntaxError -> {
                item {
                    val detail = if (result.errorIndex >= 0) {
                        stringResource(
                            R.string.regexdiff_error_syntax_with_index,
                            result.errorIndex,
                            result.description
                        )
                    } else {
                        result.description
                    }
                    ErrorBannerCard(
                        title = stringResource(R.string.regexdiff_error_syntax_title),
                        message = detail
                    )
                }
            }

            is RegexExecutionResult.Success -> {
                // Highlighted Preview
                if (testText.isNotEmpty()) {
                    item {
                        val badgeText = when {
                            result.matches.isEmpty() -> stringResource(R.string.regexdiff_no_matches)
                            result.truncated -> stringResource(
                                R.string.regexdiff_match_count_capped,
                                result.matches.size,
                                result.maxMatchesCap
                            )

                            else -> stringResource(
                                R.string.regexdiff_match_count,
                                result.matches.size
                            )
                        }
                        val highlighted = remember(
                            testText,
                            result.matches,
                            highlightPrimaryBg,
                            highlightPrimaryFg,
                            highlightAltBg,
                            highlightAltFg
                        ) {
                            buildHighlightedText(
                                source = testText,
                                matches = result.matches,
                                primaryBg = highlightPrimaryBg,
                                primaryFg = highlightPrimaryFg,
                                altBg = highlightAltBg,
                                altFg = highlightAltFg
                            )
                        }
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
                                        text = stringResource(R.string.regexdiff_highlighted_preview_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    BadgePill(
                                        text = badgeText,
                                        containerColor = if (result.matches.isNotEmpty()) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (result.matches.isNotEmpty()) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                HorizontalDivider()
                                SelectionContainer {
                                    Text(
                                        text = highlighted,
                                        style = monoTextStyle()
                                    )
                                }
                            }
                        }
                    }
                }

                // Replacement Preview
                if (shouldComputeReplacement && testText.isNotEmpty()) {
                    if (result.replacementError != null) {
                        item {
                            ErrorBannerCard(
                                title = stringResource(R.string.regexdiff_replacement_preview_title),
                                message = stringResource(
                                    R.string.regexdiff_error_replacement,
                                    result.replacementError
                                )
                            )
                        }
                    } else if (result.replacedText != null) {
                        item {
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
                                            text = stringResource(R.string.regexdiff_replacement_preview_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        TextButton(
                                            onClick = { copyToClipboard(context, result.replacedText) }
                                        ) {
                                            Text(stringResource(R.string.regexdiff_action_copy_replacement))
                                        }
                                    }
                                    HorizontalDivider()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                    ) {
                                        SelectionContainer {
                                            Text(
                                                text = result.replacedText,
                                                style = monoTextStyle()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Matches & Capture Groups (virtualized via LazyColumn itemsIndexed)
                if (result.matches.isNotEmpty()) {
                    item(key = "matches_header") {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.regexdiff_matches_list_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.regexdiff_tap_to_copy),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    itemsIndexed(
                        items = result.matches,
                        key = { idx, m -> "match_${idx}_${m.start}_${m.end}" }
                    ) { _, match ->
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                MatchDetailRow(
                                    match = match,
                                    onCopy = { value -> copyToClipboard(context, value) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchDetailRow(
    match: RegexMatchItem,
    onCopy: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCopy(match.fullMatch) }
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(
                R.string.regexdiff_match_header,
                match.index,
                match.start,
                match.end
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = match.fullMatch.ifEmpty {
                stringResource(R.string.regexdiff_match_empty_string)
            },
            style = monoTextStyle(),
            fontWeight = FontWeight.Medium
        )
        if (match.groups.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(start = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                match.groups.forEach { group ->
                    val displayValue = group.value
                        ?: stringResource(R.string.regexdiff_group_unmatched)
                    Text(
                        text = stringResource(
                            R.string.regexdiff_group_item,
                            group.index,
                            displayValue
                        ),
                        style = monoTextStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = group.value != null) {
                                group.value?.let(onCopy)
                            }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextDiffTab() {
    val context = LocalContext.current
    var originalText by rememberSaveable { mutableStateOf("") }
    var modifiedText by rememberSaveable { mutableStateOf("") }
    var ignoreWhitespace by rememberSaveable { mutableStateOf(false) }
    var jsonErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    var diffResultState by remember { mutableStateOf(TextDiffEngine.diff("", "", false)) }
    LaunchedEffect(originalText, modifiedText, ignoreWhitespace) {
        if (originalText.isEmpty() && modifiedText.isEmpty()) {
            diffResultState = TextDiffEngine.diff("", "", false)
            return@LaunchedEffect
        }
        delay(120L)
        diffResultState = withContext(Dispatchers.Default) {
            TextDiffEngine.diff(
                original = originalText,
                modified = modifiedText,
                ignoreWhitespace = ignoreWhitespace
            )
        }
    }
    val diffResult = diffResultState
    var changesOnly by rememberSaveable { mutableStateOf(false) }
    var inputsCollapsed by rememberSaveable { mutableStateOf(false) }
    val visibleDiffLines = remember(diffResult.lines, changesOnly) {
        if (changesOnly) diffResult.lines.filter { it.type != DiffLineType.UNCHANGED } else diffResult.lines
    }
    val lineNumWidth = remember(diffResult.lines.size) {
        val maxLine = diffResult.lines.maxOfOrNull {
            maxOf(it.oldLine ?: 0, it.newLine ?: 0)
        } ?: 1
        maxOf(2, maxLine.toString().length)
    }
    val sharedDiffHScroll = rememberScrollState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!inputsCollapsed) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.regexdiff_diff_original_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            TextButton(
                                onClick = {
                                    readFromClipboard(context)?.let {
                                        originalText = it
                                        jsonErrorMessage = null
                                    }
                                }
                            ) {
                                Text(stringResource(R.string.regexdiff_action_paste))
                            }
                            TextButton(
                                enabled = originalText.isNotEmpty(),
                                onClick = {
                                    originalText = ""
                                    jsonErrorMessage = null
                                }
                            ) {
                                Text(stringResource(R.string.regexdiff_action_clear))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = originalText,
                        onValueChange = {
                            originalText = it
                            jsonErrorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.regexdiff_diff_original_hint)) },
                        minLines = 4,
                        maxLines = 8,
                        textStyle = monoTextStyle()
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.regexdiff_diff_modified_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            TextButton(
                                onClick = {
                                    readFromClipboard(context)?.let {
                                        modifiedText = it
                                        jsonErrorMessage = null
                                    }
                                }
                            ) {
                                Text(stringResource(R.string.regexdiff_action_paste))
                            }
                            TextButton(
                                enabled = modifiedText.isNotEmpty(),
                                onClick = {
                                    modifiedText = ""
                                    jsonErrorMessage = null
                                }
                            ) {
                                Text(stringResource(R.string.regexdiff_action_clear))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = modifiedText,
                        onValueChange = {
                            modifiedText = it
                            jsonErrorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.regexdiff_diff_modified_hint)) },
                        minLines = 4,
                        maxLines = 8,
                        textStyle = monoTextStyle()
                    )
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = ignoreWhitespace,
                    onClick = { ignoreWhitespace = !ignoreWhitespace },
                    label = { Text(stringResource(R.string.regexdiff_diff_ignore_whitespace)) }
                )
                FilterChip(
                    selected = changesOnly,
                    onClick = { changesOnly = !changesOnly },
                    label = { Text(stringResource(R.string.regexdiff_diff_changes_only)) }
                )
                FilterChip(
                    selected = inputsCollapsed,
                    onClick = { inputsCollapsed = !inputsCollapsed },
                    label = {
                        Text(
                            stringResource(
                                if (inputsCollapsed) R.string.regexdiff_diff_show_inputs
                                else R.string.regexdiff_diff_hide_inputs
                            )
                        )
                    }
                )

                Button(
                    onClick = {
                        jsonErrorMessage = null
                        if (originalText.isBlank() && modifiedText.isBlank()) {
                            jsonErrorMessage = context.getString(R.string.regexdiff_diff_json_empty)
                            return@Button
                        }
                        var formattedOrig = originalText
                        var formattedMod = modifiedText
                        if (originalText.isNotBlank()) {
                            val r = TextDiffEngine.formatJson(originalText)
                            if (r.isFailure) {
                                jsonErrorMessage = context.getString(
                                    R.string.regexdiff_diff_json_error_original,
                                    r.exceptionOrNull()?.message.orEmpty()
                                )
                                return@Button
                            }
                            formattedOrig = r.getOrThrow()
                        }
                        if (modifiedText.isNotBlank()) {
                            val r = TextDiffEngine.formatJson(modifiedText)
                            if (r.isFailure) {
                                jsonErrorMessage = context.getString(
                                    R.string.regexdiff_diff_json_error_modified,
                                    r.exceptionOrNull()?.message.orEmpty()
                                )
                                return@Button
                            }
                            formattedMod = r.getOrThrow()
                        }
                        originalText = formattedOrig
                        modifiedText = formattedMod
                        Toast.makeText(
                            context,
                            context.getString(R.string.regexdiff_diff_json_formatted),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text(stringResource(R.string.regexdiff_diff_format_json))
                }

                OutlinedButton(
                    enabled = originalText.isNotEmpty() || modifiedText.isNotEmpty(),
                    onClick = {
                        val tmp = originalText
                        originalText = modifiedText
                        modifiedText = tmp
                        jsonErrorMessage = null
                    }
                ) {
                    Text(stringResource(R.string.regexdiff_action_swap))
                }

                OutlinedButton(
                    onClick = {
                        originalText = """{"name":"JokerBox","version":"1.0.0","features":["regex","hash"]}"""
                        modifiedText = """{"name":"JokerBox","version":"1.1.0","features":["regex","diff","hash"]}"""
                        jsonErrorMessage = null
                    }
                ) {
                    Text(stringResource(R.string.regexdiff_action_sample))
                }

                TextButton(
                    enabled = originalText.isNotEmpty() || modifiedText.isNotEmpty(),
                    onClick = {
                        originalText = ""
                        modifiedText = ""
                        jsonErrorMessage = null
                    }
                ) {
                    Text(stringResource(R.string.regexdiff_action_clear))
                }
            }
        }

        jsonErrorMessage?.let { msg ->
            item {
                ErrorBannerCard(
                    title = stringResource(R.string.regexdiff_diff_format_json),
                    message = msg
                )
            }
        }

        if (originalText.isEmpty() && modifiedText.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.regexdiff_diff_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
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
                                text = stringResource(R.string.regexdiff_diff_output_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = {
                                    val unified = TextDiffEngine.toUnifiedDiff(diffResult)
                                    copyToClipboard(context, unified)
                                }
                            ) {
                                Text(stringResource(R.string.regexdiff_diff_copy_unified))
                            }
                        }

                        if (!diffResult.hasChanges) {
                            BadgePill(
                                text = stringResource(R.string.regexdiff_diff_no_changes),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        } else {
                            BadgePill(
                                text = stringResource(
                                    R.string.regexdiff_diff_stats,
                                    diffResult.addedCount,
                                    diffResult.removedCount,
                                    diffResult.unchangedCount
                                ),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }

                        HorizontalDivider()
                    }
                }
            }

            itemsIndexed(
                items = visibleDiffLines,
                key = { idx, _ -> "diff_row_$idx" }
            ) { _, diffLine ->
                val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val rowBg = when (diffLine.type) {
                    DiffLineType.ADDED -> if (isDark) Color(0x3322C55E) else Color(0x2622C55E)
                    DiffLineType.REMOVED -> if (isDark) Color(0x33EF4444) else Color(0x26EF4444)
                    DiffLineType.UNCHANGED -> Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .horizontalScroll(sharedDiffHScroll)
                ) {
                    SelectionContainer {
                        DiffOutputRow(
                            diffLine = diffLine,
                            lineNumWidth = lineNumWidth,
                            isDark = isDark
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiffOutputRow(
    diffLine: DiffLine,
    lineNumWidth: Int,
    isDark: Boolean
) {
    val markerColor = when (diffLine.type) {
        DiffLineType.ADDED -> if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
        DiffLineType.REMOVED -> if (isDark) Color(0xFFF87171) else Color(0xFFB91C1C)
        DiffLineType.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val prefix = when (diffLine.type) {
        DiffLineType.ADDED -> "+"
        DiffLineType.REMOVED -> "-"
        DiffLineType.UNCHANGED -> " "
    }
    val oldNum = diffLine.oldLine?.toString()?.padStart(lineNumWidth, ' ')
        ?: " ".repeat(lineNumWidth)
    val newNum = diffLine.newLine?.toString()?.padStart(lineNumWidth, ' ')
        ?: " ".repeat(lineNumWidth)

    Row(
        modifier = Modifier
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$oldNum $newNum",
            style = monoTextStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = prefix,
            style = monoTextStyle(),
            fontWeight = FontWeight.Bold,
            color = markerColor
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = diffLine.text,
            style = monoTextStyle()
        )
    }
}

@Composable
private fun BadgePill(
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
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ErrorBannerCard(
    title: String,
    message: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message,
                style = monoTextStyle()
            )
        }
    }
}

private fun buildHighlightedText(
    source: String,
    matches: List<RegexMatchItem>,
    primaryBg: Color,
    primaryFg: Color,
    altBg: Color,
    altFg: Color
): AnnotatedString {
    return buildAnnotatedString {
        append(source)
        matches.forEachIndexed { index, match ->
            if (match.start in 0..source.length &&
                match.end in match.start..source.length &&
                match.end > match.start
            ) {
                val isEven = index % 2 == 0
                addStyle(
                    style = SpanStyle(
                        background = if (isEven) primaryBg else altBg,
                        color = if (isEven) primaryFg else altFg,
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = match.start,
                    end = match.end
                )
            }
        }
    }
}

private fun presetLabelRes(preset: RegexPresetKey): Int {
    return when (preset) {
        RegexPresetKey.EMAIL -> R.string.regexdiff_preset_email
        RegexPresetKey.URL -> R.string.regexdiff_preset_url
        RegexPresetKey.IPV4 -> R.string.regexdiff_preset_ipv4
        RegexPresetKey.UUID -> R.string.regexdiff_preset_uuid
        RegexPresetKey.SEMVER -> R.string.regexdiff_preset_semver
        RegexPresetKey.CN_PHONE -> R.string.regexdiff_preset_cn_phone
        RegexPresetKey.DATE_YMD -> R.string.regexdiff_preset_date_ymd
        RegexPresetKey.HEX_COLOR -> R.string.regexdiff_preset_hex_color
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
        if (clip.itemCount > 0) clip.getItemAt(0).coerceToText(context)?.toString() else null
    }.getOrNull()
    if (pasted.isNullOrEmpty()) {
        Toast.makeText(
            context,
            context.getString(R.string.regexdiff_clipboard_empty),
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
            ClipData.newPlainText(context.getString(R.string.regexdiff_clipboard_label), text)
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(
                context,
                context.getString(R.string.regexdiff_toast_copied),
                Toast.LENGTH_SHORT
            ).show()
        }
    } catch (_: RuntimeException) {
        Toast.makeText(
            context,
            context.getString(R.string.regexdiff_toast_copy_failed),
            Toast.LENGTH_SHORT
        ).show()
    }
}
