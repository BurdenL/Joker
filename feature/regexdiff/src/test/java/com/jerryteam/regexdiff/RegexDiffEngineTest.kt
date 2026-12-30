package com.jerryteam.regexdiff

import com.jerryteam.regexdiff.engine.DiffLineType
import com.jerryteam.regexdiff.engine.RegexEngine
import com.jerryteam.regexdiff.engine.RegexExecutionResult
import com.jerryteam.regexdiff.engine.RegexFlags
import com.jerryteam.regexdiff.engine.RegexPresetKey
import com.jerryteam.regexdiff.engine.TextDiffEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegexDiffEngineTest {

    @Test
    fun regexEmptyPatternReturnsEmptyPatternResult() {
        val result = RegexEngine.evaluate("", "hello world")
        assertTrue(result is RegexExecutionResult.EmptyPattern)
    }

    @Test
    fun regexInvalidPatternReturnsSyntaxErrorCleanly() {
        val result = RegexEngine.evaluate("([unclosed", "hello")
        assertTrue(result is RegexExecutionResult.SyntaxError)
        val err = result as RegexExecutionResult.SyntaxError
        assertTrue(err.description.isNotBlank())
    }

    @Test
    fun regexBacktrackingReDoSAbortsGracefully() {
        val result = RegexEngine.evaluate("(.*a){20}b", "a".repeat(30) + "c")
        assertTrue("Expected SyntaxError on ReDoS, got: $result", result is RegexExecutionResult.SyntaxError)
    }

    @Test
    fun regexMatchesCaptureGroupsAndFlags() {
        val result = RegexEngine.evaluate(
            patternText = """([a-z]+)=(\d+)(?:-([a-z]+))?""",
            inputText = "Foo=123 bar=45-ok",
            flags = RegexFlags(ignoreCase = true)
        )
        assertTrue(result is RegexExecutionResult.Success)
        val success = result as RegexExecutionResult.Success
        assertFalse(success.truncated)
        assertEquals(2, success.matches.size)

        val first = success.matches[0]
        assertEquals("Foo=123", first.fullMatch)
        assertEquals(0, first.start)
        assertEquals(7, first.end)
        assertEquals(3, first.groups.size)
        assertEquals("Foo", first.groups[0].value)
        assertEquals("123", first.groups[1].value)
        assertNull(first.groups[2].value)

        val second = success.matches[1]
        assertEquals("bar=45-ok", second.fullMatch)
        assertEquals("bar", second.groups[0].value)
        assertEquals("45", second.groups[1].value)
        assertEquals("ok", second.groups[2].value)
    }

    @Test
    fun regexMultilineAndDotMatchesAllFlags() {
        val multilineRes = RegexEngine.evaluate(
            patternText = "^line\\d+$",
            inputText = "line1\nline2\nother",
            flags = RegexFlags(multiline = true)
        ) as RegexExecutionResult.Success
        assertEquals(2, multilineRes.matches.size)

        val dotAllRes = RegexEngine.evaluate(
            patternText = "start.*end",
            inputText = "start\nmiddle\nend",
            flags = RegexFlags(dotMatchesAll = true)
        ) as RegexExecutionResult.Success
        assertEquals(1, dotAllRes.matches.size)
        assertEquals("start\nmiddle\nend", dotAllRes.matches[0].fullMatch)
    }

    @Test
    fun regexReplacementAndInvalidReplacementError() {
        val ok = RegexEngine.evaluate(
            patternText = """(\d{4})-(\d{2})-(\d{2})""",
            inputText = "Date: 2026-12-30",
            replacementText = "$3/$2/$1"
        ) as RegexExecutionResult.Success
        assertNull(ok.replacementError)
        assertEquals("Date: 30/12/2026", ok.replacedText)

        val bad = RegexEngine.evaluate(
            patternText = """(\d+)""",
            inputText = "123",
            replacementText = "$9"
        ) as RegexExecutionResult.Success
        assertNotNull(bad.replacementError)
        assertNull(bad.replacedText)
    }

    @Test
    fun regexCapsMatchesAtLimit() {
        val input = "a".repeat(600)
        val res = RegexEngine.evaluate(
            patternText = "a",
            inputText = input,
            maxMatches = 500
        ) as RegexExecutionResult.Success
        assertEquals(500, res.matches.size)
        assertTrue(res.truncated)
    }

    @Test
    fun allEightPresetsCompileAndMatchTheirSamples() {
        assertEquals(8, RegexPresetKey.entries.size)
        for (preset in RegexPresetKey.entries) {
            val res = RegexEngine.evaluate(
                patternText = preset.pattern,
                inputText = preset.sampleText,
                replacementText = preset.sampleReplacement
            )
            assertTrue("Preset ${preset.name} failed", res is RegexExecutionResult.Success)
            val success = res as RegexExecutionResult.Success
            assertTrue("Preset ${preset.name} had 0 matches", success.matches.isNotEmpty())
            assertNull("Preset ${preset.name} replacement error", success.replacementError)
        }
    }

    @Test
    fun lcsDiffDetectsInsertionsDeletionsAndLineNumbers() {
        val original = "alpha\nbeta\ngamma\ndelta"
        val modified = "alpha\nbeta2\ngamma\nepsilon\ndelta"

        val diff = TextDiffEngine.diff(original, modified)
        assertEquals(2, diff.addedCount)
        assertEquals(1, diff.removedCount)
        assertEquals(3, diff.unchangedCount)
        assertTrue(diff.hasChanges)

        // Reconstructing old from UNCHANGED + REMOVED must match original lines
        val reconstructedOld = diff.lines
            .filter { it.type != DiffLineType.ADDED }
            .map { it.text }
        assertEquals(listOf("alpha", "beta", "gamma", "delta"), reconstructedOld)

        // Reconstructing new from UNCHANGED + ADDED must match modified lines
        val reconstructedNew = diff.lines
            .filter { it.type != DiffLineType.REMOVED }
            .map { it.text }
        assertEquals(listOf("alpha", "beta2", "gamma", "epsilon", "delta"), reconstructedNew)

        // Verify line numbering monotonicity
        val oldNums = diff.lines.mapNotNull { it.oldLine }
        val newNums = diff.lines.mapNotNull { it.newLine }
        assertEquals(listOf(1, 2, 3, 4), oldNums)
        assertEquals(listOf(1, 2, 3, 4, 5), newNums)
    }

    @Test
    fun diffIgnoreWhitespaceTreatsSpacingDifferencesAsUnchanged() {
        val original = "  val x   = 1\n\tval y = 2\nval z = 3"
        val modified = "val x = 1\nval y = 2\nval z = 4"

        val strict = TextDiffEngine.diff(original, modified, ignoreWhitespace = false)
        assertEquals(3, strict.removedCount)
        assertEquals(3, strict.addedCount)
        assertEquals(0, strict.unchangedCount)

        val relaxed = TextDiffEngine.diff(original, modified, ignoreWhitespace = true)
        assertEquals(1, relaxed.removedCount)
        assertEquals(1, relaxed.addedCount)
        assertEquals(2, relaxed.unchangedCount)
    }

    @Test
    fun diffEmptyAndIdenticalInputs() {
        val bothEmpty = TextDiffEngine.diff("", "")
        assertFalse(bothEmpty.hasChanges)
        assertTrue(bothEmpty.lines.isEmpty())

        val addedOnly = TextDiffEngine.diff("", "a\nb")
        assertEquals(2, addedOnly.addedCount)
        assertEquals(0, addedOnly.removedCount)

        val removedOnly = TextDiffEngine.diff("a\nb", "")
        assertEquals(0, removedOnly.addedCount)
        assertEquals(2, removedOnly.removedCount)
    }

    @Test
    fun unifiedDiffExportFormatsHeaderHunkAndPrefixes() {
        val original = "line1\nline2\nline3\nline4"
        val modified = "line1\nline2-mod\nline3\nline4\nline5"
        val diff = TextDiffEngine.diff(original, modified)
        val unified = TextDiffEngine.toUnifiedDiff(diff, "a.txt", "b.txt")

        assertTrue(unified.startsWith("--- a.txt\n+++ b.txt\n@@ -1,4 +1,5 @@"))
        assertTrue(unified.contains(" line1"))
        assertTrue(unified.contains("-line2"))
        assertTrue(unified.contains("+line2-mod"))
        assertTrue(unified.contains("+line5"))
    }
}
