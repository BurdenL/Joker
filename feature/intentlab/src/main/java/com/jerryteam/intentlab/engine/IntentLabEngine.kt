package com.jerryteam.intentlab.engine

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExtraType {
    STRING,
    INT,
    BOOLEAN;

    companion object {
        fun fromStoredName(raw: String?): ExtraType {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STRING
        }
    }
}

data class IntentExtra(
    val key: String = "",
    val type: ExtraType = ExtraType.STRING,
    val value: String = ""
)

data class IntentSpec(
    val action: String = "android.intent.action.VIEW",
    val dataUri: String = "",
    val mimeType: String = "",
    val packageName: String = "",
    val className: String = "",
    val extras: List<IntentExtra> = emptyList()
)

data class SavedIntentRecord(
    val id: String,
    val label: String,
    val spec: IntentSpec,
    val timestampMillis: Long,
    val isFavorite: Boolean
)

data class ResolvedActivityItem(
    val appLabel: String,
    val packageName: String,
    val activityName: String
)

sealed class ParsedExtraValue {
    data class StringVal(val value: String) : ParsedExtraValue()
    data class IntVal(val value: Int) : ParsedExtraValue()
    data class BoolVal(val value: Boolean) : ParsedExtraValue()
    data class Invalid(val type: ExtraType, val raw: String) : ParsedExtraValue()
}

object IntentLabEngine {
    private val SAFE_SHELL_TOKEN = Regex("^[A-Za-z0-9._:/@+=-]+$")

    fun parseExtraValue(extra: IntentExtra): ParsedExtraValue {
        return when (extra.type) {
            ExtraType.STRING -> ParsedExtraValue.StringVal(extra.value)
            ExtraType.INT -> {
                val parsed = extra.value.trim().toIntOrNull()
                if (parsed != null) {
                    ParsedExtraValue.IntVal(parsed)
                } else {
                    ParsedExtraValue.Invalid(ExtraType.INT, extra.value)
                }
            }
            ExtraType.BOOLEAN -> {
                when (extra.value.trim().lowercase(Locale.US)) {
                    "true", "1" -> ParsedExtraValue.BoolVal(true)
                    "false", "0" -> ParsedExtraValue.BoolVal(false)
                    else -> ParsedExtraValue.Invalid(ExtraType.BOOLEAN, extra.value)
                }
            }
        }
    }

    fun buildAdbCommand(spec: IntentSpec): String {
        val parts = mutableListOf("adb", "shell", "am", "start")

        val action = spec.action.trim()
        if (action.isNotEmpty()) {
            parts.add("-a")
            parts.add(shellQuote(action))
        }

        val dataUri = spec.dataUri.trim()
        if (dataUri.isNotEmpty()) {
            parts.add("-d")
            parts.add(shellQuote(dataUri))
        }

        val mimeType = spec.mimeType.trim()
        if (mimeType.isNotEmpty()) {
            parts.add("-t")
            parts.add(shellQuote(mimeType))
        }

        val pkg = spec.packageName.trim()
        val cls = spec.className.trim()
        if (pkg.isNotEmpty() && cls.isNotEmpty()) {
            parts.add("-n")
            parts.add(shellQuote("$pkg/$cls"))
        } else if (pkg.isNotEmpty()) {
            parts.add("-p")
            parts.add(shellQuote(pkg))
        }

        spec.extras.forEach { extra ->
            val key = extra.key.trim()
            if (key.isEmpty()) return@forEach
            when (val parsed = parseExtraValue(extra)) {
                is ParsedExtraValue.StringVal -> {
                    parts.add("--es")
                    parts.add(shellQuote(key))
                    parts.add(shellQuote(parsed.value))
                }
                is ParsedExtraValue.IntVal -> {
                    parts.add("--ei")
                    parts.add(shellQuote(key))
                    parts.add(parsed.value.toString())
                }
                is ParsedExtraValue.BoolVal -> {
                    parts.add("--ez")
                    parts.add(shellQuote(key))
                    parts.add(parsed.value.toString())
                }
                is ParsedExtraValue.Invalid -> Unit
            }
        }

        return parts.joinToString(" ")
    }

    fun resolveFullClassName(packageName: String, className: String): String {
        val pkg = packageName.trim()
        val cls = className.trim()
        return if (cls.startsWith(".") && pkg.isNotEmpty()) {
            "$pkg$cls"
        } else {
            cls
        }
    }

    fun shellQuote(raw: String): String {
        if (raw.isEmpty()) return "''"
        if (SAFE_SHELL_TOKEN.matches(raw)) return raw
        return "'" + raw.replace("'", "'\\''") + "'"
    }

    fun deriveRecordLabel(spec: IntentSpec, fallbackLabel: String): String {
        val data = spec.dataUri.trim()
        if (data.isNotEmpty()) return data
        val pkg = spec.packageName.trim()
        val cls = spec.className.trim()
        if (pkg.isNotEmpty() && cls.isNotEmpty()) return "$pkg/$cls"
        val action = spec.action.trim()
        if (action.isNotEmpty()) return action.substringAfterLast('.')
        if (pkg.isNotEmpty()) return pkg
        return fallbackLabel
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return ""
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return formatter.format(Date(millis))
    }
}

object IntentRecordJsonCodec {
    private const val KEY_ID = "id"
    private const val KEY_LABEL = "label"
    private const val KEY_TIMESTAMP = "timestampMillis"
    private const val KEY_FAVORITE = "isFavorite"
    private const val KEY_ACTION = "action"
    private const val KEY_DATA_URI = "dataUri"
    private const val KEY_MIME_TYPE = "mimeType"
    private const val KEY_PACKAGE_NAME = "packageName"
    private const val KEY_CLASS_NAME = "className"
    private const val KEY_EXTRAS = "extras"
    private const val KEY_EXTRA_KEY = "key"
    private const val KEY_EXTRA_TYPE = "type"
    private const val KEY_EXTRA_VALUE = "value"

    private val isOrgJsonRuntimeAvailable: Boolean by lazy {
        try {
            val probe = JSONObject()
            probe.put("k", "v")
            probe.optString("k") == "v"
        } catch (_: Throwable) {
            false
        }
    }

    fun serialize(records: List<SavedIntentRecord>): String {
        return if (isOrgJsonRuntimeAvailable) {
            serializeWithOrgJson(records)
        } else {
            serializePureKotlin(records)
        }
    }

    fun deserialize(json: String): List<SavedIntentRecord> {
        if (json.isBlank()) return emptyList()
        return if (isOrgJsonRuntimeAvailable) {
            deserializeWithOrgJson(json)
        } else {
            deserializePureKotlin(json)
        }
    }

    private fun serializeWithOrgJson(records: List<SavedIntentRecord>): String {
        val root = JSONArray()
        records.forEach { record ->
            val extrasArray = JSONArray()
            record.spec.extras.forEach { extra ->
                val extraObj = JSONObject()
                extraObj.put(KEY_EXTRA_KEY, extra.key)
                extraObj.put(KEY_EXTRA_TYPE, extra.type.name)
                extraObj.put(KEY_EXTRA_VALUE, extra.value)
                extrasArray.put(extraObj)
            }
            val obj = JSONObject()
            obj.put(KEY_ID, record.id)
            obj.put(KEY_LABEL, record.label)
            obj.put(KEY_TIMESTAMP, record.timestampMillis)
            obj.put(KEY_FAVORITE, record.isFavorite)
            obj.put(KEY_ACTION, record.spec.action)
            obj.put(KEY_DATA_URI, record.spec.dataUri)
            obj.put(KEY_MIME_TYPE, record.spec.mimeType)
            obj.put(KEY_PACKAGE_NAME, record.spec.packageName)
            obj.put(KEY_CLASS_NAME, record.spec.className)
            obj.put(KEY_EXTRAS, extrasArray)
            root.put(obj)
        }
        return root.toString()
    }

    private fun deserializeWithOrgJson(json: String): List<SavedIntentRecord> {
        return runCatching {
            val root = JSONArray(json)
            val result = mutableListOf<SavedIntentRecord>()
            for (i in 0 until root.length()) {
                val obj = root.optJSONObject(i) ?: continue
                val id = obj.optString(KEY_ID).takeIf { it.isNotBlank() } ?: continue
                val extrasList = mutableListOf<IntentExtra>()
                val extrasArr = obj.optJSONArray(KEY_EXTRAS)
                if (extrasArr != null) {
                    for (j in 0 until extrasArr.length()) {
                        val eObj = extrasArr.optJSONObject(j) ?: continue
                        extrasList.add(
                            IntentExtra(
                                key = eObj.optString(KEY_EXTRA_KEY, ""),
                                type = ExtraType.fromStoredName(eObj.optString(KEY_EXTRA_TYPE, "")),
                                value = eObj.optString(KEY_EXTRA_VALUE, "")
                            )
                        )
                    }
                }
                result.add(
                    SavedIntentRecord(
                        id = id,
                        label = obj.optString(KEY_LABEL, ""),
                        timestampMillis = obj.optLong(KEY_TIMESTAMP, 0L),
                        isFavorite = obj.optBoolean(KEY_FAVORITE, false),
                        spec = IntentSpec(
                            action = obj.optString(KEY_ACTION, ""),
                            dataUri = obj.optString(KEY_DATA_URI, ""),
                            mimeType = obj.optString(KEY_MIME_TYPE, ""),
                            packageName = obj.optString(KEY_PACKAGE_NAME, ""),
                            className = obj.optString(KEY_CLASS_NAME, ""),
                            extras = extrasList
                        )
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun serializePureKotlin(records: List<SavedIntentRecord>): String {
        val sb = StringBuilder()
        sb.append('[')
        records.forEachIndexed { index, record ->
            if (index > 0) sb.append(',')
            sb.append('{')
            sb.appendJsonField(KEY_ID, record.id, first = true)
            sb.appendJsonField(KEY_LABEL, record.label)
            sb.append(",\"").append(KEY_TIMESTAMP).append("\":").append(record.timestampMillis)
            sb.append(",\"").append(KEY_FAVORITE).append("\":").append(record.isFavorite)
            sb.appendJsonField(KEY_ACTION, record.spec.action)
            sb.appendJsonField(KEY_DATA_URI, record.spec.dataUri)
            sb.appendJsonField(KEY_MIME_TYPE, record.spec.mimeType)
            sb.appendJsonField(KEY_PACKAGE_NAME, record.spec.packageName)
            sb.appendJsonField(KEY_CLASS_NAME, record.spec.className)
            sb.append(",\"").append(KEY_EXTRAS).append("\":[")
            record.spec.extras.forEachIndexed { eIdx, extra ->
                if (eIdx > 0) sb.append(',')
                sb.append('{')
                sb.appendJsonField(KEY_EXTRA_KEY, extra.key, first = true)
                sb.appendJsonField(KEY_EXTRA_TYPE, extra.type.name)
                sb.appendJsonField(KEY_EXTRA_VALUE, extra.value)
                sb.append('}')
            }
            sb.append("]}")
        }
        sb.append(']')
        return sb.toString()
    }

    private fun StringBuilder.appendJsonField(key: String, value: String, first: Boolean = false) {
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

    private fun deserializePureKotlin(json: String): List<SavedIntentRecord> {
        return runCatching {
            val parsed = MinimalJsonParser(json).parseValue() as? List<*> ?: return emptyList()
            val result = mutableListOf<SavedIntentRecord>()
            for (item in parsed) {
                val map = item as? Map<*, *> ?: continue
                val id = (map[KEY_ID] as? String)?.takeIf { it.isNotBlank() } ?: continue
                val rawExtras = map[KEY_EXTRAS] as? List<*> ?: emptyList<Any?>()
                val extras = rawExtras.mapNotNull { eItem ->
                    val eMap = eItem as? Map<*, *> ?: return@mapNotNull null
                    IntentExtra(
                        key = eMap[KEY_EXTRA_KEY] as? String ?: "",
                        type = ExtraType.fromStoredName(eMap[KEY_EXTRA_TYPE] as? String),
                        value = eMap[KEY_EXTRA_VALUE] as? String ?: ""
                    )
                }
                val ts = (map[KEY_TIMESTAMP] as? Number)?.toLong() ?: 0L
                val fav = map[KEY_FAVORITE] as? Boolean ?: false
                result.add(
                    SavedIntentRecord(
                        id = id,
                        label = map[KEY_LABEL] as? String ?: "",
                        timestampMillis = ts,
                        isFavorite = fav,
                        spec = IntentSpec(
                            action = map[KEY_ACTION] as? String ?: "",
                            dataUri = map[KEY_DATA_URI] as? String ?: "",
                            mimeType = map[KEY_MIME_TYPE] as? String ?: "",
                            packageName = map[KEY_PACKAGE_NAME] as? String ?: "",
                            className = map[KEY_CLASS_NAME] as? String ?: "",
                            extras = extras
                        )
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private class MinimalJsonParser(private val input: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (input[pos]) {
                '[' -> parseArray()
                '{' -> parseObject()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected character at $pos")
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            skipWhitespace()
            val list = mutableListOf<Any?>()
            if (pos < input.length && input[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= input.length) throw IllegalArgumentException("Unterminated array")
                when (input[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            skipWhitespace()
            val map = LinkedHashMap<String, Any?>()
            if (pos < input.length && input[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (pos >= input.length || input[pos] != '"') {
                    throw IllegalArgumentException("Expected string key at $pos")
                }
                val key = parseString()
                skipWhitespace()
                if (pos >= input.length || input[pos] != ':') {
                    throw IllegalArgumentException("Expected ':' at $pos")
                }
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos >= input.length) throw IllegalArgumentException("Unterminated object")
                when (input[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseString(): String {
            pos++ // '"'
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
                                if (pos + 4 > input.length) {
                                    throw IllegalArgumentException("Invalid unicode escape")
                                }
                                val hex = input.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Unknown escape \\$esc")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseLiteral(expected: String, value: Any?): Any? {
            if (!input.startsWith(expected, pos)) {
                throw IllegalArgumentException("Invalid literal at $pos")
            }
            pos += expected.length
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (input[pos] == '-') pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
            var isFloat = false
            if (pos < input.length && input[pos] == '.') {
                isFloat = true
                pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            val token = input.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos] in charArrayOf(' ', '\t', '\r', '\n')) {
                pos++
            }
        }
    }
}
