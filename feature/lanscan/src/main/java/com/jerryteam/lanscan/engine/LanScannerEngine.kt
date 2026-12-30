package com.jerryteam.lanscan.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

data class LocalLanInfo(
    val ipAddress: String,
    val subnetPrefix: String,
    val localOctet: Int,
    val interfaceName: String
)

data class LanHostResult(
    val ip: String,
    val lastOctet: Int,
    val hostname: String?,
    val latencyMs: Long,
    val openPorts: List<Int>,
    val isLocalDevice: Boolean
)

data class LanScanProgress(
    val scanned: Int,
    val total: Int = 254
)

data class PortScanResult(
    val host: String,
    val port: Int,
    val latencyMs: Long,
    val serviceName: String
)

data class PortScanProgress(
    val scanned: Int,
    val total: Int
)

object LanScannerEngine {

    private const val CONCURRENCY_LIMIT = 32
    private const val ICMP_TIMEOUT_MS = 280
    private const val FAST_TCP_TIMEOUT_MS = 180
    private const val PORT_SCAN_TIMEOUT_MS = 400
    private const val HOSTNAME_TIMEOUT_MS = 250L

    private val reverseDnsExecutor = Executors.newFixedThreadPool(4) { runnable ->
        Thread(runnable, "lanscan-rdns").apply { isDaemon = true }
    }

    fun detectLocalLanInfo(context: Context): LocalLanInfo? {
        detectFromConnectivityManager(context)?.let { return it }
        return detectFromNetworkInterfaces()
    }

    private fun detectFromConnectivityManager(context: Context): LocalLanInfo? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val activeNetwork = cm.activeNetwork ?: return null
        val capabilities = cm.getNetworkCapabilities(activeNetwork)
        val isLanTransport = capabilities == null ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val linkProperties = cm.getLinkProperties(activeNetwork) ?: return null
        val interfaceName = linkProperties.interfaceName.orEmpty()

        val ipv4Candidates = linkProperties.linkAddresses
            .mapNotNull { it.address as? Inet4Address }
            .filter { !it.isLoopbackAddress }
            .mapNotNull { it.hostAddress }

        val preferred = (ipv4Candidates.firstOrNull { LanScanUtils.isPrivateLanIpv4(it) }
            ?: if (isLanTransport) ipv4Candidates.firstOrNull() else null)
            ?: return null

        val subnet = LanScanUtils.parseSubnet24(preferred) ?: return null
        return LocalLanInfo(
            ipAddress = subnet.localIp,
            subnetPrefix = subnet.prefix,
            localOctet = subnet.localOctet,
            interfaceName = interfaceName.ifBlank { "lan" }
        )
    }

    private fun detectFromNetworkInterfaces(): LocalLanInfo? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }
            .getOrNull()
            .orEmpty()

        var fallback: LocalLanInfo? = null
        for (iface in interfaces) {
            val isUp = runCatching { iface.isUp && !iface.isLoopback }.getOrDefault(false)
            if (!isUp) continue
            val name = iface.name.orEmpty()
            val addresses = runCatching { iface.inetAddresses.toList() }.getOrNull().orEmpty()
            for (addr in addresses) {
                if (addr !is Inet4Address || addr.isLoopbackAddress) continue
                val hostIp = addr.hostAddress ?: continue
                val subnet = LanScanUtils.parseSubnet24(hostIp) ?: continue
                val info = LocalLanInfo(
                    ipAddress = subnet.localIp,
                    subnetPrefix = subnet.prefix,
                    localOctet = subnet.localOctet,
                    interfaceName = name.ifBlank { "lan" }
                )
                val looksLikeLanIface = name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("en")
                if (looksLikeLanIface && LanScanUtils.isPrivateLanIpv4(hostIp)) {
                    return info
                }
                if (fallback == null && LanScanUtils.isPrivateLanIpv4(hostIp)) {
                    fallback = info
                }
            }
        }
        return fallback
    }

    suspend fun scanLanSubnet(
        subnetPrefix: String,
        localIp: String?,
        onProgress: suspend (LanScanProgress) -> Unit,
        onHostFound: suspend (LanHostResult) -> Unit
    ) = withContext(Dispatchers.IO) {
        val semaphore = Semaphore(CONCURRENCY_LIMIT)
        val scannedCounter = AtomicInteger(0)
        val total = 254

        coroutineScope {
            val jobs = (1..254).map { octet ->
                val ip = "$subnetPrefix.$octet"
                async {
                    semaphore.withPermit {
                        coroutineContext.ensureActive()
                        val result = probeLanHost(
                            ip = ip,
                            octet = octet,
                            isLocalDevice = ip == localIp
                        )
                        if (result != null) {
                            onHostFound(result)
                        }
                        val scanned = scannedCounter.incrementAndGet()
                        onProgress(LanScanProgress(scanned = scanned, total = total))
                    }
                }
            }
            jobs.awaitAll()
        }
    }

    private suspend fun probeLanHost(
        ip: String,
        octet: Int,
        isLocalDevice: Boolean
    ): LanHostResult? = coroutineScope {
        val startNanos = System.nanoTime()
        val address = runCatching { InetAddress.getByName(ip) }.getOrNull() ?: return@coroutineScope null

        val icmpDeferred = async {
            runCatching { address.isReachable(ICMP_TIMEOUT_MS) }.getOrDefault(false)
        }
        val portDeferreds = LanScanUtils.FAST_DISCOVERY_PORTS.map { port ->
            async {
                val open = tryTcpConnect(address, port, FAST_TCP_TIMEOUT_MS) != null
                if (open) port else null
            }
        }

        val icmpReachable = icmpDeferred.await()
        val openPorts = portDeferreds.awaitAll().filterNotNull().sorted()

        if (!icmpReachable && openPorts.isEmpty() && !isLocalDevice) {
            return@coroutineScope null
        }

        val latencyMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
        val hostname = resolveHostnameWithTimeout(address, ip)

        LanHostResult(
            ip = ip,
            lastOctet = octet,
            hostname = hostname,
            latencyMs = latencyMs,
            openPorts = openPorts,
            isLocalDevice = isLocalDevice
        )
    }

    private fun resolveHostnameWithTimeout(address: InetAddress, ip: String): String? {
        val future = runCatching {
            reverseDnsExecutor.submit<String?> {
                val resolved = runCatching { address.canonicalHostName }.getOrNull()
                if (!resolved.isNullOrBlank() && resolved != ip) resolved else null
            }
        }.getOrNull() ?: return null
        return try {
            future.get(HOSTNAME_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {
            future.cancel(true)
            null
        }
    }

    suspend fun scanPorts(
        host: String,
        ports: List<Int>,
        timeoutMs: Int = PORT_SCAN_TIMEOUT_MS,
        onProgress: suspend (PortScanProgress) -> Unit,
        onPortOpen: suspend (PortScanResult) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val address = runCatching { InetAddress.getByName(host) }.getOrNull()
            ?: return@withContext false

        val semaphore = Semaphore(CONCURRENCY_LIMIT)
        val scannedCounter = AtomicInteger(0)
        val total = ports.size

        coroutineScope {
            val jobs = ports.map { port ->
                async {
                    semaphore.withPermit {
                        coroutineContext.ensureActive()
                        val latency = tryTcpConnect(address, port, timeoutMs)
                        if (latency != null) {
                            onPortOpen(
                                PortScanResult(
                                    host = host,
                                    port = port,
                                    latencyMs = latency,
                                    serviceName = LanScanUtils.serviceNameForPort(port)
                                )
                            )
                        }
                        val scanned = scannedCounter.incrementAndGet()
                        onProgress(PortScanProgress(scanned = scanned, total = total))
                    }
                }
            }
            jobs.awaitAll()
        }
        true
    }

    private fun tryTcpConnect(address: InetAddress, port: Int, timeoutMs: Int): Long? {
        val socket = Socket()
        return try {
            val startNanos = System.nanoTime()
            socket.connect(InetSocketAddress(address, port), timeoutMs)
            ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket.close() }
        }
    }
}
