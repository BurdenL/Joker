package com.jerryteam.devcodec.engine

import java.util.Locale

sealed class JsonValue {
    data class JsonObject(val entries: LinkedHashMap<String, JsonValue>) : JsonValue()
    data class JsonArray(val items: List<JsonValue>) : JsonValue()
    data class JsonString(val value: String) : JsonValue()
    data class JsonNumber(val raw: String) : JsonValue() {
        fun asLongOrNull(): Long? {
            return raw.toLongOrNull() ?: raw.toDoubleOrNull()?.let { d ->
                if (d.isFinite() && d == kotlin.math.floor(d) && d >= Long.MIN_VALUE.toDouble() && d <= Long.MAX_VALUE.toDouble()) {
                    d.toLong()
                } else {
                    null
                }
            }
        }
    }

    data class JsonBoolean(val value: Boolean) : JsonValue()
    data object JsonNull : JsonValue()
}

class JsonParseException(
    val detail: String,
    val line: Int,
    val column: Int,
    val index: Int
) : IllegalArgumentException("Line $line, Col $column: $detail")

sealed class JsonValidationResult {
    data object Valid : JsonValidationResult()
    data class Invalid(val detail: String, val line: Int, val column: Int) : JsonValidationResult()
}

object JsonCodec {
    private const val MAX_DEPTH = 256

    fun parse(input: String): JsonValue {
        val parser = Parser(input)
        val value = parser.parseRoot()
        return value
    }

    fun prettyPrint(input: String, indentSpaces: Int = 2): String {
        val parsed = parse(input)
        return format(parsed, indentSpaces = indentSpaces.coerceAtLeast(1))
    }

    fun minify(input: String): String {
        val parsed = parse(input)
        return format(parsed, indentSpaces = null)
    }

    fun validate(input: String): JsonValidationResult {
        return try {
            parse(input)
            JsonValidationResult.Valid
        } catch (e: JsonParseException) {
            JsonValidationResult.Invalid(e.detail, e.line, e.column)
        }
    }

    fun format(value: JsonValue, indentSpaces: Int?): String {
        val sb = StringBuilder()
        writeValue(value, sb, indentSpaces, depth = 0)
        return sb.toString()
    }

    private fun writeValue(
        value: JsonValue,
        sb: StringBuilder,
        indentSpaces: Int?,
        depth: Int
    ) {
        when (value) {
            is JsonValue.JsonNull -> sb.append("null")
            is JsonValue.JsonBoolean -> sb.append(if (value.value) "true" else "false")
            is JsonValue.JsonNumber -> sb.append(value.raw)
            is JsonValue.JsonString -> writeEscapedString(value.value, sb)
            is JsonValue.JsonArray -> {
                if (value.items.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append('[')
                val childDepth = depth + 1
                value.items.forEachIndexed { idx, item ->
                    if (indentSpaces != null) {
                        sb.append('\n')
                        appendIndent(sb, indentSpaces * childDepth)
                    }
                    writeValue(item, sb, indentSpaces, childDepth)
                    if (idx < value.items.lastIndex) {
                        sb.append(',')
                    }
                }
                if (indentSpaces != null) {
                    sb.append('\n')
                    appendIndent(sb, indentSpaces * depth)
                }
                sb.append(']')
            }

            is JsonValue.JsonObject -> {
                if (value.entries.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append('{')
                val childDepth = depth + 1
                var idx = 0
                val lastIdx = value.entries.size - 1
                for ((k, v) in value.entries) {
                    if (indentSpaces != null) {
                        sb.append('\n')
                        appendIndent(sb, indentSpaces * childDepth)
                    }
                    writeEscapedString(k, sb)
                    sb.append(if (indentSpaces != null) ": " else ":")
                    writeValue(v, sb, indentSpaces, childDepth)
                    if (idx < lastIdx) {
                        sb.append(',')
                    }
                    idx++
                }
                if (indentSpaces != null) {
                    sb.append('\n')
                    appendIndent(sb, indentSpaces * depth)
                }
                sb.append('}')
            }
        }
    }

    private fun appendIndent(sb: StringBuilder, spaces: Int) {
        repeat(spaces) { sb.append(' ') }
    }

    private fun writeEscapedString(value: String, sb: StringBuilder) {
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
    }

    private class Parser(private val src: String) {
        private var pos = 0
        private var line = 1
        private var col = 1

        fun parseRoot(): JsonValue {
            skipWhitespace()
            if (isAtEnd()) {
                fail("Unexpected end of input")
            }
            val result = parseValue(0)
            skipWhitespace()
            if (!isAtEnd()) {
                fail("Unexpected trailing character '${peek()}'")
            }
            return result
        }

        private fun parseValue(depth: Int): JsonValue {
            if (depth > MAX_DEPTH) {
                fail("Maximum nesting depth ($MAX_DEPTH) exceeded")
            }
            skipWhitespace()
            if (isAtEnd()) {
                fail("Expected a JSON value")
            }
            return when (val ch = peek()) {
                '{' -> parseObject(depth + 1)
                '[' -> parseArray(depth + 1)
                '"' -> JsonValue.JsonString(parseString())
                't' -> parseLiteral("true", JsonValue.JsonBoolean(true))
                'f' -> parseLiteral("false", JsonValue.JsonBoolean(false))
                'n' -> parseLiteral("null", JsonValue.JsonNull)
                '-', in '0'..'9' -> parseNumber()
                else -> fail("Unexpected character '$ch'")
            }
        }

        private fun parseObject(depth: Int): JsonValue.JsonObject {
            advance() // '{'
            skipWhitespace()
            val map = LinkedHashMap<String, JsonValue>()
            if (!isAtEnd() && peek() == '}') {
                advance()
                return JsonValue.JsonObject(map)
            }
            while (true) {
                skipWhitespace()
                if (isAtEnd() || peek() != '"') {
                    fail("Expected string key in object")
                }
                val key = parseString()
                skipWhitespace()
                if (isAtEnd() || peek() != ':') {
                    fail("Expected ':' after object key")
                }
                advance()
                val value = parseValue(depth)
                map[key] = value
                skipWhitespace()
                if (isAtEnd()) {
                    fail("Unterminated object, expected ',' or '}'")
                }
                when (peek()) {
                    ',' -> {
                        advance()
                        skipWhitespace()
                        if (!isAtEnd() && peek() == '}') {
                            fail("Trailing comma in object is not allowed")
                        }
                    }

                    '}' -> {
                        advance()
                        return JsonValue.JsonObject(map)
                    }

                    else -> fail("Expected ',' or '}' in object, found '${peek()}'")
                }
            }
        }

        private fun parseArray(depth: Int): JsonValue.JsonArray {
            advance() // '['
            skipWhitespace()
            val list = ArrayList<JsonValue>()
            if (!isAtEnd() && peek() == ']') {
                advance()
                return JsonValue.JsonArray(list)
            }
            while (true) {
                val value = parseValue(depth)
                list.add(value)
                skipWhitespace()
                if (isAtEnd()) {
                    fail("Unterminated array, expected ',' or ']'")
                }
                when (peek()) {
                    ',' -> {
                        advance()
                        skipWhitespace()
                        if (!isAtEnd() && peek() == ']') {
                            fail("Trailing comma in array is not allowed")
                        }
                    }

                    ']' -> {
                        advance()
                        return JsonValue.JsonArray(list)
                    }

                    else -> fail("Expected ',' or ']' in array, found '${peek()}'")
                }
            }
        }

        private fun parseString(): String {
            advance() // opening '"'
            val sb = StringBuilder()
            while (!isAtEnd()) {
                val ch = advance()
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> {
                        if (isAtEnd()) {
                            fail("Unterminated escape sequence in string")
                        }
                        when (val esc = advance()) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) {
                                    fail("Incomplete Unicode escape sequence")
                                }
                                var codePoint = 0
                                repeat(4) {
                                    val hex = advance()
                                    val digit = Character.digit(hex, 16)
                                    if (digit < 0) {
                                        fail("Invalid hex digit '$hex' in Unicode escape")
                                    }
                                    codePoint = (codePoint shl 4) or digit
                                }
                                sb.append(codePoint.toChar())
                            }

                            else -> fail("Invalid escape character '\\$esc'")
                        }
                    }

                    ch.code < 0x20 -> fail("Unescaped control character in string")
                    else -> sb.append(ch)
                }
            }
            fail("Unterminated string literal")
        }

        private fun parseNumber(): JsonValue.JsonNumber {
            val start = pos
            if (peek() == '-') {
                advance()
                if (isAtEnd()) fail("Expected digit after '-'")
            }
            when {
                peek() == '0' -> {
                    advance()
                    if (!isAtEnd() && peek() in '0'..'9') {
                        fail("Leading zeros are not allowed in JSON numbers")
                    }
                }

                peek() in '1'..'9' -> {
                    while (!isAtEnd() && peek() in '0'..'9') {
                        advance()
                    }
                }

                else -> fail("Invalid number syntax")
            }

            if (!isAtEnd() && peek() == '.') {
                advance()
                if (isAtEnd() || peek() !in '0'..'9') {
                    fail("Expected digit after decimal point")
                }
                while (!isAtEnd() && peek() in '0'..'9') {
                    advance()
                }
            }

            if (!isAtEnd() && (peek() == 'e' || peek() == 'E')) {
                advance()
                if (!isAtEnd() && (peek() == '+' || peek() == '-')) {
                    advance()
                }
                if (isAtEnd() || peek() !in '0'..'9') {
                    fail("Expected digit in exponent")
                }
                while (!isAtEnd() && peek() in '0'..'9') {
                    advance()
                }
            }

            return JsonValue.JsonNumber(src.substring(start, pos))
        }

        private fun parseLiteral(literal: String, value: JsonValue): JsonValue {
            for (expected in literal) {
                if (isAtEnd() || peek() != expected) {
                    fail("Expected '$literal'")
                }
                advance()
            }
            return value
        }

        private fun skipWhitespace() {
            while (!isAtEnd()) {
                when (peek()) {
                    ' ', '\t', '\r', '\n' -> advance()
                    else -> return
                }
            }
        }

        private fun isAtEnd(): Boolean = pos >= src.length

        private fun peek(): Char = src[pos]

        private fun advance(): Char {
            val ch = src[pos++]
            if (ch == '\n') {
                line++
                col = 1
            } else {
                col++
            }
            return ch
        }

        private fun fail(detail: String): Nothing {
            throw JsonParseException(detail = detail, line = line, column = col, index = pos)
        }
    }
}
