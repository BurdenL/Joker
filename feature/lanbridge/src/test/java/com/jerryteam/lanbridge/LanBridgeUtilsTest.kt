package com.jerryteam.lanbridge

import com.jerryteam.lanbridge.engine.LanBridgeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanBridgeUtilsTest {

    @Test
    fun sanitizeFileName_rejectsTraversalAndControlChars() {
        assertNull(LanBridgeUtils.sanitizeFileName(null))
        assertNull(LanBridgeUtils.sanitizeFileName(""))
        assertNull(LanBridgeUtils.sanitizeFileName("   "))
        assertNull(LanBridgeUtils.sanitizeFileName(".."))
        assertNull(LanBridgeUtils.sanitizeFileName("."))
        assertNull(LanBridgeUtils.sanitizeFileName("../etc/passwd"))
        assertNull(LanBridgeUtils.sanitizeFileName("..\\windows\\win.ini"))
        assertNull(LanBridgeUtils.sanitizeFileName("subdir/../../secret.txt"))
        assertNull(LanBridgeUtils.sanitizeFileName("subdir/./secret.txt"))
        assertNull(LanBridgeUtils.sanitizeFileName("safe\u0000evil.txt"))
    }

    @Test
    fun sanitizeFileName_stripsDirectoryPrefixesAndKeepsValidNames() {
        assertEquals("report.pdf", LanBridgeUtils.sanitizeFileName("report.pdf"))
        assertEquals("notes..v2.txt", LanBridgeUtils.sanitizeFileName("notes..v2.txt"))
        assertEquals("photo 2026.jpg", LanBridgeUtils.sanitizeFileName("/tmp/uploads/photo 2026.jpg"))
        assertEquals("notes.txt", LanBridgeUtils.sanitizeFileName("C:\\Users\\demo\\notes.txt"))
        assertEquals("测试文档.txt", LanBridgeUtils.sanitizeFileName("测试文档.txt"))
        assertEquals("a_b_c.txt", LanBridgeUtils.sanitizeFileName("a:b*c.txt"))
    }

    @Test
    fun parseHttpRequestHead_parsesMethodPathQueryAndHeaders() {
        val lines = listOf(
            "POST /upload?name=hello%20world.txt&pin=1234 HTTP/1.1",
            "Host: 192.168.1.10:8080",
            "Content-Length: 4096",
            "X-LanBridge-Pin: 1234",
            "Content-Type: application/octet-stream"
        )
        val parsed = LanBridgeUtils.parseHttpRequestHead(lines)
        assertNotNull(parsed)
        requireNotNull(parsed)

        assertEquals("POST", parsed.method)
        assertEquals("/upload", parsed.path)
        assertEquals("HTTP/1.1", parsed.httpVersion)
        assertEquals("hello world.txt", parsed.queryParams["name"])
        assertEquals("1234", parsed.queryParams["pin"])
        assertEquals("4096", parsed.headers["content-length"])
        assertEquals("1234", parsed.headers["x-lanbridge-pin"])
        assertEquals("192.168.1.10:8080", parsed.headers["host"])
    }

    @Test
    fun parseHttpRequestHead_rejectsMalformedLines() {
        assertNull(LanBridgeUtils.parseHttpRequestHead(emptyList()))
        assertNull(LanBridgeUtils.parseHttpRequestHead(listOf("INVALID_REQUEST")))
        assertNull(LanBridgeUtils.parseHttpRequestHead(listOf("GET relative/path HTTP/1.1")))
        assertNull(LanBridgeUtils.parseHttpRequestHead(listOf("GET / FTP/1.0")))
    }

    @Test
    fun decodeUrlPathSegment_preservesPlusAndDecodesUtf8() {
        assertEquals("a+b c.txt", LanBridgeUtils.decodeUrlPathSegment("a+b%20c.txt"))
        assertEquals("中文.txt", LanBridgeUtils.decodeUrlPathSegment("%E4%B8%AD%E6%96%87.txt"))
    }

    @Test
    fun formatByteSize_formatsUnitsAccurately() {
        assertEquals("0 B", LanBridgeUtils.formatByteSize(-10L))
        assertEquals("0 B", LanBridgeUtils.formatByteSize(0L))
        assertEquals("512 B", LanBridgeUtils.formatByteSize(512L))
        assertEquals("1.00 KB", LanBridgeUtils.formatByteSize(1024L))
        assertEquals("1.50 KB", LanBridgeUtils.formatByteSize(1536L))
        assertEquals("2.00 MB", LanBridgeUtils.formatByteSize(2L * 1024L * 1024L))
        assertEquals("1.00 GB", LanBridgeUtils.formatByteSize(1024L * 1024L * 1024L))
    }

    @Test
    fun generatePin_producesFourDigits() {
        val pin = LanBridgeUtils.generatePin()
        assertEquals(4, pin.length)
        assertTrue(pin.all { it.isDigit() })
    }
}
