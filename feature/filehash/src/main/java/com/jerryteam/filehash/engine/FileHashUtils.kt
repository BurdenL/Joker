package com.jerryteam.filehash.engine

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HashAlgorithm(val displayName: String) {
    MD5("MD5"),
    SHA1("SHA-1"),
    SHA256("SHA-256"),
    SHA512("SHA-512")
}

data class MultiHashResult(
    val md5: String,
    val sha1: String,
    val sha256: String,
    val sha512: String,
    val bytesProcessed: Long
) {
    fun valueFor(algorithm: HashAlgorithm, uppercase: Boolean = false): String {
        val raw = when (algorithm) {
            HashAlgorithm.MD5 -> md5
            HashAlgorithm.SHA1 -> sha1
            HashAlgorithm.SHA256 -> sha256
            HashAlgorithm.SHA512 -> sha512
        }
        return if (uppercase) raw.uppercase(Locale.US) else raw
    }
}

sealed class HashVerificationResult {
    data object Empty : HashVerificationResult()
    data class Matched(val algorithm: HashAlgorithm) : HashVerificationResult()
    data object Mismatched : HashVerificationResult()
}

object FileHashUtils {
    const val DEFAULT_BUFFER_SIZE = 64 * 1024
    const val TEXT_PREVIEW_MAX_BYTES = 16 * 1024
    const val HEX_DUMP_MAX_BYTES = 4 * 1024
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    private val LOWER_HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'
    )
    private val UPPER_HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'A', 'B', 'C', 'D', 'E', 'F'
    )

    fun computeStreamingHashes(
        input: InputStream,
        totalBytes: Long = -1L,
        bufferSize: Int = DEFAULT_BUFFER_SIZE,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
        checkCancelled: (() -> Unit)? = null
    ): MultiHashResult {
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val sha512 = MessageDigest.getInstance("SHA-512")

        val buffer = ByteArray(bufferSize.coerceAtLeast(1024))
        var bytesProcessed = 0L

        while (true) {
            checkCancelled?.invoke()
            val read = input.read(buffer)
            if (read == -1) break
            if (read == 0) continue

            md5.update(buffer, 0, read)
            sha1.update(buffer, 0, read)
            sha256.update(buffer, 0, read)
            sha512.update(buffer, 0, read)
            bytesProcessed += read
            onProgress?.invoke(bytesProcessed, totalBytes)
        }

        checkCancelled?.invoke()
        onProgress?.invoke(bytesProcessed, totalBytes)

        return MultiHashResult(
            md5 = bytesToHex(md5.digest(), uppercase = false),
            sha1 = bytesToHex(sha1.digest(), uppercase = false),
            sha256 = bytesToHex(sha256.digest(), uppercase = false),
            sha512 = bytesToHex(sha512.digest(), uppercase = false),
            bytesProcessed = bytesProcessed
        )
    }

    fun normalizeHashInput(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (!ch.isWhitespace() && ch != ':' && ch != '-') {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    fun verifyExpectedHash(
        expectedInput: String,
        result: MultiHashResult
    ): HashVerificationResult {
        val normalized = normalizeHashInput(expectedInput)
        if (normalized.isEmpty()) {
            return HashVerificationResult.Empty
        }
        return when (normalized) {
            result.md5.lowercase(Locale.US) -> HashVerificationResult.Matched(HashAlgorithm.MD5)
            result.sha1.lowercase(Locale.US) -> HashVerificationResult.Matched(HashAlgorithm.SHA1)
            result.sha256.lowercase(Locale.US) -> HashVerificationResult.Matched(HashAlgorithm.SHA256)
            result.sha512.lowercase(Locale.US) -> HashVerificationResult.Matched(HashAlgorithm.SHA512)
            else -> HashVerificationResult.Mismatched
        }
    }

    fun bytesToHex(bytes: ByteArray, uppercase: Boolean = false): String {
        if (bytes.isEmpty()) return ""
        val chars = if (uppercase) UPPER_HEX_CHARS else LOWER_HEX_CHARS
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = chars[v ushr 4]
            out[i * 2 + 1] = chars[v and 0x0F]
        }
        return String(out)
    }

    fun formatColonHex(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(bytes.size * 3 - 1)
        for (i in bytes.indices) {
            if (i > 0) sb.append(':')
            val v = bytes[i].toInt() and 0xFF
            sb.append(UPPER_HEX_CHARS[v ushr 4])
            sb.append(UPPER_HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    fun computeCertDigest(certBytes: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(certBytes)
        return formatColonHex(digest)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        val tb = gb * 1024.0
        return when {
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.2f KB", bytes / kb)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / mb)
            bytes < 1024L * 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", bytes / gb)
            else -> String.format(Locale.US, "%.2f TB", bytes / tb)
        }
    }

    fun formatExactBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        return String.format(Locale.US, "%,d B", bytes)
    }

    fun formatHexDump(bytes: ByteArray, maxBytes: Int = HEX_DUMP_MAX_BYTES): String {
        val limit = minOf(bytes.size, maxBytes.coerceAtLeast(0))
        if (limit == 0) return ""

        val rowCount = (limit + 15) / 16
        val sb = StringBuilder(rowCount * 78)
        var offset = 0

        while (offset < limit) {
            if (offset > 0) sb.append('\n')
            val rowLen = minOf(16, limit - offset)

            // 8-digit uppercase hex offset
            sb.append(String.format(Locale.US, "%08X  ", offset))

            // 16 hex bytes with an extra divider space after byte 7
            for (col in 0 until 16) {
                if (col == 8) sb.append(' ')
                if (col < rowLen) {
                    val v = bytes[offset + col].toInt() and 0xFF
                    sb.append(UPPER_HEX_CHARS[v ushr 4])
                    sb.append(UPPER_HEX_CHARS[v and 0x0F])
                    sb.append(' ')
                } else {
                    sb.append("   ")
                }
            }

            // ASCII sidebar
            sb.append(" |")
            for (col in 0 until rowLen) {
                val v = bytes[offset + col].toInt() and 0xFF
                sb.append(if (v in 0x20..0x7E) v.toChar() else '.')
            }
            sb.append('|')

            offset += 16
        }

        return sb.toString()
    }

    fun decodeUtf8Preview(bytes: ByteArray, maxBytes: Int = TEXT_PREVIEW_MAX_BYTES): String {
        val limit = minOf(bytes.size, maxBytes.coerceAtLeast(0))
        if (limit == 0) return ""
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
        return decoder.decode(ByteBuffer.wrap(bytes, 0, limit)).toString()
    }

    fun isApkFile(displayName: String?, mimeType: String?): Boolean {
        val nameMatch = displayName?.trim()?.lowercase(Locale.US)?.endsWith(".apk") == true
        val mimeMatch = mimeType?.trim()?.equals(APK_MIME_TYPE, ignoreCase = true) == true
        return nameMatch || mimeMatch
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return ""
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return formatter.format(Date(millis))
    }
}
