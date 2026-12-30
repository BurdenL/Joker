package com.jerryteam.regexdiff.engine

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class DiffLineType {
    UNCHANGED,
    ADDED,
    REMOVED
}

data class DiffLine(
    val type: DiffLineType,
    val text: String,
    val oldLine: Int?,
    val newLine: Int?
)

data class DiffResult(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
    val unchangedCount: Int
) {
    val hasChanges: Boolean
        get() = addedCount > 0 || removedCount > 0
}

object TextDiffEngine {
    private const val MAX_LCS_CELLS = 1_500_000L
    private val HORIZONTAL_WHITESPACE_REGEX = Regex("[ \\t]+")

    fun diff(
        original: String,
        modified: String,
        ignoreWhitespace: Boolean = false
    ): DiffResult {
        val oldLines = splitLines(original)
        val newLines = splitLines(modified)

        if (oldLines.isEmpty() && newLines.isEmpty()) {
            return DiffResult(emptyList(), addedCount = 0, removedCount = 0, unchangedCount = 0)
        }

        val oldKeys = if (ignoreWhitespace) oldLines.map(::normalizeWhitespace) else oldLines
        val newKeys = if (ignoreWhitespace) newLines.map(::normalizeWhitespace) else newLines

        // Strip common prefix
        var prefix = 0
        val minLen = minOf(oldLines.size, newLines.size)
        while (prefix < minLen && oldKeys[prefix] == newKeys[prefix]) {
            prefix++
        }

        // Strip common suffix
        var suffix = 0
        val maxSuffix = minLen - prefix
        while (suffix < maxSuffix &&
            oldKeys[oldLines.lastIndex - suffix] == newKeys[newLines.lastIndex - suffix]
        ) {
            suffix++
        }

        val result = ArrayList<DiffLine>(oldLines.size + newLines.size)
        var added = 0
        var removed = 0
        var unchanged = 0

        for (i in 0 until prefix) {
            result.add(
                DiffLine(
                    type = DiffLineType.UNCHANGED,
                    text = newLines[i],
                    oldLine = i + 1,
                    newLine = i + 1
                )
            )
            unchanged++
        }

        val oldMidCount = oldLines.size - prefix - suffix
        val newMidCount = newLines.size - prefix - suffix

        if (oldMidCount > 0 || newMidCount > 0) {
            val midDiff = if (oldMidCount == 0) {
                List(newMidCount) { idx ->
                    DiffLine(
                        type = DiffLineType.ADDED,
                        text = newLines[prefix + idx],
                        oldLine = null,
                        newLine = prefix + idx + 1
                    )
                }
            } else if (newMidCount == 0) {
                List(oldMidCount) { idx ->
                    DiffLine(
                        type = DiffLineType.REMOVED,
                        text = oldLines[prefix + idx],
                        oldLine = prefix + idx + 1,
                        newLine = null
                    )
                }
            } else if (oldMidCount.toLong() * newMidCount.toLong() <= MAX_LCS_CELLS) {
                diffLcsDp(
                    oldLines = oldLines,
                    newLines = newLines,
                    oldKeys = oldKeys,
                    newKeys = newKeys,
                    oldStart = prefix,
                    oldCount = oldMidCount,
                    newStart = prefix,
                    newCount = newMidCount
                )
            } else {
                diffMyersFallback(
                    oldLines = oldLines,
                    newLines = newLines,
                    oldKeys = oldKeys,
                    newKeys = newKeys,
                    oldStart = prefix,
                    oldCount = oldMidCount,
                    newStart = prefix,
                    newCount = newMidCount
                )
            }

            for (line in midDiff) {
                result.add(line)
                when (line.type) {
                    DiffLineType.UNCHANGED -> unchanged++
                    DiffLineType.ADDED -> added++
                    DiffLineType.REMOVED -> removed++
                }
            }
        }

        val oldSuffixStart = oldLines.size - suffix
        val newSuffixStart = newLines.size - suffix
        for (i in 0 until suffix) {
            result.add(
                DiffLine(
                    type = DiffLineType.UNCHANGED,
                    text = newLines[newSuffixStart + i],
                    oldLine = oldSuffixStart + i + 1,
                    newLine = newSuffixStart + i + 1
                )
            )
            unchanged++
        }

        return DiffResult(
            lines = result,
            addedCount = added,
            removedCount = removed,
            unchangedCount = unchanged
        )
    }

    fun toUnifiedDiff(
        result: DiffResult,
        originalLabel: String = "original",
        modifiedLabel: String = "modified",
        contextLines: Int = 3
    ): String {
        val sb = StringBuilder()
        sb.appendLine("--- $originalLabel")
        sb.appendLine("+++ $modifiedLabel")

        val lines = result.lines
        if (!result.hasChanges) {
            return sb.toString().trimEnd()
        }

        val ctx = contextLines.coerceAtLeast(0)
        val changeIndices = lines.indices.filter { lines[it].type != DiffLineType.UNCHANGED }
        if (changeIndices.isEmpty()) {
            return sb.toString().trimEnd()
        }

        // Merge overlapping/adjacent hunk ranges
        val hunks = ArrayList<IntRange>()
        var hunkStart = (changeIndices.first() - ctx).coerceAtLeast(0)
        var hunkEnd = (changeIndices.first() + ctx).coerceAtMost(lines.lastIndex)

        for (i in 1 until changeIndices.size) {
            val nextStart = (changeIndices[i] - ctx).coerceAtLeast(0)
            val nextEnd = (changeIndices[i] + ctx).coerceAtMost(lines.lastIndex)
            if (nextStart <= hunkEnd + 1) {
                hunkEnd = maxOf(hunkEnd, nextEnd)
            } else {
                hunks.add(hunkStart..hunkEnd)
                hunkStart = nextStart
                hunkEnd = nextEnd
            }
        }
        hunks.add(hunkStart..hunkEnd)

        for (range in hunks) {
            val slice = lines.subList(range.first, range.last + 1)
            val oldCount = slice.count { it.type != DiffLineType.ADDED }
            val newCount = slice.count { it.type != DiffLineType.REMOVED }

            val firstOld = slice.firstNotNullOfOrNull { it.oldLine }
                ?: previousLineNumber(lines, range.first, isOld = true)
            val firstNew = slice.firstNotNullOfOrNull { it.newLine }
                ?: previousLineNumber(lines, range.first, isOld = false)

            val oldStartDisplay = if (oldCount == 0) firstOld else firstOld.coerceAtLeast(1)
            val newStartDisplay = if (newCount == 0) firstNew else firstNew.coerceAtLeast(1)

            sb.appendLine("@@ -$oldStartDisplay,$oldCount +$newStartDisplay,$newCount @@")
            for (line in slice) {
                val prefix = when (line.type) {
                    DiffLineType.UNCHANGED -> ' '
                    DiffLineType.ADDED -> '+'
                    DiffLineType.REMOVED -> '-'
                }
                sb.append(prefix).appendLine(line.text)
            }
        }

        return sb.toString().trimEnd()
    }

    fun formatJson(input: String, indentSpaces: Int = 2): Result<String> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return Result.success("")
        }
        return try {
            val formatted = when {
                trimmed.startsWith("{") -> JSONObject(trimmed).toString(indentSpaces)
                trimmed.startsWith("[") -> JSONArray(trimmed).toString(indentSpaces)
                else -> throw JSONException("JSON must start with '{' or '['")
            }
            Result.success(formatted)
        } catch (e: JSONException) {
            Result.failure(e)
        }
    }

    private fun previousLineNumber(lines: List<DiffLine>, beforeIndex: Int, isOld: Boolean): Int {
        for (i in (beforeIndex - 1) downTo 0) {
            val num = if (isOld) lines[i].oldLine else lines[i].newLine
            if (num != null) return num
        }
        return 0
    }

    private fun diffLcsDp(
        oldLines: List<String>,
        newLines: List<String>,
        oldKeys: List<String>,
        newKeys: List<String>,
        oldStart: Int,
        oldCount: Int,
        newStart: Int,
        newCount: Int
    ): List<DiffLine> {
        // Bottom-up LCS table: dp[i][j] = LCS length of old[i..oldCount) and new[j..newCount)
        val cols = newCount + 1
        val dp = IntArray((oldCount + 1) * cols)

        for (i in oldCount - 1 downTo 0) {
            val rowOffset = i * cols
            val nextRowOffset = (i + 1) * cols
            val oldKey = oldKeys[oldStart + i]
            for (j in newCount - 1 downTo 0) {
                dp[rowOffset + j] = if (oldKey == newKeys[newStart + j]) {
                    dp[nextRowOffset + j + 1] + 1
                } else {
                    maxOf(dp[nextRowOffset + j], dp[rowOffset + j + 1])
                }
            }
        }

        val out = ArrayList<DiffLine>(oldCount + newCount)
        var i = 0
        var j = 0
        while (i < oldCount && j < newCount) {
            if (oldKeys[oldStart + i] == newKeys[newStart + j]) {
                out.add(
                    DiffLine(
                        type = DiffLineType.UNCHANGED,
                        text = newLines[newStart + j],
                        oldLine = oldStart + i + 1,
                        newLine = newStart + j + 1
                    )
                )
                i++
                j++
            } else if (dp[(i + 1) * cols + j] >= dp[i * cols + j + 1]) {
                out.add(
                    DiffLine(
                        type = DiffLineType.REMOVED,
                        text = oldLines[oldStart + i],
                        oldLine = oldStart + i + 1,
                        newLine = null
                    )
                )
                i++
            } else {
                out.add(
                    DiffLine(
                        type = DiffLineType.ADDED,
                        text = newLines[newStart + j],
                        oldLine = null,
                        newLine = newStart + j + 1
                    )
                )
                j++
            }
        }

        while (i < oldCount) {
            out.add(
                DiffLine(
                    type = DiffLineType.REMOVED,
                    text = oldLines[oldStart + i],
                    oldLine = oldStart + i + 1,
                    newLine = null
                )
            )
            i++
        }

        while (j < newCount) {
            out.add(
                DiffLine(
                    type = DiffLineType.ADDED,
                    text = newLines[newStart + j],
                    oldLine = null,
                    newLine = newStart + j + 1
                )
            )
            j++
        }

        return out
    }

    /**
     * Bounded linear-memory fallback for very large files (> 1.5M DP cells) to prevent OOM.
     * Uses a sliding lookahead window to re-sync matching lines cleanly.
     */
    private fun diffMyersFallback(
        oldLines: List<String>,
        newLines: List<String>,
        oldKeys: List<String>,
        newKeys: List<String>,
        oldStart: Int,
        oldCount: Int,
        newStart: Int,
        newCount: Int
    ): List<DiffLine> {
        val out = ArrayList<DiffLine>(oldCount + newCount)
        val lookahead = 64
        var i = 0
        var j = 0

        while (i < oldCount && j < newCount) {
            if (oldKeys[oldStart + i] == newKeys[newStart + j]) {
                out.add(
                    DiffLine(
                        type = DiffLineType.UNCHANGED,
                        text = newLines[newStart + j],
                        oldLine = oldStart + i + 1,
                        newLine = newStart + j + 1
                    )
                )
                i++
                j++
                continue
            }

            var bestOldShift = -1
            var bestNewShift = -1
            var bestDist = Int.MAX_VALUE

            val maxOldStep = minOf(lookahead, oldCount - i)
            val maxNewStep = minOf(lookahead, newCount - j)

            for (di in 0 until maxOldStep) {
                val ok = oldKeys[oldStart + i + di]
                for (dj in 0 until maxNewStep) {
                    if (di + dj >= bestDist) break
                    if (ok == newKeys[newStart + j + dj]) {
                        bestDist = di + dj
                        bestOldShift = di
                        bestNewShift = dj
                        break
                    }
                }
            }

            if (bestOldShift >= 0 && bestNewShift >= 0) {
                repeat(bestOldShift) {
                    out.add(
                        DiffLine(
                            type = DiffLineType.REMOVED,
                            text = oldLines[oldStart + i],
                            oldLine = oldStart + i + 1,
                            newLine = null
                        )
                    )
                    i++
                }
                repeat(bestNewShift) {
                    out.add(
                        DiffLine(
                            type = DiffLineType.ADDED,
                            text = newLines[newStart + j],
                            oldLine = null,
                            newLine = newStart + j + 1
                        )
                    )
                    j++
                }
            } else {
                out.add(
                    DiffLine(
                        type = DiffLineType.REMOVED,
                        text = oldLines[oldStart + i],
                        oldLine = oldStart + i + 1,
                        newLine = null
                    )
                )
                out.add(
                    DiffLine(
                        type = DiffLineType.ADDED,
                        text = newLines[newStart + j],
                        oldLine = null,
                        newLine = newStart + j + 1
                    )
                )
                i++
                j++
            }
        }

        while (i < oldCount) {
            out.add(
                DiffLine(
                    type = DiffLineType.REMOVED,
                    text = oldLines[oldStart + i],
                    oldLine = oldStart + i + 1,
                    newLine = null
                )
            )
            i++
        }

        while (j < newCount) {
            out.add(
                DiffLine(
                    type = DiffLineType.ADDED,
                    text = newLines[newStart + j],
                    oldLine = null,
                    newLine = newStart + j + 1
                )
            )
            j++
        }

        return out
    }

    private fun splitLines(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        return text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    }

    private fun normalizeWhitespace(line: String): String {
        return line.trim().replace(HORIZONTAL_WHITESPACE_REGEX, " ")
    }
}
