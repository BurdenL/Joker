package com.jerryteam.appinspector.inspector

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppFilter {
    ALL,
    USER,
    SYSTEM
}

data class AppSummary(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val apkSizeBytes: Long,
    val lastUpdateTime: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val sourceDir: String
)

data class SignatureFingerprint(
    val index: Int,
    val md5: String,
    val sha1: String,
    val sha256: String
)

data class ExportedComponents(
    val activities: List<String> = emptyList(),
    val services: List<String> = emptyList(),
    val receivers: List<String> = emptyList(),
    val providers: List<String> = emptyList()
) {
    val totalCount: Int
        get() = activities.size + services.size + receivers.size + providers.size
}

data class AppDetail(
    val summary: AppSummary,
    val firstInstallTime: Long,
    val signatures: List<SignatureFingerprint>,
    val declaredPermissions: List<String>,
    val requestedPermissions: List<String>,
    val exportedComponents: ExportedComponents,
    val canLaunch: Boolean
)

object AppInspectorFormatters {
    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'A', 'B', 'C', 'D', 'E', 'F'
    )

    fun formatDigestHex(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(bytes.size * 3 - 1)
        for (i in bytes.indices) {
            if (i > 0) sb.append(':')
            val v = bytes[i].toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    fun computeDigestHex(input: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(input)
        return formatDigestHex(digest)
    }

    fun formatApkSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / kb)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / mb)
            else -> String.format(Locale.US, "%.2f GB", bytes / gb)
        }
    }

    fun filterApps(
        apps: List<AppSummary>,
        query: String,
        filter: AppFilter
    ): List<AppSummary> {
        val trimmedQuery = query.trim().lowercase(Locale.ROOT)
        return apps.filter { app ->
            val matchesFilter = when (filter) {
                AppFilter.ALL -> true
                AppFilter.USER -> !app.isSystemApp
                AppFilter.SYSTEM -> app.isSystemApp
            }
            if (!matchesFilter) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true
            app.appName.lowercase(Locale.ROOT).contains(trimmedQuery) ||
                app.packageName.lowercase(Locale.ROOT).contains(trimmedQuery)
        }
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return ""
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return formatter.format(Date(millis))
    }

    fun sanitizeFileNameSegment(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return cleaned.ifEmpty { "app" }
    }
}
