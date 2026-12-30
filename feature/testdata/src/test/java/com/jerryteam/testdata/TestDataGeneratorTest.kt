package com.jerryteam.testdata

import com.jerryteam.testdata.engine.CharsetKind
import com.jerryteam.testdata.engine.EdgeCaseKind
import com.jerryteam.testdata.engine.SnippetItem
import com.jerryteam.testdata.engine.SnippetJsonCodec
import com.jerryteam.testdata.engine.SnippetStore
import com.jerryteam.testdata.engine.TestDataGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class TestDataGeneratorTest {

    @Test
    fun generateBoundaryString_respectsExactLengthForSingleUnitCharsets() {
        val random = Random(42L)
        val presets = listOf(0, 16, 64, 255, 1024, 4096)
        val singleUnitCharsets = listOf(
            CharsetKind.ASCII_ALNUM,
            CharsetKind.CJK,
            CharsetKind.DIGITS,
            CharsetKind.SPECIAL_SYMBOLS
        )

        for (charset in singleUnitCharsets) {
            for (len in presets) {
                val result = TestDataGenerator.generateBoundaryString(len, charset, random)
                assertEquals("Charset=$charset len=$len", len, result.length)
            }
        }
    }

    @Test
    fun generateBoundaryString_clampsAboveMaximumAndNegative() {
        val random = Random(7L)
        assertEquals("", TestDataGenerator.generateBoundaryString(-10, CharsetKind.ASCII_ALNUM, random))
        val clamped = TestDataGenerator.generateBoundaryString(99_999, CharsetKind.DIGITS, random)
        assertEquals(TestDataGenerator.MAX_BOUNDARY_LENGTH, clamped.length)
        assertTrue(clamped.all { it.isDigit() })
    }

    @Test
    fun utf8ByteCount_countsAsciiCjkAndEmojiAccurately() {
        assertEquals(0, TestDataGenerator.utf8ByteCount(""))
        assertEquals(5, TestDataGenerator.utf8ByteCount("hello"))
        // 3 bytes per CJK character in UTF-8
        assertEquals(6, TestDataGenerator.utf8ByteCount("测试"))
        // Family ZWJ emoji: 4 emojis (4B each) + 3 ZWJ (3B each) = 25 UTF-8 bytes
        assertEquals(25, TestDataGenerator.utf8ByteCount("👨‍👩‍👧‍👦"))

        val cjk = TestDataGenerator.generateBoundaryString(16, CharsetKind.CJK, Random(1L))
        assertEquals(16, cjk.length)
        assertEquals(48, TestDataGenerator.utf8ByteCount(cjk))
    }

    @Test
    fun truncatePreviewSafely_neverSplitsSurrogatesOrZwjSequences() {
        val family = "👨‍👩‍👧‍👦" // 11 UTF-16 code units
        val repeated = family.repeat(60) // 660 code units
        val preview = TestDataGenerator.truncatePreviewSafely(repeated, 512)
        assertTrue(preview.length <= 512)
        assertTrue(preview.isNotEmpty())
        assertFalse(Character.isHighSurrogate(preview.last()))
        assertFalse(preview.endsWith("\u200D"))
        // Must end on an intact family cluster boundary
        assertEquals(0, preview.length % family.length)
    }

    @Test
    fun generateStrongPassword_guaranteesAllCharacterClasses() {
        val random = Random(12345L)
        val symbols = "!@#\$%^&*()-_=+[]{}?"
        for (len in TestDataGenerator.PASSWORD_LENGTHS) {
            repeat(20) {
                val pwd = TestDataGenerator.generateStrongPassword(len, random)
                assertEquals(len, pwd.length)
                assertTrue("Missing uppercase: $pwd", pwd.any { it in 'A'..'Z' })
                assertTrue("Missing lowercase: $pwd", pwd.any { it in 'a'..'z' })
                assertTrue("Missing digit: $pwd", pwd.any { it in '0'..'9' })
                assertTrue("Missing symbol: $pwd", pwd.any { it in symbols })
            }
        }
    }

    @Test
    fun mockGenerators_produceValidFormats() {
        val random = Random(99L)
        val bundle = TestDataGenerator.generateMockBundle(16, random)
        assertTrue(bundle.email.contains("@"))
        assertTrue(bundle.mobile.startsWith("+1-555-01"))
        assertEquals(16, bundle.password.length)
        assertTrue(
            Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
                .matches(bundle.uuid)
        )
        assertTrue(bundle.jsonUser.startsWith("{"))
        assertTrue(bundle.jsonUser.contains("\"username\""))
        assertEquals(EdgeCaseKind.entries.size, TestDataGenerator.EDGE_CASE_PAYLOADS.size)
    }

    @Test
    fun snippetJsonCodec_roundTripsSpecialCharactersAndOrdering() {
        val original = listOf(
            SnippetItem(
                id = "a",
                title = "Staging \"Token\"",
                value = "line1\nline2\t\\slash\\",
                category = "Auth",
                pinned = false,
                updatedAtMillis = 1000L
            ),
            SnippetItem(
                id = "b",
                title = "Pinned Account 测试",
                value = "qa+1@example.test / 👨‍👩‍👧‍👦",
                category = "QA",
                pinned = true,
                updatedAtMillis = 500L
            ),
            SnippetItem(
                id = "c",
                title = "Recent Unpinned",
                value = "https://staging.example.test/?a=1&b=2",
                category = "",
                pinned = false,
                updatedAtMillis = 2000L
            ),
            SnippetItem(
                id = "d",
                title = "Newer Pinned",
                value = "secret",
                category = "QA",
                pinned = true,
                updatedAtMillis = 1500L
            )
        )

        val json = SnippetJsonCodec.serialize(original)
        val decoded = SnippetJsonCodec.deserialize(json)
        assertEquals(original, decoded)

        val sorted = SnippetStore.sortSnippets(decoded)
        // Pinned items first (sorted by updatedAtMillis desc), then unpinned (desc)
        assertEquals(listOf("d", "b", "c", "a"), sorted.map { it.id })
        assertTrue(sorted[0].pinned)
        assertTrue(sorted[1].pinned)
        assertFalse(sorted[2].pinned)

        val filteredByCategory = SnippetStore.filterSnippets(decoded, "auth")
        assertEquals(listOf("a"), filteredByCategory.map { it.id })

        val filteredByValue = SnippetStore.filterSnippets(decoded, "staging.example")
        assertEquals(listOf("c"), filteredByValue.map { it.id })
    }
}
