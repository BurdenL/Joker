package com.jerryteam.displayj.label

import kotlin.math.abs

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level M, Versions 1..10).
 * Keeps the module zero-dependency and completely offline.
 */
object QrCodeGenerator {

    const val MAX_QR_PAYLOAD_BYTES = 213

    data class QrMatrix(
        val size: Int,
        val modules: BooleanArray
    ) {
        fun get(x: Int, y: Int): Boolean = modules[y * size + x]

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is QrMatrix) return false
            return size == other.size && modules.contentEquals(other.modules)
        }

        override fun hashCode(): Int = 31 * size + modules.contentHashCode()
    }

    private data class VersionSpec(
        val version: Int,
        val totalDataBytes: Int,
        val ecPerBlock: Int,
        val group1Blocks: Int,
        val group1DataBytes: Int,
        val group2Blocks: Int = 0,
        val group2DataBytes: Int = 0,
        val alignmentCoords: IntArray = intArrayOf(),
        val versionInfoBits: Int = 0
    ) {
        val size: Int get() = 17 + 4 * version
        val charCountBits: Int get() = if (version <= 9) 8 else 16
        val maxPayloadBytes: Int get() = (totalDataBytes * 8 - 4 - charCountBits) / 8
    }

    // ISO/IEC 18004 Table 9 (Error Correction Level M) + Annex E + Annex D
    private val SPECS = listOf(
        VersionSpec(1, 16, 10, 1, 16, alignmentCoords = intArrayOf()),
        VersionSpec(2, 28, 16, 1, 28, alignmentCoords = intArrayOf(6, 18)),
        VersionSpec(3, 44, 26, 1, 44, alignmentCoords = intArrayOf(6, 22)),
        VersionSpec(4, 64, 18, 2, 32, alignmentCoords = intArrayOf(6, 26)),
        VersionSpec(5, 86, 24, 2, 43, alignmentCoords = intArrayOf(6, 30)),
        VersionSpec(6, 108, 16, 4, 27, alignmentCoords = intArrayOf(6, 34)),
        VersionSpec(7, 124, 18, 4, 31, alignmentCoords = intArrayOf(6, 22, 38), versionInfoBits = 0x07C94),
        VersionSpec(8, 154, 22, 2, 38, 2, 39, alignmentCoords = intArrayOf(6, 24, 42), versionInfoBits = 0x085BC),
        VersionSpec(9, 182, 22, 3, 36, 2, 37, alignmentCoords = intArrayOf(6, 26, 46), versionInfoBits = 0x09A99),
        VersionSpec(10, 216, 26, 4, 43, 1, 44, alignmentCoords = intArrayOf(6, 28, 50), versionInfoBits = 0x0A4D3)
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    fun encode(text: String): QrMatrix? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val maxCap = SPECS.last().maxPayloadBytes
        val payload = truncateUtf8(trimmed, maxCap)
        val spec = SPECS.first { it.maxPayloadBytes >= payload.size }

        val dataCodewords = buildDataCodewords(payload, spec)
        val allCodewords = interleaveWithEcc(dataCodewords, spec)

        val size = spec.size
        val baseModules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        drawFunctionPatterns(spec, baseModules, isFunction)
        placeCodewords(size, allCodewords, baseModules, isFunction)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestMatrix: BooleanArray? = null

        for (mask in 0 until 8) {
            val candidate = baseModules.copyOf()
            applyMask(size, candidate, isFunction, mask)
            drawFormatBits(size, candidate, mask)
            val penalty = computePenalty(size, candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestMatrix = candidate
            }
        }
        // Keep bestMask referenced for clarity
        check(bestMask in 0..7)
        return QrMatrix(size = size, modules = bestMatrix!!)
    }

    private fun truncateUtf8(text: String, maxBytes: Int): ByteArray {
        val raw = text.toByteArray(Charsets.UTF_8)
        if (raw.size <= maxBytes) return raw
        var len = maxBytes
        while (len > 0 && (raw[len].toInt() and 0xC0) == 0x80) {
            len--
        }
        return raw.copyOf(len)
    }

    private fun buildDataCodewords(payload: ByteArray, spec: VersionSpec): ByteArray {
        val bits = BitBuffer()
        // Mode indicator: Byte mode = 0100
        bits.append(0b0100, 4)
        bits.append(payload.size, spec.charCountBits)
        for (b in payload) {
            bits.append(b.toInt() and 0xFF, 8)
        }

        val totalBits = spec.totalDataBytes * 8
        val terminator = minOf(4, totalBits - bits.length)
        if (terminator > 0) bits.append(0, terminator)

        val padToByte = (8 - (bits.length % 8)) % 8
        if (padToByte > 0) bits.append(0, padToByte)

        var padToggle = true
        while (bits.length < totalBits) {
            bits.append(if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }
        return bits.toByteArray()
    }

    private fun interleaveWithEcc(data: ByteArray, spec: VersionSpec): ByteArray {
        val dataBlocks = ArrayList<ByteArray>(spec.group1Blocks + spec.group2Blocks)
        val ecBlocks = ArrayList<ByteArray>(spec.group1Blocks + spec.group2Blocks)
        val genPoly = rsGeneratorPoly(spec.ecPerBlock)

        var offset = 0
        repeat(spec.group1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group1DataBytes)
            offset += spec.group1DataBytes
            dataBlocks += block
            ecBlocks += rsComputeRemainder(block, genPoly)
        }
        repeat(spec.group2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group2DataBytes)
            offset += spec.group2DataBytes
            dataBlocks += block
            ecBlocks += rsComputeRemainder(block, genPoly)
        }

        val totalOut = spec.totalDataBytes + (spec.group1Blocks + spec.group2Blocks) * spec.ecPerBlock
        val result = ByteArray(totalOut)
        var outIdx = 0

        val maxDataLen = maxOf(spec.group1DataBytes, spec.group2DataBytes)
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) {
                    result[outIdx++] = block[i]
                }
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ec in ecBlocks) {
                result[outIdx++] = ec[i]
            }
        }
        return result
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeRemainder(data: ByteArray, genPoly: IntArray): ByteArray {
        val ecLen = genPoly.size - 1
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            if (factor != 0) {
                for (j in 0 until ecLen) {
                    rem[j] = rem[j] xor gfMul(genPoly[j + 1], factor)
                }
            }
        }
        return ByteArray(ecLen) { rem[it].toByte() }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun drawFunctionPatterns(spec: VersionSpec, modules: BooleanArray, isFunc: BooleanArray) {
        val size = spec.size
        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                modules[y * size + x] = dark
                isFunc[y * size + x] = true
            }
        }

        // Finder patterns + separators
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(abs(dx), abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFunc(cx + dx, cy + dy, dark)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2) == 0
            setFunc(i, 6, dark)
            setFunc(6, i, dark)
        }

        // Alignment patterns
        val coords = spec.alignmentCoords
        for (cy in coords) {
            for (cx in coords) {
                val overlapsFinder =
                    (cx == 6 && cy == 6) ||
                        (cx == 6 && cy == coords.last()) ||
                        (cx == coords.last() && cy == 6)
                if (overlapsFinder) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(abs(dx), abs(dy))
                        setFunc(cx + dx, cy + dy, dist != 1)
                    }
                }
            }
        }

        // Reserve format info areas + dark module
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0 until 8) {
            setFunc(size - 1 - i, 8, false)
            setFunc(8, size - 1 - i, false)
        }
        setFunc(8, size - 8, true)

        // Version information (V7..V10)
        if (spec.version >= 7) {
            val bits = spec.versionInfoBits
            for (i in 0 until 18) {
                val dark = ((bits ushr i) and 1) != 0
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunc(a, b, dark)
                setFunc(b, a, dark)
            }
        }
    }

    private fun placeCodewords(
        size: Int,
        codewords: ByteArray,
        modules: BooleanArray,
        isFunc: BooleanArray
    ) {
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var upward = true
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right--
            for (vert in 0 until size) {
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    val idx = y * size + x
                    if (!isFunc[idx]) {
                        val dark = if (bitIndex < totalBits) {
                            val b = codewords[bitIndex ushr 3].toInt() and 0xFF
                            ((b ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[idx] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            right -= 2
        }
    }

    private fun applyMask(size: Int, modules: BooleanArray, isFunc: BooleanArray, mask: Int) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (isFunc[idx]) continue
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> ((y / 2) + (x / 3)) % 2 == 0
                    5 -> ((x * y) % 2) + ((x * y) % 3) == 0
                    6 -> (((x * y) % 2) + ((x * y) % 3)) % 2 == 0
                    7 -> (((x + y) % 2) + ((x * y) % 3)) % 2 == 0
                    else -> false
                }
                if (invert) {
                    modules[idx] = !modules[idx]
                }
            }
        }
    }

    internal fun computeFormatBitsLevelM(mask: Int): Int {
        // Error correction level M = 00 (2 bits), followed by 3-bit mask
        val data = mask and 0x07
        var rem = data shl 10
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (0x537 shl (i - 10))
            }
        }
        return ((data shl 10) or rem) xor 0x5412
    }

    private fun drawFormatBits(size: Int, modules: BooleanArray, mask: Int) {
        val bits = computeFormatBitsLevelM(mask)
        fun set(x: Int, y: Int, bitIndex: Int) {
            modules[y * size + x] = ((bits ushr bitIndex) and 1) != 0
        }

        // First copy around top-left finder
        for (i in 0..5) set(8, i, i)
        set(8, 7, 6)
        set(8, 8, 7)
        set(7, 8, 8)
        for (i in 9 until 15) set(14 - i, 8, i)

        // Second copy along top-right and bottom-left finders
        for (i in 0 until 8) set(size - 1 - i, 8, i)
        for (i in 8 until 15) set(8, size - 15 + i, i)
        modules[(size - 8) * size + 8] = true
    }

    private fun computePenalty(size: Int, modules: BooleanArray): Int {
        var penalty = 0
        // Rule 1: adjacent runs in rows & columns
        for (y in 0 until size) {
            var runColor = modules[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (x in 0 until size) {
            var runColor = modules[x]
            var runLen = 1
            for (y in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        // Rule 2: 2x2 blocks
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = modules[y * size + x]
                if (c == modules[y * size + x + 1] &&
                    c == modules[(y + 1) * size + x] &&
                    c == modules[(y + 1) * size + x + 1]
                ) {
                    penalty += 3
                }
            }
        }
        // Rule 4: dark/light balance
        var darkCount = 0
        for (m in modules) if (m) darkCount++
        val total = size * size
        val k = (abs(darkCount * 20 - total * 10) + total - 1) / total - 1
        if (k > 0) penalty += k * 10
        return penalty
    }

    private class BitBuffer {
        private var bytes = ByteArray(32)
        var length: Int = 0
            private set

        fun append(value: Int, bitCount: Int) {
            for (i in bitCount - 1 downTo 0) {
                val byteIdx = length ushr 3
                if (byteIdx >= bytes.size) {
                    bytes = bytes.copyOf(bytes.size * 2)
                }
                if (((value ushr i) and 1) != 0) {
                    bytes[byteIdx] = (bytes[byteIdx].toInt() or (1 shl (7 - (length and 7)))).toByte()
                }
                length++
            }
        }

        fun toByteArray(): ByteArray = bytes.copyOf((length + 7) ushr 3)
    }
}
