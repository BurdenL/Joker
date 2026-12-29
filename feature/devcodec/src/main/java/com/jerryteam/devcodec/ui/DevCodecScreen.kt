package com.jerryteam.devcodec.ui

import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.PrimaryScrollableTabRow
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jerryteam.devcodec.R
import com.jerryteam.devcodec.engine.CodecEngine
import com.jerryteam.devcodec.engine.HashAlgorithm
import com.jerryteam.devcodec.engine.JsonCodec
import com.jerryteam.devcodec.engine.JsonParseException
import com.jerryteam.devcodec.engine.JsonValidationResult
import com.jerryteam.devcodec.engine.JwtClaimTime
import com.jerryteam.devcodec.engine.JwtDecodeOutcome
import com.jerryteam.devcodec.engine.JwtErrorReason
import com.jerryteam.devcodec.engine.TimestampConversion
import com.jerryteam.devcodec.engine.TimestampUnit
import kotlinx.coroutines.delay

private enum class DevCodecTab(val titleRes: Int) {
    BASE64_URL(R.string.tab_base64_url),
    HASH(R.string.tab_hash),
    JWT(R.string.tab_jwt),
    TIME_UUID(R.string.tab_time_uuid),
    JSON(R.string.tab_json)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevCodecScreen(onBack: (() -> Unit)? = null) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = DevCodecTab.entries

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
                        Text(stringResource(R.string.title_dev_codec))
                        Text(
                            text = stringResource(R.string.subtitle_offline),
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
        ) {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = { Text(stringResource(tab.titleRes)) }
                    )
                }
            }

            when (tabs[selectedTabIndex]) {
                DevCodecTab.BASE64_URL -> Base64UrlTab()
                DevCodecTab.HASH -> HashTab()
                DevCodecTab.JWT -> JwtTab()
                DevCodecTab.TIME_UUID -> TimeUuidTab()
                DevCodecTab.JSON -> JsonTab()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Base64UrlTab() {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var urlSafe by rememberSaveable { mutableStateOf(false) }
    var errorRes by rememberSaveable { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    errorRes = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.label_input)) },
                placeholder = { Text(stringResource(R.string.base64_input_hint)) },
                minLines = 3,
                maxLines = 6,
                textStyle = monoTextStyle()
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = urlSafe,
                    onClick = { urlSafe = !urlSafe },
                    label = { Text(stringResource(R.string.toggle_url_safe)) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            val pasted = readFromClipboard(context)
                            if (pasted != null) {
                                input = pasted
                                errorRes = null
                            }
                        }
                    ) {
                        Text(stringResource(R.string.devcodec_action_paste))
                    }
                    TextButton(
                        enabled = input.isNotEmpty() || output.isNotEmpty(),
                        onClick = {
                            input = ""
                            output = ""
                            errorRes = null
                        }
                    ) {
                        Text(stringResource(R.string.devcodec_action_clear))
                    }
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        errorRes = null
                        output = CodecEngine.encodeBase64String(input, urlSafe = urlSafe, pad = !urlSafe)
                    }
                ) {
                    Text(stringResource(R.string.action_base64_encode))
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            CodecEngine.decodeBase64String(input, urlSafe = urlSafe)
                        }.onSuccess {
                            output = it
                            errorRes = null
                        }.onFailure {
                            output = ""
                            errorRes = R.string.error_invalid_base64
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_base64_decode))
                }

                Button(
                    onClick = {
                        errorRes = null
                        output = CodecEngine.urlEncode(input)
                    }
                ) {
                    Text(stringResource(R.string.action_url_encode))
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            CodecEngine.urlDecode(input)
                        }.onSuccess {
                            output = it
                            errorRes = null
                        }.onFailure {
                            output = ""
                            errorRes = R.string.error_invalid_url_encoding
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_url_decode))
                }

                OutlinedButton(
                    enabled = output.isNotEmpty(),
                    onClick = {
                        val prevInput = input
                        input = output
                        output = prevInput
                        errorRes = null
                    }
                ) {
                    Text(stringResource(R.string.action_swap))
                }
            }
        }

        errorRes?.let { resId ->
            item {
                ErrorCard(message = stringResource(resId))
            }
        }

        if (output.isNotEmpty()) {
            item {
                CodeOutputCard(
                    title = stringResource(R.string.label_output),
                    content = output,
                    copyButtonText = stringResource(R.string.action_copy_output),
                    onCopy = { copyToClipboard(context, output) }
                )
            }
        }
    }
}

@Composable
private fun HashTab() {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var uppercase by rememberSaveable { mutableStateOf(false) }

    val hashes = remember(input, uppercase) {
        if (input.isEmpty()) {
            emptyMap()
        } else {
            CodecEngine.computeAllHashes(input, uppercase = uppercase)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.label_input)) },
                placeholder = { Text(stringResource(R.string.hash_input_hint)) },
                minLines = 3,
                maxLines = 6,
                textStyle = monoTextStyle()
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = uppercase,
                    onClick = { uppercase = !uppercase },
                    label = { Text(stringResource(R.string.toggle_uppercase)) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            readFromClipboard(context)?.let { input = it }
                        }
                    ) {
                        Text(stringResource(R.string.devcodec_action_paste))
                    }
                    TextButton(
                        enabled = hashes.isNotEmpty(),
                        onClick = {
                            val summary = HashAlgorithm.entries.joinToString("\n") { algo ->
                                "${algo.jcaName}: ${hashes[algo].orEmpty()}"
                            }
                            copyToClipboard(context, summary)
                        }
                    ) {
                        Text(stringResource(R.string.devcodec_action_copy_all))
                    }
                    TextButton(
                        enabled = input.isNotEmpty(),
                        onClick = { input = "" }
                    ) {
                        Text(stringResource(R.string.devcodec_action_clear))
                    }
                }
            }
        }

        if (hashes.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.hint_tap_to_copy),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        HashAlgorithm.entries.forEachIndexed { idx, algo ->
                            val labelRes = when (algo) {
                                HashAlgorithm.MD5 -> R.string.hash_md5
                                HashAlgorithm.SHA1 -> R.string.hash_sha1
                                HashAlgorithm.SHA256 -> R.string.hash_sha256
                                HashAlgorithm.SHA512 -> R.string.hash_sha512
                            }
                            val value = hashes[algo].orEmpty()
                            CopyableKeyValueRow(
                                label = stringResource(labelRes),
                                value = value,
                                onClick = { copyToClipboard(context, value) }
                            )
                            if (idx < HashAlgorithm.entries.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JwtTab() {
    val context = LocalContext.current
    var tokenInput by remember { mutableStateOf("") }
    var nowEpochSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    val outcome = remember(tokenInput, nowEpochSeconds) {
        if (tokenInput.isBlank()) {
            null
        } else {
            CodecEngine.decodeJwt(tokenInput, nowEpochSeconds = nowEpochSeconds)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = tokenInput,
                onValueChange = {
                    tokenInput = it
                    nowEpochSeconds = System.currentTimeMillis() / 1000L
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.tab_jwt)) },
                placeholder = { Text(stringResource(R.string.jwt_input_hint)) },
                minLines = 3,
                maxLines = 6,
                textStyle = monoTextStyle()
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { nowEpochSeconds = System.currentTimeMillis() / 1000L }
                ) {
                    Text(stringResource(R.string.action_decode_jwt))
                }
                OutlinedButton(
                    onClick = {
                        readFromClipboard(context)?.let {
                            tokenInput = it
                            nowEpochSeconds = System.currentTimeMillis() / 1000L
                        }
                    }
                ) {
                    Text(stringResource(R.string.devcodec_action_paste))
                }
                OutlinedButton(
                    onClick = {
                        val now = System.currentTimeMillis() / 1000L
                        nowEpochSeconds = now
                        tokenInput = CodecEngine.buildSampleJwt(now)
                    }
                ) {
                    Text(stringResource(R.string.action_sample_jwt))
                }
                TextButton(
                    enabled = tokenInput.isNotEmpty(),
                    onClick = { tokenInput = "" }
                ) {
                    Text(stringResource(R.string.devcodec_action_clear))
                }
            }
        }

        when (outcome) {
            null -> Unit
            is JwtDecodeOutcome.Failure -> {
                val msgRes = when (outcome.reason) {
                    JwtErrorReason.INVALID_FORMAT -> R.string.error_jwt_format
                    JwtErrorReason.INVALID_HEADER -> R.string.error_jwt_header
                    JwtErrorReason.INVALID_PAYLOAD -> R.string.error_jwt_payload
                }
                item {
                    ErrorCard(message = stringResource(msgRes))
                }
            }

            is JwtDecodeOutcome.Success -> {
                val result = outcome.result
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.jwt_section_claims),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val (statusTextRes, isErrorBadge) = when {
                                    result.isExpired == true -> R.string.jwt_status_expired to true
                                    result.isNotYetValid == true -> R.string.jwt_status_not_yet_valid to true
                                    result.isExpired == false -> R.string.jwt_status_active to false
                                    else -> R.string.jwt_status_no_exp to false
                                }
                                StatusChip(
                                    text = stringResource(statusTextRes),
                                    isError = isErrorBadge
                                )
                                result.algorithm?.let { alg ->
                                    StatusChip(
                                        text = stringResource(R.string.jwt_algorithm_label, alg),
                                        isError = false
                                    )
                                }
                            }

                            result.issuedAt?.let { claim ->
                                HorizontalDivider()
                                JwtClaimRow(
                                    label = stringResource(R.string.jwt_claim_iat),
                                    claim = claim,
                                    onCopy = { copyToClipboard(context, claim.utcFormatted) }
                                )
                            }
                            result.notBefore?.let { claim ->
                                HorizontalDivider()
                                JwtClaimRow(
                                    label = stringResource(R.string.jwt_claim_nbf),
                                    claim = claim,
                                    onCopy = { copyToClipboard(context, claim.utcFormatted) }
                                )
                            }
                            result.expiresAt?.let { claim ->
                                HorizontalDivider()
                                JwtClaimRow(
                                    label = stringResource(R.string.jwt_claim_exp),
                                    claim = claim,
                                    onCopy = { copyToClipboard(context, claim.utcFormatted) }
                                )
                            }
                        }
                    }
                }

                item {
                    CodeOutputCard(
                        title = stringResource(R.string.jwt_section_header),
                        content = result.headerPretty,
                        copyButtonText = stringResource(R.string.devcodec_action_copy),
                        onCopy = { copyToClipboard(context, result.headerPretty) }
                    )
                }

                item {
                    CodeOutputCard(
                        title = stringResource(R.string.jwt_section_payload),
                        content = result.payloadPretty,
                        copyButtonText = stringResource(R.string.devcodec_action_copy),
                        onCopy = { copyToClipboard(context, result.payloadPretty) }
                    )
                }

                item {
                    val hasSig = result.signature.isNotBlank()
                    val sigDisplay = if (hasSig) result.signature else stringResource(R.string.jwt_signature_empty)
                    CodeOutputCard(
                        title = stringResource(R.string.jwt_section_signature),
                        content = sigDisplay,
                        copyButtonText = stringResource(R.string.devcodec_action_copy),
                        copyEnabled = hasSig,
                        onCopy = {
                            if (hasSig) {
                                copyToClipboard(context, result.signature)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun JwtClaimRow(
    label: String,
    claim: JwtClaimTime,
    onCopy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "$label (${claim.epochSeconds})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = stringResource(R.string.jwt_time_local, claim.localFormatted),
            style = monoTextStyle()
        )
        Text(
            text = stringResource(R.string.jwt_time_utc, claim.utcFormatted),
            style = monoTextStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeUuidTab() {
    val context = LocalContext.current
    var liveMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            liveMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val liveConversion = remember(liveMillis) {
        CodecEngine.convertEpochMillis(liveMillis)
    }

    var tsInput by rememberSaveable { mutableStateOf("") }
    var tsUnitOrdinal by rememberSaveable { mutableIntStateOf(TimestampUnit.AUTO.ordinal) }
    var tsResultMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var tsError by rememberSaveable { mutableStateOf(false) }
    val tsResult = remember(tsResultMillis) {
        tsResultMillis?.let { CodecEngine.convertEpochMillis(it) }
    }

    var dateInput by rememberSaveable { mutableStateOf("") }
    var dateResultMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var dateError by rememberSaveable { mutableStateOf(false) }
    val dateResult = remember(dateResultMillis) {
        dateResultMillis?.let { CodecEngine.convertEpochMillis(it) }
    }

    var uuidCount by rememberSaveable { mutableIntStateOf(5) }
    var uuidUppercase by rememberSaveable { mutableStateOf(false) }
    var uuidNoHyphens by rememberSaveable { mutableStateOf(false) }
    var uuids by rememberSaveable {
        mutableStateOf(CodecEngine.generateUuids(5, uppercase = false, withoutHyphens = false))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Unix Timestamp Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.time_live_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.hint_tap_to_copy),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CopyableKeyValueRow(
                        label = stringResource(R.string.time_seconds_label),
                        value = liveConversion.epochSeconds.toString(),
                        onClick = { copyToClipboard(context, liveConversion.epochSeconds.toString()) }
                    )
                    HorizontalDivider()
                    CopyableKeyValueRow(
                        label = stringResource(R.string.time_millis_label),
                        value = liveConversion.epochMillis.toString(),
                        onClick = { copyToClipboard(context, liveConversion.epochMillis.toString()) }
                    )
                    HorizontalDivider()
                    CopyableKeyValueRow(
                        label = stringResource(R.string.time_local_label),
                        value = liveConversion.localFormatted,
                        onClick = { copyToClipboard(context, liveConversion.localFormatted) }
                    )
                    HorizontalDivider()
                    CopyableKeyValueRow(
                        label = stringResource(R.string.time_iso_utc_label),
                        value = liveConversion.isoUtc,
                        onClick = { copyToClipboard(context, liveConversion.isoUtc) }
                    )
                }
            }
        }

        // Timestamp -> Date Converter
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.time_to_date_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = tsInput,
                        onValueChange = {
                            tsInput = it
                            tsError = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.time_to_date_hint)) },
                        singleLine = true,
                        trailingIcon = if (tsInput.isNotEmpty()) {
                            {
                                JokerClearButton(onClick = {
                                    tsInput = ""
                                    tsResultMillis = null
                                    tsError = false
                                })
                            }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        textStyle = monoTextStyle()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimestampUnit.entries.forEach { unit ->
                            val labelRes = when (unit) {
                                TimestampUnit.AUTO -> R.string.time_unit_auto
                                TimestampUnit.SECONDS -> R.string.time_unit_seconds
                                TimestampUnit.MILLISECONDS -> R.string.time_unit_millis
                            }
                            FilterChip(
                                selected = tsUnitOrdinal == unit.ordinal,
                                onClick = {
                                    tsUnitOrdinal = unit.ordinal
                                    if (tsInput.isNotBlank()) {
                                        val converted = CodecEngine.parseUnixTimestamp(tsInput, unit)
                                        tsResultMillis = converted?.epochMillis
                                        tsError = converted == null
                                    }
                                },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val unit = TimestampUnit.entries[tsUnitOrdinal]
                                val converted = CodecEngine.parseUnixTimestamp(tsInput, unit)
                                tsResultMillis = converted?.epochMillis
                                tsError = converted == null
                            }
                        ) {
                            Text(stringResource(R.string.action_convert))
                        }
                        OutlinedButton(
                            onClick = {
                                val unit = TimestampUnit.entries[tsUnitOrdinal]
                                val nowMillis = System.currentTimeMillis()
                                tsInput = if (unit == TimestampUnit.MILLISECONDS) {
                                    nowMillis.toString()
                                } else {
                                    (nowMillis / 1000L).toString()
                                }
                                tsResultMillis = CodecEngine.parseUnixTimestamp(tsInput, unit)?.epochMillis
                                tsError = false
                            }
                        ) {
                            Text(stringResource(R.string.action_use_now))
                        }
                    }
                    if (tsError) {
                        Text(
                            text = stringResource(R.string.error_invalid_timestamp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    tsResult?.let { converted ->
                        HorizontalDivider()
                        ConversionResultBlock(context = context, conversion = converted)
                    }
                }
            }
        }

        // Date / ISO -> Timestamp Converter
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.date_to_time_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = dateInput,
                        onValueChange = {
                            dateInput = it
                            dateError = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.date_to_time_hint)) },
                        singleLine = true,
                        trailingIcon = if (dateInput.isNotEmpty()) {
                            {
                                JokerClearButton(onClick = {
                                    dateInput = ""
                                    dateResultMillis = null
                                    dateError = false
                                })
                            }
                        } else {
                            null
                        },
                        textStyle = monoTextStyle()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val converted = CodecEngine.parseDateString(dateInput)
                                dateResultMillis = converted?.epochMillis
                                dateError = converted == null
                            }
                        ) {
                            Text(stringResource(R.string.action_convert))
                        }
                        OutlinedButton(
                            onClick = {
                                dateInput = CodecEngine.formatIsoUtc(System.currentTimeMillis())
                                dateResultMillis = CodecEngine.parseDateString(dateInput)?.epochMillis
                                dateError = false
                            }
                        ) {
                            Text(stringResource(R.string.action_use_now))
                        }
                    }
                    if (dateError) {
                        Text(
                            text = stringResource(R.string.error_invalid_date),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    dateResult?.let { converted ->
                        HorizontalDivider()
                        ConversionResultBlock(context = context, conversion = converted)
                    }
                }
            }
        }

        // UUID v4 Generator
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.uuid_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1, 5, 10).forEach { count ->
                            FilterChip(
                                selected = uuidCount == count,
                                onClick = {
                                    uuidCount = count
                                    uuids = CodecEngine.generateUuids(count, uuidUppercase, uuidNoHyphens)
                                },
                                label = { Text(stringResource(R.string.uuid_count_option, count)) }
                            )
                        }
                        FilterChip(
                            selected = uuidUppercase,
                            onClick = {
                                uuidUppercase = !uuidUppercase
                                uuids = CodecEngine.generateUuids(uuidCount, uuidUppercase, uuidNoHyphens)
                            },
                            label = { Text(stringResource(R.string.toggle_uppercase)) }
                        )
                        FilterChip(
                            selected = uuidNoHyphens,
                            onClick = {
                                uuidNoHyphens = !uuidNoHyphens
                                uuids = CodecEngine.generateUuids(uuidCount, uuidUppercase, uuidNoHyphens)
                            },
                            label = { Text(stringResource(R.string.toggle_no_hyphens)) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                uuids = CodecEngine.generateUuids(uuidCount, uuidUppercase, uuidNoHyphens)
                            }
                        ) {
                            Text(stringResource(R.string.action_generate_uuid))
                        }
                        OutlinedButton(
                            onClick = { copyToClipboard(context, uuids.joinToString("\n")) }
                        ) {
                            Text(stringResource(R.string.devcodec_action_copy_all))
                        }
                    }
                    HorizontalDivider()
                    uuids.forEachIndexed { idx, value ->
                        Text(
                            text = value,
                            style = monoTextStyle(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { copyToClipboard(context, value) }
                                .padding(vertical = 4.dp)
                        )
                        if (idx < uuids.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversionResultBlock(
    context: Context,
    conversion: TimestampConversion
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CopyableKeyValueRow(
            label = stringResource(R.string.time_seconds_label),
            value = conversion.epochSeconds.toString(),
            onClick = { copyToClipboard(context, conversion.epochSeconds.toString()) }
        )
        CopyableKeyValueRow(
            label = stringResource(R.string.time_millis_label),
            value = conversion.epochMillis.toString(),
            onClick = { copyToClipboard(context, conversion.epochMillis.toString()) }
        )
        CopyableKeyValueRow(
            label = stringResource(R.string.time_local_label),
            value = conversion.localFormatted,
            onClick = { copyToClipboard(context, conversion.localFormatted) }
        )
        CopyableKeyValueRow(
            label = stringResource(R.string.time_utc_label),
            value = conversion.utcFormatted,
            onClick = { copyToClipboard(context, conversion.utcFormatted) }
        )
        CopyableKeyValueRow(
            label = stringResource(R.string.time_iso_utc_label),
            value = conversion.isoUtc,
            onClick = { copyToClipboard(context, conversion.isoUtc) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JsonTab() {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isStatusError by rememberSaveable { mutableStateOf(false) }

    val validMsg = stringResource(R.string.json_valid_status)
    val emptyMsg = stringResource(R.string.json_empty_input)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    statusMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.label_input)) },
                placeholder = { Text(stringResource(R.string.json_input_hint)) },
                minLines = 5,
                maxLines = 10,
                textStyle = monoTextStyle()
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (input.isBlank()) {
                            statusMessage = emptyMsg
                            isStatusError = true
                            output = ""
                        } else {
                            try {
                                output = JsonCodec.prettyPrint(input, indentSpaces = 2)
                                statusMessage = validMsg
                                isStatusError = false
                            } catch (e: JsonParseException) {
                                output = ""
                                statusMessage = context.getString(
                                    R.string.json_invalid_status,
                                    e.line,
                                    e.column,
                                    e.detail
                                )
                                isStatusError = true
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_json_pretty))
                }

                OutlinedButton(
                    onClick = {
                        if (input.isBlank()) {
                            statusMessage = emptyMsg
                            isStatusError = true
                            output = ""
                        } else {
                            try {
                                output = JsonCodec.minify(input)
                                statusMessage = validMsg
                                isStatusError = false
                            } catch (e: JsonParseException) {
                                output = ""
                                statusMessage = context.getString(
                                    R.string.json_invalid_status,
                                    e.line,
                                    e.column,
                                    e.detail
                                )
                                isStatusError = true
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_json_minify))
                }

                OutlinedButton(
                    onClick = {
                        if (input.isBlank()) {
                            output = ""
                            statusMessage = emptyMsg
                            isStatusError = true
                        } else {
                            when (val res = JsonCodec.validate(input)) {
                                JsonValidationResult.Valid -> {
                                    statusMessage = validMsg
                                    isStatusError = false
                                }

                                is JsonValidationResult.Invalid -> {
                                    output = ""
                                    statusMessage = context.getString(
                                        R.string.json_invalid_status,
                                        res.line,
                                        res.column,
                                        res.detail
                                    )
                                    isStatusError = true
                                }
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_json_validate))
                }

                TextButton(
                    onClick = {
                        readFromClipboard(context)?.let {
                            input = it
                            statusMessage = null
                        }
                    }
                ) {
                    Text(stringResource(R.string.devcodec_action_paste))
                }

                TextButton(
                    enabled = input.isNotEmpty() || output.isNotEmpty(),
                    onClick = {
                        input = ""
                        output = ""
                        statusMessage = null
                        isStatusError = false
                    }
                ) {
                    Text(stringResource(R.string.devcodec_action_clear))
                }
            }
        }

        statusMessage?.let { msg ->
            item {
                if (isStatusError) {
                    ErrorCard(message = msg)
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }

        if (output.isNotEmpty()) {
            item {
                CodeOutputCard(
                    title = stringResource(R.string.label_output),
                    content = output,
                    copyButtonText = stringResource(R.string.action_copy_output),
                    onCopy = { copyToClipboard(context, output) }
                )
            }
        }
    }
}

@Composable
private fun CodeOutputCard(
    title: String,
    content: String,
    copyButtonText: String,
    onCopy: () -> Unit,
    copyEnabled: Boolean = true
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onCopy,
                    enabled = copyEnabled
                ) {
                    Text(copyButtonText)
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
                        text = content,
                        style = monoTextStyle()
                    )
                }
            }
        }
    }
}

@Composable
private fun CopyableKeyValueRow(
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
private fun StatusChip(
    text: String,
    isError: Boolean
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (isError) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        }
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
private fun ErrorCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(14.dp)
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
    val clip = runCatching { clipboard.primaryClip }.getOrNull()
    val pasted = if (clip != null && clip.itemCount > 0) {
        clip.getItemAt(0).coerceToText(context)?.toString()
    } else {
        null
    }
    if (pasted.isNullOrEmpty()) {
        Toast.makeText(
            context,
            context.getString(R.string.devcodec_clipboard_empty),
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
            ClipData.newPlainText(context.getString(R.string.clipboard_label_result), text)
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, context.getString(R.string.toast_copied), Toast.LENGTH_SHORT).show()
        }
    } catch (_: RuntimeException) {
        Toast.makeText(
            context,
            context.getString(R.string.devcodec_toast_copy_failed),
            Toast.LENGTH_SHORT
        ).show()
    }
}
