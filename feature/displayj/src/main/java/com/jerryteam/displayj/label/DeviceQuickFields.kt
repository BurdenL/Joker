package com.jerryteam.displayj.label

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

/**
 * Zero-permission helpers for populating common device identity fields into labels.
 */
object DeviceQuickFields {

    fun deviceModel(): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        if (manufacturer.isEmpty()) return model
        if (model.isEmpty()) return manufacturer
        return if (model.lowercase(Locale.ROOT).startsWith(manufacturer.lowercase(Locale.ROOT))) {
            model
        } else {
            "$manufacturer $model"
        }
    }

    fun androidVersion(): String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    fun lanIpAddress(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            var fallback: String? = null
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses?.toList().orEmpty()
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        val name = iface.name.lowercase(Locale.ROOT)
                        if (name.startsWith("wlan") || name.startsWith("eth")) {
                            return@runCatching ip
                        }
                        if (fallback == null) fallback = ip
                    }
                }
            }
            fallback
        }.getOrNull()
    }

    @SuppressLint("HardwareIds")
    fun androidId(context: Context): String? {
        return runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun appendLineIfMissing(current: String, line: String): String {
        val trimmedLine = line.trim()
        if (trimmedLine.isEmpty()) return current
        val existingLines = current.lineSequence().map { it.trim() }.toList()
        if (existingLines.any { it.equals(trimmedLine, ignoreCase = true) }) {
            return current
        }
        return if (current.isBlank()) {
            trimmedLine
        } else {
            "${current.trimEnd()}\n$trimmedLine"
        }
    }
}
