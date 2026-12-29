package com.jerryteam.notiflog.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object NotificationLogProcessor {
    const val MAX_RECORDS = 300

    fun appendWithCap(
        existing: List<NotificationRecord>,
        incoming: NotificationRecord,
        maxSize: Int = MAX_RECORDS
    ): List<NotificationRecord> {
        if (maxSize <= 0) return emptyList()
        val result = ArrayList<NotificationRecord>(minOf(existing.size + 1, maxSize))
        result.add(incoming)
        val remaining = maxSize - 1
        if (remaining > 0 && existing.isNotEmpty()) {
            val copyCount = minOf(existing.size, remaining)
            for (i in 0 until copyCount) {
                result.add(existing[i])
            }
        }
        return result
    }

    fun filterRecords(
        records: List<NotificationRecord>,
        query: String,
        packageFilter: String?
    ): List<NotificationRecord> {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        val normalizedPkg = packageFilter?.trim()?.takeIf { it.isNotEmpty() }

        return records.filter { record ->
            val pkgMatches = normalizedPkg == null || record.packageName == normalizedPkg
            if (!pkgMatches) return@filter false
            if (normalizedQuery.isEmpty()) return@filter true

            record.title.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                record.text.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                record.subText.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                record.appName.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                record.packageName.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                record.channelId.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                record.category.lowercase(Locale.ROOT).contains(normalizedQuery)
        }
    }

    fun extractPackageFilters(records: List<NotificationRecord>): List<PackageFilterOption> {
        val counts = LinkedHashMap<String, Pair<String, Int>>()
        for (record in records) {
            val current = counts[record.packageName]
            if (current == null) {
                counts[record.packageName] = record.appName.ifBlank { record.packageName } to 1
            } else {
                counts[record.packageName] = current.first to (current.second + 1)
            }
        }
        return counts.entries
            .map { (pkg, info) -> PackageFilterOption(pkg, info.first, info.second) }
            .sortedWith(compareByDescending<PackageFilterOption> { it.count }.thenBy { it.appName.lowercase(Locale.ROOT) })
    }

    fun formatTimestamp(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            this.timeZone = timeZone
        }
        return formatter.format(Date(epochMillis))
    }

    fun formatRecordPlainText(
        record: NotificationRecord,
        labels: ExportLabels,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        fun valueOrNone(raw: String): String = raw.ifBlank { labels.none }

        return buildString {
            append(labels.time).append(": ").append(formatTimestamp(record.postTime, timeZone)).append('\n')
            append(labels.app).append(": ").append(valueOrNone(record.appName)).append('\n')
            append(labels.packageName).append(": ").append(valueOrNone(record.packageName)).append('\n')
            append(labels.channel).append(": ").append(valueOrNone(record.channelId)).append('\n')
            append(labels.category).append(": ").append(valueOrNone(record.category)).append('\n')
            append(labels.ongoing).append(": ").append(if (record.isOngoing) labels.yes else labels.no).append('\n')
            append(labels.title).append(": ").append(valueOrNone(record.title)).append('\n')
            append(labels.text).append(": ").append(valueOrNone(record.text))
            if (record.subText.isNotBlank()) {
                append('\n').append(labels.subText).append(": ").append(record.subText)
            }
        }
    }

    fun formatAllPlainText(
        records: List<NotificationRecord>,
        labels: ExportLabels,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        return records.joinToString(separator = "\n\n---\n\n") { record ->
            formatRecordPlainText(record, labels, timeZone)
        }
    }

    fun formatAllJson(
        records: List<NotificationRecord>,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        if (records.isEmpty()) return "[]"
        return buildString {
            append("[\n")
            records.forEachIndexed { index, record ->
                append("  {\n")
                append("    \"id\": ").append(jsonQuote(record.id)).append(",\n")
                append("    \"packageName\": ").append(jsonQuote(record.packageName)).append(",\n")
                append("    \"appName\": ").append(jsonQuote(record.appName)).append(",\n")
                append("    \"title\": ").append(jsonQuote(record.title)).append(",\n")
                append("    \"text\": ").append(jsonQuote(record.text)).append(",\n")
                append("    \"subText\": ").append(jsonQuote(record.subText)).append(",\n")
                append("    \"channelId\": ").append(jsonQuote(record.channelId)).append(",\n")
                append("    \"postTime\": ").append(record.postTime).append(",\n")
                append("    \"formattedTime\": ").append(jsonQuote(formatTimestamp(record.postTime, timeZone))).append(",\n")
                append("    \"isOngoing\": ").append(record.isOngoing).append(",\n")
                append("    \"category\": ").append(jsonQuote(record.category)).append('\n')
                append("  }")
                if (index < records.lastIndex) append(',')
                append('\n')
            }
            append(']')
        }
    }

    private fun jsonQuote(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
