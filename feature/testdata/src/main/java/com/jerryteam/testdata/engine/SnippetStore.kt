package com.jerryteam.testdata.engine

import android.content.Context
import java.util.Locale
import java.util.UUID

data class SnippetItem(
    val id: String,
    val title: String,
    val value: String,
    val category: String = "",
    val pinned: Boolean = false,
    val updatedAtMillis: Long = 0L
)

object SnippetStore {
    const val MAX_SNIPPET_VALUE_LENGTH = 16_384
    private const val PREFS_NAME = "joker_testdata_snippets_prefs"
    private const val KEY_SNIPPETS_JSON = "snippets_json"

    fun load(context: Context): List<SnippetItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SNIPPETS_JSON, "") ?: ""
        return sortSnippets(SnippetJsonCodec.deserialize(raw))
    }

    fun add(
        context: Context,
        title: String,
        value: String,
        category: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): List<SnippetItem> {
        val cleanTitle = title.trim().take(200)
        val cleanValue = value.take(MAX_SNIPPET_VALUE_LENGTH)
        if (cleanTitle.isEmpty() || cleanValue.isEmpty()) return load(context)
        val current = load(context).toMutableList()
        current.add(
            0,
            SnippetItem(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                value = cleanValue,
                category = category.trim().take(64),
                pinned = false,
                updatedAtMillis = nowMillis
            )
        )
        val sorted = sortSnippets(current)
        saveAll(context, sorted)
        return sorted
    }

    fun update(
        context: Context,
        id: String,
        title: String,
        value: String,
        category: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): List<SnippetItem> {
        val cleanTitle = title.trim().take(200)
        val cleanValue = value.take(MAX_SNIPPET_VALUE_LENGTH)
        if (cleanTitle.isEmpty() || cleanValue.isEmpty()) return load(context)
        val updated = load(context).map { item ->
            if (item.id == id) {
                item.copy(
                    title = cleanTitle,
                    value = cleanValue,
                    category = category.trim().take(64),
                    updatedAtMillis = nowMillis
                )
            } else {
                item
            }
        }
        val sorted = sortSnippets(updated)
        saveAll(context, sorted)
        return sorted
    }

    fun togglePin(context: Context, id: String): List<SnippetItem> {
        val updated = load(context).map { item ->
            if (item.id == id) item.copy(pinned = !item.pinned) else item
        }
        val sorted = sortSnippets(updated)
        saveAll(context, sorted)
        return sorted
    }

    fun delete(context: Context, id: String): List<SnippetItem> {
        val updated = load(context).filterNot { it.id == id }
        val sorted = sortSnippets(updated)
        saveAll(context, sorted)
        return sorted
    }

    fun sortSnippets(items: List<SnippetItem>): List<SnippetItem> {
        return items.sortedWith(
            compareByDescending<SnippetItem> { it.pinned }
                .thenByDescending { it.updatedAtMillis }
                .thenBy { it.title.lowercase(Locale.US) }
        )
    }

    fun filterSnippets(items: List<SnippetItem>, query: String): List<SnippetItem> {
        val needle = query.trim().lowercase(Locale.US)
        if (needle.isEmpty()) return sortSnippets(items)
        return sortSnippets(
            items.filter { item ->
                item.title.lowercase(Locale.US).contains(needle) ||
                    item.value.lowercase(Locale.US).contains(needle) ||
                    item.category.lowercase(Locale.US).contains(needle)
            }
        )
    }

    private fun saveAll(context: Context, items: List<SnippetItem>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SNIPPETS_JSON, SnippetJsonCodec.serialize(items)).apply()
    }
}

object SnippetJsonCodec {
    private const val KEY_ID = "id"
    private const val KEY_TITLE = "title"
    private const val KEY_VALUE = "value"
    private const val KEY_CATEGORY = "category"
    private const val KEY_PINNED = "pinned"
    private const val KEY_UPDATED_AT = "updatedAtMillis"

    fun serialize(items: List<SnippetItem>): String {
        val sb = StringBuilder()
        sb.append('[')
        items.forEachIndexed { index, item ->
            if (index > 0) sb.append(',')
            sb.append('{')
            sb.appendStringField(KEY_ID, item.id, first = true)
            sb.appendStringField(KEY_TITLE, item.title)
            sb.appendStringField(KEY_VALUE, item.value)
            sb.appendStringField(KEY_CATEGORY, item.category)
            sb.append(",\"").append(KEY_PINNED).append("\":").append(item.pinned)
            sb.append(",\"").append(KEY_UPDATED_AT).append("\":").append(item.updatedAtMillis)
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun deserialize(json: String): List<SnippetItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val parsed = MinimalJsonReader(json).readValue() as? List<*> ?: return emptyList()
            parsed.mapNotNull { entry ->
                val map = entry as? Map<*, *> ?: return@mapNotNull null
                val id = (map[KEY_ID] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val title = map[KEY_TITLE] as? String ?: ""
                val value = map[KEY_VALUE] as? String ?: ""
                val category = map[KEY_CATEGORY] as? String ?: ""
                val pinned = map[KEY_PINNED] as? Boolean ?: false
                val updatedAt = (map[KEY_UPDATED_AT] as? Number)?.toLong() ?: 0L
                SnippetItem(
                    id = id,
                    title = title,
                    value = value,
                    category = category,
                    pinned = pinned,
                    updatedAtMillis = updatedAt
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

    private class MinimalJsonReader(private val input: String) {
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
            pos++ // '['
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
                    throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
            return list
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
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
                    throw IllegalArgumentException("Expected ':' at $pos")
                }
                pos++
                val value = readValue()
                map[key] = value
                skipWhitespace()
                if (pos < input.length && input[pos] == ',') {
                    pos++
                } else if (pos < input.length && input[pos] == '}') {
                    pos++
                    break
                } else {
                    throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
            return map
        }

        private fun readString(): String {
            if (pos >= input.length || input[pos] != '"') {
                throw IllegalArgumentException("Expected '\"' at $pos")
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
                                if (pos + 4 > input.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = input.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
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

        private fun readBoolean(): Boolean {
            return when {
                input.startsWith("true", pos) -> {
                    pos += 4
                    true
                }
                input.startsWith("false", pos) -> {
                    pos += 5
                    false
                }
                else -> throw IllegalArgumentException("Invalid boolean at $pos")
            }
        }

        private fun readNull(): Any? {
            if (input.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalArgumentException("Invalid null at $pos")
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
            while (pos < input.length && input[pos].isWhitespace()) {
                pos++
            }
        }
    }
}
