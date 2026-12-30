package com.jerryteam.webviewlab.engine

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class UrlValidationResult {
    data class Allowed(val normalizedUrl: String) : UrlValidationResult()

    enum class RejectReason {
        EMPTY,
        BLOCKED_SCHEME,
        INVALID_FORMAT
    }

    data class Rejected(
        val reason: RejectReason,
        val scheme: String? = null
    ) : UrlValidationResult()
}

enum class UserAgentPreset(
    val id: String,
    val userAgent: String?
) {
    DEFAULT(
        id = "default",
        userAgent = null
    ),
    ANDROID_MOBILE(
        id = "android_mobile",
        userAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    ),
    IOS_SAFARI(
        id = "ios_safari",
        userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Mobile/15E148 Safari/604.1"
    ),
    DESKTOP_CHROME(
        id = "desktop_chrome",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    ),
    CUSTOM(
        id = "custom",
        userAgent = null
    )
}

enum class ConsoleLogLevel(val tag: String) {
    LOG("LOG"),
    WARN("WARN"),
    ERROR("ERR"),
    JS_INPUT("JS>"),
    JS_RESULT("RES")
}

data class ConsoleLogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: ConsoleLogLevel,
    val message: String,
    val source: String? = null,
    val lineNumber: Int? = null
) {
    fun formatLine(): String {
        val time = formatTime(timestampMs)
        val location = buildString {
            if (!source.isNullOrBlank()) {
                append(" (")
                append(source)
                if (lineNumber != null && lineNumber > 0) {
                    append(':')
                    append(lineNumber)
                }
                append(')')
            }
        }
        return "[$time] [${level.tag}] $message$location"
    }

    companion object {
        private fun formatTime(timestampMs: Long): String {
            return SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(timestampMs))
        }
    }
}

class ConsoleLogBuffer(
    val maxEntries: Int = DEFAULT_MAX_ENTRIES
) {
    companion object {
        const val DEFAULT_MAX_ENTRIES = 200
    }

    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val deque = ArrayDeque<ConsoleLogEntry>(maxEntries)
    private var nextId = 1L

    @Synchronized
    fun append(
        level: ConsoleLogLevel,
        message: String,
        source: String? = null,
        lineNumber: Int? = null,
        timestampMs: Long = System.currentTimeMillis()
    ): List<ConsoleLogEntry> {
        val entry = ConsoleLogEntry(
            id = nextId++,
            timestampMs = timestampMs,
            level = level,
            message = message,
            source = source?.takeIf { it.isNotBlank() },
            lineNumber = lineNumber?.takeIf { it > 0 }
        )
        if (deque.size >= maxEntries) {
            deque.removeFirst()
        }
        deque.addLast(entry)
        return deque.toList()
    }

    @Synchronized
    fun snapshot(): List<ConsoleLogEntry> = deque.toList()

    @Synchronized
    fun clear(): List<ConsoleLogEntry> {
        deque.clear()
        return emptyList()
    }

    @Synchronized
    fun size(): Int = deque.size

    @Synchronized
    fun formatAll(): String = deque.joinToString("\n") { it.formatLine() }
}

object WebViewLabRuntime {
    @Volatile
    var remoteDebugEnabled: Boolean = false
}

object WebViewLabUtils {

    const val DEFAULT_START_URL = "https://example.com"
    val ALLOWED_SCHEMES: Set<String> = setOf("http", "https", "about")

    val JS_REPL_PRESETS: List<Pair<String, String>> = listOf(
        "document.title" to "document.title",
        "navigator.userAgent" to "navigator.userAgent",
        "document.cookie" to "document.cookie",
        "Object.keys(localStorage)" to "Object.keys(localStorage)"
    )

    private val SCHEME_PREFIX_REGEX = Regex("^([A-Za-z][A-Za-z0-9+.-]*):(.*)$", RegexOption.DOT_MATCHES_ALL)
    private val HOST_PORT_PATTERN = Regex("^[A-Za-z0-9.-]+:\\d{1,5}([/?#].*)?$")

    fun normalizeAndValidateUrl(rawInput: String): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Rejected(UrlValidationResult.RejectReason.EMPTY)
        }
        if (trimmed.any { it.isWhitespace() }) {
            return UrlValidationResult.Rejected(UrlValidationResult.RejectReason.INVALID_FORMAT)
        }

        // Handle bare host:port without scheme (e.g. "192.168.1.1:8080" or "localhost:3000/app")
        if (!trimmed.contains("://") && HOST_PORT_PATTERN.matches(trimmed)) {
            return UrlValidationResult.Allowed("https://$trimmed")
        }

        val schemeMatch = SCHEME_PREFIX_REGEX.matchEntire(trimmed)
        if (schemeMatch != null) {
            val scheme = schemeMatch.groupValues[1].lowercase(Locale.US)
            val remainder = schemeMatch.groupValues[2]
            if (scheme !in ALLOWED_SCHEMES) {
                return UrlValidationResult.Rejected(
                    reason = UrlValidationResult.RejectReason.BLOCKED_SCHEME,
                    scheme = scheme
                )
            }
            if (scheme == "about") {
                if (remainder.isBlank()) {
                    return UrlValidationResult.Rejected(UrlValidationResult.RejectReason.INVALID_FORMAT)
                }
                return UrlValidationResult.Allowed("about:$remainder")
            }
            if (!remainder.startsWith("//")) {
                return UrlValidationResult.Rejected(UrlValidationResult.RejectReason.INVALID_FORMAT)
            }
            val authorityAndPath = remainder.removePrefix("//")
            val hostPart = authorityAndPath.substringBefore('/').substringBefore('?').substringBefore('#')
            if (hostPart.isBlank()) {
                return UrlValidationResult.Rejected(UrlValidationResult.RejectReason.INVALID_FORMAT)
            }
            return UrlValidationResult.Allowed("$scheme://$authorityAndPath")
        }

        val hostPart = trimmed.substringBefore('/').substringBefore('?').substringBefore('#')
        if (hostPart.isBlank() || hostPart.startsWith(".")) {
            return UrlValidationResult.Rejected(UrlValidationResult.RejectReason.INVALID_FORMAT)
        }
        return UrlValidationResult.Allowed("https://$trimmed")
    }

    fun isSchemeAllowed(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        val match = SCHEME_PREFIX_REGEX.matchEntire(trimmed) ?: return false
        val scheme = match.groupValues[1].lowercase(Locale.US)
        return scheme in ALLOWED_SCHEMES
    }

    fun resolveUserAgent(
        preset: UserAgentPreset,
        defaultSystemUa: String,
        customUa: String
    ): String {
        return when (preset) {
            UserAgentPreset.DEFAULT -> defaultSystemUa
            UserAgentPreset.CUSTOM -> customUa.trim().ifEmpty { defaultSystemUa }
            else -> preset.userAgent ?: defaultSystemUa
        }
    }

    fun formatJsEvaluationResult(rawResult: String?): String {
        if (rawResult == null) return "null"
        if (rawResult.length >= 2 && rawResult.startsWith("\"") && rawResult.endsWith("\"")) {
            val inner = rawResult.substring(1, rawResult.length - 1)
            val sb = StringBuilder(inner.length)
            var i = 0
            while (i < inner.length) {
                val ch = inner[i]
                if (ch == '\\' && i + 1 < inner.length) {
                    when (val next = inner[i + 1]) {
                        '"' -> {
                            sb.append('"')
                            i += 2
                        }
                        '\\' -> {
                            sb.append('\\')
                            i += 2
                        }
                        '/' -> {
                            sb.append('/')
                            i += 2
                        }
                        'b' -> {
                            sb.append('\b')
                            i += 2
                        }
                        'f' -> {
                            sb.append('\u000C')
                            i += 2
                        }
                        'n' -> {
                            sb.append('\n')
                            i += 2
                        }
                        'r' -> {
                            sb.append('\r')
                            i += 2
                        }
                        't' -> {
                            sb.append('\t')
                            i += 2
                        }
                        'u' -> {
                            val hex = if (i + 6 <= inner.length) inner.substring(i + 2, i + 6) else null
                            val codeUnit = hex?.toIntOrNull(16)
                            if (codeUnit != null) {
                                sb.append(codeUnit.toChar())
                                i += 6
                            } else {
                                sb.append("\\u")
                                i += 2
                            }
                        }
                        else -> {
                            sb.append('\\')
                            sb.append(next)
                            i += 2
                        }
                    }
                } else {
                    sb.append(ch)
                    i++
                }
            }
            return sb.toString()
        }
        return rawResult
    }
}
