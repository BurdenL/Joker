package com.jerryteam.deviceinfo.collector

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import com.jerryteam.deviceinfo.R
import com.jerryteam.deviceinfo.model.DeviceInfoItem
import com.jerryteam.deviceinfo.model.DeviceInfoSection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface
import java.util.Locale
import java.util.TimeZone

object NetworkLocaleCollector {

    fun collect(context: Context): DeviceInfoSection {
        val items = buildList {
            addAll(collectNetwork(context))
            addAll(collectCarrier(context))
            addAll(collectLocaleAndTimeZone(context))
        }
        return DeviceInfoSection(
            id = "network_locale",
            title = context.getString(R.string.section_network_locale),
            items = items
        )
    }

    private fun collectNetwork(context: Context): List<DeviceInfoItem> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val capabilities = activeNetwork?.let { cm.getNetworkCapabilities(it) }

        val networkType = if (capabilities == null) {
            context.getString(R.string.network_none)
        } else {
            val transports = buildList {
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    add(context.getString(R.string.network_wifi))
                }
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                    add(context.getString(R.string.network_cellular))
                }
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    add(context.getString(R.string.network_ethernet))
                }
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    add(context.getString(R.string.network_vpn))
                }
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) {
                    add(context.getString(R.string.network_bluetooth))
                }
            }
            val typeLabel = if (transports.isEmpty()) {
                context.getString(R.string.network_other)
            } else {
                transports.joinToString(" + ")
            }
            val internetLabel = context.getString(
                when {
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ->
                        R.string.network_internet_validated
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ->
                        R.string.network_internet_connected
                    else -> R.string.network_internet_none
                }
            )
            "$typeLabel ($internetLabel)"
        }

        val none = context.getString(R.string.deviceinfo_value_none)
        val (ipv4List, ipv6List) = collectLocalIps()
        return listOf(
            DeviceInfoItem(context.getString(R.string.label_active_network), networkType),
            DeviceInfoItem(
                context.getString(R.string.label_local_ipv4),
                ipv4List.ifEmpty { listOf(none) }.joinToString(", ")
            ),
            DeviceInfoItem(
                context.getString(R.string.label_local_ipv6),
                ipv6List.ifEmpty { listOf(none) }.joinToString(", ")
            )
        )
    }

    private fun collectLocalIps(): Pair<List<String>, List<String>> {
        val ipv4 = mutableListOf<String>()
        val ipv6 = mutableListOf<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addresses = nif.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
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

    private fun collectCarrier(context: Context): List<DeviceInfoItem> {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return emptyList()
        val networkOp = runCatching { tm.networkOperatorName }.getOrNull().orEmpty().trim()
        val simOp = runCatching { tm.simOperatorName }.getOrNull().orEmpty().trim()
        val carrier = when {
            networkOp.isNotEmpty() -> networkOp
            simOp.isNotEmpty() -> simOp
            else -> context.getString(R.string.carrier_none)
        }
        return listOf(DeviceInfoItem(context.getString(R.string.label_carrier), carrier))
    }

    private fun collectLocaleAndTimeZone(context: Context): List<DeviceInfoItem> {
        val locale = Locale.getDefault()
        val tz = TimeZone.getDefault()
        val offsetStr = formatUtcOffset(tz.getOffset(System.currentTimeMillis()))
        return listOf(
            DeviceInfoItem(
                context.getString(R.string.label_system_locale),
                "${locale.toLanguageTag()} (${locale.displayName})"
            ),
            DeviceInfoItem(
                context.getString(R.string.label_timezone),
                "${tz.id} ($offsetStr)"
            )
        )
    }

    internal fun formatUtcOffset(offsetMillis: Int): String {
        val totalMinutes = offsetMillis / 60_000
        val sign = if (totalMinutes < 0) "-" else "+"
        val absMinutes = kotlin.math.abs(totalMinutes)
        val hours = absMinutes / 60
        val minutes = absMinutes % 60
        return if (minutes == 0) {
            "UTC$sign$hours"
        } else {
            String.format(Locale.US, "UTC%s%02d:%02d", sign, hours, minutes)
        }
    }
}
