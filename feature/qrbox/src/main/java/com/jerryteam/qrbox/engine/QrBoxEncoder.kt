package com.jerryteam.qrbox.engine

import java.nio.charset.StandardCharsets

enum class QrEccLevel(val formatBits: Int) {
    L(formatBits = 1),
    M(formatBits = 0),
    Q(formatBits = 3),
    H(formatBits = 2);

    companion object {
        fun fromStoredName(name: String?): QrEccLevel {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: M
        }
    }
}

data class QrMatrix(
    val version: Int,
    val size: Int,
    val eccLevel: QrEccLevel,
    val maskPattern: Int,
    val modules: Array<BooleanArray>,
    val originalByteCount: Int,
    val encodedByteCount: Int,
    val wasTruncated: Boolean
) {
    fun get(row: Int, col: Int): Boolean = modules[row][col]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QrMatrix) return false
        if (version != other.version || size != other.size || eccLevel != other.eccLevel) return false
        if (maskPattern != other.maskPattern) return false
        if (originalByteCount != other.originalByteCount || encodedByteCount != other.encodedByteCount) return false
        if (wasTruncated != other.wasTruncated) return false
        return modules.contentDeepEquals(other.modules)
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + size
        result = 31 * result + eccLevel.hashCode()
        result = 31 * result + maskPattern
        result = 31 * result + modules.contentDeepHashCode()
        result = 31 * result + originalByteCount
        result = 31 * result + encodedByteCount
        result = 31 * result + wasTruncated.hashCode()
        return result
    }
}

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder supporting Byte mode,
 * Versions 1..12, all 4 error correction levels (L, M, Q, H),
 * full GF(256) Reed-Solomon interleaving, and 8-mask penalty evaluation.
 */
object QrBoxEncoder {

    const val MIN_VERSION: Int = 1
    const val MAX_VERSION: Int = 12

    // Total codewords for versions 1..12 (index = version)
    private val TOTAL_CODEWORDS = intArrayOf(
        0,
        26, 44, 70, 100, 134, 172, 196, 242, 292, 346, 404, 466
    )

    // Alignment pattern center coordinates for versions 1..12 (ISO/IEC 18004 Annex E)
    private val ALIGNMENT_COORDS: Array<IntArray> = arrayOf(
        intArrayOf(),
        intArrayOf(),             // V1
        intArrayOf(6, 18),        // V2
        intArrayOf(6, 22),        // V3
        intArrayOf(6, 26),        // V4
        intArrayOf(6, 30),        // V5
        intArrayOf(6, 34),        // V6
        intArrayOf(6, 22, 38),    // V7
        intArrayOf(6, 24, 42),    // V8
        intArrayOf(6, 26, 46),    // V9
        intArrayOf(6, 28, 50),    // V10
        intArrayOf(6, 30, 54),    // V11
        intArrayOf(6, 32, 58)     // V12
    )

    // Error-correction codewords per block [eccOrdinal][version]
    private val EC_CODEWORDS_PER_BLOCK: Array<IntArray> = arrayOf(
        // L: V1..V12
        intArrayOf(0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24),
        // M: V1..V12
        intArrayOf(0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22),
        // Q: V1..V12
        intArrayOf(0, 13, 22, 18, 26, 18, 24, 18, 22, 20, 24, 28, 26),
        // H: V1..V12
        intArrayOf(0, 17, 28, 22, 16, 22, 28, 26, 26, 24, 28, 24, 28)
    )

    // Number of Reed-Solomon blocks [eccOrdinal][version]
    private val NUM_ERROR_CORRECTION_BLOCKS: Array<IntArray> = arrayOf(
        // L: V1..V12
        intArrayOf(0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4),
        // M: V1..V12
        intArrayOf(0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8),
        // Q: V1..V12
        intArrayOf(0, 1, 1, 2, 2, 4, 4, 6, 6, 8, 8, 8, 10),
        // H: V1..V12
        intArrayOf(0, 1, 1, 2, 4, 4, 4, 5, 6, 8, 8, 11, 11)
    )

    fun maxByteCapacity(version: Int, eccLevel: QrEccLevel): Int {
        require(version in MIN_VERSION..MAX_VERSION) { "Unsupported QR version: $version" }
        val dataCodewords = dataCodewordCount(version, eccLevel)
        val countBits = if (version <= 9) 8 else 16
        val overheadBits = 4 + countBits // 4-bit Byte mode indicator + char count bits
        return (dataCodewords * 8 - overheadBits) / 8
    }

    fun dataCodewordCount(version: Int, eccLevel: QrEccLevel): Int {
        val total = TOTAL_CODEWORDS[version]
        val ecPerBlock = EC_CODEWORDS_PER_BLOCK[eccLevel.ordinal][version]
        val numBlocks = NUM_ERROR_CORRECTION_BLOCKS[eccLevel.ordinal][version]
        return total - ecPerBlock * numBlocks
    }

    fun computeFormatInfoBits(eccLevel: QrEccLevel, maskPattern: Int): Int {
        val data = (eccLevel.formatBits shl 3) or (maskPattern and 0x7)
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        return ((data shl 10) or rem) xor 0x5412
    }

    fun computeVersionInfoBits(version: Int): Int {
        require(version in 7..MAX_VERSION) { "Version info applies only to V7..V12" }
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        return (version shl 12) or rem
    }

    fun alignmentCoordinates(version: Int): IntArray {
        require(version in MIN_VERSION..MAX_VERSION) { "Unsupported QR version: $version" }
        return ALIGNMENT_COORDS[version].copyOf()
    }

    /**
     * Safely truncates [text] on Unicode code-point boundaries so its UTF-8 encoding
     * never exceeds [maxBytes] and never produces broken UTF-8 or orphan surrogates.
     */
    fun truncateUtf8Safely(text: String, maxBytes: Int): ByteArray {
        if (maxBytes <= 0 || text.isEmpty()) return ByteArray(0)
        val full = text.toByteArray(StandardCharsets.UTF_8)
        if (full.size <= maxBytes) return full

        val sb = StringBuilder()
        var usedBytes = 0
        var idx = 0
        while (idx < text.length) {
            val cp = text.codePointAt(idx)
            val charCount = Character.charCount(cp)
            val cpBytes = when {
                cp <= 0x7F -> 1
                cp <= 0x7FF -> 2
                cp <= 0xFFFF -> 3
                else -> 4
            }
            if (usedBytes + cpBytes > maxBytes) break
            sb.appendCodePoint(cp)
            usedBytes += cpBytes
            idx += charCount
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    fun encode(text: String, eccLevel: QrEccLevel = QrEccLevel.M): QrMatrix {
        val originalBytes = text.toByteArray(StandardCharsets.UTF_8)
        val maxV12Bytes = maxByteCapacity(MAX_VERSION, eccLevel)
        val wasTruncated = originalBytes.size > maxV12Bytes
        val payloadBytes = if (wasTruncated) {
            truncateUtf8Safely(text, maxV12Bytes)
        } else {
            originalBytes
        }

        val version = selectMinVersion(payloadBytes.size, eccLevel)
        val size = 17 + 4 * version

        val dataCodewords = encodeByteModeDataCodewords(payloadBytes, version, eccLevel)
        val allCodewords = addEccAndInterleave(dataCodewords, version, eccLevel)

        val baseModules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        drawFunctionPatterns(baseModules, isFunction, version, eccLevel)
        drawCodewords(baseModules, isFunction, allCodewords)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules: Array<BooleanArray>? = null

        for (mask in 0..7) {
            val candidate = Array(size) { r -> baseModules[r].copyOf() }
            applyMask(candidate, isFunction, mask)
            drawFormatBits(candidate, isFunction, eccLevel, mask)
            val penalty = computePenaltyScore(candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }

        return QrMatrix(
            version = version,
            size = size,
            eccLevel = eccLevel,
            maskPattern = bestMask,
            modules = bestModules ?: baseModules,
            originalByteCount = originalBytes.size,
            encodedByteCount = payloadBytes.size,
            wasTruncated = wasTruncated
        )
    }

    private fun selectMinVersion(byteLength: Int, eccLevel: QrEccLevel): Int {
        for (v in MIN_VERSION..MAX_VERSION) {
            if (byteLength <= maxByteCapacity(v, eccLevel)) {
                return v
            }
        }
        return MAX_VERSION
    }

    private fun encodeByteModeDataCodewords(
        payload: ByteArray,
        version: Int,
        eccLevel: QrEccLevel
    ): ByteArray {
        val dataCapBytes = dataCodewordCount(version, eccLevel)
        val dataCapBits = dataCapBytes * 8
        val bits = BitBuffer(dataCapBits)

        // Mode indicator: Byte mode (0100)
        bits.appendBits(0b0100, 4)
        // Character count indicator: 8 bits for V1..V9, 16 bits for V10..V12
        val countBitLen = if (version <= 9) 8 else 16
        bits.appendBits(payload.size, countBitLen)
        // Payload bytes
        for (b in payload) {
            bits.appendBits(b.toInt() and 0xFF, 8)
        }
        // Terminator (up to 4 zero bits)
        val terminatorBits = minOf(4, dataCapBits - bits.length)
        bits.appendBits(0, terminatorBits)
        // Align to next byte boundary
        val padToByte = (8 - (bits.length % 8)) % 8
        bits.appendBits(0, padToByte)

        // Pad remaining codewords with 0xEC and 0x11 alternating
        val out = ByteArray(dataCapBytes)
        bits.copyBytesTo(out)
        var byteIdx = bits.length / 8
        var padByte = 0xEC
        while (byteIdx < dataCapBytes) {
            out[byteIdx++] = padByte.toByte()
            padByte = if (padByte == 0xEC) 0x11 else 0xEC
        }
        return out
    }

    private fun addEccAndInterleave(
        data: ByteArray,
        version: Int,
        eccLevel: QrEccLevel
    ): ByteArray {
        val totalCodewords = TOTAL_CODEWORDS[version]
        val numBlocks = NUM_ERROR_CORRECTION_BLOCKS[eccLevel.ordinal][version]
        val ecPerBlock = EC_CODEWORDS_PER_BLOCK[eccLevel.ordinal][version]
        val numShortBlocks = numBlocks - (totalCodewords % numBlocks)
        val shortBlockLen = totalCodewords / numBlocks
        val shortDataLen = shortBlockLen - ecPerBlock

        val divisor = rsComputeDivisor(ecPerBlock)
        val dataBlocks = ArrayList<ByteArray>(numBlocks)
        val ecBlocks = ArrayList<ByteArray>(numBlocks)

        var offset = 0
        for (i in 0 until numBlocks) {
            val blockDataLen = shortDataLen + if (i < numShortBlocks) 0 else 1
            val blockData = data.copyOfRange(offset, offset + blockDataLen)
            offset += blockDataLen
            dataBlocks.add(blockData)
            ecBlocks.add(rsComputeRemainder(blockData, divisor))
        }

        val result = ByteArray(totalCodewords)
        var outIdx = 0
        val maxDataLen = shortDataLen + if (numShortBlocks < numBlocks) 1 else 0

        // Interleave data codewords
        for (col in 0 until maxDataLen) {
            for (b in 0 until numBlocks) {
                val block = dataBlocks[b]
                if (col < block.size) {
                    result[outIdx++] = block[col]
                }
            }
        }
        // Interleave EC codewords
        for (col in 0 until ecPerBlock) {
            for (b in 0 until numBlocks) {
                result[outIdx++] = ecBlocks[b][col]
            }
        }
        return result
    }

    private fun drawFunctionPatterns(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        version: Int,
        eccLevel: QrEccLevel
    ) {
        val size = modules.size

        // Timing patterns (row 6 and column 6)
        for (i in 0 until size) {
            setFunctionModule(modules, isFunction, 6, i, i % 2 == 0)
            setFunctionModule(modules, isFunction, i, 6, i % 2 == 0)
        }

        // Three 7x7 finder patterns + 1-module white separators
        drawFinderPattern(modules, isFunction, 3, 3)
        drawFinderPattern(modules, isFunction, 3, size - 4)
        drawFinderPattern(modules, isFunction, size - 4, 3)

        // Alignment patterns (V2..V12)
        val coords = ALIGNMENT_COORDS[version]
        if (coords.isNotEmpty()) {
            val lastIdx = coords.lastIndex
            for (i in coords.indices) {
                for (j in coords.indices) {
                    val overlapsFinder =
                        (i == 0 && j == 0) ||
                            (i == 0 && j == lastIdx) ||
                            (i == lastIdx && j == 0)
                    if (!overlapsFinder) {
                        drawAlignmentPattern(modules, isFunction, coords[i], coords[j])
                    }
                }
            }
        }

        // Reserve format info modules + always-dark module
        drawFormatBits(modules, isFunction, eccLevel, maskPattern = 0)

        // Version information (V7..V12)
        if (version >= 7) {
            drawVersionBits(modules, isFunction, version)
        }
    }

    private fun drawFinderPattern(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        centerRow: Int,
        centerCol: Int
    ) {
        val size = modules.size
        for (dr in -4..4) {
            for (dc in -4..4) {
                val r = centerRow + dr
                val c = centerCol + dc
                if (r in 0 until size && c in 0 until size) {
                    val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                    val dark = dist != 2 && dist != 4
                    setFunctionModule(modules, isFunction, r, c, dark)
                }
            }
        }
    }

    private fun drawAlignmentPattern(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        centerRow: Int,
        centerCol: Int
    ) {
        for (dr in -2..2) {
            for (dc in -2..2) {
                val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                setFunctionModule(modules, isFunction, centerRow + dr, centerCol + dc, dist != 1)
            }
        }
    }

    private fun drawFormatBits(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        eccLevel: QrEccLevel,
        maskPattern: Int
    ) {
        val size = modules.size
        val bits = computeFormatInfoBits(eccLevel, maskPattern)

        // Copy 1: around top-left finder
        // Bits 14..9 -> (8, 0..5); bit 8 -> (8, 7); bit 7 -> (8, 8); bit 6 -> (7, 8); bits 5..0 -> (5..0, 8)
        for (i in 0..5) {
            setFunctionModule(modules, isFunction, 8, i, ((bits ushr (14 - i)) and 1) != 0)
        }
        setFunctionModule(modules, isFunction, 8, 7, ((bits ushr 8) and 1) != 0)
        setFunctionModule(modules, isFunction, 8, 8, ((bits ushr 7) and 1) != 0)
        setFunctionModule(modules, isFunction, 7, 8, ((bits ushr 6) and 1) != 0)
        for (i in 0..5) {
            setFunctionModule(modules, isFunction, 5 - i, 8, ((bits ushr (5 - i)) and 1) != 0)
        }

        // Copy 2: bottom-left (bits 14..8) + dark module + top-right (bits 7..0)
        for (i in 0..6) {
            setFunctionModule(modules, isFunction, size - 1 - i, 8, ((bits ushr (14 - i)) and 1) != 0)
        }
        // Always-dark module at (size - 8, 8)
        setFunctionModule(modules, isFunction, size - 8, 8, true)
        for (i in 0..7) {
            setFunctionModule(modules, isFunction, 8, size - 8 + i, ((bits ushr (7 - i)) and 1) != 0)
        }
    }

    private fun drawVersionBits(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        version: Int
    ) {
        val size = modules.size
        val bits = computeVersionInfoBits(version)
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            // Top-right 6x3 block and bottom-left 3x6 block
            setFunctionModule(modules, isFunction, b, a, dark)
            setFunctionModule(modules, isFunction, a, b, dark)
        }
    }

    private fun setFunctionModule(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        row: Int,
        col: Int,
        dark: Boolean
    ) {
        modules[row][col] = dark
        isFunction[row][col] = true
    }

    private fun drawCodewords(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        codewords: ByteArray
    ) {
        val size = modules.size
        val totalBits = codewords.size * 8
        var bitIndex = 0
        var upward = true
        var rightCol = size - 1

        while (rightCol >= 1) {
            if (rightCol == 6) {
                rightCol = 5
            }
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val col = rightCol - dx
                    if (!isFunction[row][col]) {
                        val dark = if (bitIndex < totalBits) {
                            val byteVal = codewords[bitIndex ushr 3].toInt() and 0xFF
                            ((byteVal ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[row][col] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            rightCol -= 2
        }
    }

    private fun applyMask(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        mask: Int
    ) {
        val size = modules.size
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (isFunction[r][c]) continue
                val invert = when (mask) {
                    0 -> (r + c) % 2 == 0
                    1 -> r % 2 == 0
                    2 -> c % 3 == 0
                    3 -> (r + c) % 3 == 0
                    4 -> ((r / 2) + (c / 3)) % 2 == 0
                    5 -> ((r * c) % 2) + ((r * c) % 3) == 0
                    6 -> (((r * c) % 2) + ((r * c) % 3)) % 2 == 0
                    7 -> (((r + c) % 2) + ((r * c) % 3)) % 2 == 0
                    else -> false
                }
                if (invert) {
                    modules[r][c] = !modules[r][c]
                }
            }
        }
    }

    private fun computePenaltyScore(modules: Array<BooleanArray>): Int {
        val size = modules.size
        var penalty = 0

        // Rule 1: Adjacent modules in row/column with same color (runs >= 5)
        for (r in 0 until size) {
            var runColor = modules[r][0]
            var runLen = 1
            for (c in 1 until size) {
                if (modules[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = modules[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (c in 0 until size) {
            var runColor = modules[0][c]
            var runLen = 1
            for (r in 1 until size) {
                if (modules[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = modules[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }

        // Rule 2: 2x2 blocks of same color (+3 each)
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val color = modules[r][c]
                if (modules[r][c + 1] == color &&
                    modules[r + 1][c] == color &&
                    modules[r + 1][c + 1] == color
                ) {
                    penalty += 3
                }
            }
        }

        // Rule 3: Finder-like 1:1:3:1:1 patterns with 4-white margin (+40 each)
        for (r in 0 until size) {
            for (c in 0..size - 11) {
                if (matchesFinderLikeHorizontal(modules, r, c)) {
                    penalty += 40
                }
            }
        }
        for (c in 0 until size) {
            for (r in 0..size - 11) {
                if (matchesFinderLikeVertical(modules, r, c)) {
                    penalty += 40
                }
            }
        }

        // Rule 4: Balance of dark/light modules
        var darkCount = 0
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (modules[r][c]) darkCount++
            }
        }
        val total = size * size
        val k = kotlin.math.abs(darkCount * 20 - total * 10) / total
        penalty += k * 10

        return penalty
    }

    private fun matchesFinderLikeHorizontal(m: Array<BooleanArray>, r: Int, c: Int): Boolean {
        val patternA = m[r][c] && !m[r][c + 1] && m[r][c + 2] && m[r][c + 3] &&
            m[r][c + 4] && !m[r][c + 5] && m[r][c + 6] &&
            !m[r][c + 7] && !m[r][c + 8] && !m[r][c + 9] && !m[r][c + 10]
        if (patternA) return true
        return !m[r][c] && !m[r][c + 1] && !m[r][c + 2] && !m[r][c + 3] &&
            m[r][c + 4] && !m[r][c + 5] && m[r][c + 6] &&
            m[r][c + 7] && m[r][c + 8] && !m[r][c + 9] && m[r][c + 10]
    }

    private fun matchesFinderLikeVertical(m: Array<BooleanArray>, r: Int, c: Int): Boolean {
        val patternA = m[r][c] && !m[r + 1][c] && m[r + 2][c] && m[r + 3][c] &&
            m[r + 4][c] && !m[r + 5][c] && m[r + 6][c] &&
            !m[r + 7][c] && !m[r + 8][c] && !m[r + 9][c] && !m[r + 10][c]
        if (patternA) return true
        return !m[r][c] && !m[r + 1][c] && !m[r + 2][c] && !m[r + 3][c] &&
            m[r + 4][c] && !m[r + 5][c] && m[r + 6][c] &&
            m[r + 7][c] && m[r + 8][c] && !m[r + 9][c] && m[r + 10][c]
    }

    private fun rsComputeDivisor(degree: Int): IntArray {
        val result = IntArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = gfMultiply(result[j], root)
                if (j + 1 < degree) {
                    result[j] = result[j] xor result[j + 1]
                }
            }
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun rsComputeRemainder(data: ByteArray, divisor: IntArray): ByteArray {
        val result = IntArray(divisor.size)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor result[0]
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.size - 1] = 0
            for (i in divisor.indices) {
                result[i] = result[i] xor gfMultiply(divisor[i], factor)
            }
        }
        return ByteArray(result.size) { result[it].toByte() }
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private class BitBuffer(capacityBits: Int) {
        private val bytes = ByteArray((capacityBits + 7) / 8)
        var length: Int = 0
            private set

        fun appendBits(value: Int, bitCount: Int) {
            for (i in bitCount - 1 downTo 0) {
                val bit = (value ushr i) and 1
                if (bit == 1) {
                    val byteIdx = length ushr 3
                    val bitOffset = 7 - (length and 7)
                    bytes[byteIdx] = (bytes[byteIdx].toInt() or (1 shl bitOffset)).toByte()
                }
                length++
            }
        }

        fun copyBytesTo(dest: ByteArray) {
            val count = minOf((length + 7) / 8, dest.size)
            System.arraycopy(bytes, 0, dest, 0, count)
        }
    }
}
