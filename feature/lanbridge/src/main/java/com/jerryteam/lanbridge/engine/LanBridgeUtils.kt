package com.jerryteam.lanbridge.engine

import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Locale

data class ParsedHttpRequest(
    val method: String,
    val rawTarget: String,
    val path: String,
    val queryParams: Map<String, String>,
    val httpVersion: String,
    val headers: Map<String, String>
)

object LanBridgeUtils {

    private val secureRandom = SecureRandom()
    private val illegalFileChars = Regex("[<>:\"|?*\\u0000-\\u001F\\u007F]")

    /**
     * Sanitizes a user-supplied filename and rejects path traversal attempts.
     * Returns null if the filename is blank, contains path traversal segments (".."),
     * contains null bytes, or reduces to an empty/invalid name.
     */
    fun sanitizeFileName(rawName: String?): String? {
        if (rawName.isNullOrBlank()) return null
        if (rawName.indexOf('\u0000') >= 0) return null

        val trimmed = rawName.trim()
        // Reject any explicit path traversal sequence anywhere in the input
        val rawSegments = trimmed.split('/', '\\')
        if (rawSegments.any { it == ".." }) return null
        if (trimmed.contains("..")) return null

        // Keep only the final path segment after stripping any directory prefix
        val baseSegment = rawSegments.lastOrNull { it.isNotEmpty() } ?: return null
        val cleaned = illegalFileChars.replace(baseSegment, "_")
            .trim()
            .trimStart('.')
            .trimEnd('.', ' ')

        if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") return null

        return if (cleaned.length <= 180) {
            cleaned
        } else {
            val dotIdx = cleaned.lastIndexOf('.')
            if (dotIdx in 1 until cleaned.length - 1 && cleaned.length - dotIdx <= 16) {
                val ext = cleaned.substring(dotIdx)
                cleaned.substring(0, 180 - ext.length) + ext
            } else {
                cleaned.substring(0, 180)
            }
        }
    }

    /**
     * Defense-in-depth file resolution ensuring the resolved canonical path
     * strictly stays within [baseDir].
     */
    fun resolveSafeFile(baseDir: File, rawName: String?): File? {
        val safeName = sanitizeFileName(rawName) ?: return null
        val baseCanonical = runCatching { baseDir.canonicalFile }.getOrNull() ?: return null
        val candidate = File(baseCanonical, safeName)
        val candidateCanonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        val basePathWithSep = baseCanonical.path.let {
            if (it.endsWith(File.separator)) it else it + File.separator
        }
        return if (candidateCanonical.path.startsWith(basePathWithSep)) {
            candidateCanonical
        } else {
            null
        }
    }

    fun uniqueTargetFile(baseDir: File, sanitizedName: String): File {
        var candidate = File(baseDir, sanitizedName)
        if (!candidate.exists()) return candidate

        val dotIdx = sanitizedName.lastIndexOf('.')
        val stem = if (dotIdx > 0) sanitizedName.substring(0, dotIdx) else sanitizedName
        val ext = if (dotIdx > 0) sanitizedName.substring(dotIdx) else ""
        var counter = 1
        while (candidate.exists() && counter < 10_000) {
            candidate = File(baseDir, "$stem ($counter)$ext")
            counter++
        }
        return candidate
    }

    /**
     * Parses an HTTP/1.x request line and header lines.
     * Header names are normalized to lowercase.
     */
    fun parseHttpRequestHead(lines: List<String>): ParsedHttpRequest? {
        val requestLine = lines.firstOrNull()?.trim() ?: return null
        if (requestLine.isEmpty()) return null

        val parts = requestLine.split(' ')
        if (parts.size != 3) return null

        val method = parts[0].uppercase(Locale.US)
        val rawTarget = parts[1]
        val httpVersion = parts[2].uppercase(Locale.US)

        if (method.isEmpty() || !rawTarget.startsWith("/") || !httpVersion.startsWith("HTTP/")) {
            return null
        }

        val queryIdx = rawTarget.indexOf('?')
        val path = if (queryIdx >= 0) rawTarget.substring(0, queryIdx) else rawTarget
        val queryString = if (queryIdx >= 0) rawTarget.substring(queryIdx + 1) else ""
        val queryParams = parseQueryString(queryString)

        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val key = line.substring(0, colonIdx).trim().lowercase(Locale.US)
            val value = line.substring(colonIdx + 1).trim()
            if (key.isNotEmpty()) {
                headers[key] = value
            }
        }

        return ParsedHttpRequest(
            method = method,
            rawTarget = rawTarget,
            path = path,
            queryParams = queryParams,
            httpVersion = httpVersion,
            headers = headers
        )
    }

    fun parseQueryString(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eqIdx = pair.indexOf('=')
            val rawKey = if (eqIdx >= 0) pair.substring(0, eqIdx) else pair
            val rawVal = if (eqIdx >= 0) pair.substring(eqIdx + 1) else ""
            val key = decodeQueryComponent(rawKey)
            val value = decodeQueryComponent(rawVal)
            if (key.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    fun decodeQueryComponent(encoded: String): String {
        return runCatching {
            URLDecoder.decode(encoded, StandardCharsets.UTF_8.name())
        }.getOrDefault(encoded)
    }

    /**
     * Decodes a URL path segment without turning literal '+' characters into spaces.
     */
    fun decodeUrlPathSegment(segment: String): String {
        val out = ByteArrayOutputStream(segment.length)
        var i = 0
        while (i < segment.length) {
            val ch = segment[i]
            if (ch == '%' && i + 2 < segment.length) {
                val hi = Character.digit(segment[i + 1], 16)
                val lo = Character.digit(segment[i + 2], 16)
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

    fun encodeUrlPathSegment(segment: String): String {
        return URLEncoder.encode(segment, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIdx = -1
        while (value >= 1024.0 && unitIdx < units.lastIndex) {
            value /= 1024.0
            unitIdx++
        }
        return String.format(Locale.US, "%.2f %s", value, units[unitIdx])
    }

    fun generatePin(): String {
        return String.format(Locale.US, "%04d", secureRandom.nextInt(10_000))
    }

    fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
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

    fun escapeHtml(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "txt", "log", "md", "csv" -> "text/plain; charset=utf-8"
            "html", "htm" -> "text/html; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "js" -> "application/javascript; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "xml" -> "application/xml; charset=utf-8"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "svg" -> "image/svg+xml"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "apk" -> "application/vnd.android.package-archive"
            else -> "application/octet-stream"
        }
    }
}
