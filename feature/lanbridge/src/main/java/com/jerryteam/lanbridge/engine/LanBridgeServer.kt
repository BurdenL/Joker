package com.jerryteam.lanbridge.engine

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class SharedFileItem(
    val name: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long
)

enum class TransferLogAction {
    SERVER_STARTED,
    SERVER_STOPPED,
    TEXT_RECEIVED,
    TEXT_UPDATED,
    FILE_UPLOADED,
    FILE_DOWNLOADED,
    FILE_DELETED,
    FILE_ADDED_LOCAL,
    AUTH_FAILED
}

data class TransferLogEntry(
    val id: Long,
    val timestampMs: Long,
    val action: TransferLogAction,
    val detail: String = ""
)

sealed interface ServerStatus {
    data object Stopped : ServerStatus
    data class Running(
        val ipAddress: String?,
        val port: Int,
        val fallbackUsed: Boolean
    ) : ServerStatus
    data class Error(val detail: String) : ServerStatus
}

class LanBridgeServer(private val appContext: Context) {

    val storageDir: File = File(appContext.filesDir, STORAGE_DIR_NAME).apply { mkdirs() }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private val lifecycleLock = Any()
    private val fileAllocLock = Any()
    private val logIdGen = AtomicLong(1L)
    private val activeSockets = Collections.synchronizedSet(mutableSetOf<Socket>())

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var pinEnabled: Boolean = false

    @Volatile
    private var pinCode: String = LanBridgeUtils.generatePin()

    private val _status = MutableStateFlow<ServerStatus>(ServerStatus.Stopped)
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    private val _sharedText = MutableStateFlow("")
    val sharedText: StateFlow<String> = _sharedText.asStateFlow()

    private val _files = MutableStateFlow<List<SharedFileItem>>(emptyList())
    val files: StateFlow<List<SharedFileItem>> = _files.asStateFlow()

    private val _logs = MutableStateFlow<List<TransferLogEntry>>(emptyList())
    val logs: StateFlow<List<TransferLogEntry>> = _logs.asStateFlow()

    private val _pinState = MutableStateFlow(pinEnabled to pinCode)
    val pinState: StateFlow<Pair<Boolean, String>> = _pinState.asStateFlow()

    init {
        scope.launch {
            refreshFileList()
        }
    }

    private fun updateStatus(newStatus: ServerStatus) {
        _status.value = newStatus
        LanBridgeRuntime.publishStatus(newStatus)
    }

    fun setPinEnabled(enabled: Boolean) {
        pinEnabled = enabled
        _pinState.value = pinEnabled to pinCode
    }

    fun regeneratePin(): String {
        val next = LanBridgeUtils.generatePin()
        pinCode = next
        _pinState.value = pinEnabled to pinCode
        return next
    }

    fun updateTextFromPhone(text: String) {
        _sharedText.value = text
        appendLog(TransferLogAction.TEXT_UPDATED, LanBridgeUtils.formatByteSize(text.toByteArray(StandardCharsets.UTF_8).size.toLong()))
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun refreshIpAddress() {
        val current = _status.value
        if (current is ServerStatus.Running) {
            updateStatus(current.copy(ipAddress = LocalNetworkHelper.findLocalIpv4Address()))
        }
    }

    fun refreshFileList() {
        storageDir.mkdirs()
        val list = storageDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(TEMP_SUFFIX) }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                SharedFileItem(
                    name = it.name,
                    sizeBytes = it.length(),
                    lastModifiedMs = it.lastModified()
                )
            }
            ?: emptyList()
        _files.value = list
    }

    fun deleteFileByName(name: String): Boolean {
        val safeFile = LanBridgeUtils.resolveSafeFile(storageDir, name) ?: return false
        val deleted = safeFile.exists() && safeFile.isFile && safeFile.delete()
        if (deleted) {
            refreshFileList()
            appendLog(TransferLogAction.FILE_DELETED, safeFile.name)
        }
        return deleted
    }

    private fun reserveUniqueTargetFile(safeName: String): File? {
        synchronized(fileAllocLock) {
            storageDir.mkdirs()
            val candidate = LanBridgeUtils.uniqueTargetFile(storageDir, safeName)
            val verified = LanBridgeUtils.resolveSafeFile(storageDir, candidate.name) ?: return null
            return if (runCatching { verified.createNewFile() }.getOrDefault(false)) {
                verified
            } else {
                // Retry once with unique fallback if a concurrent non-managed file appeared
                val retry = LanBridgeUtils.uniqueTargetFile(storageDir, "${System.nanoTime()}_$safeName")
                val verifiedRetry = LanBridgeUtils.resolveSafeFile(storageDir, retry.name) ?: return null
                if (runCatching { verifiedRetry.createNewFile() }.getOrDefault(false)) verifiedRetry else null
            }
        }
    }

    fun importLocalFile(displayName: String, input: InputStream): String? {
        val safeName = LanBridgeUtils.sanitizeFileName(displayName) ?: "shared_file.bin"
        val target = reserveUniqueTargetFile(safeName) ?: return null
        val tempFile = File(storageDir, "${target.name}.${System.nanoTime()}.$TEMP_SUFFIX")
        return try {
            FileOutputStream(tempFile).use { out ->
                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                }
                out.flush()
            }
            if (!tempFile.renameTo(target)) {
                tempFile.copyTo(target, overwrite = true)
                tempFile.delete()
            }
            refreshFileList()
            appendLog(
                TransferLogAction.FILE_ADDED_LOCAL,
                "${target.name} (${LanBridgeUtils.formatByteSize(target.length())})"
            )
            target.name
        } catch (_: Exception) {
            tempFile.delete()
            target.delete()
            null
        }
    }

    fun start(preferredPort: Int) {
        if (!running.compareAndSet(false, true)) return

        scope.launch {
            var boundSocket: ServerSocket? = null
            try {
                val (socket, fallbackUsed) = bindWithFallback(preferredPort)
                boundSocket = socket
                val shouldRun = synchronized(lifecycleLock) {
                    if (!running.get()) {
                        runCatching { socket.close() }
                        false
                    } else {
                        serverSocket = socket
                        true
                    }
                }
                if (!shouldRun) return@launch

                val ip = LocalNetworkHelper.findLocalIpv4Address()
                val actualPort = socket.localPort
                updateStatus(
                    ServerStatus.Running(
                        ipAddress = ip,
                        port = actualPort,
                        fallbackUsed = fallbackUsed
                    )
                )
                val endpoint = if (ip != null) "http://$ip:$actualPort" else ":$actualPort"
                appendLog(TransferLogAction.SERVER_STARTED, endpoint)

                while (running.get() && !socket.isClosed) {
                    val client = try {
                        socket.accept()
                    } catch (e: IOException) {
                        if (running.compareAndSet(true, false)) {
                            updateStatus(ServerStatus.Error(e.message ?: e.javaClass.simpleName))
                        }
                        break
                    }
                    activeSockets.add(client)
                    scope.launch {
                        try {
                            handleClient(client)
                        } catch (_: Exception) {
                            // Client disconnected or malformed socket I/O
                        } finally {
                            activeSockets.remove(client)
                            runCatching { client.close() }
                        }
                    }
                }
            } catch (e: Exception) {
                if (running.compareAndSet(true, false)) {
                    updateStatus(ServerStatus.Error(e.message ?: e.javaClass.simpleName))
                }
            } finally {
                synchronized(lifecycleLock) {
                    if (serverSocket === boundSocket) {
                        serverSocket = null
                    }
                }
                runCatching { boundSocket?.close() }
            }
        }
    }

    fun stop() {
        val wasRunning = running.getAndSet(false)
        val socketToClose = synchronized(lifecycleLock) {
            val s = serverSocket
            serverSocket = null
            s
        }
        runCatching { socketToClose?.close() }
        synchronized(activeSockets) {
            activeSockets.forEach { runCatching { it.close() } }
            activeSockets.clear()
        }
        updateStatus(ServerStatus.Stopped)
        if (wasRunning) {
            appendLog(TransferLogAction.SERVER_STOPPED, "")
        }
    }

    private fun bindWithFallback(preferredPort: Int): Pair<ServerSocket, Boolean> {
        val safeStart = preferredPort.coerceIn(1024, 65535)
        for (offset in 0..20) {
            val candidate = safeStart + offset
            if (candidate > 65535) break
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress(candidate))
                return ss to (offset > 0)
            } catch (_: IOException) {
                // Port busy, try next port
            }
        }
        val ephemeral = ServerSocket()
        ephemeral.reuseAddress = true
        ephemeral.bind(InetSocketAddress(0))
        return ephemeral to true
    }

    private sealed interface HeaderReadResult {
        data class Ok(val lines: List<String>) : HeaderReadResult
        data object TooLarge : HeaderReadResult
        data object Eof : HeaderReadResult
    }

    private fun handleClient(socket: Socket) {
        socket.soTimeout = SOCKET_TIMEOUT_MS
        val input = BufferedInputStream(socket.getInputStream(), STREAM_BUFFER_SIZE)
        val output = BufferedOutputStream(socket.getOutputStream(), STREAM_BUFFER_SIZE)

        val headerLines = when (val res = readHeaderLines(input)) {
            is HeaderReadResult.Ok -> res.lines
            HeaderReadResult.TooLarge -> {
                writeTextResponse(
                    output,
                    431,
                    "Request Header Fields Too Large",
                    "text/plain; charset=utf-8",
                    "Request Header Fields Too Large"
                )
                return
            }
            HeaderReadResult.Eof -> return
        }
        val request = LanBridgeUtils.parseHttpRequestHead(headerLines)
        if (request == null) {
            writeTextResponse(output, 400, "Bad Request", "text/plain; charset=utf-8", "Bad Request")
            return
        }

        val path = request.path
        if (path == "/" || path == "/index.html") {
            if (request.method != "GET" && request.method != "HEAD") {
                writeTextResponse(output, 405, "Method Not Allowed", "text/plain; charset=utf-8", "Method Not Allowed")
                return
            }
            val html = LanBridgeWebPage.render(appContext, pinEnabled)
            writeTextResponse(
                output = output,
                statusCode = 200,
                statusText = "OK",
                contentType = "text/html; charset=utf-8",
                body = if (request.method == "HEAD") "" else html,
                explicitContentLength = html.toByteArray(StandardCharsets.UTF_8).size.toLong()
            )
            return
        }

        if (!isAuthorized(request)) {
            val clientIp = socket.inetAddress?.hostAddress.orEmpty()
            appendLog(TransferLogAction.AUTH_FAILED, clientIp)
            writeJsonResponse(output, 401, "Unauthorized", """{"error":"unauthorized"}""")
            return
        }

        when {
            path == "/api/text" && request.method == "GET" -> {
                val escaped = LanBridgeUtils.escapeJson(_sharedText.value)
                writeJsonResponse(output, 200, "OK", """{"text":"$escaped"}""")
            }

            path == "/api/text" && request.method == "POST" -> {
                handlePostText(request, input, output)
            }

            path == "/api/files" && request.method == "GET" -> {
                refreshFileList()
                val itemsJson = _files.value.joinToString(",") { item ->
                    val nameEsc = LanBridgeUtils.escapeJson(item.name)
                    """{"name":"$nameEsc","size":${item.sizeBytes},"modified":${item.lastModifiedMs}}"""
                }
                writeJsonResponse(output, 200, "OK", """{"files":[$itemsJson]}""")
            }

            path == "/upload" && request.method == "POST" -> {
                handleUpload(request, input, output)
            }

            path.startsWith("/files/") && (request.method == "GET" || request.method == "HEAD") -> {
                val rawSegment = path.removePrefix("/files/")
                val decodedName = LanBridgeUtils.decodeUrlPathSegment(rawSegment)
                handleFileDownload(decodedName, request.method == "HEAD", output)
            }

            path.startsWith("/files/") && request.method == "DELETE" -> {
                val rawSegment = path.removePrefix("/files/")
                val decodedName = LanBridgeUtils.decodeUrlPathSegment(rawSegment)
                if (deleteFileByName(decodedName)) {
                    writeJsonResponse(output, 200, "OK", """{"deleted":true}""")
                } else {
                    writeJsonResponse(output, 404, "Not Found", """{"error":"not_found"}""")
                }
            }

            else -> {
                writeJsonResponse(output, 404, "Not Found", """{"error":"not_found"}""")
            }
        }
    }

    private fun isAuthorized(request: ParsedHttpRequest): Boolean {
        if (!pinEnabled) return true
        val supplied = request.headers["x-lanbridge-pin"]
            ?: request.queryParams["pin"]
            ?: ""
        return supplied == pinCode
    }

    private fun handlePostText(
        request: ParsedHttpRequest,
        input: InputStream,
        output: OutputStream
    ) {
        val contentLength = request.headers["content-length"]?.toLongOrNull()
        if (contentLength == null || contentLength < 0L) {
            writeJsonResponse(output, 411, "Length Required", """{"error":"length_required"}""")
            return
        }
        if (contentLength > MAX_TEXT_BYTES) {
            writeJsonResponse(output, 413, "Payload Too Large", """{"error":"payload_too_large"}""")
            return
        }
        sendContinueIfExpected(request, output)
        val bytes = readExactBytes(input, contentLength.toInt())
        if (bytes == null) {
            writeJsonResponse(output, 400, "Bad Request", """{"error":"incomplete_body"}""")
            return
        }
        val text = String(bytes, StandardCharsets.UTF_8)
        _sharedText.value = text
        appendLog(TransferLogAction.TEXT_RECEIVED, LanBridgeUtils.formatByteSize(contentLength))
        writeJsonResponse(output, 200, "OK", """{"ok":true,"bytes":$contentLength}""")
    }

    private fun handleUpload(
        request: ParsedHttpRequest,
        input: InputStream,
        output: OutputStream
    ) {
        val contentLength = request.headers["content-length"]?.toLongOrNull()
        if (contentLength == null || contentLength < 0L) {
            writeJsonResponse(output, 411, "Length Required", """{"error":"length_required"}""")
            return
        }
        if (contentLength > MAX_UPLOAD_BYTES) {
            writeJsonResponse(output, 413, "Payload Too Large", """{"error":"file_too_large"}""")
            return
        }

        val rawName = request.queryParams["name"]
            ?: request.headers["x-filename"]?.let { LanBridgeUtils.decodeQueryComponent(it) }
        val safeName = LanBridgeUtils.sanitizeFileName(rawName)
        if (safeName == null) {
            writeJsonResponse(output, 400, "Bad Request", """{"error":"invalid_filename"}""")
            return
        }

        val verifiedTarget = reserveUniqueTargetFile(safeName)
        if (verifiedTarget == null) {
            writeJsonResponse(output, 400, "Bad Request", """{"error":"invalid_path"}""")
            return
        }

        sendContinueIfExpected(request, output)

        val tempFile = File(storageDir, "${verifiedTarget.name}.${System.nanoTime()}.$TEMP_SUFFIX")
        try {
            var remaining = contentLength
            val buffer = ByteArray(STREAM_BUFFER_SIZE)
            FileOutputStream(tempFile).use { fileOut ->
                while (remaining > 0L) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = input.read(buffer, 0, toRead)
                    if (read <= 0) {
                        throw IOException("Unexpected EOF during upload")
                    }
                    fileOut.write(buffer, 0, read)
                    remaining -= read
                }
                fileOut.flush()
            }

            if (!tempFile.renameTo(verifiedTarget)) {
                tempFile.copyTo(verifiedTarget, overwrite = true)
                tempFile.delete()
            }

            refreshFileList()
            appendLog(
                TransferLogAction.FILE_UPLOADED,
                "${verifiedTarget.name} (${LanBridgeUtils.formatByteSize(contentLength)})"
            )
            val escapedName = LanBridgeUtils.escapeJson(verifiedTarget.name)
            writeJsonResponse(output, 200, "OK", """{"name":"$escapedName","size":$contentLength}""")
        } catch (_: IOException) {
            tempFile.delete()
            verifiedTarget.delete()
            writeJsonResponse(output, 500, "Internal Server Error", """{"error":"upload_failed"}""")
        }
    }

    private fun sendContinueIfExpected(request: ParsedHttpRequest, output: OutputStream) {
        if (request.headers["expect"]?.equals("100-continue", ignoreCase = true) == true) {
            output.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.flush()
        }
    }

    private fun handleFileDownload(
        decodedName: String,
        headOnly: Boolean,
        output: OutputStream
    ) {
        val safeFile = LanBridgeUtils.resolveSafeFile(storageDir, decodedName)
        if (safeFile == null || !safeFile.exists() || !safeFile.isFile) {
            writeJsonResponse(output, 404, "Not Found", """{"error":"not_found"}""")
            return
        }

        val length = safeFile.length()
        val mime = LanBridgeUtils.guessMimeType(safeFile.name)
        val asciiFallback = safeFile.name.map { if (it.code in 0x20..0x7E && it != '"' && it != '\\') it else '_' }.joinToString("")
        val utf8Encoded = LanBridgeUtils.encodeUrlPathSegment(safeFile.name)

        val headers = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: ").append(mime).append("\r\n")
            append("Content-Length: ").append(length).append("\r\n")
            append("Content-Disposition: attachment; filename=\"").append(asciiFallback)
                .append("\"; filename*=UTF-8''").append(utf8Encoded).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(StandardCharsets.US_ASCII))
        if (!headOnly) {
            FileInputStream(safeFile).use { fileIn ->
                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                while (true) {
                    val read = fileIn.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
            }
            appendLog(
                TransferLogAction.FILE_DOWNLOADED,
                "${safeFile.name} (${LanBridgeUtils.formatByteSize(length)})"
            )
        }
        output.flush()
    }

    private sealed interface LineReadResult {
        data class Line(val text: String) : LineReadResult
        data object TooLong : LineReadResult
        data object Eof : LineReadResult
    }

    private fun readHeaderLines(input: InputStream): HeaderReadResult {
        val lines = ArrayList<String>(16)
        while (true) {
            when (val res = readAsciiLine(input)) {
                is LineReadResult.Line -> {
                    if (res.text.isEmpty()) {
                        return if (lines.isEmpty()) HeaderReadResult.Eof else HeaderReadResult.Ok(lines)
                    }
                    if (lines.size >= MAX_HEADER_LINES) {
                        return HeaderReadResult.TooLarge
                    }
                    lines.add(res.text)
                }
                LineReadResult.TooLong -> return HeaderReadResult.TooLarge
                LineReadResult.Eof -> {
                    return if (lines.isEmpty()) HeaderReadResult.Eof else HeaderReadResult.Ok(lines)
                }
            }
        }
    }

    private fun readAsciiLine(input: InputStream): LineReadResult {
        val out = ByteArrayOutputStream(128)
        var count = 0
        while (count < MAX_HEADER_LINE_LENGTH) {
            val b = input.read()
            if (b == -1) {
                return if (out.size() == 0) {
                    LineReadResult.Eof
                } else {
                    LineReadResult.Line(String(out.toByteArray(), StandardCharsets.ISO_8859_1))
                }
            }
            if (b == '\n'.code) {
                val bytes = out.toByteArray()
                val len = if (bytes.isNotEmpty() && bytes[bytes.lastIndex] == '\r'.code.toByte()) {
                    bytes.size - 1
                } else {
                    bytes.size
                }
                return LineReadResult.Line(String(bytes, 0, len, StandardCharsets.ISO_8859_1))
            }
            out.write(b)
            count++
        }
        return LineReadResult.TooLong
    }

    private fun readExactBytes(input: InputStream, length: Int): ByteArray? {
        val data = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(data, offset, length - offset)
            if (read <= 0) return null
            offset += read
        }
        return data
    }

    private fun writeJsonResponse(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        json: String
    ) {
        writeTextResponse(output, statusCode, statusText, "application/json; charset=utf-8", json)
    }

    private fun writeTextResponse(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        contentType: String,
        body: String,
        explicitContentLength: Long? = null
    ) {
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
        val contentLength = explicitContentLength ?: bodyBytes.size.toLong()
        val head = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(contentLength).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(head.toByteArray(StandardCharsets.US_ASCII))
        if (bodyBytes.isNotEmpty()) {
            output.write(bodyBytes)
        }
        output.flush()
    }

    private fun appendLog(action: TransferLogAction, detail: String) {
        val entry = TransferLogEntry(
            id = logIdGen.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            action = action,
            detail = detail
        )
        _logs.update { current ->
            val updated = ArrayList<TransferLogEntry>(minOf(current.size + 1, MAX_LOG_ENTRIES))
            updated.add(entry)
            for (i in 0 until minOf(current.size, MAX_LOG_ENTRIES - 1)) {
                updated.add(current[i])
            }
            updated
        }
    }

    companion object {
        private const val STORAGE_DIR_NAME = "lanbridge_files"
        private const val TEMP_SUFFIX = "lanbridge.tmp"
        private const val STREAM_BUFFER_SIZE = 16 * 1024
        private const val SOCKET_TIMEOUT_MS = 30_000
        private const val MAX_HEADER_LINES = 64
        private const val MAX_HEADER_LINE_LENGTH = 8 * 1024
        private const val MAX_TEXT_BYTES = 1024L * 1024L
        private const val MAX_UPLOAD_BYTES = 2L * 1024L * 1024L * 1024L
        private const val MAX_LOG_ENTRIES = 60
    }
}
