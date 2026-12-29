package com.jerryteam.nettest.engine

import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

sealed class PingResult {
    data class Success(
        val host: String,
        val stats: PingStats,
        val rawOutput: String
    ) : PingResult()

    data class Failure(val message: String) : PingResult()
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

    data class Failure(val message: String) : HttpProbeResult()
}

object ConnectivityProber {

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

    suspend fun runPing(host: String, count: Int = 4): PingResult = withContext(Dispatchers.IO) {
        val safeCount = count.coerceIn(1, 10)
        var process: Process? = null
        val cancelHandle = coroutineContext.job.invokeOnCompletion { cause ->
            if (cause != null) destroyProcessCompat(process)
        }
        try {
            process = ProcessBuilder(
                "/system/bin/ping",
                "-c", safeCount.toString(),
                "-W", "2",
                host
            )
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
                PingResult.Failure("No output from ping")
            } else {
                val stats = NetTestFormatters.parsePingOutput(output, safeCount)
                PingResult.Success(host = host, stats = stats, rawOutput = output)
            }
        } catch (e: CancellationException) {
            destroyProcessCompat(process)
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            PingResult.Failure(e.message ?: e.javaClass.simpleName)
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
        val target = "$host:$port"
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
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", "JokerNetTest/1.0")
            }

            val code = connection.responseCode
            val ttfbMs = (System.nanoTime() - startNanos) / 1_000_000.0
            val message = connection.responseMessage.orEmpty()
            val contentType = connection.contentType
            val contentLength = connection.contentLengthLong
            val finalUrl = connection.url?.toString() ?: urlString

            val stream = if (code in 200..399) connection.inputStream else connection.errorStream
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
            HttpProbeResult.Failure(e.message ?: e.javaClass.simpleName)
        } finally {
            cancelHandle.dispose()
            connection?.disconnect()
        }
    }
}
