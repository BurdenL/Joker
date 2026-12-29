package com.jerryteam.nettest.engine

import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.Locale

enum class PingFailureReason {
    NO_OUTPUT,
    EXCEPTION
}

enum class HttpFailureReason {
    TOO_MANY_REDIRECTS,
    INVALID_REDIRECT,
    EXCEPTION
}

sealed class PingResult {
    data class Success(
        val host: String,
        val stats: PingStats,
        val rawOutput: String
    ) : PingResult()

    data class Failure(
        val reason: PingFailureReason,
        val detail: String = ""
    ) : PingResult()
}

sealed class TcpProbeResult {
    data class Success(
        val target: String,
        val latencyMs: Double
    ) : TcpProbeResult()

    data class Failure(
        val target: String,
        val message: String
    ) : TcpProbeResult()
}

sealed class HttpProbeResult {
    data class Success(
        val statusCode: Int,
        val responseMessage: String,
        val ttfbMs: Double,
        val totalMs: Double,
        val finalUrl: String,
        val contentType: String?,
        val contentLength: Long
    ) : HttpProbeResult()

    data class Failure(
        val reason: HttpFailureReason,
        val detail: String = ""
    ) : HttpProbeResult()
}

object ConnectivityProber {

    private const val MAX_REDIRECTS = 5
    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

    private fun destroyProcessCompat(process: Process?) {
        if (process == null) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.destroyForcibly()
            } else {
                process.destroy()
            }
        }
    }

    private fun buildPingCommand(host: String, safeCount: Int): List<String> {
        val isIpv6 = host.contains(':')
        return if (isIpv6) {
            if (File("/system/bin/ping6").canExecute()) {
                listOf("/system/bin/ping6", "-c", safeCount.toString(), "-W", "2", host)
            } else {
                listOf("/system/bin/ping", "-6", "-c", safeCount.toString(), "-W", "2", host)
            }
        } else {
            listOf("/system/bin/ping", "-c", safeCount.toString(), "-W", "2", host)
        }
    }

    suspend fun runPing(host: String, count: Int = 4): PingResult = withContext(Dispatchers.IO) {
        val safeCount = count.coerceIn(1, 10)
        var process: Process? = null
        val cancelHandle = coroutineContext.job.invokeOnCompletion { cause ->
            if (cause != null) destroyProcessCompat(process)
        }
        try {
            process = ProcessBuilder(buildPingCommand(host, safeCount))
                .redirectErrorStream(true)
                .start()

            coroutineContext.ensureActive()

            val output = buildString {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        coroutineContext.ensureActive()
                        appendLine(line)
                        line = reader.readLine()
                    }
                }
            }.trim()

            process.waitFor()
            coroutineContext.ensureActive()

            if (output.isBlank()) {
                PingResult.Failure(PingFailureReason.NO_OUTPUT)
            } else {
                val stats = NetTestFormatters.parsePingOutput(output, safeCount)
                PingResult.Success(host = host, stats = stats, rawOutput = output)
            }
        } catch (e: CancellationException) {
            destroyProcessCompat(process)
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            PingResult.Failure(PingFailureReason.EXCEPTION, e.message ?: e.javaClass.simpleName)
        } finally {
            cancelHandle.dispose()
            destroyProcessCompat(process)
        }
    }

    suspend fun probeTcp(
        host: String,
        port: Int,
        timeoutMs: Int = 5_000
    ): TcpProbeResult = withContext(Dispatchers.IO) {
        val target = if (host.contains(':')) "[$host]:$port" else "$host:$port"
        val socket = Socket()
        val cancelHandle = coroutineContext.job.invokeOnCompletion { cause ->
            if (cause != null) runCatching { socket.close() }
        }
        try {
            val startNanos = System.nanoTime()
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
            TcpProbeResult.Success(target = target, latencyMs = elapsedMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            TcpProbeResult.Failure(target = target, message = e.message ?: e.javaClass.simpleName)
        } finally {
            cancelHandle.dispose()
            runCatching { socket.close() }
        }
    }

    suspend fun probeHttp(
        urlString: String,
        timeoutMs: Int = 10_000
    ): HttpProbeResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        val cancelHandle = coroutineContext.job.invokeOnCompletion { cause ->
            if (cause != null) runCatching { connection?.disconnect() }
        }
        try {
            val startNanos = System.nanoTime()
            var currentUrl = urlString
            var redirects = 0
            var code: Int

            while (true) {
                coroutineContext.ensureActive()
                connection?.disconnect()
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("User-Agent", "JokerNetTest/1.0")
                }

                code = connection.responseCode
                if (code in REDIRECT_CODES) {
                    val location = connection.getHeaderField("Location")
                    if (location.isNullOrBlank()) break
                    if (redirects >= MAX_REDIRECTS) {
                        return@withContext HttpProbeResult.Failure(HttpFailureReason.TOO_MANY_REDIRECTS)
                    }
                    val resolved = runCatching { URL(URL(currentUrl), location) }.getOrNull()
                    val scheme = resolved?.protocol?.lowercase(Locale.ROOT)
                    if (resolved == null || (scheme != "http" && scheme != "https")) {
                        return@withContext HttpProbeResult.Failure(HttpFailureReason.INVALID_REDIRECT, location)
                    }
                    currentUrl = resolved.toString()
                    redirects++
                } else {
                    break
                }
            }

            val finalConn = connection!!
            val ttfbMs = (System.nanoTime() - startNanos) / 1_000_000.0
            val message = finalConn.responseMessage.orEmpty()
            val contentType = finalConn.contentType
            val contentLength = finalConn.contentLengthLong
            val finalUrl = finalConn.url?.toString() ?: currentUrl

            val stream = if (code in 200..399) finalConn.inputStream else finalConn.errorStream
            if (stream != null) {
                stream.use { input ->
                    val buffer = ByteArray(8192)
                    var readTotal = 0
                    while (readTotal < 65_536) {
                        coroutineContext.ensureActive()
                        val n = input.read(buffer)
                        if (n <= 0) break
                        readTotal += n
                    }
                }
            }
            val totalMs = (System.nanoTime() - startNanos) / 1_000_000.0

            HttpProbeResult.Success(
                statusCode = code,
                responseMessage = message,
                ttfbMs = ttfbMs,
                totalMs = totalMs,
                finalUrl = finalUrl,
                contentType = contentType,
                contentLength = contentLength
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            HttpProbeResult.Failure(HttpFailureReason.EXCEPTION, e.message ?: e.javaClass.simpleName)
        } finally {
            cancelHandle.dispose()
            connection?.disconnect()
        }
    }
}
