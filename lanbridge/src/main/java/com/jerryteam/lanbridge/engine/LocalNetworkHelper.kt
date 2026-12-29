package com.jerryteam.lanbridge.engine

import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

object LocalNetworkHelper {

    fun findLocalIpv4Address(): String? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull()
            ?: return null

        var fallbackSiteLocal: String? = null
        var fallbackAny: String? = null

        while (interfaces.hasMoreElements()) {
            val netIf = interfaces.nextElement()
            val isUp = runCatching { netIf.isUp && !netIf.isLoopback }.getOrDefault(false)
            if (!isUp) continue

            val name = netIf.name.orEmpty().lowercase(Locale.US)
            val isPreferredWifiOrEth = name.startsWith("wlan") ||
                name.startsWith("eth") ||
                name.startsWith("en") ||
                name.startsWith("ap") ||
                name.startsWith("swlan")

            val addresses = netIf.inetAddresses
            while (addresses.hasMoreElements()) {
                val addr = addresses.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    val host = addr.hostAddress ?: continue
                    if (isPreferredWifiOrEth && addr.isSiteLocalAddress) {
                        return host
                    }
                    if (addr.isSiteLocalAddress && fallbackSiteLocal == null) {
                        fallbackSiteLocal = host
                    }
                    if (fallbackAny == null) {
                        fallbackAny = host
                    }
                }
            }
        }
        return fallbackSiteLocal ?: fallbackAny
    }
}
