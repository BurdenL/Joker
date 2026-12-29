package com.jerryteam.devcodec

import com.jerryteam.devcodec.engine.CodecEngine
import com.jerryteam.devcodec.engine.HashAlgorithm
import com.jerryteam.devcodec.engine.JwtDecodeOutcome
import com.jerryteam.devcodec.engine.JwtErrorReason
import com.jerryteam.devcodec.engine.TimestampUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class CodecEngineTest {

    @Test
    fun base64Standard_rfc4648VectorsAndUnicode() {
        val vectors = listOf(
            "" to "",
            "f" to "Zg==",
            "fo" to "Zm8=",
            "foo" to "Zm9v",
            "foob" to "Zm9vYg==",
            "fooba" to "Zm9vYmE=",
            "foobar" to "Zm9vYmFy"
        )
        for ((plain, encoded) in vectors) {
            assertEquals(encoded, CodecEngine.encodeBase64String(plain, urlSafe = false, pad = true))
            assertEquals(plain, CodecEngine.decodeBase64String(encoded, urlSafe = false))
        }

        val unicode = "你好，開發者 🚀"
        val encodedUnicode = CodecEngine.encodeBase64String(unicode)
        assertEquals(unicode, CodecEngine.decodeBase64String(encodedUnicode))
    }

    @Test
    fun base64UrlSafe_handlesMinusUnderscoreAndNoPadding() {
        val bytes = byteArrayOf(0xFB.toByte(), 0xFF.toByte(), 0xBF.toByte(), 0xFE.toByte())
        val standard = CodecEngine.encodeBase64(bytes, urlSafe = false, pad = true)
        val urlSafe = CodecEngine.encodeBase64(bytes, urlSafe = true, pad = false)

        assertTrue(standard.contains('+') || standard.contains('/'))
        assertFalse(urlSafe.contains('+'))
        assertFalse(urlSafe.contains('/'))
        assertFalse(urlSafe.contains('='))
        assertEquals(bytes.toList(), CodecEngine.decodeBase64(urlSafe, urlSafe = true).toList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun base64Decode_rejectsInvalidCharacters() {
        CodecEngine.decodeBase64("not@valid#base64!")
    }

    @Test
    fun urlEncodeDecode_roundTripsSpacesAndUnicode() {
        val input = "hello world & key=中文+100%"
        val encoded = CodecEngine.urlEncode(input)
        assertTrue(encoded.contains("%20"))
        assertFalse(encoded.contains(" "))
        assertEquals(input, CodecEngine.urlDecode(encoded))
    }

    @Test
    fun hashes_matchKnownVectorsAndCaseToggle() {
        assertEquals(
            "5d41402abc4b2a76b9719d911017c592",
            CodecEngine.computeHash("hello", HashAlgorithm.MD5, uppercase = false)
        )
        assertEquals(
            "AAF4C61DDCC5E8A2DABEDE0F3B482CD9AEA9434D",
            CodecEngine.computeHash("hello", HashAlgorithm.SHA1, uppercase = true)
        )
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            CodecEngine.computeHash("hello", HashAlgorithm.SHA256, uppercase = false)
        )
        assertEquals(
            "9b71d224bd62f3785d96d46ad3ea3d73319bfbc2890caadae2dff72519673ca72323c3d99ba5c11d7c7acc6e14b8c5da0c4663475c2e5c3adef46f73bcdec043",
            CodecEngine.computeHash("hello", HashAlgorithm.SHA512, uppercase = false)
        )
    }

    @Test
    fun decodeJwt_parsesClaimsAndDetectsExpiration() {
        val utc = TimeZone.getTimeZone("UTC")
        val token = CodecEngine.buildSampleJwt(nowEpochSeconds = 1_700_000_000L)

        // Active before exp
        val activeOutcome = CodecEngine.decodeJwt(
            rawToken = "Bearer $token",
            nowEpochSeconds = 1_700_000_500L,
            localTimeZone = utc
        )
        assertTrue(activeOutcome is JwtDecodeOutcome.Success)
        val active = (activeOutcome as JwtDecodeOutcome.Success).result
        assertEquals("HS256", active.algorithm)
        assertEquals(false, active.isExpired)
        assertEquals(false, active.isNotYetValid)
        assertEquals("2023-11-14 22:13:20", active.issuedAt?.utcFormatted)
        assertEquals("2023-11-14 23:13:20", active.expiresAt?.utcFormatted)
        assertTrue(active.headerPretty.contains("\"alg\": \"HS256\""))
        assertTrue(active.payloadPretty.contains("\"role\": \"admin\""))

        // Expired after exp
        val expiredOutcome = CodecEngine.decodeJwt(
            rawToken = token,
            nowEpochSeconds = 1_700_004_000L,
            localTimeZone = utc
        )
        assertTrue(expiredOutcome is JwtDecodeOutcome.Success)
        assertEquals(true, (expiredOutcome as JwtDecodeOutcome.Success).result.isExpired)

        // Not yet valid before nbf
        val earlyOutcome = CodecEngine.decodeJwt(
            rawToken = token,
            nowEpochSeconds = 1_699_999_000L,
            localTimeZone = utc
        )
        assertTrue(earlyOutcome is JwtDecodeOutcome.Success)
        assertEquals(true, (earlyOutcome as JwtDecodeOutcome.Success).result.isNotYetValid)
    }

    @Test
    fun decodeJwt_reportsSpecificErrors() {
        val badFormat = CodecEngine.decodeJwt("only.two")
        assertTrue(badFormat is JwtDecodeOutcome.Failure)
        assertEquals(JwtErrorReason.INVALID_FORMAT, (badFormat as JwtDecodeOutcome.Failure).reason)

        val badHeader = CodecEngine.decodeJwt("!!!.e30.sig")
        assertTrue(badHeader is JwtDecodeOutcome.Failure)
        assertEquals(JwtErrorReason.INVALID_HEADER, (badHeader as JwtDecodeOutcome.Failure).reason)

        val validHeader = CodecEngine.encodeBase64String("""{"alg":"none"}""", urlSafe = true, pad = false)
        val badPayload = CodecEngine.decodeJwt("$validHeader.not_json_b64!.sig")
        assertTrue(badPayload is JwtDecodeOutcome.Failure)
        assertEquals(JwtErrorReason.INVALID_PAYLOAD, (badPayload as JwtDecodeOutcome.Failure).reason)
    }

    @Test
    fun timestampConversion_supportsSecondsMillisAutoAndIsoStrings() {
        val utc = TimeZone.getTimeZone("UTC")
        val fromSec = CodecEngine.parseUnixTimestamp("1700000000", TimestampUnit.AUTO, utc)
        assertNotNull(fromSec)
        assertEquals(1_700_000_000L, fromSec!!.epochSeconds)
        assertEquals(1_700_000_000_000L, fromSec.epochMillis)
        assertEquals("2023-11-14 22:13:20", fromSec.utcFormatted)
        assertEquals("2023-11-14T22:13:20.000Z", fromSec.isoUtc)

        val fromMillis = CodecEngine.parseUnixTimestamp("1700000000000", TimestampUnit.AUTO, utc)
        assertNotNull(fromMillis)
        assertEquals(1_700_000_000L, fromMillis!!.epochSeconds)

        val fromIso = CodecEngine.parseDateString("2023-11-14T22:13:20Z", utc)
        assertNotNull(fromIso)
        assertEquals(1_700_000_000L, fromIso!!.epochSeconds)

        val fromLocalDate = CodecEngine.parseDateString("2023-11-14 22:13:20", utc)
        assertNotNull(fromLocalDate)
        assertEquals(1_700_000_000L, fromLocalDate!!.epochSeconds)

        assertNull(CodecEngine.parseUnixTimestamp("abc", TimestampUnit.AUTO, utc))
        assertNull(CodecEngine.parseDateString("not-a-date", utc))

        // Fractional seconds normalization (1-digit, 2-digit, micro/nanoseconds)
        val halfSec = CodecEngine.parseDateString("2023-11-14T22:13:20.5Z", utc)
        assertNotNull(halfSec)
        assertEquals(1_700_000_000_500L, halfSec!!.epochMillis)

        val microSec = CodecEngine.parseDateString("2023-11-14T22:13:20.123456Z", utc)
        assertNotNull(microSec)
        assertEquals(1_700_000_000_123L, microSec!!.epochMillis)

        val twoDigit = CodecEngine.parseDateString("2023-11-14 22:13:20.05", utc)
        assertNotNull(twoDigit)
        assertEquals(1_700_000_000_050L, twoDigit!!.epochMillis)

        // Overflow and Long.MIN_VALUE safety
        val minAuto = CodecEngine.parseUnixTimestamp(Long.MIN_VALUE.toString(), TimestampUnit.AUTO, utc)
        assertNotNull(minAuto)
        assertEquals(Long.MIN_VALUE, minAuto!!.epochMillis)

        assertNull(CodecEngine.parseUnixTimestamp(Long.MIN_VALUE.toString(), TimestampUnit.SECONDS, utc))
        assertNull(CodecEngine.parseUnixTimestamp(Long.MAX_VALUE.toString(), TimestampUnit.SECONDS, utc))

        val negativeSec = CodecEngine.parseUnixTimestamp("-86400", TimestampUnit.AUTO, utc)
        assertNotNull(negativeSec)
        assertEquals(-86_400_000L, negativeSec!!.epochMillis)
    }

    @Test
    fun generateUuids_respectsCountCaseHyphensAndUniqueness() {
        val standard = CodecEngine.generateUuids(count = 10, uppercase = false, withoutHyphens = false)
        assertEquals(10, standard.size)
        assertEquals(10, standard.toSet().size)
        val uuidV4Regex = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
        for (id in standard) {
            assertTrue("Expected UUID v4 format: $id", uuidV4Regex.matches(id))
        }

        val compactUpper = CodecEngine.generateUuids(count = 5, uppercase = true, withoutHyphens = true)
        assertEquals(5, compactUpper.size)
        val compactRegex = Regex("^[0-9A-F]{32}$")
        for (id in compactUpper) {
            assertTrue("Expected compact uppercase UUID: $id", compactRegex.matches(id))
        }
    }
}
