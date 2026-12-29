package com.jerryteam.nettest.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.jerryteam.nettest.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

data class EnvItem(
    val key: String,
    val value: String
)

object NetworkEnvironmentCollector {

    suspend fun collect(context: Context): List<EnvItem> = withContext(Dispatchers.IO) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }

        val none = context.getString(R.string.nettest_value_none)
        val yes = context.getString(R.string.nettest_value_yes)
        val no = context.getString(R.string.nettest_value_no)

        val networkType = if (caps == null) {
            context.getString(R.string.net_disconnected)
        } else {
            val transports = buildList {
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add(context.getString(R.string.net_wifi))
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add(context.getString(R.string.net_cellular))
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add(context.getString(R.string.net_ethernet))
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add(context.getString(R.string.net_vpn))
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) add(context.getString(R.string.net_bluetooth))
            }
            if (transports.isEmpty()) context.getString(R.string.net_other) else transports.joinToString(" + ")
        }

        val internetStatus = when {
            caps == null -> context.getString(R.string.net_disconnected)
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ->
                context.getString(R.string.net_cap_validated)
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ->
                context.getString(R.string.net_cap_internet)
            else -> context.getString(R.string.net_cap_none)
        }

        val isMetered = cm.isActiveNetworkMetered
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

        val bandwidth = if (caps != null) {
            context.getString(
                R.string.env_bandwidth_format,
                NetTestFormatters.formatBandwidthKbps(caps.linkDownstreamBandwidthKbps),
                NetTestFormatters.formatBandwidthKbps(caps.linkUpstreamBandwidthKbps)
            )
        } else {
            none
        }

        val iface = linkProps?.interfaceName?.takeIf { it.isNotBlank() } ?: none

        val linkIpv4 = linkProps?.linkAddresses
            ?.mapNotNull { it.address as? Inet4Address }
            ?.mapNotNull { it.hostAddress }
            .orEmpty()
        val linkIpv6 = linkProps?.linkAddresses
            ?.mapNotNull { it.address as? Inet6Address }
            ?.filterNot { it.isLinkLocalAddress }
            ?.mapNotNull { it.hostAddress?.substringBefore('%') }
            .orEmpty()

        val (fallbackIpv4, fallbackIpv6) = collectFallbackIps()
        val ipv4List = (linkIpv4 + fallbackIpv4).distinct()
        val ipv6List = (linkIpv6 + fallbackIpv6).distinct()

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress?.substringBefore('%') }
            ?.distinct()
            .orEmpty()

        val gateways = linkProps?.routes
            ?.filter { it.isDefaultRoute }
            ?.mapNotNull { it.gateway?.hostAddress?.substringBefore('%') }
            ?.filterNot { it == "0.0.0.0" || it == "::" }
            ?.distinct()
            .orEmpty()

        val proxyInfo = linkProps?.httpProxy
        val proxyText = when {
            proxyInfo != null && !proxyInfo.host.isNullOrBlank() -> "${proxyInfo.host}:${proxyInfo.port}"
            else -> {
                val sysHost = System.getProperty("http.proxyHost")?.trim().orEmpty()
                val sysPort = System.getProperty("http.proxyPort")?.trim().orEmpty()
                if (sysHost.isNotEmpty()) {
                    if (sysPort.isNotEmpty()) "$sysHost:$sysPort" else sysHost
                } else {
                    context.getString(R.string.env_proxy_none)
                }
            }
        }

        listOf(
            EnvItem(context.getString(R.string.env_active_network), networkType),
            EnvItem(context.getString(R.string.env_internet_status), internetStatus),
            EnvItem(context.getString(R.string.env_metered), if (isMetered) yes else no),
            EnvItem(
                context.getString(R.string.env_vpn_status),
                context.getString(if (isVpn) R.string.env_vpn_active else R.string.env_vpn_inactive)
            ),
            EnvItem(context.getString(R.string.env_interface), iface),
            EnvItem(context.getString(R.string.env_bandwidth), bandwidth),
            EnvItem(context.getString(R.string.env_local_ipv4), ipv4List.ifEmpty { listOf(none) }.joinToString(", ")),
            EnvItem(context.getString(R.string.env_local_ipv6), ipv6List.ifEmpty { listOf(none) }.joinToString(", ")),
            EnvItem(context.getString(R.string.env_dns_servers), dnsServers.ifEmpty { listOf(none) }.joinToString(", ")),
            EnvItem(context.getString(R.string.env_gateways), gateways.ifEmpty { listOf(none) }.joinToString(", ")),
            EnvItem(context.getString(R.string.env_proxy), proxyText)
        )
    }

    private fun collectFallbackIps(): Pair<List<String>, List<String>> {
        val ipv4 = mutableListOf<String>()
        val ipv6 = mutableListOf<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr.isLoopbackAddress) continue
                    val host = addr.hostAddress?.substringBefore('%') ?: continue
                    when (addr) {
                        is Inet4Address -> ipv4.add(host)
                        is Inet6Address -> if (!addr.isLinkLocalAddress) ipv6.add(host)
                    }
                }
            }
        }
        return ipv4.distinct() to ipv6.distinct()
    }
}
