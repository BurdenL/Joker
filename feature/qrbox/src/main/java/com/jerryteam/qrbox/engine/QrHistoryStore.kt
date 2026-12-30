package com.jerryteam.qrbox.engine

import android.content.Context
import java.util.Locale
import java.util.UUID

data class QrHistoryEntry(
    val id: String,
    val payload: String,
    val templateKind: String,
    val eccLevel: QrEccLevel,
    val colorArgb: Long,
    val savedAtMillis: Long
)

object QrHistoryStore {
    const val MAX_HISTORY_ENTRIES: Int = 30
    private const val PREFS_NAME = "joker_qrbox_history_prefs"
    private const val KEY_HISTORY_JSON = "qr_history_json"

    fun load(context: Context): List<QrHistoryEntry> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_HISTORY_JSON, "") ?: ""
        return QrHistoryJsonCodec.deserialize(raw)
            .sortedByDescending { it.savedAtMillis }
            .take(MAX_HISTORY_ENTRIES)
    }

    fun save(
        context: Context,
        payload: String,
        templateKind: String,
        eccLevel: QrEccLevel,
        colorArgb: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): List<QrHistoryEntry> {
        if (payload.isEmpty()) return load(context)
        val entry = QrHistoryEntry(
            id = UUID.randomUUID().toString(),
            payload = payload,
            templateKind = templateKind,
            eccLevel = eccLevel,
            colorArgb = colorArgb,
            savedAtMillis = nowMillis
        )
        val updated = upsertEntry(load(context), entry)
        persist(context, updated)
        return updated
    }

    fun delete(context: Context, id: String): List<QrHistoryEntry> {
        val updated = load(context).filterNot { it.id == id }
        persist(context, updated)
        return updated
    }

    fun clearAll(context: Context): List<QrHistoryEntry> {
        persist(context, emptyList())
        return emptyList()
    }

    fun upsertEntry(
        existing: List<QrHistoryEntry>,
        newEntry: QrHistoryEntry,
        maxEntries: Int = MAX_HISTORY_ENTRIES
    ): List<QrHistoryEntry> {
        val deduplicated = existing.filterNot {
            it.payload == newEntry.payload &&
                it.eccLevel == newEntry.eccLevel &&
                it.colorArgb == newEntry.colorArgb
        }
        return (listOf(newEntry) + deduplicated)
            .sortedByDescending { it.savedAtMillis }
            .take(maxEntries)
    }

    private fun persist(context: Context, entries: List<QrHistoryEntry>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_HISTORY_JSON, QrHistoryJsonCodec.serialize(entries)).apply()
    }
}

object QrHistoryJsonCodec {
    private const val KEY_ID = "id"
    private const val KEY_PAYLOAD = "payload"
    private const val KEY_TEMPLATE = "templateKind"
    private const val KEY_ECC = "eccLevel"
    private const val KEY_COLOR = "colorArgb"
    private const val KEY_SAVED_AT = "savedAtMillis"

    fun serialize(entries: List<QrHistoryEntry>): String {
        val sb = StringBuilder()
        sb.append('[')
        entries.forEachIndexed { index, entry ->
            if (index > 0) sb.append(',')
            sb.append('{')
            sb.appendStringField(KEY_ID, entry.id, first = true)
            sb.appendStringField(KEY_PAYLOAD, entry.payload)
            sb.appendStringField(KEY_TEMPLATE, entry.templateKind)
            sb.appendStringField(KEY_ECC, entry.eccLevel.name)
            sb.append(",\"").append(KEY_COLOR).append("\":").append(entry.colorArgb)
            sb.append(",\"").append(KEY_SAVED_AT).append("\":").append(entry.savedAtMillis)
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun deserialize(json: String): List<QrHistoryEntry> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val parsed = JsonArrayReader(json).readValue() as? List<*> ?: return emptyList()
            parsed.mapNotNull { raw ->
                val map = raw as? Map<*, *> ?: return@mapNotNull null
                val id = (map[KEY_ID] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val payload = map[KEY_PAYLOAD] as? String ?: return@mapNotNull null
                val templateKind = map[KEY_TEMPLATE] as? String ?: "TEXT"
                val eccLevel = QrEccLevel.fromStoredName(map[KEY_ECC] as? String)
                val colorArgb = (map[KEY_COLOR] as? Number)?.toLong() ?: 0xFF111827L
                val savedAt = (map[KEY_SAVED_AT] as? Number)?.toLong() ?: 0L
                QrHistoryEntry(
                    id = id,
                    payload = payload,
                    templateKind = templateKind,
                    eccLevel = eccLevel,
                    colorArgb = colorArgb,
                    savedAtMillis = savedAt
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun StringBuilder.appendStringField(key: String, value: String, first: Boolean = false) {
        if (!first) append(',')
        append('"').append(escapeJson(key)).append("\":\"").append(escapeJson(value)).append('"')
    }

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length + 8)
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
        return sb.toString()
    }

    private class JsonArrayReader(private val input: String) {
        private var pos = 0

        fun readValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) return null
            return when (input[pos]) {
                '[' -> readArray()
                '{' -> readObject()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                else -> readNumber()
            }
        }

        private fun readArray(): List<Any?> {
            pos++
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == ']') {
                pos++
                return list
            }
            while (pos < input.length) {
                list.add(readValue())
                skipWhitespace()
                if (pos < input.length && input[pos] == ',') {
                    pos++
                } else if (pos < input.length && input[pos] == ']') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Expected ',' or ']'")
                }
            }
            return list
        }

        private fun readObject(): Map<String, Any?> {
            pos++
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == '}') {
                pos++
                return map
            }
            while (pos < input.length) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                if (pos >= input.length || input[pos] != ':') {
                    throw IllegalArgumentException("Expected ':'")
                }
                pos++
                map[key] = readValue()
                skipWhitespace()
                if (pos < input.length && input[pos] == ',') {
                    pos++
                } else if (pos < input.length && input[pos] == '}') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Expected ',' or '}'")
                }
            }
            return map
        }

        private fun readString(): String {
            if (pos >= input.length || input[pos] != '"') {
                throw IllegalArgumentException("Expected '\"'")
            }
            pos++
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) throw IllegalArgumentException("Invalid unicode")
                                sb.append(input.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun readBoolean(): Boolean = when {
            input.startsWith("true", pos) -> {
                pos += 4
                true
            }
            input.startsWith("false", pos) -> {
                pos += 5
                false
            }
            else -> throw IllegalArgumentException("Invalid boolean")
        }

        private fun readNull(): Any? {
            if (input.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalArgumentException("Invalid null")
        }

        private fun readNumber(): Number {
            val start = pos
            if (pos < input.length && input[pos] == '-') pos++
            while (pos < input.length && input[pos].isDigit()) pos++
            var isFloat = false
            if (pos < input.length && input[pos] == '.') {
                isFloat = true
                pos++
                while (pos < input.length && input[pos].isDigit()) pos++
            }
            if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                while (pos < input.length && input[pos].isDigit()) pos++
            }
            val token = input.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }
    }
}
