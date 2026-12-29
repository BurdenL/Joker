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

data class SpeedProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val currentBytesPerSec: Double = 0.0,
    val averageBytesPerSec: Double = 0.0,
    val peakBytesPerSec: Double = 0.0,
    val elapsedMs: Long = 0L
)

sealed class SpeedTestOutcome {
    data class Completed(val finalProgress: SpeedProgress) : SpeedTestOutcome()
    data class Cancelled(val lastProgress: SpeedProgress) : SpeedTestOutcome()
    data class Failed(val message: String, val lastProgress: SpeedProgress) : SpeedTestOutcome()
}

object DownloadSpeedTester {

    const val PRESET_URL_10MB = "https://speed.cloudflare.com/__down?bytes=10485760"
    const val PRESET_URL_25MB = "https://speed.cloudflare.com/__down?bytes=26214400"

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
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", "JokerNetTest/1.0")
                setRequestProperty("Accept-Encoding", "identity")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext SpeedTestOutcome.Failed(
                    message = "HTTP $code ${connection.responseMessage.orEmpty()}".trim(),
                    lastProgress = lastProgress
                )
            }

            val totalBytes = connection.contentLengthLong
            val buffer = ByteArray(16_384)
            val startNanos = System.nanoTime()
            var windowStartNanos = startNanos
            var windowBytes = 0L
            var totalDownloaded = 0L
            var peakBps = 0.0

            connection.inputStream.use { input ->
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
                message = e.message ?: e.javaClass.simpleName,
                lastProgress = lastProgress
            )
        } finally {
            cancelHandle.dispose()
            connection?.disconnect()
        }
    }
}
