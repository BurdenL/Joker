package com.jerryteam.qrbox

import com.jerryteam.qrbox.engine.ParsedQrPayload
import com.jerryteam.qrbox.engine.QrBoxEncoder
import com.jerryteam.qrbox.engine.QrEccLevel
import com.jerryteam.qrbox.engine.QrHistoryEntry
import com.jerryteam.qrbox.engine.QrHistoryJsonCodec
import com.jerryteam.qrbox.engine.QrHistoryStore
import com.jerryteam.qrbox.engine.QrPayloadCodec
import com.jerryteam.qrbox.engine.WifiSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class QrBoxEncoderTest {

    @Test
    fun formatInfoBits_matchIso18004TableC1AcrossAllFourEccLevels() {
        // Verified against ISO/IEC 18004 Annex C Table C.1 (mask 000):
        // L (01): 111011111000100 = 0x77C4
        // M (00): 101010000010010 = 0x5412
        // Q (11): 011010101011111 = 0x355F
        // H (10): 001011010001001 = 0x1689
        assertEquals(0x77C4, QrBoxEncoder.computeFormatInfoBits(QrEccLevel.L, 0))
        assertEquals(0x5412, QrBoxEncoder.computeFormatInfoBits(QrEccLevel.M, 0))
        assertEquals(0x355F, QrBoxEncoder.computeFormatInfoBits(QrEccLevel.Q, 0))
        assertEquals(0x1689, QrBoxEncoder.computeFormatInfoBits(QrEccLevel.H, 0))

        // Additional mask spot checks from ISO Table C.1:
        // L, mask 1: 0x72F3; M, mask 5: 0x40CE; Q, mask 3: 0x3A06; H, mask 7: 0x083B
        assertEquals(0x72F3, QrBoxEncoder.computeFormatInfoBits(QrEccLevel.L, 1))
        assertEquals(0x40CE, QrBoxEncoder.computeFormatInfoBits(QrEccLevel.M, 5))
        assertEquals(0x3A06, QrBoxEncoder.computeFormatInfoBits(QrEccLevel.Q, 3))
        assertEquals(0x083B, QrBoxEncoder.computeFormatInfoBits(QrEccLevel.H, 7))
    }

    @Test
    fun encodedMatrix_hasValidFinderTimingDarkModuleAndFormatBits() {
        for (ecc in QrEccLevel.entries) {
            val qr = QrBoxEncoder.encode("JokerBox QR Test", ecc)
            val s = qr.size
            assertEquals(17 + 4 * qr.version, s)
            assertTrue(qr.version in 1..12)

            // Verify 3 finder pattern centers (3x3 solid dark core) & outer borders
            val finderCenters = listOf(3 to 3, 3 to (s - 4), (s - 4) to 3)
            for ((cr, cc) in finderCenters) {
                for (dr in -3..3) {
                    for (dc in -3..3) {
                        val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        val expectedDark = dist != 2
                        assertEquals(
                            "Finder mismatch at ($cr+$dr, $cc+$dc) for $ecc",
                            expectedDark,
                            qr.get(cr + dr, cc + dc)
                        )
                    }
                }
            }

            // Verify horizontal & vertical timing patterns between finders
            for (i in 8 until s - 8) {
                assertEquals("Row 6 timing at $i", i % 2 == 0, qr.get(6, i))
                assertEquals("Col 6 timing at $i", i % 2 == 0, qr.get(i, 6))
            }

            // Verify always-dark module at (size - 8, 8)
            assertTrue(qr.get(s - 8, 8))

            // Verify written format info bits match computeFormatInfoBits(ecc, maskPattern)
            val expectedFmt = QrBoxEncoder.computeFormatInfoBits(ecc, qr.maskPattern)
            for (i in 0..5) {
                assertEquals(((expectedFmt ushr (14 - i)) and 1) != 0, qr.get(8, i))
            }
            assertEquals(((expectedFmt ushr 8) and 1) != 0, qr.get(8, 7))
            assertEquals(((expectedFmt ushr 7) and 1) != 0, qr.get(8, 8))
            assertEquals(((expectedFmt ushr 6) and 1) != 0, qr.get(7, 8))
            for (i in 0..5) {
                assertEquals(((expectedFmt ushr (5 - i)) and 1) != 0, qr.get(5 - i, 8))
            }
        }
    }

    @Test
    fun version7AndHigher_embedIsoVersionInfoBits() {
        // ISO Table D.1: Version 7 = 0x07C94, Version 10 = 0x0A4D3, Version 12 = 0x0C762
        assertEquals(0x07C94, QrBoxEncoder.computeVersionInfoBits(7))
        assertEquals(0x0A4D3, QrBoxEncoder.computeVersionInfoBits(10))
        assertEquals(0x0C762, QrBoxEncoder.computeVersionInfoBits(12))

        // Force Version >= 7 using a 120-byte string at ECC M (V6-M max is 106 bytes)
        val payload = "A".repeat(120)
        val qr = QrBoxEncoder.encode(payload, QrEccLevel.M)
        assertEquals(7, qr.version)
        assertEquals(45, qr.size)

        val expectedVersionBits = QrBoxEncoder.computeVersionInfoBits(7)
        for (i in 0 until 18) {
            val expectedDark = ((expectedVersionBits ushr i) and 1) != 0
            val a = qr.size - 11 + (i % 3)
            val b = i / 3
            assertEquals("Top-right version bit $i", expectedDark, qr.get(b, a))
            assertEquals("Bottom-left version bit $i", expectedDark, qr.get(a, b))
        }
    }

    @Test
    fun encode_truncatesOverlongUtf8SafelyWithoutSplittingCharacters() {
        // 3 bytes per CJK char -> 200 chars = 600 bytes (> V12-H capacity of 155 bytes)
        val longCjk = "测".repeat(200)
        val qr = QrBoxEncoder.encode(longCjk, QrEccLevel.H)
        assertEquals(12, qr.version)
        assertTrue(qr.wasTruncated)
        assertEquals(600, qr.originalByteCount)
        assertTrue(qr.encodedByteCount <= QrBoxEncoder.maxByteCapacity(12, QrEccLevel.H))
        // Must be an exact multiple of 3 bytes (no partial UTF-8 character)
        assertEquals(0, qr.encodedByteCount % 3)

        val truncatedBytes = QrBoxEncoder.truncateUtf8Safely("😀😀😀", 6)
        assertEquals(4, truncatedBytes.size)
        assertEquals("😀", String(truncatedBytes, StandardCharsets.UTF_8))
    }

    @Test
    fun wifiAndMeCard_formatAndParseRoundTrip() {
        val wifiStr = QrPayloadCodec.formatWifiPayload(
            ssid = "Lab:Office;5G",
            password = "p@ss\\word;123",
            security = WifiSecurity.WPA,
            hidden = true
        )
        assertTrue(wifiStr.startsWith("WIFI:"))
        val parsedWifi = QrPayloadCodec.parsePayload(wifiStr) as ParsedQrPayload.Wifi
        assertEquals("Lab:Office;5G", parsedWifi.ssid)
        assertEquals("p@ss\\word;123", parsedWifi.password)
        assertEquals("WPA", parsedWifi.security)
        assertTrue(parsedWifi.hidden)

        // Open (NONE) Wi-Fi must never leak a leftover password into the QR payload
        val openWifi = QrPayloadCodec.formatWifiPayload(
            ssid = "GuestNet",
            password = "should-never-leak",
            security = WifiSecurity.NONE,
            hidden = false
        )
        assertFalse(openWifi.contains("should-never-leak"))
        assertFalse(openWifi.contains("P:"))
        assertEquals("WIFI:T:nopass;S:GuestNet;;", openWifi)

        val meCardStr = QrPayloadCodec.formatMeCardPayload(
            name = "Alex Chen",
            phone = "+1-555-0100",
            email = "alex@example.test"
        )
        val parsedMeCard = QrPayloadCodec.parsePayload(meCardStr) as ParsedQrPayload.Contact
        assertEquals("MECARD", parsedMeCard.format)
        assertEquals("Alex Chen", parsedMeCard.name)
        assertEquals("+1-555-0100", parsedMeCard.phone)
        assertEquals("alex@example.test", parsedMeCard.email)

        val vcard = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Jordan Lin
            ORG:Joker QA Lab
            TEL:+86-13800138000
            EMAIL:jordan@example.test
            END:VCARD
        """.trimIndent()
        val parsedVCard = QrPayloadCodec.parsePayload(vcard) as ParsedQrPayload.Contact
        assertEquals("VCARD", parsedVCard.format)
        assertEquals("Jordan Lin", parsedVCard.name)
        assertEquals("Joker QA Lab", parsedVCard.org)
        assertEquals("+86-13800138000", parsedVCard.phone)
        assertEquals("jordan@example.test", parsedVCard.email)

        // iOS grouped properties, folded continuation lines, and escaped commas/semicolons
        val iosVCard = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Lin\\, Alex\r\n" +
            "ORG:Joker\\;Labs \r\n QA Division\r\n" +
            "item1.TEL;type=CELL:+1-555-0199\r\n" +
            "item2.EMAIL;type=INTERNET:alex@joker.dev\r\nEND:VCARD"
        val parsedIosVCard = QrPayloadCodec.parsePayload(iosVCard) as ParsedQrPayload.Contact
        assertEquals("Lin, Alex", parsedIosVCard.name)
        assertEquals("Joker;Labs QA Division", parsedIosVCard.org)
        assertEquals("+1-555-0199", parsedIosVCard.phone)
        assertEquals("alex@joker.dev", parsedIosVCard.email)
    }

    @Test
    fun parsePayload_extractsUriQueryParamsMailTelGeoAndJson() {
        val parsedDeepLink = QrPayloadCodec.parsePayload(
            "jokerbox://tool/qr?mode=generate&label=Hello%20World&ecc=H"
        ) as ParsedQrPayload.UriLink
        assertFalse(parsedDeepLink.isHttp)
        assertEquals("jokerbox", parsedDeepLink.scheme)
        assertEquals("tool", parsedDeepLink.host)
        assertEquals("/qr", parsedDeepLink.path)
        assertEquals(
            listOf("mode" to "generate", "label" to "Hello World", "ecc" to "H"),
            parsedDeepLink.queryParams
        )

        val parsedHttp = QrPayloadCodec.parsePayload("https://example.test/api?v=2") as ParsedQrPayload.UriLink
        assertTrue(parsedHttp.isHttp)
        assertEquals("https", parsedHttp.scheme)
        assertEquals("example.test", parsedHttp.host)

        val parsedMail = QrPayloadCodec.parsePayload("mailto:qa+test@example.test?subject=C++%20Bug%20Report&body=Steps+1")
            as ParsedQrPayload.MailTo
        assertEquals("qa+test@example.test", parsedMail.address)
        assertEquals("C++ Bug Report", parsedMail.subject)
        assertEquals("Steps+1", parsedMail.body)

        val parsedTel = QrPayloadCodec.parsePayload("tel:+15550199") as ParsedQrPayload.Telephone
        assertEquals("+15550199", parsedTel.number)

        val parsedGeo = QrPayloadCodec.parsePayload("geo:37.7749,-122.4194?q=San%20Francisco")
            as ParsedQrPayload.Geo
        assertEquals("37.7749", parsedGeo.latitude)
        assertEquals("-122.4194", parsedGeo.longitude)
        assertEquals("San Francisco", parsedGeo.query)

        val parsedJson = QrPayloadCodec.parsePayload("{\"env\":\"staging\",\"retries\":3}")
            as ParsedQrPayload.JsonContent
        assertTrue(parsedJson.prettyJson.contains("\n  \"env\": \"staging\""))
    }

    @Test
    fun historyPersistence_roundTripsJsonAndEnforcesCapOf30() {
        var list = emptyList<QrHistoryEntry>()
        for (i in 1..35) {
            list = QrHistoryStore.upsertEntry(
                existing = list,
                newEntry = QrHistoryEntry(
                    id = "id-$i",
                    payload = "https://example.test/item/$i",
                    templateKind = "TEXT",
                    eccLevel = QrEccLevel.entries[i % 4],
                    colorArgb = 0xFF343AB8L,
                    savedAtMillis = i * 1000L
                )
            )
        }
        assertEquals(QrHistoryStore.MAX_HISTORY_ENTRIES, list.size)
        assertEquals("id-35", list.first().id)
        assertEquals("id-6", list.last().id)

        val serialized = QrHistoryJsonCodec.serialize(list)
        val deserialized = QrHistoryJsonCodec.deserialize(serialized)
        assertEquals(list, deserialized)
    }
}
