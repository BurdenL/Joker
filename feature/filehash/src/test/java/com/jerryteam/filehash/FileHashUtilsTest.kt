package com.jerryteam.filehash

import com.jerryteam.filehash.engine.FileHashUtils
import com.jerryteam.filehash.engine.HashAlgorithm
import com.jerryteam.filehash.engine.HashVerificationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class FileHashUtilsTest {

    @Test
    fun streamingHashesMatchKnownVectorsForHelloWorld() {
        val payload = "hello world".toByteArray(Charsets.UTF_8)
        var progressCalls = 0
        var lastRead = 0L

        val result = FileHashUtils.computeStreamingHashes(
            input = ByteArrayInputStream(payload),
            totalBytes = payload.size.toLong(),
            bufferSize = 1024,
            onProgress = { read, _ ->
                progressCalls++
                lastRead = read
            }
        )

        assertEquals(payload.size.toLong(), result.bytesProcessed)
        assertTrue(progressCalls > 0)
        assertEquals(payload.size.toLong(), lastRead)

        assertEquals("5eb63bbbe01eeed093cb22bb8f5acdc3", result.md5)
        assertEquals("2aae6c35c94fcfb415dbe95f408b9ce91ee846ed", result.sha1)
        assertEquals(
            "b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9",
            result.sha256
        )
        assertEquals(
            "309ecc489c12d6eb4cc40f50c902f2b4d0ed77ee511a7c7a9bcd3ca86d4cd86f" +
                "989dd35bc5ff499670da34255b45b0cfd830e81f605dcf7dc5542e93ae9cd76f",
            result.sha512
        )
        assertEquals("5EB63BBBE01EEED093CB22BB8F5ACDC3", result.valueFor(HashAlgorithm.MD5, uppercase = true))
    }

    @Test
    fun streamingHashesHandleMultiChunkInput() {
        val payload = ByteArray(150_000) { idx -> (idx % 251).toByte() }
        val result = FileHashUtils.computeStreamingHashes(
            input = ByteArrayInputStream(payload),
            totalBytes = payload.size.toLong(),
            bufferSize = 4096
        )
        assertEquals(150_000L, result.bytesProcessed)
        assertEquals(32, result.md5.length)
        assertEquals(40, result.sha1.length)
        assertEquals(64, result.sha256.length)
        assertEquals(128, result.sha512.length)
    }

    @Test
    fun verifyExpectedHashIsCaseInsensitiveAndStripsColonsAndWhitespace() {
        val payload = "hello world".toByteArray(Charsets.UTF_8)
        val hashes = FileHashUtils.computeStreamingHashes(ByteArrayInputStream(payload))

        // Blank input -> Empty
        assertEquals(
            HashVerificationResult.Empty,
            FileHashUtils.verifyExpectedHash("   \n\t ", hashes)
        )

        // Uppercase + colons MD5 -> Matched(MD5)
        val colonMd5 = "5E:B6:3B:BB:E0:1E:EE:D0:93:CB:22:BB:8F:5A:CD:C3"
        assertEquals(
            HashVerificationResult.Matched(HashAlgorithm.MD5),
            FileHashUtils.verifyExpectedHash(colonMd5, hashes)
        )

        // Uppercase SHA-1 with spaces -> Matched(SHA1)
        assertEquals(
            HashVerificationResult.Matched(HashAlgorithm.SHA1),
            FileHashUtils.verifyExpectedHash("  2AAE6C35C94FCFB415DBE95F408B9CE91EE846ED  ", hashes)
        )

        // SHA-256 with hyphens -> Matched(SHA256)
        val hyphenSha256 = hashes.sha256.chunked(8).joinToString("-").uppercase()
        assertEquals(
            HashVerificationResult.Matched(HashAlgorithm.SHA256),
            FileHashUtils.verifyExpectedHash(hyphenSha256, hashes)
        )

        // SHA-512 exact -> Matched(SHA512)
        assertEquals(
            HashVerificationResult.Matched(HashAlgorithm.SHA512),
            FileHashUtils.verifyExpectedHash(hashes.sha512, hashes)
        )

        // Wrong digest -> Mismatched
        assertEquals(
            HashVerificationResult.Mismatched,
            FileHashUtils.verifyExpectedHash("00000000000000000000000000000000", hashes)
        )
    }

    @Test
    fun hexDumpFormatsOffsetHexAndAsciiCleanly() {
        val data = byteArrayOf(
            0x48, 0x65, 0x6C, 0x6C, 0x6F, 0x20, 0x00, 0x7F,
            0x31, 0x32, 0x33, 0x34, 0x35, 0x36, 0x37, 0x38,
            0x41, 0x42
        )
        val dump = FileHashUtils.formatHexDump(data)
        val lines = dump.split('\n')
        assertEquals(2, lines.size)
        assertEquals(
            "00000000  48 65 6C 6C 6F 20 00 7F  31 32 33 34 35 36 37 38  |Hello ..12345678|",
            lines[0]
        )
        assertEquals(
            "00000010  41 42                                             |AB|",
            lines[1]
        )
        assertEquals("", FileHashUtils.formatHexDump(ByteArray(0)))
    }

    @Test
    fun formatBytesHandlesAllMagnitudeRanges() {
        assertEquals("0 B", FileHashUtils.formatBytes(-5L))
        assertEquals("0 B", FileHashUtils.formatBytes(0L))
        assertEquals("512 B", FileHashUtils.formatBytes(512L))
        assertEquals("1.00 KB", FileHashUtils.formatBytes(1024L))
        assertEquals("1.50 MB", FileHashUtils.formatBytes(1536L * 1024L))
        assertEquals("2.00 GB", FileHashUtils.formatBytes(2L * 1024L * 1024L * 1024L))
        assertEquals("1,024 B", FileHashUtils.formatExactBytes(1024L))
    }

    @Test
    fun apkDetectionAndUtf8SafeDecodeWorkCorrectly() {
        assertTrue(FileHashUtils.isApkFile("release.APK", null))
        assertTrue(FileHashUtils.isApkFile("archive.bin", "application/vnd.android.package-archive"))
        assertFalse(FileHashUtils.isApkFile("notes.txt", "text/plain"))

        // Invalid UTF-8 bytes must not throw
        val mixed = byteArrayOf(0x41, 0xFF.toByte(), 0xFE.toByte(), 0x42)
        val decoded = FileHashUtils.decodeUtf8Preview(mixed)
        assertTrue(decoded.startsWith("A"))
        assertTrue(decoded.endsWith("B"))
    }
}
