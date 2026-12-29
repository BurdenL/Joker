package com.jerryteam.nettest.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class SpeedProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val currentBytesPerSec: Double = 0.0,
    val averageBytesPerSec: Double = 0.0,
    val peakBytesPerSec: Double = 0.0,
    val elapsedMs: Long = 0L
)

enum class SpeedTestFailureReason {
    HTTP_ERROR,
    TOO_MANY_REDIRECTS,
    INVALID_REDIRECT,
    EXCEPTION
}

sealed class SpeedTestOutcome {
    data class Completed(val finalProgress: SpeedProgress) : SpeedTestOutcome()
    data class Cancelled(val lastProgress: SpeedProgress) : SpeedTestOutcome()
    data class Failed(
        val reason: SpeedTestFailureReason,
        val lastProgress: SpeedProgress,
        val httpCode: Int = 0,
        val detail: String = ""
    ) : SpeedTestOutcome()
}

object DownloadSpeedTester {

    const val PRESET_URL_10MB = "https://speed.cloudflare.com/__down?bytes=10485760"
    const val PRESET_URL_25MB = "https://speed.cloudflare.com/__down?bytes=26214400"
    private const val MAX_REDIRECTS = 5
    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

    suspend fun runDownloadTest(
        urlString: String,
        connectTimeoutMs: Int = 10_000,
        readTimeoutMs: Int = 15_000,
        onProgress: (SpeedProgress) -> Unit
    ): SpeedTestOutcome = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        var lastProgress = SpeedProgress()
        val cancelHandle = coroutineContext.job.invokeOnCompletion { cause ->
            if (cause != null) runCatching { connection?.disconnect() }
        }
        try {
            var currentUrl = urlString
            var redirects = 0
            var code: Int

            while (true) {
                coroutineContext.ensureActive()
                connection?.disconnect()
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("User-Agent", "JokerNetTest/1.0")
                    setRequestProperty("Accept-Encoding", "identity")
                }

                code = connection.responseCode
                if (code in REDIRECT_CODES) {
                    val location = connection.getHeaderField("Location")
                    if (location.isNullOrBlank()) break
                    if (redirects >= MAX_REDIRECTS) {
                        return@withContext SpeedTestOutcome.Failed(
                            reason = SpeedTestFailureReason.TOO_MANY_REDIRECTS,
                            lastProgress = lastProgress
                        )
                    }
                    val resolved = runCatching { URL(URL(currentUrl), location) }.getOrNull()
                    val scheme = resolved?.protocol?.lowercase(Locale.ROOT)
                    if (resolved == null || (scheme != "http" && scheme != "https")) {
                        return@withContext SpeedTestOutcome.Failed(
                            reason = SpeedTestFailureReason.INVALID_REDIRECT,
                            lastProgress = lastProgress,
                            detail = location
                        )
                    }
                    currentUrl = resolved.toString()
                    redirects++
                } else {
                    break
                }
            }

            val finalConn = connection!!
            if (code !in 200..299) {
                return@withContext SpeedTestOutcome.Failed(
                    reason = SpeedTestFailureReason.HTTP_ERROR,
                    lastProgress = lastProgress,
                    httpCode = code,
                    detail = finalConn.responseMessage.orEmpty()
                )
            }

            val totalBytes = finalConn.contentLengthLong
            val buffer = ByteArray(16_384)
            val startNanos = System.nanoTime()
            var windowStartNanos = startNanos
            var windowBytes = 0L
            var totalDownloaded = 0L
            var peakBps = 0.0

            finalConn.inputStream.use { input ->
                while (currentCoroutineContext().isActive) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    totalDownloaded += read
                    windowBytes += read

                    val nowNanos = System.nanoTime()
                    val windowElapsedNanos = nowNanos - windowStartNanos
                    if (windowElapsedNanos >= 250_000_000L) {
                        val currentBps = windowBytes / (windowElapsedNanos / 1_000_000_000.0)
                        val totalElapsedSec = ((nowNanos - startNanos) / 1_000_000_000.0).coerceAtLeast(0.001)
                        val avgBps = totalDownloaded / totalElapsedSec
                        if (currentBps > peakBps) peakBps = currentBps

                        lastProgress = SpeedProgress(
                            downloadedBytes = totalDownloaded,
                            totalBytes = totalBytes,
                            currentBytesPerSec = currentBps,
                            averageBytesPerSec = avgBps,
                            peakBytesPerSec = peakBps,
                            elapsedMs = (nowNanos - startNanos) / 1_000_000L
                        )
                        withContext(Dispatchers.Main) {
                            onProgress(lastProgress)
                        }
                        windowStartNanos = nowNanos
                        windowBytes = 0L
                    }
                }
            }

            val endNanos = System.nanoTime()
            val totalElapsedSec = ((endNanos - startNanos) / 1_000_000_000.0).coerceAtLeast(0.001)
            val finalAvgBps = totalDownloaded / totalElapsedSec
            if (finalAvgBps > peakBps) peakBps = finalAvgBps

            lastProgress = SpeedProgress(
                downloadedBytes = totalDownloaded,
                totalBytes = totalBytes,
                currentBytesPerSec = finalAvgBps,
                averageBytesPerSec = finalAvgBps,
                peakBytesPerSec = peakBps,
                elapsedMs = (endNanos - startNanos) / 1_000_000L
            )
            withContext(Dispatchers.Main) {
                onProgress(lastProgress)
            }

            coroutineContext.ensureActive()
            SpeedTestOutcome.Completed(lastProgress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            SpeedTestOutcome.Failed(
                reason = SpeedTestFailureReason.EXCEPTION,
                lastProgress = lastProgress,
                detail = e.message ?: e.javaClass.simpleName
            )
        } finally {
            cancelHandle.dispose()
            connection?.disconnect()
        }
    }
}
