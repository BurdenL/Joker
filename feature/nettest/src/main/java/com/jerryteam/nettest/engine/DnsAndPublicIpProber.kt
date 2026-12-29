package com.jerryteam.nettest.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URL

enum class PublicIpFailureReason {
    UNAVAILABLE,
    UNEXPECTED_RESPONSE,
    HTTP_ERROR,
    EXCEPTION
}

sealed class DnsLookupResult {
    data class Success(
        val domain: String,
        val latencyMs: Double,
        val ipv4: List<String>,
        val ipv6: List<String>
    ) : DnsLookupResult()

    data class Failure(val message: String) : DnsLookupResult()
}

sealed class PublicIpResult {
    data class Success(
        val ip: String,
        val endpoint: String,
        val latencyMs: Double
    ) : PublicIpResult()

    data class Failure(
        val reason: PublicIpFailureReason,
        val endpoint: String = "",
        val httpCode: Int = 0,
        val detail: String = ""
    ) : PublicIpResult()
}

object DnsAndPublicIpProber {

    private val PUBLIC_IP_ENDPOINTS = listOf(
        "https://api.ipify.org",
        "https://ifconfig.me/ip",
        "https://icanhazip.com"
    )

    private val IP_TEXT_PATTERN = Regex("^[0-9a-fA-F:.]{3,45}$")

    suspend fun resolveDns(domain: String): DnsLookupResult = withContext(Dispatchers.IO) {
        try {
            val startNanos = System.nanoTime()
            val addresses = InetAddress.getAllByName(domain)
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000.0

            val ipv4 = addresses.filterIsInstance<Inet4Address>()
                .mapNotNull { it.hostAddress }
                .distinct()
            val ipv6 = addresses.filterIsInstance<Inet6Address>()
                .mapNotNull { it.hostAddress?.substringBefore('%') }
                .distinct()

            DnsLookupResult.Success(
                domain = domain,
                latencyMs = latencyMs,
                ipv4 = ipv4,
                ipv6 = ipv6
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DnsLookupResult.Failure(e.message ?: e.javaClass.simpleName)
        }
    }

    suspend fun detectPublicIp(timeoutMs: Int = 5_000): PublicIpResult = withContext(Dispatchers.IO) {
        var lastFailure = PublicIpResult.Failure(PublicIpFailureReason.UNAVAILABLE)
        for (endpoint in PUBLIC_IP_ENDPOINTS) {
            coroutineContext.ensureActive()
            var conn: HttpURLConnection? = null
            val cancelHandle = coroutineContext.job.invokeOnCompletion { cause ->
                if (cause != null) runCatching { conn?.disconnect() }
            }
            try {
                val startNanos = System.nanoTime()
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    useCaches = false
                    setRequestProperty("User-Agent", "JokerNetTest/1.0")
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }.trim()
                    val latencyMs = (System.nanoTime() - startNanos) / 1_000_000.0
                    if (IP_TEXT_PATTERN.matches(body)) {
                        return@withContext PublicIpResult.Success(
                            ip = body,
                            endpoint = endpoint,
                            latencyMs = latencyMs
                        )
                    } else {
                        lastFailure = PublicIpResult.Failure(
                            reason = PublicIpFailureReason.UNEXPECTED_RESPONSE,
                            endpoint = endpoint
                        )
                    }
                } else {
                    lastFailure = PublicIpResult.Failure(
                        reason = PublicIpFailureReason.HTTP_ERROR,
                        endpoint = endpoint,
                        httpCode = code
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                coroutineContext.ensureActive()
                lastFailure = PublicIpResult.Failure(
                    reason = PublicIpFailureReason.EXCEPTION,
                    endpoint = endpoint,
                    detail = e.message ?: e.javaClass.simpleName
                )
            } finally {
                cancelHandle.dispose()
                conn?.disconnect()
            }
        }
        lastFailure
    }
}
