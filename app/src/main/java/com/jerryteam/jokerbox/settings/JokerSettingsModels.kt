package com.jerryteam.jokerbox.settings

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

enum class DashboardLayout(val storageValue: String, val columns: Int) {
    TWO_COLUMNS("grid_2", 2),
    ONE_COLUMN("list_1", 1);

    companion object {
        fun fromStorage(value: String?): DashboardLayout =
            entries.firstOrNull { it.storageValue == value } ?: TWO_COLUMNS
    }
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    ZH_CN("zh-CN"),
    ZH_TW("zh-TW");

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            if (tag.isNullOrBlank()) return SYSTEM
            val normalized = tag.replace('_', '-').lowercase(Locale.ROOT)
            return when {
                normalized.startsWith("zh-tw") || normalized.startsWith("zh-hant") -> ZH_TW
                normalized.startsWith("zh") -> ZH_CN
                normalized.startsWith("en") -> ENGLISH
                else -> SYSTEM
            }
        }
    }
}

data class JokerSettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val dashboardLayout: DashboardLayout = DashboardLayout.TWO_COLUMNS,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val recentToolIds: List<String> = emptyList()
)

object JokerRecentTools {
    const val MAX_ITEMS = 4

    fun record(current: List<String>, toolId: String, maxSize: Int = MAX_ITEMS): List<String> {
        if (toolId.isBlank() || maxSize <= 0) return emptyList()
        return (listOf(toolId) + current.filterNot { it == toolId }).take(maxSize)
    }

    fun parse(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_ITEMS)
    }

    fun serialize(ids: List<String>): String =
        ids.filter { it.isNotBlank() }.distinct().take(MAX_ITEMS).joinToString(",")
}

data class JokerAppInfo(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val targetSdk: Int,
    val minSdk: Int,
    val moduleCount: Int,
    val signingSha256: String,
    val firstInstallTimeMillis: Long,
    val lastUpdateTimeMillis: Long
)

object JokerSettingsFormatters {

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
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

    fun formatColonHex(bytes: ByteArray): String =
        bytes.joinToString(":") { b -> String.format(Locale.US, "%02X", b.toInt() and 0xFF) }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "-"
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return formatter.format(Date(millis))
    }
}
