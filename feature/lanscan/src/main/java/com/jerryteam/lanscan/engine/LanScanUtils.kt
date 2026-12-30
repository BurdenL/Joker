package com.jerryteam.lanscan.engine

data class Subnet24(
    val localIp: String,
    val prefix: String,
    val localOctet: Int
) {
    val cidrLabel: String
        get() = "$prefix.0/24"

    fun hostIps(): List<String> = (1..254).map { octet -> "$prefix.$octet" }
}

sealed class PortRangeResult {
    data class Valid(val ports: List<Int>) : PortRangeResult()

    enum class ErrorReason {
        EMPTY,
        INVALID_FORMAT,
        OUT_OF_RANGE,
        INVERTED_RANGE,
        TOO_LARGE
    }

    data class Invalid(val reason: ErrorReason) : PortRangeResult()
}

object LanScanUtils {

    const val MIN_PORT = 1
    const val MAX_PORT = 65535
    const val MAX_CUSTOM_PORT_RANGE = 500
    const val ADB_PORT = 5555

    val FAST_DISCOVERY_PORTS: List<Int> = listOf(80, 443, 5555, 8080, 22)

    val COMMON_DEV_PORTS: List<Int> = listOf(
        21, 22, 53, 80, 443, 3000, 3306, 5000,
        5432, 5555, 6379, 8000, 8080, 8443, 8888, 9000
    )

    private val HOST_REGEX = Regex("^[A-Za-z0-9._:-]{1,253}$")

    fun parseIpv4Octets(ip: String): IntArray? {
        val trimmed = ip.trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split('.')
        if (parts.size != 4) return null
        val octets = IntArray(4)
        for (i in 0 until 4) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 3 || !part.all { it.isDigit() }) {
                return null
            }
            if (part.length > 1 && part[0] == '0') {
                return null
            }
            val value = part.toIntOrNull() ?: return null
            if (value !in 0..255) return null
            octets[i] = value
        }
        return octets
    }

    fun parseSubnet24(ipv4: String): Subnet24? {
        val octets = parseIpv4Octets(ipv4) ?: return null
        val prefix = "${octets[0]}.${octets[1]}.${octets[2]}"
        val normalizedIp = "$prefix.${octets[3]}"
        return Subnet24(
            localIp = normalizedIp,
            prefix = prefix,
            localOctet = octets[3]
        )
    }

    /**
     * Extracts a `/24` prefix `"a.b.c"` from formats such as:
     * - `"192.168.1"`
     * - `"192.168.1."`
     * - `"192.168.1.x"` / `"192.168.1.*"`
     * - `"192.168.1.0/24"`
     * - `"192.168.1.42"`
     */
    fun parseSubnetPrefix(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val slashIndex = trimmed.indexOf('/')
        val basePart = if (slashIndex >= 0) {
            val cidrMask = trimmed.substring(slashIndex + 1).trim()
            if (cidrMask != "24") return null
            trimmed.substring(0, slashIndex).trim()
        } else {
            trimmed
        }

        val fullOctets = parseIpv4Octets(basePart)
        if (fullOctets != null) {
            return "${fullOctets[0]}.${fullOctets[1]}.${fullOctets[2]}"
        }

        val cleaned = basePart
            .removeSuffix(".x")
            .removeSuffix(".X")
            .removeSuffix(".*")
            .removeSuffix(".")

        val parts = cleaned.split('.')
        if (parts.size != 3) return null
        val parsed = IntArray(3)
        for (i in 0 until 3) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 3 || !part.all { it.isDigit() }) {
                return null
            }
            if (part.length > 1 && part[0] == '0') {
                return null
            }
            val value = part.toIntOrNull() ?: return null
            if (value !in 0..255) return null
            parsed[i] = value
        }
        return "${parsed[0]}.${parsed[1]}.${parsed[2]}"
    }

    fun isPrivateLanIpv4(ip: String): Boolean {
        val octets = parseIpv4Octets(ip) ?: return false
        return when (octets[0]) {
            10 -> true
            172 -> octets[1] in 16..31
            192 -> octets[1] == 168
            169 -> octets[1] == 254
            else -> false
        }
    }

    fun lastOctet(ip: String): Int {
        val octets = parseIpv4Octets(ip) ?: return Int.MAX_VALUE
        return octets[3]
    }

    fun ipv4ToSortableLong(ip: String): Long {
        val octets = parseIpv4Octets(ip) ?: return Long.MAX_VALUE
        return (octets[0].toLong() shl 24) or
            (octets[1].toLong() shl 16) or
            (octets[2].toLong() shl 8) or
            octets[3].toLong()
    }

    fun <T> sortByIp(items: List<T>, ipSelector: (T) -> String): List<T> {
        return items.sortedWith(
            compareBy<T> { ipv4ToSortableLong(ipSelector(it)) }
                .thenBy { ipSelector(it) }
        )
    }

    fun parsePortRange(
        startText: String,
        endText: String,
        maxCount: Int = MAX_CUSTOM_PORT_RANGE
    ): PortRangeResult {
        val startTrim = startText.trim()
        val endTrim = endText.trim()
        if (startTrim.isEmpty() || endTrim.isEmpty()) {
            return PortRangeResult.Invalid(PortRangeResult.ErrorReason.EMPTY)
        }
        val start = startTrim.toIntOrNull()
            ?: return PortRangeResult.Invalid(PortRangeResult.ErrorReason.INVALID_FORMAT)
        val end = endTrim.toIntOrNull()
            ?: return PortRangeResult.Invalid(PortRangeResult.ErrorReason.INVALID_FORMAT)

        if (start !in MIN_PORT..MAX_PORT || end !in MIN_PORT..MAX_PORT) {
            return PortRangeResult.Invalid(PortRangeResult.ErrorReason.OUT_OF_RANGE)
        }
        if (start > end) {
            return PortRangeResult.Invalid(PortRangeResult.ErrorReason.INVERTED_RANGE)
        }
        val count = end - start + 1
        if (count > maxCount) {
            return PortRangeResult.Invalid(PortRangeResult.ErrorReason.TOO_LARGE)
        }
        return PortRangeResult.Valid((start..end).toList())
    }

    private val SCHEME_PREFIX_REGEX = Regex("(?i)^https?://")

    fun sanitizeHostInput(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withoutScheme = trimmed
            .replace(SCHEME_PREFIX_REGEX, "")
            .substringBefore('/')
            .trim()
        if (withoutScheme.isEmpty()) return null
        val host = if (withoutScheme.startsWith("[") && withoutScheme.contains("]")) {
            withoutScheme.substringAfter("[").substringBefore("]")
        } else if (withoutScheme.count { it == ':' } == 1) {
            withoutScheme.substringBefore(':')
        } else {
            withoutScheme
        }
        if (host.isEmpty() || host.startsWith("-") || !HOST_REGEX.matches(host)) {
            return null
        }
        return host
    }

    fun serviceNameForPort(port: Int): String = when (port) {
        21 -> "FTP"
        22 -> "SSH"
        23 -> "Telnet"
        25 -> "SMTP"
        53 -> "DNS"
        80 -> "HTTP"
        110 -> "POP3"
        135 -> "RPC"
        139 -> "NetBIOS"
        143 -> "IMAP"
        443 -> "HTTPS"
        445 -> "SMB"
        548 -> "AFP"
        631 -> "IPP"
        1433 -> "MSSQL"
        1883 -> "MQTT"
        3000 -> "Dev HTTP"
        3306 -> "MySQL"
        3389 -> "RDP"
        5000 -> "UPnP / Flask"
        5353 -> "mDNS"
        5432 -> "PostgreSQL"
        5555 -> "ADB"
        5900 -> "VNC"
        6379 -> "Redis"
        8000 -> "HTTP Alt"
        8008 -> "Cast / HTTP"
        8080 -> "HTTP Proxy"
        8443 -> "HTTPS Alt"
        8888 -> "Dev Proxy"
        9000 -> "Dev Server"
        9090 -> "Prometheus"
        27017 -> "MongoDB"
        else -> ""
    }
}
