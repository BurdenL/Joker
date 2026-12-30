package com.jerryteam.testdata.engine

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.text.BreakIterator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.TimeZone
import java.util.UUID

enum class CharsetKind {
    ASCII_ALNUM,
    CJK,
    DIGITS,
    EMOJI_ZWJ,
    SPECIAL_SYMBOLS
}

enum class EdgeCaseKind {
    MULTI_SCRIPT_RTL,
    EMOJI_ZWJ,
    WHITESPACE_ZERO_WIDTH,
    ESCAPING_QUOTES,
    SQL_XSS_PROBES,
    NUMERIC_EXTREMES
}

data class EdgeCasePayload(
    val kind: EdgeCaseKind,
    val payload: String,
    val isQaProbe: Boolean = false
)

data class MockIdentityBundle(
    val email: String,
    val mobile: String,
    val password: String,
    val uuid: String,
    val jsonUser: String
)

object TestDataGenerator {

    const val MAX_BOUNDARY_LENGTH: Int = 20_000
    val LENGTH_PRESETS: List<Int> = listOf(16, 64, 255, 1024, 4096)
    val PASSWORD_LENGTHS: List<Int> = listOf(12, 16, 24)

    private val secureRandom = SecureRandom()

    private const val UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
    private const val DIGITS = "0123456789"
    private const val ASCII_ALNUM_CHARS = "$UPPERCASE$LOWERCASE$DIGITS"
    private const val PASSWORD_SYMBOLS = "!@#\$%^&*()-_=+[]{}?"
    private const val SPECIAL_CHARS = "!@#\$%^&*()-_=+[]{}|;:'\",.<>?/`~\\"
    private const val CJK_CHARS =
        "测试数据边界字符质量验证开发工具盒常用汉字示例输入表单性能压力长文本渲染排版对齐"

    private val EMOJI_ZWJ_TOKENS: List<String> = listOf(
        "👨‍👩‍👧‍👦",
        "🏳️‍🌈",
        "👩🏽‍💻",
        "🧑🏾‍🚀",
        "👨‍❤️‍💋‍👨",
        "🧪",
        "🔥",
        "🚀",
        "1️⃣",
        "🇺🇸",
        "🫠",
        "🦊"
    )

    private val FIRST_NAMES = listOf(
        "alex", "casey", "devon", "harper", "jordan", "morgan", "quinn", "riley", "taylor", "skyler"
    )
    private val LAST_NAMES = listOf(
        "chen", "garcia", "kim", "lin", "patel", "sato", "smith", "tanaka", "wang", "zhang"
    )
    private val TEST_DOMAINS = listOf(
        "example.test", "qa.example.com", "sandbox.example.org", "staging.example.net"
    )
    private val ROLES = listOf("qa_tester", "developer", "viewer", "staging_admin")

    val EDGE_CASE_PAYLOADS: List<EdgeCasePayload> = listOf(
        EdgeCasePayload(
            kind = EdgeCaseKind.MULTI_SCRIPT_RTL,
            payload = "العربية / עברית / 日本語 / 한국어 / Ελληνικά / Кириллица — LTR\u202Eoverride\u202C"
        ),
        EdgeCasePayload(
            kind = EdgeCaseKind.EMOJI_ZWJ,
            payload = "👨‍👩‍👧‍👦 🏳️‍🌈 👩🏽‍💻 🧑🏾‍🚀 🇺🇸 1️⃣ 👨‍❤️‍💋‍👨 🫠"
        ),
        EdgeCasePayload(
            kind = EdgeCaseKind.WHITESPACE_ZERO_WIDTH,
            payload = "leading\t\ttab\u00A0NBSP\u200BZWSP\u200C\u200D\uFEFFBOM\r\ntrailing   "
        ),
        EdgeCasePayload(
            kind = EdgeCaseKind.ESCAPING_QUOTES,
            payload = "\"double\" 'single' \\backslash\\ <tag attr=\"1\"> & %20 %00 \${env} `tick`"
        ),
        EdgeCasePayload(
            kind = EdgeCaseKind.SQL_XSS_PROBES,
            payload = "' OR '1'='1' -- ; DROP TABLE users; <script>alert(1)</script> <img src=x onerror=alert(1)>",
            isQaProbe = true
        ),
        EdgeCasePayload(
            kind = EdgeCaseKind.NUMERIC_EXTREMES,
            payload = "${Int.MAX_VALUE} | ${Int.MIN_VALUE} | ${Long.MAX_VALUE} | -0.0 | NaN | Infinity | 99999999999999999999"
        )
    )

    fun clampLength(requested: Int): Int {
        return requested.coerceIn(0, MAX_BOUNDARY_LENGTH)
    }

    /**
     * Generates a boundary test string.
     * For single-UTF-16-unit charsets (ASCII_ALNUM, CJK, DIGITS, SPECIAL_SYMBOLS),
     * the returned string has exact `.length == clampLength(length)`.
     * For EMOJI_ZWJ, generates `clampLength(length)` emoji / ZWJ cluster tokens.
     */
    fun generateBoundaryString(
        length: Int,
        charset: CharsetKind,
        random: Random = secureRandom
    ): String {
        val count = clampLength(length)
        if (count == 0) return ""

        if (charset == CharsetKind.EMOJI_ZWJ) {
            val sb = StringBuilder(count * 4)
            for (i in 0 until count) {
                sb.append(EMOJI_ZWJ_TOKENS[random.nextInt(EMOJI_ZWJ_TOKENS.size)])
            }
            return sb.toString()
        }

        val pool = when (charset) {
            CharsetKind.ASCII_ALNUM -> ASCII_ALNUM_CHARS
            CharsetKind.CJK -> CJK_CHARS
            CharsetKind.DIGITS -> DIGITS
            CharsetKind.SPECIAL_SYMBOLS -> SPECIAL_CHARS
            CharsetKind.EMOJI_ZWJ -> ASCII_ALNUM_CHARS
        }

        val chars = CharArray(count)
        for (i in 0 until count) {
            chars[i] = pool[random.nextInt(pool.length)]
        }
        return String(chars)
    }

    fun utf8ByteCount(text: String): Int {
        if (text.isEmpty()) return 0
        return text.toByteArray(StandardCharsets.UTF_8).size
    }

    /**
     * Truncates [text] to at most [maxCodeUnits] UTF-16 code units without splitting
     * surrogate pairs, variation selectors, or Emoji ZWJ grapheme clusters.
     */
    fun truncatePreviewSafely(text: String, maxCodeUnits: Int): String {
        if (maxCodeUnits <= 0) return ""
        if (text.length <= maxCodeUnits) return text

        var cut = maxCodeUnits
        // Use BreakIterator to find a clean grapheme boundary <= maxCodeUnits
        val iter = BreakIterator.getCharacterInstance(Locale.ROOT)
        iter.setText(text)
        val boundary = iter.preceding(cut + 1)
        if (boundary != BreakIterator.DONE && boundary > 0) {
            cut = boundary
        }

        // Guard against splitting a surrogate pair
        if (cut > 0 && cut < text.length && Character.isHighSurrogate(text[cut - 1]) && Character.isLowSurrogate(text[cut])) {
            cut--
        }

        // Guard against cutting right before or after a ZWJ (\u200D) or variation selector (\uFE0F / \u20E3)
        while (cut > 0 && cut < text.length) {
            val prev = text[cut - 1]
            val next = text[cut]
            val isBrokenJoin = prev == '\u200D' ||
                next == '\u200D' ||
                next == '\uFE0F' ||
                next == '\u20E3' ||
                (Character.isHighSurrogate(next) && cut + 1 < text.length &&
                    Character.toCodePoint(next, text[cut + 1]) in 0x1F3FB..0x1F3FF)
            if (!isBrokenJoin) break
            val prevBoundary = iter.preceding(cut)
            cut = if (prevBoundary != BreakIterator.DONE && prevBoundary >= 0) prevBoundary else cut - 1
        }

        if (cut <= 0) {
            // Fallback: avoid splitting high surrogate at least
            cut = maxCodeUnits
            if (cut > 0 && Character.isHighSurrogate(text[cut - 1])) {
                cut--
            }
        }
        return text.substring(0, cut)
    }

    fun generateEmail(random: Random = secureRandom): String {
        val first = FIRST_NAMES[random.nextInt(FIRST_NAMES.size)]
        val last = LAST_NAMES[random.nextInt(LAST_NAMES.size)]
        val suffix = 1000 + random.nextInt(9000)
        val domain = TEST_DOMAINS[random.nextInt(TEST_DOMAINS.size)]
        return "qa.$first.$last$suffix@$domain"
    }

    fun generateTestMobile(random: Random = secureRandom): String {
        val mid = random.nextInt(100)
        val tail = random.nextInt(10_000)
        return String.format(Locale.US, "+1-555-01%02d-%04d", mid, tail)
    }

    /**
     * Generates a strong password guaranteed to contain at least one uppercase letter,
     * one lowercase letter, one digit, and one special symbol.
     */
    fun generateStrongPassword(
        length: Int = 16,
        random: Random = secureRandom
    ): String {
        val targetLength = length.coerceIn(4, 128)
        val allChars = "$UPPERCASE$LOWERCASE$DIGITS$PASSWORD_SYMBOLS"
        val chars = CharArray(targetLength)
        chars[0] = UPPERCASE[random.nextInt(UPPERCASE.length)]
        chars[1] = LOWERCASE[random.nextInt(LOWERCASE.length)]
        chars[2] = DIGITS[random.nextInt(DIGITS.length)]
        chars[3] = PASSWORD_SYMBOLS[random.nextInt(PASSWORD_SYMBOLS.length)]
        for (i in 4 until targetLength) {
            chars[i] = allChars[random.nextInt(allChars.length)]
        }
        // Fisher-Yates shuffle
        for (i in targetLength - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    fun generateUuidV4(): String = UUID.randomUUID().toString()

    fun generateMockJsonUser(random: Random = secureRandom): String {
        val id = generateUuidV4()
        val first = FIRST_NAMES[random.nextInt(FIRST_NAMES.size)]
        val last = LAST_NAMES[random.nextInt(LAST_NAMES.size)]
        val num = 100 + random.nextInt(900)
        val username = "${first}_${last}_$num"
        val email = "$username@${TEST_DOMAINS[random.nextInt(TEST_DOMAINS.size)]}"
        val phone = generateTestMobile(random)
        val role = ROLES[random.nextInt(ROLES.size)]
        val active = random.nextBoolean()
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val createdAt = sdf.format(Date())

        return buildString {
            appendLine("{")
            appendLine("  \"id\": \"$id\",")
            appendLine("  \"username\": \"$username\",")
            appendLine("  \"email\": \"$email\",")
            appendLine("  \"phone\": \"$phone\",")
            appendLine("  \"role\": \"$role\",")
            appendLine("  \"active\": $active,")
            appendLine("  \"createdAt\": \"$createdAt\"")
            append("}")
        }
    }

    fun generateMockBundle(
        passwordLength: Int = 16,
        random: Random = secureRandom
    ): MockIdentityBundle {
        return MockIdentityBundle(
            email = generateEmail(random),
            mobile = generateTestMobile(random),
            password = generateStrongPassword(passwordLength, random),
            uuid = generateUuidV4(),
            jsonUser = generateMockJsonUser(random)
        )
    }
}
