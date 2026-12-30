package com.jerryteam.qrbox.engine

import java.io.ByteArrayOutputStream
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class WifiSecurity(val qrToken: String) {
    WPA("WPA"),
    WEP("WEP"),
    NONE("nopass")
}

sealed class ParsedQrPayload {
    data class Wifi(
        val ssid: String,
        val password: String,
        val security: String,
        val hidden: Boolean
    ) : ParsedQrPayload()

    data class Contact(
        val format: String,
        val name: String,
        val phone: String,
        val email: String,
        val org: String
    ) : ParsedQrPayload()

    data class UriLink(
        val rawUri: String,
        val scheme: String,
        val host: String,
        val path: String,
        val queryParams: List<Pair<String, String>>,
        val isHttp: Boolean
    ) : ParsedQrPayload()

    data class MailTo(
        val address: String,
        val subject: String,
        val body: String,
        val rawUri: String
    ) : ParsedQrPayload()

    data class Telephone(
        val number: String,
        val rawUri: String
    ) : ParsedQrPayload()

    data class Geo(
        val latitude: String,
        val longitude: String,
        val query: String,
        val rawUri: String
    ) : ParsedQrPayload()

    data class JsonContent(
        val prettyJson: String
    ) : ParsedQrPayload()

    data class PlainText(
        val text: String
    ) : ParsedQrPayload()
}

object QrPayloadCodec {

    fun formatWifiPayload(
        ssid: String,
        password: String,
        security: WifiSecurity,
        hidden: Boolean
    ): String {
        val cleanSsid = ssid.trim()
        if (cleanSsid.isEmpty()) return ""
        val sb = StringBuilder("WIFI:")
        sb.append("T:").append(security.qrToken).append(';')
        sb.append("S:").append(escapeQrValue(cleanSsid)).append(';')
        if (security != WifiSecurity.NONE && password.isNotEmpty()) {
            sb.append("P:").append(escapeQrValue(password)).append(';')
        }
        if (hidden) {
            sb.append("H:true;")
        }
        sb.append(';')
        return sb.toString()
    }

    fun formatMeCardPayload(
        name: String,
        phone: String,
        email: String
    ): String {
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanEmail = email.trim()
        if (cleanName.isEmpty() && cleanPhone.isEmpty() && cleanEmail.isEmpty()) return ""

        val sb = StringBuilder("MECARD:")
        if (cleanName.isNotEmpty()) {
            sb.append("N:").append(escapeQrValue(cleanName)).append(';')
        }
        if (cleanPhone.isNotEmpty()) {
            sb.append("TEL:").append(escapeQrValue(cleanPhone)).append(';')
        }
        if (cleanEmail.isNotEmpty()) {
            sb.append("EMAIL:").append(escapeQrValue(cleanEmail)).append(';')
        }
        sb.append(';')
        return sb.toString()
    }

    fun parsePayload(raw: String): ParsedQrPayload {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ParsedQrPayload.PlainText("")

        val upper = trimmed.uppercase(Locale.US)
        return when {
            upper.startsWith("WIFI:") -> parseWifi(trimmed)
            upper.startsWith("MECARD:") -> parseMeCard(trimmed)
            upper.startsWith("BEGIN:VCARD") -> parseVCard(trimmed)
            upper.startsWith("MAILTO:") -> parseMailTo(trimmed)
            upper.startsWith("TEL:") -> parseTel(trimmed)
            upper.startsWith("GEO:") -> parseGeo(trimmed)
            looksLikeUri(trimmed) -> parseUri(trimmed)
            else -> {
                val pretty = tryPrettyPrintJson(trimmed)
                if (pretty != null) {
                    ParsedQrPayload.JsonContent(pretty)
                } else {
                    ParsedQrPayload.PlainText(trimmed)
                }
            }
        }
    }

    private fun parseWifi(raw: String): ParsedQrPayload.Wifi {
        val body = raw.substring(5) // strip "WIFI:"
        val tokens = splitEscaped(body, ';')
        var ssid = ""
        var password = ""
        var security = "nopass"
        var hidden = false

        for (token in tokens) {
            if (token.isEmpty()) continue
            val colonIdx = indexOfUnescaped(token, ':')
            if (colonIdx <= 0) continue
            val key = token.substring(0, colonIdx).uppercase(Locale.US)
            val value = unescapeQrValue(token.substring(colonIdx + 1))
            when (key) {
                "S" -> ssid = value
                "P" -> password = value
                "T" -> security = value.ifBlank { "nopass" }
                "H" -> hidden = value.equals("true", ignoreCase = true)
            }
        }
        return ParsedQrPayload.Wifi(
            ssid = ssid,
            password = password,
            security = security,
            hidden = hidden
        )
    }

    private fun parseMeCard(raw: String): ParsedQrPayload.Contact {
        val body = raw.substring(7) // strip "MECARD:"
        val tokens = splitEscaped(body, ';')
        var name = ""
        var phone = ""
        var email = ""
        var org = ""

        for (token in tokens) {
            if (token.isEmpty()) continue
            val colonIdx = indexOfUnescaped(token, ':')
            if (colonIdx <= 0) continue
            val key = token.substring(0, colonIdx).uppercase(Locale.US)
            val value = unescapeQrValue(token.substring(colonIdx + 1))
            when (key) {
                "N" -> name = value
                "TEL" -> if (phone.isEmpty()) phone = value
                "EMAIL" -> if (email.isEmpty()) email = value
                "ORG" -> if (org.isEmpty()) org = value
            }
        }
        return ParsedQrPayload.Contact(
            format = "MECARD",
            name = name,
            phone = phone,
            email = email,
            org = org
        )
    }

    private fun parseVCard(raw: String): ParsedQrPayload.Contact {
        var fn = ""
        var nField = ""
        var phone = ""
        var email = ""
        var org = ""

        val unfolded = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("\n[ \t]"), "")
        val lines = unfolded.split('\n')
        for (line in lines) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val propName = line.substring(0, colonIdx)
                .substringBefore(';')
                .substringAfterLast('.')
                .trim()
                .uppercase(Locale.US)
            val rawValue = line.substring(colonIdx + 1).trim()
            val value = unescapeVCardValue(rawValue)
            when (propName) {
                "FN" -> if (fn.isEmpty()) fn = value
                "N" -> if (nField.isEmpty()) {
                    nField = splitEscaped(rawValue, ';')
                        .map { unescapeVCardValue(it).trim() }
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                }
                "TEL" -> if (phone.isEmpty()) phone = value
                "EMAIL" -> if (email.isEmpty()) email = value
                "ORG" -> if (org.isEmpty()) {
                    org = splitEscaped(rawValue, ';')
                        .map { unescapeVCardValue(it).trim() }
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                }
            }
        }

        return ParsedQrPayload.Contact(
            format = "VCARD",
            name = fn.ifEmpty { nField },
            phone = phone,
            email = email,
            org = org
        )
    }

    private fun unescapeVCardValue(value: String): String {
        if (!value.contains('\\')) return value
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    'n', 'N' -> sb.append('\n')
                    ',', ';', '\\' -> sb.append(next)
                    else -> {
                        sb.append('\\')
                        sb.append(next)
                    }
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun parseMailTo(raw: String): ParsedQrPayload.MailTo {
        val afterScheme = raw.substring(7)
        val qIdx = afterScheme.indexOf('?')
        val address = decodeUrlComponent(if (qIdx >= 0) afterScheme.substring(0, qIdx) else afterScheme)
        val params = if (qIdx >= 0) parseQueryParams(afterScheme.substring(qIdx + 1)) else emptyList()
        val subject = params.firstOrNull { it.first.equals("subject", ignoreCase = true) }?.second ?: ""
        val body = params.firstOrNull { it.first.equals("body", ignoreCase = true) }?.second ?: ""
        return ParsedQrPayload.MailTo(
            address = address,
            subject = subject,
            body = body,
            rawUri = raw
        )
    }

    private fun parseTel(raw: String): ParsedQrPayload.Telephone {
        val number = raw.substring(4).trim()
        return ParsedQrPayload.Telephone(number = number, rawUri = raw)
    }

    private fun parseGeo(raw: String): ParsedQrPayload.Geo {
        val afterScheme = raw.substring(4)
        val qIdx = afterScheme.indexOf('?')
        val coordsPart = if (qIdx >= 0) afterScheme.substring(0, qIdx) else afterScheme
        val params = if (qIdx >= 0) parseQueryParams(afterScheme.substring(qIdx + 1)) else emptyList()
        val parts = coordsPart.split(',')
        val lat = parts.getOrNull(0)?.trim() ?: ""
        val lng = parts.getOrNull(1)?.trim() ?: ""
        val query = params.firstOrNull { it.first.equals("q", ignoreCase = true) }?.second ?: ""
        return ParsedQrPayload.Geo(
            latitude = lat,
            longitude = lng,
            query = query,
            rawUri = raw
        )
    }

    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.+")

    private fun looksLikeUri(text: String): Boolean {
        return !text.any { it.isWhitespace() } && SCHEME_REGEX.matches(text)
    }

    private fun parseUri(raw: String): ParsedQrPayload.UriLink {
        val schemeEnd = raw.indexOf("://")
        val fallbackScheme = if (schemeEnd > 0) raw.substring(0, schemeEnd) else ""
        val uri = runCatching { URI(raw) }.getOrNull()

        val scheme = (uri?.scheme ?: fallbackScheme).lowercase(Locale.US)
        val host = uri?.host
            ?: uri?.rawAuthority?.substringBefore(':')
            ?: raw.substring(schemeEnd + 3).substringBefore('/').substringBefore('?').substringBefore('#')
        val path = uri?.rawPath?.ifEmpty { "/" }
            ?: run {
                val afterAuth = raw.substring(schemeEnd + 3)
                val slashIdx = afterAuth.indexOf('/')
                if (slashIdx >= 0) {
                    afterAuth.substring(slashIdx).substringBefore('?').substringBefore('#')
                } else {
                    ""
                }
            }
        val rawQuery = uri?.rawQuery ?: run {
            val qIdx = raw.indexOf('?')
            if (qIdx >= 0) raw.substring(qIdx + 1).substringBefore('#') else null
        }
        val queryParams = if (!rawQuery.isNullOrEmpty()) parseQueryParams(rawQuery) else emptyList()
        val isHttp = scheme == "http" || scheme == "https"

        return ParsedQrPayload.UriLink(
            rawUri = raw,
            scheme = scheme,
            host = host,
            path = path,
            queryParams = queryParams,
            isHttp = isHttp
        )
    }

    fun parseQueryParams(rawQuery: String): List<Pair<String, String>> {
        if (rawQuery.isBlank()) return emptyList()
        return rawQuery.split('&')
            .filter { it.isNotEmpty() }
            .map { pair ->
                val eqIdx = pair.indexOf('=')
                if (eqIdx >= 0) {
                    decodeUrlComponent(pair.substring(0, eqIdx)) to
                        decodeUrlComponent(pair.substring(eqIdx + 1))
                } else {
                    decodeUrlComponent(pair) to ""
                }
            }
    }

    private fun decodeUrlComponent(value: String): String {
        if (!value.contains('%')) return value
        val out = ByteArrayOutputStream(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length) {
                val hi = Character.digit(value[i + 1], 16)
                val lo = Character.digit(value[i + 2], 16)
                if (hi >= 0 && lo >= 0) {
                    out.write((hi shl 4) or lo)
                    i += 3
                    continue
                }
            }
            val bytes = ch.toString().toByteArray(StandardCharsets.UTF_8)
            out.write(bytes)
            i++
        }
        return String(out.toByteArray(), StandardCharsets.UTF_8)
    }

    fun escapeQrValue(value: String): String {
        val sb = StringBuilder(value.length + 4)
        for (ch in value) {
            if (ch == '\\' || ch == ';' || ch == ',' || ch == ':' || ch == '"') {
                sb.append('\\')
            }
            sb.append(ch)
        }
        return sb.toString()
    }

    fun unescapeQrValue(value: String): String {
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                sb.append(value[i + 1])
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun splitEscaped(input: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in input) {
            if (escaped) {
                current.append('\\').append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == delimiter) {
                result.add(current.toString())
                current.clear()
            } else {
                current.append(ch)
            }
        }
        if (escaped) current.append('\\')
        if (current.isNotEmpty()) {
            result.add(current.toString())
        }
        return result
    }

    private fun indexOfUnescaped(input: String, target: Char): Int {
        var escaped = false
        for (i in input.indices) {
            val ch = input[i]
            if (escaped) {
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == target) {
                return i
            }
        }
        return -1
    }

    /**
     * Pure-Kotlin JSON validator & pretty-printer for object/array QR payloads.
     * Returns null if [raw] is not valid JSON object/array.
     */
    fun tryPrettyPrintJson(raw: String): String? {
        val trimmed = raw.trim()
        if (!((trimmed.startsWith("{") && trimmed.endsWith("}")) ||
                (trimmed.startsWith("[") && trimmed.endsWith("]")))
        ) {
            return null
        }
        return runCatching {
            val parser = SimpleJsonPrettyPrinter(trimmed)
            parser.format()
        }.getOrNull()
    }

    private class SimpleJsonPrettyPrinter(private val input: String) {
        private var pos = 0

        fun format(): String {
            val out = StringBuilder(input.length + 32)
            writeValue(out, 0)
            skipWhitespace()
            if (pos != input.length) {
                throw IllegalArgumentException("Trailing content at $pos")
            }
            return out.toString()
        }

        private fun writeValue(out: StringBuilder, indent: Int) {
            skipWhitespace()
            if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
            when (input[pos]) {
                '{' -> writeObject(out, indent)
                '[' -> writeArray(out, indent)
                '"' -> writeString(out)
                't' -> writeLiteral(out, "true")
                'f' -> writeLiteral(out, "false")
                'n' -> writeLiteral(out, "null")
                else -> writeNumber(out)
            }
        }

        private fun writeObject(out: StringBuilder, indent: Int) {
            pos++ // '{'
            skipWhitespace()
            if (pos < input.length && input[pos] == '}') {
                pos++
                out.append("{}")
                return
            }
            out.append("{\n")
            var first = true
            while (pos < input.length) {
                if (!first) out.append(",\n")
                first = false
                appendIndent(out, indent + 2)
                skipWhitespace()
                writeString(out)
                skipWhitespace()
                if (pos >= input.length || input[pos] != ':') {
                    throw IllegalArgumentException("Expected ':'")
                }
                pos++
                out.append(": ")
                writeValue(out, indent + 2)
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
            out.append('\n')
            appendIndent(out, indent)
            out.append('}')
        }

        private fun writeArray(out: StringBuilder, indent: Int) {
            pos++ // '['
            skipWhitespace()
            if (pos < input.length && input[pos] == ']') {
                pos++
                out.append("[]")
                return
            }
            out.append("[\n")
            var first = true
            while (pos < input.length) {
                if (!first) out.append(",\n")
                first = false
                appendIndent(out, indent + 2)
                writeValue(out, indent + 2)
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
            out.append('\n')
            appendIndent(out, indent)
            out.append(']')
        }

        private fun writeString(out: StringBuilder) {
            if (pos >= input.length || input[pos] != '"') {
                throw IllegalArgumentException("Expected string")
            }
            out.append('"')
            pos++
            while (pos < input.length) {
                val ch = input[pos++]
                out.append(ch)
                if (ch == '\\') {
                    if (pos >= input.length) throw IllegalArgumentException("Bad escape")
                    out.append(input[pos++])
                } else if (ch == '"') {
                    return
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun writeLiteral(out: StringBuilder, literal: String) {
            if (!input.startsWith(literal, pos)) {
                throw IllegalArgumentException("Expected $literal")
            }
            out.append(literal)
            pos += literal.length
        }

        private fun writeNumber(out: StringBuilder) {
            val start = pos
            if (pos < input.length && input[pos] == '-') pos++
            var digits = 0
            while (pos < input.length && input[pos].isDigit()) {
                pos++
                digits++
            }
            if (digits == 0) throw IllegalArgumentException("Invalid number")
            if (pos < input.length && input[pos] == '.') {
                pos++
                var frac = 0
                while (pos < input.length && input[pos].isDigit()) {
                    pos++
                    frac++
                }
                if (frac == 0) throw IllegalArgumentException("Invalid fraction")
            }
            if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                pos++
                if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                var exp = 0
                while (pos < input.length && input[pos].isDigit()) {
                    pos++
                    exp++
                }
                if (exp == 0) throw IllegalArgumentException("Invalid exponent")
            }
            out.append(input, start, pos)
        }

        private fun appendIndent(out: StringBuilder, count: Int) {
            repeat(count) { out.append(' ') }
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }
    }
}
