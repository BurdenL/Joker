package com.jerryteam.nettest.engine

import java.net.URI
import java.util.Locale

data class PingStats(
    val transmitted: Int,
    val received: Int,
    val lossPercent: Double,
    val minMs: Double?,
    val avgMs: Double?,
    val maxMs: Double?
)

object NetTestFormatters {

    private val HOSTNAME_PATTERN = Regex("^[a-zA-Z0-9._\\-]+$")
    private val IPV6_PATTERN = Regex("^[0-9a-fA-F:.]+$")
    private val PACKETS_PATTERN = Regex("(\\d+)\\s+packets transmitted,\\s+(\\d+)\\s+received.*?(\\d+(?:\\.\\d+)?)%\\s+packet loss")
    private val RTT_PATTERN = Regex("min/avg/max(?:/[a-z]+)?\\s*=\\s*([0-9.]+)/([0-9.]+)/([0-9.]+)")
    private val LINE_TIME_PATTERN = Regex("time=([0-9.]+)\\s*ms")

    fun sanitizeHost(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val candidate = when {
            trimmed.contains("://") -> runCatching { URI(trimmed).host }.getOrNull().orEmpty()
            trimmed.startsWith("[") -> {
                val closeIdx = trimmed.indexOf(']')
                if (closeIdx <= 1) return null
                trimmed.substring(1, closeIdx)
            }
            else -> trimmed.substringBefore('/').substringBefore('?')
        }.trim().removePrefix("[").removeSuffix("]")

        if (candidate.isEmpty() || candidate.startsWith("-")) return null

        return if (candidate.contains(':')) {
            candidate.takeIf { isValidIpv6Literal(it) }
        } else {
            candidate.takeIf { HOSTNAME_PATTERN.matches(it) }
        }
    }

    private fun isValidIpv6Literal(value: String): Boolean {
        val colonCount = value.count { it == ':' }
        if (colonCount < 2) return false
        if (!IPV6_PATTERN.matches(value)) return false
        if (value.contains(":::")) return false
        val doubleColonCount = value.windowed(2).count { it == "::" }
        return doubleColonCount <= 1
    }

    fun normalizeHttpUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.contains("://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
                uri.toString()
            } else {
                null
            }
        }.getOrNull()
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "-"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var idx = -1
        while (value >= 1024.0 && idx < units.lastIndex) {
            value /= 1024.0
            idx++
        }
        return String.format(Locale.US, "%.2f %s", value, units[idx])
    }

    fun formatBandwidthKbps(kbps: Int): String {
        if (kbps <= 0) return "-"
        return if (kbps >= 1000) {
            String.format(Locale.US, "%.1f Mbps", kbps / 1000.0)
        } else {
            "$kbps Kbps"
        }
    }

    fun formatSpeedMbps(bytesPerSec: Double): String {
        val mbps = (bytesPerSec.coerceAtLeast(0.0) * 8.0) / 1_000_000.0
        return String.format(Locale.US, "%.2f Mbps", mbps)
    }

    fun formatBytesPerSec(bytesPerSec: Double): String {
        val safe = bytesPerSec.coerceAtLeast(0.0)
        return when {
            safe >= 1024.0 * 1024.0 -> String.format(Locale.US, "%.2f MB/s", safe / (1024.0 * 1024.0))
            safe >= 1024.0 -> String.format(Locale.US, "%.1f KB/s", safe / 1024.0)
            else -> String.format(Locale.US, "%.0f B/s", safe)
        }
    }

    fun formatLatencyMs(ms: Double?): String {
        if (ms == null || ms.isNaN() || ms.isInfinite()) return "-"
        return String.format(Locale.US, "%.1f ms", ms)
    }

    fun formatPercent(percent: Double): String {
        return if (percent == percent.toInt().toDouble()) {
            "${percent.toInt()}%"
        } else {
            String.format(Locale.US, "%.1f%%", percent)
        }
    }

    fun parsePingOutput(rawOutput: String, fallbackSent: Int): PingStats {
        val pktMatch = PACKETS_PATTERN.find(rawOutput)
        val rttMatch = RTT_PATTERN.find(rawOutput)

        val lineTimes = LINE_TIME_PATTERN.findAll(rawOutput)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .toList()

        val transmitted = pktMatch?.groupValues?.get(1)?.toIntOrNull() ?: fallbackSent
        val received = pktMatch?.groupValues?.get(2)?.toIntOrNull() ?: lineTimes.size
        val lossPercent = pktMatch?.groupValues?.get(3)?.toDoubleOrNull()
            ?: if (transmitted > 0) ((transmitted - received).coerceAtLeast(0) * 100.0 / transmitted) else 100.0

        val minMs = rttMatch?.groupValues?.get(1)?.toDoubleOrNull() ?: lineTimes.minOrNull()
        val avgMs = rttMatch?.groupValues?.get(2)?.toDoubleOrNull()
            ?: if (lineTimes.isNotEmpty()) lineTimes.average() else null
        val maxMs = rttMatch?.groupValues?.get(3)?.toDoubleOrNull() ?: lineTimes.maxOrNull()

        return PingStats(
            transmitted = transmitted,
            received = received,
            lossPercent = lossPercent,
            minMs = minMs,
            avgMs = avgMs,
            maxMs = maxMs
        )
    }
}
