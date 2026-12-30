package com.jerryteam.webviewlab.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.jerryteam.jokerbox.core.ui.JokerBackButton
import com.jerryteam.jokerbox.core.ui.JokerClearButton
import com.jerryteam.webviewlab.R
import com.jerryteam.webviewlab.engine.ConsoleLogBuffer
import com.jerryteam.webviewlab.engine.ConsoleLogEntry
import com.jerryteam.webviewlab.engine.ConsoleLogLevel
import com.jerryteam.webviewlab.engine.UrlValidationResult
import com.jerryteam.webviewlab.engine.UserAgentPreset
import com.jerryteam.webviewlab.engine.WebViewLabRuntime
import com.jerryteam.webviewlab.engine.WebViewLabUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewLabScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val logBuffer = remember { ConsoleLogBuffer(ConsoleLogBuffer.DEFAULT_MAX_ENTRIES) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var defaultSystemUa by remember { mutableStateOf("") }

    var urlInput by rememberSaveable { mutableStateOf(WebViewLabUtils.DEFAULT_START_URL) }
    var isUrlFieldFocused by remember { mutableStateOf(false) }
    var pageTitle by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    var isLoading by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    var selectedUaPresetName by rememberSaveable { mutableStateOf(UserAgentPreset.DEFAULT.name) }
    var customUaText by rememberSaveable { mutableStateOf("") }
    var showUaDialog by remember { mutableStateOf(false) }

    var remoteDebugEnabled by remember { mutableStateOf(WebViewLabRuntime.remoteDebugEnabled) }

    var consoleOpen by rememberSaveable { mutableStateOf(false) }
    var consoleExpanded by rememberSaveable { mutableStateOf(false) }
    var errorsOnly by rememberSaveable { mutableStateOf(false) }
    var consoleEntries by remember { mutableStateOf<List<ConsoleLogEntry>>(emptyList()) }
    var unreadLogCount by remember { mutableIntStateOf(0) }
    var unreadErrorCount by remember { mutableIntStateOf(0) }
    var jsInput by rememberSaveable { mutableStateOf("") }

    val activePreset = remember(selectedUaPresetName) {
        UserAgentPreset.entries.firstOrNull { it.name == selectedUaPresetName }
            ?: UserAgentPreset.DEFAULT
    }

    fun appendLog(
        level: ConsoleLogLevel,
        message: String,
        source: String? = null,
        lineNumber: Int? = null
    ) {
        consoleEntries = logBuffer.append(
            level = level,
            message = message,
            source = source,
            lineNumber = lineNumber
        )
        if (!consoleOpen) {
            unreadLogCount++
            if (level == ConsoleLogLevel.ERROR) {
                unreadErrorCount++
            }
        }
    }

    fun loadValidatedUrl(raw: String) {
        when (val result = WebViewLabUtils.normalizeAndValidateUrl(raw)) {
            is UrlValidationResult.Allowed -> {
                focusManager.clearFocus()
                urlInput = result.normalizedUrl
                webViewRef?.loadUrl(result.normalizedUrl)
            }
            is UrlValidationResult.Rejected -> {
                val msg = when (result.reason) {
                    UrlValidationResult.RejectReason.EMPTY ->
                        context.getString(R.string.webviewlab_error_empty_url)
                    UrlValidationResult.RejectReason.BLOCKED_SCHEME ->
                        context.getString(
                            R.string.webviewlab_error_blocked_scheme,
                            result.scheme.orEmpty()
                        )
                    UrlValidationResult.RejectReason.INVALID_FORMAT ->
                        context.getString(R.string.webviewlab_error_invalid_url)
                }
                appendLog(ConsoleLogLevel.ERROR, msg)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun executeJs(script: String) {
        val trimmed = script.trim()
        if (trimmed.isEmpty()) return
        val wv = webViewRef ?: return
        appendLog(ConsoleLogLevel.JS_INPUT, trimmed)
        wv.evaluateJavascript(trimmed) { rawResult ->
            appendLog(
                ConsoleLogLevel.JS_RESULT,
                WebViewLabUtils.formatJsEvaluationResult(rawResult)
            )
        }
    }

    var webViewInstanceKey by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    BackHandler(enabled = canGoBack || consoleOpen) {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else if (consoleOpen) {
            consoleOpen = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> wv.onPause()
                Lifecycle.Event.ON_RESUME -> wv.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(webViewInstanceKey) {
        onDispose {
            webViewRef?.let { wv ->
                wv.stopLoading()
                wv.webChromeClient = null
                wv.webViewClient = WebViewClient()
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.removeAllViews()
                wv.destroy()
            }
            webViewRef = null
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
                        Text(stringResource(R.string.webviewlab_title))
                        Text(
                            text = pageTitle.ifBlank {
                                stringResource(R.string.webviewlab_subtitle_default)
                            },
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
            // URL Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = canGoBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_webviewlab_back),
                        contentDescription = stringResource(R.string.webviewlab_action_back),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.goForward() },
                    enabled = canGoForward,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_webviewlab_forward),
                        contentDescription = stringResource(R.string.webviewlab_action_forward),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        if (isLoading) {
                            webViewRef?.stopLoading()
                        } else {
                            webViewRef?.reload()
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(
                            if (isLoading) R.drawable.ic_webviewlab_stop else R.drawable.ic_webviewlab_reload
                        ),
                        contentDescription = stringResource(
                            if (isLoading) R.string.webviewlab_action_stop else R.string.webviewlab_action_reload
                        ),
                        modifier = Modifier.size(20.dp)
                    )
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { isUrlFieldFocused = it.isFocused },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.webviewlab_url_placeholder),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = {
                        if (urlInput.isNotEmpty()) {
                            JokerClearButton(onClick = { urlInput = "" })
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { loadValidatedUrl(urlInput) }
                    )
                )

                TextButton(
                    onClick = { loadValidatedUrl(urlInput) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(stringResource(R.string.webviewlab_action_go))
                }
            }

            if (isLoading && loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Quick Controls Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = activePreset != UserAgentPreset.DEFAULT,
                    onClick = { showUaDialog = true },
                    label = {
                        Text(
                            text = stringResource(
                                R.string.webviewlab_chip_ua_format,
                                uaPresetLabel(activePreset)
                            )
                        )
                    }
                )

                val consoleChipText = when {
                    unreadErrorCount > 0 ->
                        stringResource(R.string.webviewlab_chip_console_error_badge, unreadErrorCount)
                    unreadLogCount > 0 ->
                        stringResource(R.string.webviewlab_chip_console_badge, unreadLogCount)
                    else ->
                        stringResource(R.string.webviewlab_chip_console)
                }
                FilterChip(
                    selected = consoleOpen || unreadErrorCount > 0,
                    onClick = {
                        consoleOpen = !consoleOpen
                        if (consoleOpen) {
                            unreadLogCount = 0
                            unreadErrorCount = 0
                        }
                    },
                    label = { Text(consoleChipText) }
                )

                FilterChip(
                    selected = remoteDebugEnabled,
                    onClick = {
                        val next = !remoteDebugEnabled
                        remoteDebugEnabled = next
                        WebViewLabRuntime.remoteDebugEnabled = next
                        WebView.setWebContentsDebuggingEnabled(next)
                        Toast.makeText(
                            context,
                            context.getString(
                                if (next) {
                                    R.string.webviewlab_toast_remote_debug_on
                                } else {
                                    R.string.webviewlab_toast_remote_debug_off
                                }
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    label = { Text(stringResource(R.string.webviewlab_chip_remote_debug)) }
                )

                AssistChip(
                    onClick = {
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.removeAllCookies {
                            cookieManager.flush()
                        }
                        WebStorage.getInstance().deleteAllData()
                        webViewRef?.apply {
                            clearCache(true)
                            clearFormData()
                            clearHistory()
                        }
                        canGoBack = false
                        canGoForward = false
                        Toast.makeText(
                            context,
                            context.getString(R.string.webviewlab_toast_data_cleared),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    label = { Text(stringResource(R.string.webviewlab_action_clear_data)) }
                )
            }

            HorizontalDivider()

            // Main WebView + Optional Console Split Pane
            Column(modifier = Modifier.weight(1f)) {
                key(webViewInstanceKey) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        factory = { ctx ->
                            createConfiguredWebView(
                                context = ctx,
                                onDefaultUaCaptured = { ua -> defaultSystemUa = ua },
                                onPageStarted = { url ->
                                    isLoading = true
                                    if (url != null && !isUrlFieldFocused) {
                                        urlInput = url
                                    }
                                },
                                onPageFinished = { view, url ->
                                    isLoading = false
                                    loadProgress = 100
                                    if (url != null && !isUrlFieldFocused) {
                                        urlInput = url
                                    }
                                    canGoBack = view.canGoBack()
                                    canGoForward = view.canGoForward()
                                    view.title?.let { title -> pageTitle = title }
                                },
                                onHistoryUpdated = { view, url ->
                                    if (!url.isNullOrBlank() && !isUrlFieldFocused) {
                                        urlInput = url
                                    }
                                    canGoBack = view.canGoBack()
                                    canGoForward = view.canGoForward()
                                },
                                onProgressChanged = { progress ->
                                    loadProgress = progress
                                    if (progress >= 100) {
                                        isLoading = false
                                    }
                                },
                                onTitleReceived = { title ->
                                    pageTitle = title
                                },
                                onRenderProcessGone = {
                                    isLoading = false
                                    canGoBack = false
                                    canGoForward = false
                                    webViewInstanceKey += 1
                                },
                                onLog = { level, message, source, line ->
                                    appendLog(level, message, source, line)
                                }
                            ).also { wv ->
                                webViewRef = wv
                                val resolvedUa = WebViewLabUtils.resolveUserAgent(
                                    preset = activePreset,
                                    defaultSystemUa = wv.settings.userAgentString.orEmpty(),
                                    customUa = customUaText
                                )
                                wv.settings.userAgentString = resolvedUa
                                val initialUrl = (WebViewLabUtils.normalizeAndValidateUrl(urlInput)
                                    as? UrlValidationResult.Allowed)?.normalizedUrl
                                    ?: WebViewLabUtils.DEFAULT_START_URL
                                wv.loadUrl(initialUrl)
                            }
                        }
                    )
                }

                if (consoleOpen) {
                    HorizontalDivider(thickness = 2.dp)
                    ConsoleAndJsPane(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (consoleExpanded) 2.2f else 0.95f),
                        entries = consoleEntries,
                        errorsOnly = errorsOnly,
                        onErrorsOnlyChange = { errorsOnly = it },
                        expanded = consoleExpanded,
                        onToggleExpanded = { consoleExpanded = !consoleExpanded },
                        jsInput = jsInput,
                        onJsInputChange = { jsInput = it },
                        onExecuteJs = { code ->
                            executeJs(code)
                            if (code == jsInput) {
                                jsInput = ""
                            }
                        },
                        onCopyEntry = { entry ->
                            copyText(context, entry.formatLine(), R.string.webviewlab_toast_copied)
                        },
                        onCopyVisible = { text ->
                            if (text.isNotEmpty()) {
                                copyText(context, text, R.string.webviewlab_toast_copied_all)
                            }
                        },
                        onClearLogs = {
                            consoleEntries = logBuffer.clear()
                            unreadLogCount = 0
                            unreadErrorCount = 0
                        },
                        onClose = { consoleOpen = false }
                    )
                }
            }
        }
    }

    if (showUaDialog) {
        UserAgentDialog(
            currentPreset = activePreset,
            currentCustomUa = customUaText,
            onDismiss = { showUaDialog = false },
            onApply = { chosenPreset, chosenCustom ->
                selectedUaPresetName = chosenPreset.name
                customUaText = chosenCustom
                showUaDialog = false
                webViewRef?.let { wv ->
                    val fallbackUa = defaultSystemUa.ifBlank { wv.settings.userAgentString.orEmpty() }
                    wv.settings.userAgentString = WebViewLabUtils.resolveUserAgent(
                        preset = chosenPreset,
                        defaultSystemUa = fallbackUa,
                        customUa = chosenCustom
                    )
                    wv.reload()
                }
                Toast.makeText(
                    context,
                    context.getString(
                        R.string.webviewlab_toast_ua_applied,
                        uaPresetLabelString(context, chosenPreset)
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    onDefaultUaCaptured: (String) -> Unit,
    onPageStarted: (String?) -> Unit,
    onPageFinished: (WebView, String?) -> Unit,
    onHistoryUpdated: (WebView, String?) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onTitleReceived: (String) -> Unit,
    onRenderProcessGone: () -> Unit,
    onLog: (ConsoleLogLevel, String, String?, Int?) -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            onDefaultUaCaptured(userAgentString.orEmpty())
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val targetUrl = request?.url?.toString()
                if (!WebViewLabUtils.isSchemeAllowed(targetUrl)) {
                    onLog(
                        ConsoleLogLevel.WARN,
                        context.getString(
                            R.string.webviewlab_log_blocked_navigation,
                            targetUrl.orEmpty()
                        ),
                        null,
                        null
                    )
                    return true
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                onPageStarted(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view != null) {
                    onPageFinished(view, url)
                }
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                if (view != null) {
                    onHistoryUpdated(view, url)
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                val primaryError = error?.primaryError ?: -1
                val failedUrl = error?.url.orEmpty()
                onLog(
                    ConsoleLogLevel.ERROR,
                    context.getString(R.string.webviewlab_log_ssl_error, primaryError, failedUrl),
                    failedUrl.ifBlank { null },
                    null
                )
                handler?.cancel()
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                onLog(
                    ConsoleLogLevel.ERROR,
                    context.getString(R.string.webviewlab_log_render_gone),
                    null,
                    null
                )
                onRenderProcessGone()
                return true
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (error == null) return
                val reqUrl = request?.url?.toString().orEmpty()
                onLog(
                    ConsoleLogLevel.ERROR,
                    context.getString(
                        R.string.webviewlab_log_web_error,
                        error.errorCode,
                        error.description?.toString().orEmpty(),
                        reqUrl
                    ),
                    reqUrl,
                    null
                )
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                if (errorResponse == null) return
                val reqUrl = request?.url?.toString().orEmpty()
                val level = if (errorResponse.statusCode >= 500) {
                    ConsoleLogLevel.ERROR
                } else {
                    ConsoleLogLevel.WARN
                }
                onLog(
                    level,
                    context.getString(
                        R.string.webviewlab_log_http_error,
                        errorResponse.statusCode,
                        errorResponse.reasonPhrase.orEmpty(),
                        reqUrl
                    ),
                    reqUrl,
                    null
                )
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgressChanged(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    onTitleReceived(title)
                }
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                if (consoleMessage == null) return false
                val level = when (consoleMessage.messageLevel()) {
                    ConsoleMessage.MessageLevel.ERROR -> ConsoleLogLevel.ERROR
                    ConsoleMessage.MessageLevel.WARNING -> ConsoleLogLevel.WARN
                    else -> ConsoleLogLevel.LOG
                }
                onLog(
                    level,
                    consoleMessage.message().orEmpty(),
                    consoleMessage.sourceId(),
                    consoleMessage.lineNumber()
                )
                return true
            }
        }
    }
}

@Composable
private fun ConsoleAndJsPane(
    modifier: Modifier,
    entries: List<ConsoleLogEntry>,
    errorsOnly: Boolean,
    onErrorsOnlyChange: (Boolean) -> Unit,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    jsInput: String,
    onJsInputChange: (String) -> Unit,
    onExecuteJs: (String) -> Unit,
    onCopyEntry: (ConsoleLogEntry) -> Unit,
    onCopyVisible: (String) -> Unit,
    onClearLogs: () -> Unit,
    onClose: () -> Unit
) {
    val visibleEntries = remember(entries, errorsOnly) {
        if (errorsOnly) {
            entries.filter { it.level == ConsoleLogLevel.ERROR }
        } else {
            entries
        }
    }
    val logListState = rememberLazyListState()
    LaunchedEffect(visibleEntries.lastOrNull()?.id) {
        if (visibleEntries.isNotEmpty()) {
            logListState.animateScrollToItem(visibleEntries.lastIndex)
        }
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header row (horizontally scrollable controls to prevent narrow-screen clipping)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.webviewlab_console_title, visibleEntries.size),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )

                    FilterChip(
                        selected = !errorsOnly,
                        onClick = { onErrorsOnlyChange(false) },
                        label = { Text(stringResource(R.string.webviewlab_console_filter_all)) }
                    )
                    FilterChip(
                        selected = errorsOnly,
                        onClick = { onErrorsOnlyChange(true) },
                        label = { Text(stringResource(R.string.webviewlab_console_filter_errors)) }
                    )

                    TextButton(
                        onClick = onToggleExpanded,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            stringResource(
                                if (expanded) R.string.webviewlab_action_compact
                                else R.string.webviewlab_action_expand
                            )
                        )
                    }
                    TextButton(
                        onClick = {
                            onCopyVisible(visibleEntries.joinToString("\n") { it.formatLine() })
                        },
                        enabled = visibleEntries.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(stringResource(R.string.webviewlab_action_copy_all))
                    }
                    TextButton(
                        onClick = onClearLogs,
                        enabled = entries.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(stringResource(R.string.webviewlab_action_clear_logs))
                    }
                }
                JokerClearButton(onClick = onClose)
            }

            HorizontalDivider()

            // Log stream
            if (visibleEntries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.webviewlab_console_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = logListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(visibleEntries, key = { it.id }) { entry ->
                        ConsoleLogRow(
                            entry = entry,
                            onClick = { onCopyEntry(entry) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Quick JS Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WebViewLabUtils.JS_REPL_PRESETS.forEach { (label, script) ->
                    AssistChip(
                        onClick = { onExecuteJs(script) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    )
                }
            }

            // JS REPL Input Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = jsInput,
                    onValueChange = onJsInputChange,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.webviewlab_js_input_placeholder),
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    trailingIcon = {
                        if (jsInput.isNotEmpty()) {
                            JokerClearButton(onClick = { onJsInputChange("") })
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = { onExecuteJs(jsInput) }
                    )
                )
                Button(
                    onClick = { onExecuteJs(jsInput) },
                    enabled = jsInput.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(stringResource(R.string.webviewlab_action_run))
                }
            }
        }
    }
}

@Composable
private fun ConsoleLogRow(
    entry: ConsoleLogEntry,
    onClick: () -> Unit
) {
    val badgeBg = when (entry.level) {
        ConsoleLogLevel.ERROR -> MaterialTheme.colorScheme.errorContainer
        ConsoleLogLevel.WARN -> MaterialTheme.colorScheme.tertiaryContainer
        ConsoleLogLevel.JS_INPUT -> MaterialTheme.colorScheme.primaryContainer
        ConsoleLogLevel.JS_RESULT -> MaterialTheme.colorScheme.secondaryContainer
        ConsoleLogLevel.LOG -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when (entry.level) {
        ConsoleLogLevel.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        ConsoleLogLevel.WARN -> MaterialTheme.colorScheme.onTertiaryContainer
        ConsoleLogLevel.JS_INPUT -> MaterialTheme.colorScheme.onPrimaryContainer
        ConsoleLogLevel.JS_RESULT -> MaterialTheme.colorScheme.onSecondaryContainer
        ConsoleLogLevel.LOG -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = badgeBg,
            contentColor = badgeFg
        ) {
            Text(
                text = entry.level.tag,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = if (entry.level == ConsoleLogLevel.ERROR) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            if (!entry.source.isNullOrBlank()) {
                val loc = if (entry.lineNumber != null) {
                    "${entry.source}:${entry.lineNumber}"
                } else {
                    entry.source
                }
                Text(
                    text = loc,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UserAgentDialog(
    currentPreset: UserAgentPreset,
    currentCustomUa: String,
    onDismiss: () -> Unit,
    onApply: (UserAgentPreset, String) -> Unit
) {
    var selected by remember { mutableStateOf(currentPreset) }
    var customInput by remember { mutableStateOf(currentCustomUa) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.webviewlab_ua_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                UserAgentPreset.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = preset }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == preset,
                            onClick = { selected = preset }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = uaPresetLabel(preset),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                if (selected == UserAgentPreset.CUSTOM) {
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { customInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        maxLines = 3,
                        label = { Text(stringResource(R.string.webviewlab_ua_custom_label)) },
                        placeholder = { Text(stringResource(R.string.webviewlab_ua_custom_hint)) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(selected, customInput) }) {
                Text(stringResource(R.string.webviewlab_action_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.webviewlab_action_cancel))
            }
        }
    )
}

@Composable
private fun uaPresetLabel(preset: UserAgentPreset): String = when (preset) {
    UserAgentPreset.DEFAULT -> stringResource(R.string.webviewlab_ua_default)
    UserAgentPreset.ANDROID_MOBILE -> stringResource(R.string.webviewlab_ua_android_mobile)
    UserAgentPreset.IOS_SAFARI -> stringResource(R.string.webviewlab_ua_ios_safari)
    UserAgentPreset.DESKTOP_CHROME -> stringResource(R.string.webviewlab_ua_desktop_chrome)
    UserAgentPreset.CUSTOM -> stringResource(R.string.webviewlab_ua_custom)
}

private fun uaPresetLabelString(context: Context, preset: UserAgentPreset): String = when (preset) {
    UserAgentPreset.DEFAULT -> context.getString(R.string.webviewlab_ua_default)
    UserAgentPreset.ANDROID_MOBILE -> context.getString(R.string.webviewlab_ua_android_mobile)
    UserAgentPreset.IOS_SAFARI -> context.getString(R.string.webviewlab_ua_ios_safari)
    UserAgentPreset.DESKTOP_CHROME -> context.getString(R.string.webviewlab_ua_desktop_chrome)
    UserAgentPreset.CUSTOM -> context.getString(R.string.webviewlab_ua_custom)
}

private fun copyText(context: Context, text: String, toastRes: Int) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("webviewlab", text))
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
        Toast.makeText(context, context.getString(toastRes), Toast.LENGTH_SHORT).show()
    }
}
