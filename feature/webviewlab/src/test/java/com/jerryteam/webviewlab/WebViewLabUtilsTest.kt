package com.jerryteam.webviewlab

import com.jerryteam.webviewlab.engine.ConsoleLogBuffer
import com.jerryteam.webviewlab.engine.ConsoleLogLevel
import com.jerryteam.webviewlab.engine.UrlValidationResult
import com.jerryteam.webviewlab.engine.UserAgentPreset
import com.jerryteam.webviewlab.engine.WebViewLabUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebViewLabUtilsTest {

    @Test
    fun normalizeAndValidateUrl_prependsHttpsAndAllowsSafeSchemes() {
        assertEquals(
            UrlValidationResult.Allowed("https://example.com"),
            WebViewLabUtils.normalizeAndValidateUrl("example.com")
        )
        assertEquals(
            UrlValidationResult.Allowed("https://example.com/path?a=1#top"),
            WebViewLabUtils.normalizeAndValidateUrl("  example.com/path?a=1#top  ")
        )
        assertEquals(
            UrlValidationResult.Allowed("https://192.168.1.10:8080/debug"),
            WebViewLabUtils.normalizeAndValidateUrl("192.168.1.10:8080/debug")
        )
        assertEquals(
            UrlValidationResult.Allowed("https://localhost:3000?debug=1"),
            WebViewLabUtils.normalizeAndValidateUrl("localhost:3000?debug=1")
        )
        assertEquals(
            UrlValidationResult.Allowed("https://localhost:3000#panel"),
            WebViewLabUtils.normalizeAndValidateUrl("localhost:3000#panel")
        )
        assertEquals(
            UrlValidationResult.Allowed("http://192.168.1.1:8080"),
            WebViewLabUtils.normalizeAndValidateUrl("http://192.168.1.1:8080")
        )
        assertEquals(
            UrlValidationResult.Allowed("https://developer.android.com"),
            WebViewLabUtils.normalizeAndValidateUrl("HTTPS://developer.android.com")
        )
        assertEquals(
            UrlValidationResult.Allowed("about:blank"),
            WebViewLabUtils.normalizeAndValidateUrl("about:blank")
        )
    }

    @Test
    fun normalizeAndValidateUrl_blocksUnsafeSchemesAndInvalidUrls() {
        assertEquals(
            UrlValidationResult.Rejected(UrlValidationResult.RejectReason.EMPTY),
            WebViewLabUtils.normalizeAndValidateUrl("   ")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlValidationResult.RejectReason.BLOCKED_SCHEME, "file"),
            WebViewLabUtils.normalizeAndValidateUrl("file:///etc/hosts")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlValidationResult.RejectReason.BLOCKED_SCHEME, "content"),
            WebViewLabUtils.normalizeAndValidateUrl("content://com.example/secret")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlValidationResult.RejectReason.BLOCKED_SCHEME, "javascript"),
            WebViewLabUtils.normalizeAndValidateUrl("javascript:alert(1)")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlValidationResult.RejectReason.BLOCKED_SCHEME, "data"),
            WebViewLabUtils.normalizeAndValidateUrl("data:text/html,<h1>Hi</h1>")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlValidationResult.RejectReason.INVALID_FORMAT),
            WebViewLabUtils.normalizeAndValidateUrl("https://")
        )
        assertEquals(
            UrlValidationResult.Rejected(UrlValidationResult.RejectReason.INVALID_FORMAT),
            WebViewLabUtils.normalizeAndValidateUrl("https://example.com/has space")
        )
    }

    @Test
    fun isSchemeAllowed_filtersAllowedSchemesStrictly() {
        assertTrue(WebViewLabUtils.isSchemeAllowed("https://example.com"))
        assertTrue(WebViewLabUtils.isSchemeAllowed("http://127.0.0.1:8080"))
        assertTrue(WebViewLabUtils.isSchemeAllowed("about:blank"))

        assertFalse(WebViewLabUtils.isSchemeAllowed("file:///sdcard/test.html"))
        assertFalse(WebViewLabUtils.isSchemeAllowed("content://provider/item"))
        assertFalse(WebViewLabUtils.isSchemeAllowed("javascript:void(0)"))
        assertFalse(WebViewLabUtils.isSchemeAllowed("intent://scan/#Intent;end"))
        assertFalse(WebViewLabUtils.isSchemeAllowed(null))
        assertFalse(WebViewLabUtils.isSchemeAllowed(""))
    }

    @Test
    fun resolveUserAgent_returnsPresetOrCustomOrDefault() {
        val systemUa = "SystemWebView/1.0"
        assertEquals(
            systemUa,
            WebViewLabUtils.resolveUserAgent(UserAgentPreset.DEFAULT, systemUa, "Ignored")
        )
        assertTrue(
            WebViewLabUtils.resolveUserAgent(UserAgentPreset.ANDROID_MOBILE, systemUa, "")
                .contains("Android")
        )
        assertTrue(
            WebViewLabUtils.resolveUserAgent(UserAgentPreset.IOS_SAFARI, systemUa, "")
                .contains("iPhone")
        )
        assertTrue(
            WebViewLabUtils.resolveUserAgent(UserAgentPreset.DESKTOP_CHROME, systemUa, "")
                .contains("Windows NT")
        )
        assertEquals(
            "MyCustomAgent/2.0",
            WebViewLabUtils.resolveUserAgent(UserAgentPreset.CUSTOM, systemUa, "  MyCustomAgent/2.0  ")
        )
        assertEquals(
            systemUa,
            WebViewLabUtils.resolveUserAgent(UserAgentPreset.CUSTOM, systemUa, "   ")
        )
    }

    @Test
    fun consoleLogBuffer_enforcesRingBufferCapAndFifoEviction() {
        val buffer = ConsoleLogBuffer(maxEntries = 3)
        buffer.append(ConsoleLogLevel.LOG, "msg-1", "app.js", 10, timestampMs = 1000L)
        buffer.append(ConsoleLogLevel.WARN, "msg-2", "app.js", 20, timestampMs = 2000L)
        buffer.append(ConsoleLogLevel.ERROR, "msg-3", "app.js", 30, timestampMs = 3000L)
        assertEquals(3, buffer.size())

        val afterOverflow = buffer.append(ConsoleLogLevel.JS_RESULT, "msg-4", timestampMs = 4000L)
        assertEquals(3, afterOverflow.size)
        assertEquals(listOf("msg-2", "msg-3", "msg-4"), afterOverflow.map { it.message })
        assertEquals(listOf(2L, 3L, 4L), afterOverflow.map { it.id })

        val formatted = buffer.formatAll()
        assertTrue(formatted.contains("[WARN] msg-2 (app.js:20)"))
        assertTrue(formatted.contains("[ERR] msg-3 (app.js:30)"))
        assertTrue(formatted.contains("[RES] msg-4"))

        val cleared = buffer.clear()
        assertTrue(cleared.isEmpty())
        assertEquals(0, buffer.size())
    }

    @Test
    fun formatJsEvaluationResult_unescapesQuotedStringsAndHandlesNull() {
        assertEquals("null", WebViewLabUtils.formatJsEvaluationResult(null))
        assertEquals("42", WebViewLabUtils.formatJsEvaluationResult("42"))
        assertEquals("Example Domain", WebViewLabUtils.formatJsEvaluationResult("\"Example Domain\""))
        assertEquals("line1\n\"quoted\"", WebViewLabUtils.formatJsEvaluationResult("\"line1\\n\\\"quoted\\\"\""))
        assertEquals("<div>a/b</div>", WebViewLabUtils.formatJsEvaluationResult("\"\\u003Cdiv\\u003Ea\\/b\\u003C\\/div\\u003E\""))
    }
}
