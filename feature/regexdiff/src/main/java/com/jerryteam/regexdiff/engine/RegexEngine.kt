package com.jerryteam.regexdiff.engine

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

data class RegexFlags(
    val ignoreCase: Boolean = false,
    val multiline: Boolean = false,
    val dotMatchesAll: Boolean = false
)

enum class RegexPresetKey(
    val pattern: String,
    val sampleText: String,
    val sampleReplacement: String
) {
    EMAIL(
        pattern = """([a-zA-Z0-9._%+-]+)@([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})""",
        sampleText = "Contact support@jokerbox.dev or admin.team+qa@example.co.uk for help.",
        sampleReplacement = "$1 [at] $2"
    ),
    URL(
        pattern = """(https?)://([^\s/$.?#].[^\s]*)""",
        sampleText = "Docs: https://developer.android.com/jetpack/compose and http://example.org/api?v=2",
        sampleReplacement = "[$1] $2"
    ),
    IPV4(
        pattern = """\b(?:(?:25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(?:25[0-5]|2[0-4]\d|1?\d?\d)\b""",
        sampleText = "Nodes: 192.168.1.1, 10.0.0.254, invalid 999.1.2.3, loopback 127.0.0.1",
        sampleReplacement = "[IP]"
    ),
    UUID(
        pattern = """\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\b""",
        sampleText = "Request trace-id: 550e8400-e29b-41d4-a716-446655440000 finished.",
        sampleReplacement = "<UUID>"
    ),
    SEMVER(
        pattern = """\bv?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.-]+))?(?:\+([0-9A-Za-z.-]+))?\b""",
        sampleText = "Releases: v1.0.0-alpha.1, 2.4.18, 3.0.0-rc.2+build.42",
        sampleReplacement = "major=$1 minor=$2 patch=$3"
    ),
    CN_PHONE(
        pattern = """\b(1[3-9]\d)(\d{4})(\d{4})\b""",
        sampleText = "Contacts: 13800138000, 18612345678, invalid 12345678901",
        sampleReplacement = "$1****$3"
    ),
    DATE_YMD(
        pattern = """\b(\d{4})-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])\b""",
        sampleText = "Milestones: 2025-01-15, 2026-12-30, invalid 2026-13-40",
        sampleReplacement = "$1/$2/$3"
    ),
    HEX_COLOR(
        pattern = """#([0-9a-fA-F]{8}|[0-9a-fA-F]{6}|[0-9a-fA-F]{3})\b""",
        sampleText = "Palette: primary #0F766E, accent #34D399, alpha #80FF5722, short #FFF",
        sampleReplacement = "0x$1"
    )
}

data class RegexCaptureGroup(
    val index: Int,
    val value: String?,
    val start: Int,
    val end: Int
)

data class RegexMatchItem(
    val index: Int,
    val fullMatch: String,
    val start: Int,
    val end: Int,
    val groups: List<RegexCaptureGroup>
)

sealed class RegexExecutionResult {
    data object EmptyPattern : RegexExecutionResult()

    data class SyntaxError(
        val description: String,
        val errorIndex: Int,
        val rawMessage: String
    ) : RegexExecutionResult()

    data class Success(
        val matches: List<RegexMatchItem>,
        val truncated: Boolean,
        val maxMatchesCap: Int,
        val replacedText: String?,
        val replacementError: String?
    ) : RegexExecutionResult()
}

object RegexEngine {
    const val MAX_MATCHES = 500
    private const val MAX_CHAR_ACCESS_STEPS = 1_000_000
    private const val MAX_EVAL_NANOS = 1_500_000_000L

    private class RegexTimeoutException : RuntimeException("Regex evaluation exceeded step limit")

    private class StepBudget(
        private val maxSteps: Int = MAX_CHAR_ACCESS_STEPS,
        private val deadlineNanos: Long = System.nanoTime() + MAX_EVAL_NANOS
    ) {
        private var steps = 0

        fun tick() {
            val current = ++steps
            if ((current and 0xFF) == 0) {
                if (current > maxSteps || System.nanoTime() > deadlineNanos || Thread.currentThread().isInterrupted) {
                    throw RegexTimeoutException()
                }
            }
        }
    }

    private class BoundedCharSequence(
        private val delegate: CharSequence,
        private val budget: StepBudget = StepBudget()
    ) : CharSequence {
        override val length: Int get() = delegate.length

        override fun get(index: Int): Char {
            budget.tick()
            return delegate[index]
        }

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            BoundedCharSequence(delegate.subSequence(startIndex, endIndex), budget)

        override fun toString(): String = delegate.toString()
    }

    fun evaluate(
        patternText: String,
        inputText: String,
        flags: RegexFlags = RegexFlags(),
        replacementText: String? = null,
        maxMatches: Int = MAX_MATCHES
    ): RegexExecutionResult {
        if (patternText.isEmpty()) {
            return RegexExecutionResult.EmptyPattern
        }

        val flagBits = buildFlagBits(flags)
        val compiled = try {
            Pattern.compile(patternText, flagBits)
        } catch (e: PatternSyntaxException) {
            return RegexExecutionResult.SyntaxError(
                description = e.description.orEmpty().ifBlank { e.message.orEmpty() },
                errorIndex = e.index,
                rawMessage = e.message.orEmpty()
            )
        }

        val effectiveCap = maxMatches.coerceAtLeast(1)
        val matches = ArrayList<RegexMatchItem>()
        var truncated = false
        val safeInput = BoundedCharSequence(inputText)
        val matcher = compiled.matcher(safeInput)

        try {
            while (matcher.find()) {
                if (matches.size >= effectiveCap) {
                    truncated = true
                    break
                }
                val groupCount = matcher.groupCount()
                val groups = if (groupCount > 0) {
                    List(groupCount) { idx ->
                        val groupIndex = idx + 1
                        RegexCaptureGroup(
                            index = groupIndex,
                            value = matcher.group(groupIndex),
                            start = matcher.start(groupIndex),
                            end = matcher.end(groupIndex)
                        )
                    }
                } else {
                    emptyList()
                }
                matches.add(
                    RegexMatchItem(
                        index = matches.size + 1,
                        fullMatch = matcher.group() ?: "",
                        start = matcher.start(),
                        end = matcher.end(),
                        groups = groups
                    )
                )
            }
        } catch (e: RegexTimeoutException) {
            return RegexExecutionResult.SyntaxError(
                description = e.message ?: "Regex evaluation timed out",
                errorIndex = -1,
                rawMessage = e.message ?: "Regex evaluation timed out"
            )
        }

        var replacedText: String? = null
        var replacementError: String? = null
        if (replacementText != null) {
            try {
                val replaceMatcher = compiled.matcher(BoundedCharSequence(inputText))
                val sb = StringBuffer()
                var count = 0
                while (replaceMatcher.find() && count < effectiveCap) {
                    replaceMatcher.appendReplacement(sb, replacementText)
                    count++
                }
                replaceMatcher.appendTail(sb)
                replacedText = sb.toString()
            } catch (e: RegexTimeoutException) {
                replacementError = e.message ?: "Replacement timed out"
            } catch (e: IllegalArgumentException) {
                replacementError = e.message ?: "Invalid replacement pattern"
            } catch (e: IndexOutOfBoundsException) {
                replacementError = e.message ?: "Group reference out of bounds"
            }
        }

        return RegexExecutionResult.Success(
            matches = matches,
            truncated = truncated,
            maxMatchesCap = effectiveCap,
            replacedText = replacedText,
            replacementError = replacementError
        )
    }

    private fun buildFlagBits(flags: RegexFlags): Int {
        var bits = 0
        if (flags.ignoreCase) {
            bits = bits or Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
        }
        if (flags.multiline) {
            bits = bits or Pattern.MULTILINE
        }
        if (flags.dotMatchesAll) {
            bits = bits or Pattern.DOTALL
        }
        return bits
    }
}
