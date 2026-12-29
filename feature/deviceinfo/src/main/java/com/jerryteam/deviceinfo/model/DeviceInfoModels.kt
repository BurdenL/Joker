package com.jerryteam.deviceinfo.model

import android.content.Context
import com.jerryteam.deviceinfo.R
import java.util.Locale

data class DeviceInfoItem(
    val key: String,
    val value: String
)

data class DeviceInfoSection(
    val id: String,
    val title: String,
    val items: List<DeviceInfoItem>
) {
    fun toPlainText(): String = buildString {
        appendLine("[$title]")
        items.forEach { item ->
            appendLine("${item.key}: ${item.value}")
        }
    }.trimEnd()
}

data class DeviceInfoSnapshot(
    val sections: List<DeviceInfoSection>,
    val collectedAtMillis: Long
) {
    fun filter(query: String): List<DeviceInfoSection> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return sections
        val lower = trimmed.lowercase(Locale.ROOT)
        return sections.mapNotNull { section ->
            if (section.title.lowercase(Locale.ROOT).contains(lower)) {
                section
            } else {
                val matched = section.items.filter { item ->
                    item.key.lowercase(Locale.ROOT).contains(lower) ||
                        item.value.lowercase(Locale.ROOT).contains(lower)
                }
                if (matched.isEmpty()) null else section.copy(items = matched)
            }
        }
    }

    fun toPlainText(): String = sections.joinToString("\n\n") { it.toPlainText() }
}

data class DurationUnits(
    val day: String = "d",
    val hour: String = "h",
    val minute: String = "m",
    val second: String = "s",
    val unknown: String = "Unknown"
) {
    companion object {
        fun from(context: Context): DurationUnits = DurationUnits(
            day = context.getString(R.string.unit_day),
            hour = context.getString(R.string.unit_hour),
            minute = context.getString(R.string.unit_minute),
            second = context.getString(R.string.unit_second),
            unknown = context.getString(R.string.deviceinfo_value_unknown)
        )
    }
}

object DeviceInfoFormatter {

    fun formatBytes(bytes: Long, unknownLabel: String = "Unknown"): String {
        if (bytes < 0L) return unknownLabel
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = -1
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return String.format(Locale.US, "%.2f %s", value, units[unitIndex])
    }

    fun formatBytes(context: Context, bytes: Long): String =
        formatBytes(bytes, context.getString(R.string.deviceinfo_value_unknown))

    fun formatDuration(millis: Long, units: DurationUnits = DurationUnits()): String {
        if (millis < 0L) return units.unknown
        val totalSeconds = millis / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return buildString {
            if (days > 0) append("$days${units.day} ")
            if (hours > 0 || days > 0) append("$hours${units.hour} ")
            if (minutes > 0 || hours > 0 || days > 0) append("$minutes${units.minute} ")
            append("$seconds${units.second}")
        }
    }

    fun formatDuration(context: Context, millis: Long): String =
        formatDuration(millis, DurationUnits.from(context))
}
