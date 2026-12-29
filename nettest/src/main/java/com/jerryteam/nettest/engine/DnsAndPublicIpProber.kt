package com.jerryteam.nettest.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URL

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

    data class Failure(val message: String) : PublicIpResult()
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
        var lastError = "Unavailable"
        for (endpoint in PUBLIC_IP_ENDPOINTS) {
            var conn: HttpURLConnection? = null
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
                        lastError = "Unexpected response from $endpoint"
                    }
                } else {
                    lastError = "HTTP $code from $endpoint"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.message ?: e.javaClass.simpleName
            } finally {
                conn?.disconnect()
            }
        }
        PublicIpResult.Failure(lastError)
    }
}
