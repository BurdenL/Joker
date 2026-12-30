package com.jerryteam.medialab.engine

import java.util.Locale

enum class CodecFilter {
    ALL,
    HARDWARE,
    SOFTWARE,
    VIDEO,
    AUDIO,
    ENCODER,
    DECODER
}

data class CodecCapabilityInfo(
    val name: String,
    val isEncoder: Boolean,
    val isHardwareAccelerated: Boolean,
    val isSoftwareOnly: Boolean,
    val isVendor: Boolean? = null,
    val mimeTypes: List<String>,
    val maxVideoWidth: Int? = null,
    val maxVideoHeight: Int? = null,
    val maxVideoFrameRate: Int? = null
) {
    val isVideo: Boolean
        get() = mimeTypes.any { it.startsWith("video/", ignoreCase = true) }

    val isAudio: Boolean
        get() = mimeTypes.any { it.startsWith("audio/", ignoreCase = true) }
}

data class WidevineDrmInfo(
    val supported: Boolean,
    val errorMessage: String? = null,
    val securityLevel: String? = null,
    val vendor: String? = null,
    val version: String? = null,
    val algorithms: String? = null,
    val maxHdcpLevel: String? = null,
    val connectedHdcpLevel: String? = null,
    val systemId: String? = null
)

enum class HdrType {
    DOLBY_VISION,
    HDR10,
    HLG,
    HDR10_PLUS,
    UNKNOWN
}

data class DisplayHdrInfo(
    val supportedTypes: List<HdrType>,
    val maxLuminanceNits: Float? = null,
    val maxAverageLuminanceNits: Float? = null,
    val minLuminanceNits: Float? = null
)

enum class CameraLensFacing {
    FRONT,
    BACK,
    EXTERNAL,
    UNKNOWN
}

enum class CameraHardwareLevel {
    LEGACY,
    LIMITED,
    FULL,
    LEVEL_3,
    EXTERNAL,
    UNKNOWN
}

data class CameraCapabilityInfo(
    val cameraId: String,
    val lensFacing: CameraLensFacing,
    val hardwareLevel: CameraHardwareLevel,
    val sensorWidthMm: Float? = null,
    val sensorHeightMm: Float? = null,
    val pixelArrayWidth: Int? = null,
    val pixelArrayHeight: Int? = null,
    val maxJpegWidth: Int? = null,
    val maxJpegHeight: Int? = null,
    val focalLengthsMm: List<Float> = emptyList(),
    val apertures: List<Float> = emptyList(),
    val flashAvailable: Boolean = false,
    val oisSupported: Boolean = false
)

data class MediaLabSnapshot(
    val codecs: List<CodecCapabilityInfo>,
    val widevine: WidevineDrmInfo,
    val hdr: DisplayHdrInfo,
    val cameras: List<CameraCapabilityInfo>
)

object MediaLabEngine {

    private val SOFTWARE_PREFIXES = listOf(
        "omx.google.",
        "c2.android.",
        "omx.ffmpeg.",
        "omx.sec.avc.sw",
        "omx.sec.hevc.sw",
        "omx.sec.mpeg4.sw",
        "omx.sec.vp8.sw",
        "omx.sec.vp9.sw",
        "omx.marvell.video.h264decoder.sw"
    )

    private val HARDWARE_PREFIXES = listOf(
        "omx.qcom.",
        "c2.qti.",
        "omx.mtk.",
        "c2.mtk.",
        "omx.exynos.",
        "c2.exynos.",
        "omx.hisi.",
        "c2.hisi.",
        "omx.kirin.",
        "omx.nvidia.",
        "omx.intel.",
        "omx.rk.",
        "c2.rk.",
        "omx.amlogic.",
        "c2.amlogic.",
        "omx.sprd.",
        "c2.unisoc.",
        "omx.brcm.",
        "omx.img.",
        "omx.ti.",
        "omx.allwinner.",
        "c2.sec.",
        "omx.sec.",
        "c2.vendor.",
        "omx.vendor."
    )

    /**
     * Heuristic used on API 24-28 (prior to MediaCodecInfo.isHardwareAccelerated on API 29+).
     */
    fun inferHardwareAccelerated(codecName: String): Boolean {
        val lower = codecName.trim().lowercase(Locale.US)
        if (lower.isEmpty()) return false
        if (SOFTWARE_PREFIXES.any { lower.startsWith(it) }) return false
        if (lower.contains(".sw.") || lower.endsWith(".sw") || lower.contains("swcodec")) return false
        if (lower.contains("google") || lower.contains("ffmpeg")) return false
        if (HARDWARE_PREFIXES.any { lower.startsWith(it) }) return true
        return (lower.startsWith("omx.") || lower.startsWith("c2.")) && !lower.startsWith("c2.android.")
    }

    fun filterCodecs(
        codecs: List<CodecCapabilityInfo>,
        filter: CodecFilter,
        query: String
    ): List<CodecCapabilityInfo> {
        val trimmedQuery = query.trim()
        return codecs.filter { codec ->
            val matchesFilter = when (filter) {
                CodecFilter.ALL -> true
                CodecFilter.HARDWARE -> codec.isHardwareAccelerated
                CodecFilter.SOFTWARE -> !codec.isHardwareAccelerated
                CodecFilter.VIDEO -> codec.isVideo
                CodecFilter.AUDIO -> codec.isAudio
                CodecFilter.ENCODER -> codec.isEncoder
                CodecFilter.DECODER -> !codec.isEncoder
            }
            if (!matchesFilter) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true
            codec.name.contains(trimmedQuery, ignoreCase = true) ||
                codec.mimeTypes.any { it.contains(trimmedQuery, ignoreCase = true) }
        }
    }

    fun mapHdrType(androidHdrConstant: Int): HdrType = when (androidHdrConstant) {
        1 -> HdrType.DOLBY_VISION
        2 -> HdrType.HDR10
        3 -> HdrType.HLG
        4 -> HdrType.HDR10_PLUS
        else -> HdrType.UNKNOWN
    }

    fun formatHdrTypeLabel(type: HdrType): String = when (type) {
        HdrType.DOLBY_VISION -> "Dolby Vision"
        HdrType.HDR10 -> "HDR10"
        HdrType.HLG -> "HLG"
        HdrType.HDR10_PLUS -> "HDR10+"
        HdrType.UNKNOWN -> "Unknown"
    }

    fun mapCameraLensFacing(lensFacingConstant: Int?): CameraLensFacing = when (lensFacingConstant) {
        0 -> CameraLensFacing.FRONT
        1 -> CameraLensFacing.BACK
        2 -> CameraLensFacing.EXTERNAL
        else -> CameraLensFacing.UNKNOWN
    }

    fun mapCameraHardwareLevel(levelConstant: Int?): CameraHardwareLevel = when (levelConstant) {
        2 -> CameraHardwareLevel.LEGACY
        0 -> CameraHardwareLevel.LIMITED
        1 -> CameraHardwareLevel.FULL
        3 -> CameraHardwareLevel.LEVEL_3
        4 -> CameraHardwareLevel.EXTERNAL
        else -> CameraHardwareLevel.UNKNOWN
    }

    fun formatHardwareLevelLabel(level: CameraHardwareLevel): String = when (level) {
        CameraHardwareLevel.LEGACY -> "LEGACY"
        CameraHardwareLevel.LIMITED -> "LIMITED"
        CameraHardwareLevel.FULL -> "FULL"
        CameraHardwareLevel.LEVEL_3 -> "LEVEL_3"
        CameraHardwareLevel.EXTERNAL -> "EXTERNAL"
        CameraHardwareLevel.UNKNOWN -> "UNKNOWN"
    }

    fun formatLensFacingLabel(facing: CameraLensFacing): String = when (facing) {
        CameraLensFacing.FRONT -> "Front"
        CameraLensFacing.BACK -> "Back"
        CameraLensFacing.EXTERNAL -> "External"
        CameraLensFacing.UNKNOWN -> "Unknown"
    }

    fun formatResolution(width: Int?, height: Int?): String? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        return "$width × $height"
    }

    fun formatMegapixels(width: Int?, height: Int?): String? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        val mp = (width.toLong() * height.toLong()) / 1_000_000.0
        return String.format(Locale.US, "%.1f MP", mp)
    }

    fun formatSensorSize(widthMm: Float?, heightMm: Float?): String? {
        if (widthMm == null || heightMm == null || widthMm <= 0f || heightMm <= 0f) return null
        return String.format(Locale.US, "%.2f × %.2f mm", widthMm, heightMm)
    }

    fun formatFocalLengths(focalLengthsMm: List<Float>): String? {
        if (focalLengthsMm.isEmpty()) return null
        return focalLengthsMm.joinToString(", ") { String.format(Locale.US, "%.2f mm", it) }
    }

    fun formatApertures(apertures: List<Float>): String? {
        if (apertures.isEmpty()) return null
        return apertures.joinToString(", ") { String.format(Locale.US, "f/%.2f", it) }
    }

    fun formatHdcpLevelCode(code: Int): String = when (code) {
        0 -> "Unknown"
        1 -> "None"
        2 -> "HDCP v1"
        3 -> "HDCP v2"
        4 -> "HDCP v2.1"
        5 -> "HDCP v2.2"
        6 -> "HDCP v2.3"
        Int.MAX_VALUE -> "No Digital Output"
        else -> "Level($code)"
    }

    fun buildTextReport(snapshot: MediaLabSnapshot): String = buildString {
        appendLine("=== JokerBox Media Lab Report ===")
        appendLine()

        appendLine("[Widevine DRM]")
        if (snapshot.widevine.supported) {
            appendLine("Supported: Yes")
            appendLine("Security Level: ${snapshot.widevine.securityLevel ?: "N/A"}")
            appendLine("Vendor: ${snapshot.widevine.vendor ?: "N/A"}")
            appendLine("Version: ${snapshot.widevine.version ?: "N/A"}")
            appendLine("System ID: ${snapshot.widevine.systemId ?: "N/A"}")
            appendLine("Max HDCP Level: ${snapshot.widevine.maxHdcpLevel ?: "N/A"}")
            appendLine("Connected HDCP Level: ${snapshot.widevine.connectedHdcpLevel ?: "N/A"}")
            appendLine("Algorithms: ${snapshot.widevine.algorithms ?: "N/A"}")
        } else {
            appendLine("Supported: No")
            if (!snapshot.widevine.errorMessage.isNullOrBlank()) {
                appendLine("Detail: ${snapshot.widevine.errorMessage}")
            }
        }
        appendLine()

        appendLine("[Display HDR]")
        val hdrFormats = if (snapshot.hdr.supportedTypes.isEmpty()) {
            "None (SDR only)"
        } else {
            snapshot.hdr.supportedTypes.joinToString(", ") { formatHdrTypeLabel(it) }
        }
        appendLine("Supported Formats: $hdrFormats")
        appendLine(
            "Max Luminance: ${
                snapshot.hdr.maxLuminanceNits?.let { String.format(Locale.US, "%.1f nits", it) } ?: "N/A"
            }"
        )
        appendLine(
            "Max Average Luminance: ${
                snapshot.hdr.maxAverageLuminanceNits?.let { String.format(Locale.US, "%.1f nits", it) } ?: "N/A"
            }"
        )
        appendLine(
            "Min Luminance: ${
                snapshot.hdr.minLuminanceNits?.let { String.format(Locale.US, "%.2f nits", it) } ?: "N/A"
            }"
        )
        appendLine()

        appendLine("[Cameras (${snapshot.cameras.size})]")
        if (snapshot.cameras.isEmpty()) {
            appendLine("None detected")
        } else {
            snapshot.cameras.forEach { cam ->
                val jpegRes = formatResolution(cam.maxJpegWidth, cam.maxJpegHeight)
                val jpegMp = formatMegapixels(cam.maxJpegWidth, cam.maxJpegHeight)
                val jpegText = when {
                    jpegRes != null && jpegMp != null -> "$jpegRes ($jpegMp)"
                    jpegRes != null -> jpegRes
                    else -> "N/A"
                }
                appendLine(
                    "- Camera #${cam.cameraId} [${formatLensFacingLabel(cam.lensFacing)}] " +
                        "Level=${formatHardwareLevelLabel(cam.hardwareLevel)}, " +
                        "MaxJPEG=$jpegText, " +
                        "PixelArray=${formatResolution(cam.pixelArrayWidth, cam.pixelArrayHeight) ?: "N/A"}, " +
                        "Sensor=${formatSensorSize(cam.sensorWidthMm, cam.sensorHeightMm) ?: "N/A"}, " +
                        "Focal=${formatFocalLengths(cam.focalLengthsMm) ?: "N/A"}, " +
                        "Aperture=${formatApertures(cam.apertures) ?: "N/A"}, " +
                        "Flash=${if (cam.flashAvailable) "Yes" else "No"}, " +
                        "OIS=${if (cam.oisSupported) "Yes" else "No"}"
                )
            }
        }
        appendLine()

        val hwCount = snapshot.codecs.count { it.isHardwareAccelerated }
        val swCount = snapshot.codecs.size - hwCount
        appendLine("[Media Codecs (${snapshot.codecs.size} total, $hwCount HW, $swCount SW)]")
        snapshot.codecs.forEach { codec ->
            val role = if (codec.isEncoder) "ENC" else "DEC"
            val accel = if (codec.isHardwareAccelerated) "HW" else "SW"
            val res = formatResolution(codec.maxVideoWidth, codec.maxVideoHeight)
            val fps = codec.maxVideoFrameRate?.let { "${it}fps" }
            val videoExtra = listOfNotNull(res, fps).joinToString(" @ ")
            val suffix = if (videoExtra.isNotEmpty()) " [$videoExtra]" else ""
            appendLine("- ${codec.name} ($role/$accel): ${codec.mimeTypes.joinToString(", ")}$suffix")
        }
    }.trimEnd()
}
