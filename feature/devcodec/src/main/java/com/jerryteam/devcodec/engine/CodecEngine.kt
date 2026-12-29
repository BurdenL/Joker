package com.jerryteam.devcodec.engine

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs

enum class HashAlgorithm(val jcaName: String) {
    MD5("MD5"),
    SHA1("SHA-1"),
    SHA256("SHA-256"),
    SHA512("SHA-512")
}

enum class TimestampUnit {
    AUTO,
    SECONDS,
    MILLISECONDS
}

data class JwtClaimTime(
    val epochSeconds: Long,
    val localFormatted: String,
    val utcFormatted: String
)

data class JwtDecodeResult(
    val headerPretty: String,
    val payloadPretty: String,
    val signature: String,
    val algorithm: String?,
    val issuedAt: JwtClaimTime?,
    val expiresAt: JwtClaimTime?,
    val notBefore: JwtClaimTime?,
    val isExpired: Boolean?,
    val isNotYetValid: Boolean?
)

enum class JwtErrorReason {
    INVALID_FORMAT,
    INVALID_HEADER,
    INVALID_PAYLOAD
}

sealed class JwtDecodeOutcome {
    data class Success(val result: JwtDecodeResult) : JwtDecodeOutcome()
    data class Failure(val reason: JwtErrorReason) : JwtDecodeOutcome()
}

data class TimestampConversion(
    val epochSeconds: Long,
    val epochMillis: Long,
    val localFormatted: String,
    val utcFormatted: String,
    val isoUtc: String
)

object CodecEngine {
    private const val STANDARD_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private const val URL_SAFE_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private val STANDARD_DECODE_TABLE = IntArray(128) { -1 }.apply {
        STANDARD_ALPHABET.forEachIndexed { idx, ch -> this[ch.code] = idx }
    }

    private val URL_SAFE_DECODE_TABLE = IntArray(128) { -1 }.apply {
        URL_SAFE_ALPHABET.forEachIndexed { idx, ch -> this[ch.code] = idx }
    }

    // Standard RFC 4648 Base64 & Base64URL (pure Kotlin, works on API 24+ and JVM tests)
    fun encodeBase64(
        input: ByteArray,
        urlSafe: Boolean = false,
        pad: Boolean = !urlSafe
    ): String {
        if (input.isEmpty()) return ""
        val alphabet = if (urlSafe) URL_SAFE_ALPHABET else STANDARD_ALPHABET
        val sb = StringBuilder(((input.size + 2) / 3) * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val hasB1 = i + 1 < input.size
            val hasB2 = i + 2 < input.size
            val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(alphabet[(triple ushr 18) and 0x3F])
            sb.append(alphabet[(triple ushr 12) and 0x3F])
            if (hasB1) {
                sb.append(alphabet[(triple ushr 6) and 0x3F])
            } else if (pad) {
                sb.append('=')
            }
            if (hasB2) {
                sb.append(alphabet[triple and 0x3F])
            } else if (pad) {
                sb.append('=')
            }
            i += 3
        }
        return sb.toString()
    }

    fun encodeBase64String(
        input: String,
        urlSafe: Boolean = false,
        pad: Boolean = !urlSafe
    ): String {
        return encodeBase64(input.toByteArray(StandardCharsets.UTF_8), urlSafe = urlSafe, pad = pad)
    }

    fun decodeBase64(input: String, urlSafe: Boolean = false): ByteArray {
        val cleaned = buildString(input.length) {
            for (ch in input) {
                if (!ch.isWhitespace()) append(ch)
            }
        }
        if (cleaned.isEmpty()) return ByteArray(0)

        var padCount = 0
        var end = cleaned.length
        while (end > 0 && cleaned[end - 1] == '=') {
            padCount++
            end--
        }
        if (padCount > 2) {
            throw IllegalArgumentException("Invalid Base64 padding")
        }
        val dataLen = end
        val remainder = dataLen % 4
        if (remainder == 1) {
            throw IllegalArgumentException("Invalid Base64 length")
        }
        if (padCount > 0 && cleaned.length % 4 != 0) {
            throw IllegalArgumentException("Invalid padded Base64 length")
        }

        val table = if (urlSafe) URL_SAFE_DECODE_TABLE else STANDARD_DECODE_TABLE
        val outputLen = (dataLen / 4) * 3 + when (remainder) {
            2 -> 1
            3 -> 2
            else -> 0
        }
        val out = ByteArray(outputLen)
        var outIdx = 0
        var i = 0

        fun decodeChar(ch: Char): Int {
            val code = ch.code
            if (code >= 128) throw IllegalArgumentException("Invalid Base64 character '$ch'")
            val v = table[code]
            if (v < 0) throw IllegalArgumentException("Invalid Base64 character '$ch'")
            return v
        }

        while (i + 4 <= dataLen) {
            val v0 = decodeChar(cleaned[i])
            val v1 = decodeChar(cleaned[i + 1])
            val v2 = decodeChar(cleaned[i + 2])
            val v3 = decodeChar(cleaned[i + 3])
            val triple = (v0 shl 18) or (v1 shl 12) or (v2 shl 6) or v3
            out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
            out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
            out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }

        when (remainder) {
            2 -> {
                val v0 = decodeChar(cleaned[i])
                val v1 = decodeChar(cleaned[i + 1])
                out[outIdx] = (((v0 shl 2) or (v1 ushr 4)) and 0xFF).toByte()
            }

            3 -> {
                val v0 = decodeChar(cleaned[i])
                val v1 = decodeChar(cleaned[i + 1])
                val v2 = decodeChar(cleaned[i + 2])
                out[outIdx++] = (((v0 shl 2) or (v1 ushr 4)) and 0xFF).toByte()
                out[outIdx] = ((((v1 and 0x0F) shl 4) or (v2 ushr 2)) and 0xFF).toByte()
            }
        }

        return out
    }

    fun decodeBase64String(input: String, urlSafe: Boolean = false): String {
        return String(decodeBase64(input, urlSafe = urlSafe), StandardCharsets.UTF_8)
    }

    // URL encode/decode (uses UTF-8 String overload for minSdk 24 compatibility)
    fun urlEncode(input: String): String {
        return URLEncoder.encode(input, "UTF-8").replace("+", "%20")
    }

    fun urlDecode(input: String): String {
        return URLDecoder.decode(input, "UTF-8")
    }

    // Hashing (MD5, SHA-1, SHA-256, SHA-512)
    fun computeHash(
        input: String,
        algorithm: HashAlgorithm,
        uppercase: Boolean = false
    ): String {
        val digest = MessageDigest.getInstance(algorithm.jcaName)
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        val hexChars = if (uppercase) "0123456789ABCDEF" else "0123456789abcdef"
        val sb = StringBuilder(digest.size * 2)
        for (byte in digest) {
            val unsigned = byte.toInt() and 0xFF
            sb.append(hexChars[unsigned ushr 4])
            sb.append(hexChars[unsigned and 0x0F])
        }
        return sb.toString()
    }

    fun computeAllHashes(
        input: String,
        uppercase: Boolean = false
    ): Map<HashAlgorithm, String> {
        val map = LinkedHashMap<HashAlgorithm, String>(HashAlgorithm.entries.size)
        for (algo in HashAlgorithm.entries) {
            map[algo] = computeHash(input, algo, uppercase)
        }
        return map
    }

    // JWT Decoder
    fun decodeJwt(
        rawToken: String,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): JwtDecodeOutcome {
        val trimmed = rawToken.trim().let { token ->
            if (token.startsWith("Bearer ", ignoreCase = true)) {
                token.substring(7).trim()
            } else {
                token
            }
        }
        val parts = trimmed.split('.')
        if (parts.size != 3 || parts[0].isEmpty() || parts[1].isEmpty()) {
            return JwtDecodeOutcome.Failure(JwtErrorReason.INVALID_FORMAT)
        }

        val headerObj = try {
            val headerJson = decodeBase64String(parts[0], urlSafe = true)
            JsonCodec.parse(headerJson) as? JsonValue.JsonObject
                ?: return JwtDecodeOutcome.Failure(JwtErrorReason.INVALID_HEADER)
        } catch (_: Exception) {
            return JwtDecodeOutcome.Failure(JwtErrorReason.INVALID_HEADER)
        }

        val payloadObj = try {
            val payloadJson = decodeBase64String(parts[1], urlSafe = true)
            JsonCodec.parse(payloadJson) as? JsonValue.JsonObject
                ?: return JwtDecodeOutcome.Failure(JwtErrorReason.INVALID_PAYLOAD)
        } catch (_: Exception) {
            return JwtDecodeOutcome.Failure(JwtErrorReason.INVALID_PAYLOAD)
        }

        val alg = (headerObj.entries["alg"] as? JsonValue.JsonString)?.value
        val iatSec = (payloadObj.entries["iat"] as? JsonValue.JsonNumber)?.asLongOrNull()
        val expSec = (payloadObj.entries["exp"] as? JsonValue.JsonNumber)?.asLongOrNull()
        val nbfSec = (payloadObj.entries["nbf"] as? JsonValue.JsonNumber)?.asLongOrNull()

        fun buildClaimTime(epochSec: Long?): JwtClaimTime? {
            if (epochSec == null) return null
            val millis = epochSec * 1000L
            return JwtClaimTime(
                epochSeconds = epochSec,
                localFormatted = formatDateTime(millis, localTimeZone),
                utcFormatted = formatDateTime(millis, UTC_TIME_ZONE)
            )
        }

        val result = JwtDecodeResult(
            headerPretty = JsonCodec.format(headerObj, indentSpaces = 2),
            payloadPretty = JsonCodec.format(payloadObj, indentSpaces = 2),
            signature = parts[2],
            algorithm = alg,
            issuedAt = buildClaimTime(iatSec),
            expiresAt = buildClaimTime(expSec),
            notBefore = buildClaimTime(nbfSec),
            isExpired = expSec?.let { nowEpochSeconds >= it },
            isNotYetValid = nbfSec?.let { nowEpochSeconds < it }
        )
        return JwtDecodeOutcome.Success(result)
    }

    fun buildSampleJwt(nowEpochSeconds: Long = System.currentTimeMillis() / 1000L): String {
        val header = """{"alg":"HS256","typ":"JWT"}"""
        val exp = nowEpochSeconds + 3600L
        val payload = """{"sub":"1234567890","name":"Developer","role":"admin","iat":$nowEpochSeconds,"nbf":$nowEpochSeconds,"exp":$exp}"""
        val headerB64 = encodeBase64String(header, urlSafe = true, pad = false)
        val payloadB64 = encodeBase64String(payload, urlSafe = true, pad = false)
        val signature = "sample_offline_signature_not_verified"
        return "$headerB64.$payloadB64.$signature"
    }

    // Timestamp & Date utilities
    private val UTC_TIME_ZONE: TimeZone = TimeZone.getTimeZone("UTC")

    fun convertEpochMillis(
        epochMillis: Long,
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): TimestampConversion {
        return TimestampConversion(
            epochSeconds = epochMillis.floorDiv(1000L),
            epochMillis = epochMillis,
            localFormatted = formatDateTime(epochMillis, localTimeZone),
            utcFormatted = formatDateTime(epochMillis, UTC_TIME_ZONE),
            isoUtc = formatIsoUtc(epochMillis)
        )
    }

    private val FRACTIONAL_SECONDS_PATTERN = Regex("\\.(\\d{1,9})(?=(?:Z|[+-]\\d{2}:?\\d{2})?\$)")

    fun parseUnixTimestamp(
        input: String,
        unit: TimestampUnit = TimestampUnit.AUTO,
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): TimestampConversion? {
        val raw = input.trim().toLongOrNull() ?: return null
        val maxSeconds = Long.MAX_VALUE / 1000L
        val minSeconds = Long.MIN_VALUE / 1000L
        val epochMillis = when (unit) {
            TimestampUnit.SECONDS -> {
                if (raw > maxSeconds || raw < minSeconds) return null
                raw * 1000L
            }
            TimestampUnit.MILLISECONDS -> raw
            TimestampUnit.AUTO -> {
                val isMillis = raw <= -100_000_000_000L || raw >= 100_000_000_000L
                if (isMillis) raw else raw * 1000L
            }
        }
        return convertEpochMillis(epochMillis, localTimeZone)
    }

    private fun normalizeFractionalSeconds(raw: String): String {
        return FRACTIONAL_SECONDS_PATTERN.replace(raw) { match ->
            val digits = match.groupValues[1]
            "." + digits.padEnd(3, '0').take(3)
        }
    }

    fun parseDateString(
        input: String,
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): TimestampConversion? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val normalized = normalizeFractionalSeconds(trimmed)

        val patterns: List<Pair<String, TimeZone?>> = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'" to UTC_TIME_ZONE,
            "yyyy-MM-dd'T'HH:mm:ss'Z'" to UTC_TIME_ZONE,
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX" to null,
            "yyyy-MM-dd'T'HH:mm:ssXXX" to null,
            "yyyy-MM-dd'T'HH:mm:ss.SSS" to localTimeZone,
            "yyyy-MM-dd'T'HH:mm:ss" to localTimeZone,
            "yyyy-MM-dd HH:mm:ss.SSS" to localTimeZone,
            "yyyy-MM-dd HH:mm:ss" to localTimeZone,
            "yyyy-MM-dd HH:mm" to localTimeZone,
            "yyyy-MM-dd" to localTimeZone,
            "yyyy/MM/dd HH:mm:ss" to localTimeZone,
            "yyyy/MM/dd" to localTimeZone
        )

        for ((pattern, tz) in patterns) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                if (tz != null) {
                    timeZone = tz
                }
            }
            val parsed = runCatching {
                val parsePos = java.text.ParsePosition(0)
                val date = sdf.parse(normalized, parsePos)
                if (date != null && parsePos.index == normalized.length) date else null
            }.getOrNull()
            if (parsed != null) {
                return convertEpochMillis(parsed.time, localTimeZone)
            }
        }
        return null
    }

    fun formatDateTime(epochMillis: Long, timeZone: TimeZone): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            this.timeZone = timeZone
        }
        return sdf.format(Date(epochMillis))
    }

    fun formatIsoUtc(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = UTC_TIME_ZONE
        }
        return sdf.format(Date(epochMillis))
    }

    // UUID v4 Generator
    fun generateUuids(
        count: Int,
        uppercase: Boolean = false,
        withoutHyphens: Boolean = false
    ): List<String> {
        val safeCount = count.coerceIn(1, 100)
        return List(safeCount) {
            var uuid = UUID.randomUUID().toString()
            if (withoutHyphens) {
                uuid = uuid.replace("-", "")
            }
            if (uppercase) {
                uuid = uuid.uppercase(Locale.US)
            }
            uuid
        }
    }
}
