package com.jerryteam.medialab

import com.jerryteam.medialab.engine.CameraCapabilityInfo
import com.jerryteam.medialab.engine.CameraHardwareLevel
import com.jerryteam.medialab.engine.CameraLensFacing
import com.jerryteam.medialab.engine.CodecCapabilityInfo
import com.jerryteam.medialab.engine.CodecFilter
import com.jerryteam.medialab.engine.DisplayHdrInfo
import com.jerryteam.medialab.engine.HdrType
import com.jerryteam.medialab.engine.MediaLabEngine
import com.jerryteam.medialab.engine.MediaLabSnapshot
import com.jerryteam.medialab.engine.WidevineDrmInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLabModelsTest {

    private val sampleCodecs = listOf(
        CodecCapabilityInfo(
            name = "c2.qti.hevc.decoder",
            isEncoder = false,
            isHardwareAccelerated = true,
            isSoftwareOnly = false,
            isVendor = true,
            mimeTypes = listOf("video/hevc"),
            maxVideoWidth = 7680,
            maxVideoHeight = 4320,
            maxVideoFrameRate = 120
        ),
        CodecCapabilityInfo(
            name = "c2.android.avc.decoder",
            isEncoder = false,
            isHardwareAccelerated = false,
            isSoftwareOnly = true,
            isVendor = false,
            mimeTypes = listOf("video/avc"),
            maxVideoWidth = 1920,
            maxVideoHeight = 1080,
            maxVideoFrameRate = 60
        ),
        CodecCapabilityInfo(
            name = "c2.android.aac.encoder",
            isEncoder = true,
            isHardwareAccelerated = false,
            isSoftwareOnly = true,
            isVendor = false,
            mimeTypes = listOf("audio/mp4a-latm")
        ),
        CodecCapabilityInfo(
            name = "OMX.qcom.audio.decoder.flac",
            isEncoder = false,
            isHardwareAccelerated = true,
            isSoftwareOnly = false,
            isVendor = true,
            mimeTypes = listOf("audio/flac")
        )
    )

    @Test
    fun inferHardwareAccelerated_distinguishesVendorHardwareFromSoftwareCodecs() {
        assertTrue(MediaLabEngine.inferHardwareAccelerated("OMX.qcom.video.decoder.avc"))
        assertTrue(MediaLabEngine.inferHardwareAccelerated("c2.qti.hevc.decoder"))
        assertTrue(MediaLabEngine.inferHardwareAccelerated("OMX.MTK.VIDEO.DECODER.HEVC"))
        assertTrue(MediaLabEngine.inferHardwareAccelerated("OMX.Exynos.avc.dec"))
        assertTrue(MediaLabEngine.inferHardwareAccelerated("c2.vendor.av1.decoder"))

        assertFalse(MediaLabEngine.inferHardwareAccelerated("OMX.google.h264.decoder"))
        assertFalse(MediaLabEngine.inferHardwareAccelerated("c2.android.avc.decoder"))
        assertFalse(MediaLabEngine.inferHardwareAccelerated("OMX.ffmpeg.h264.decoder"))
        assertFalse(MediaLabEngine.inferHardwareAccelerated("OMX.SEC.avc.sw.dec"))
        assertFalse(MediaLabEngine.inferHardwareAccelerated(""))
    }

    @Test
    fun filterCodecs_appliesFilterChipsAndSearchQueries() {
        assertEquals(4, MediaLabEngine.filterCodecs(sampleCodecs, CodecFilter.ALL, "").size)
        assertEquals(
            listOf("c2.qti.hevc.decoder", "OMX.qcom.audio.decoder.flac"),
            MediaLabEngine.filterCodecs(sampleCodecs, CodecFilter.HARDWARE, "").map { it.name }
        )
        assertEquals(
            listOf("c2.android.avc.decoder", "c2.android.aac.encoder"),
            MediaLabEngine.filterCodecs(sampleCodecs, CodecFilter.SOFTWARE, "").map { it.name }
        )
        assertEquals(
            listOf("c2.qti.hevc.decoder", "c2.android.avc.decoder"),
            MediaLabEngine.filterCodecs(sampleCodecs, CodecFilter.VIDEO, "").map { it.name }
        )
        assertEquals(
            listOf("c2.android.aac.encoder", "OMX.qcom.audio.decoder.flac"),
            MediaLabEngine.filterCodecs(sampleCodecs, CodecFilter.AUDIO, "").map { it.name }
        )

        // Query matching codec name and MIME type case-insensitively
        assertEquals(
            listOf("c2.qti.hevc.decoder"),
            MediaLabEngine.filterCodecs(sampleCodecs, CodecFilter.ALL, "HEVC").map { it.name }
        )
        assertEquals(
            listOf("c2.android.aac.encoder"),
            MediaLabEngine.filterCodecs(sampleCodecs, CodecFilter.AUDIO, "MP4A").map { it.name }
        )
        assertTrue(MediaLabEngine.filterCodecs(sampleCodecs, CodecFilter.HARDWARE, "mp4a").isEmpty())
    }

    @Test
    fun hdrAndCameraFormatting_mapConstantsAndFormatValuesCorrectly() {
        assertEquals(HdrType.DOLBY_VISION, MediaLabEngine.mapHdrType(1))
        assertEquals(HdrType.HDR10, MediaLabEngine.mapHdrType(2))
        assertEquals(HdrType.HLG, MediaLabEngine.mapHdrType(3))
        assertEquals(HdrType.HDR10_PLUS, MediaLabEngine.mapHdrType(4))
        assertEquals(HdrType.UNKNOWN, MediaLabEngine.mapHdrType(99))

        assertEquals("Dolby Vision", MediaLabEngine.formatHdrTypeLabel(HdrType.DOLBY_VISION))
        assertEquals("HDR10+", MediaLabEngine.formatHdrTypeLabel(HdrType.HDR10_PLUS))
        assertEquals("HLG", MediaLabEngine.formatHdrTypeLabel(HdrType.HLG))

        assertEquals(CameraLensFacing.FRONT, MediaLabEngine.mapCameraLensFacing(0))
        assertEquals(CameraLensFacing.BACK, MediaLabEngine.mapCameraLensFacing(1))
        assertEquals(CameraLensFacing.EXTERNAL, MediaLabEngine.mapCameraLensFacing(2))
        assertEquals(CameraLensFacing.UNKNOWN, MediaLabEngine.mapCameraLensFacing(null))

        assertEquals(CameraHardwareLevel.LIMITED, MediaLabEngine.mapCameraHardwareLevel(0))
        assertEquals(CameraHardwareLevel.FULL, MediaLabEngine.mapCameraHardwareLevel(1))
        assertEquals(CameraHardwareLevel.LEGACY, MediaLabEngine.mapCameraHardwareLevel(2))
        assertEquals(CameraHardwareLevel.LEVEL_3, MediaLabEngine.mapCameraHardwareLevel(3))
        assertEquals(CameraHardwareLevel.EXTERNAL, MediaLabEngine.mapCameraHardwareLevel(4))
        assertEquals("LEVEL_3", MediaLabEngine.formatHardwareLevelLabel(CameraHardwareLevel.LEVEL_3))

        assertEquals("4032 × 3024", MediaLabEngine.formatResolution(4032, 3024))
        assertNull(MediaLabEngine.formatResolution(0, 1080))
        assertEquals("12.2 MP", MediaLabEngine.formatMegapixels(4032, 3024))
        assertEquals("7.12 × 5.34 mm", MediaLabEngine.formatSensorSize(7.12f, 5.34f))
        assertEquals("4.71 mm, 6.80 mm", MediaLabEngine.formatFocalLengths(listOf(4.71f, 6.80f)))
        assertEquals("f/1.80", MediaLabEngine.formatApertures(listOf(1.8f)))
        assertEquals("HDCP v2.3", MediaLabEngine.formatHdcpLevelCode(6))
    }

    @Test
    fun buildTextReport_includesAllSectionsAndHandlesUnsupportedDrm() {
        val snapshot = MediaLabSnapshot(
            codecs = sampleCodecs.take(2),
            widevine = WidevineDrmInfo(
                supported = true,
                securityLevel = "L1",
                vendor = "Google",
                version = "17.0.0",
                algorithms = "AES/CBC/NoPadding",
                maxHdcpLevel = "HDCP-2.3",
                connectedHdcpLevel = "Unprotected",
                systemId = "21474"
            ),
            hdr = DisplayHdrInfo(
                supportedTypes = listOf(HdrType.HDR10, HdrType.HDR10_PLUS, HdrType.HLG),
                maxLuminanceNits = 1200f,
                maxAverageLuminanceNits = 800f,
                minLuminanceNits = 0.01f
            ),
            cameras = listOf(
                CameraCapabilityInfo(
                    cameraId = "0",
                    lensFacing = CameraLensFacing.BACK,
                    hardwareLevel = CameraHardwareLevel.LEVEL_3,
                    sensorWidthMm = 7.12f,
                    sensorHeightMm = 5.34f,
                    pixelArrayWidth = 4032,
                    pixelArrayHeight = 3024,
                    maxJpegWidth = 4032,
                    maxJpegHeight = 3024,
                    focalLengthsMm = listOf(5.43f),
                    apertures = listOf(1.7f),
                    flashAvailable = true,
                    oisSupported = true
                )
            )
        )

        val report = MediaLabEngine.buildTextReport(snapshot)
        assertTrue(report.contains("Security Level: L1"))
        assertTrue(report.contains("System ID: 21474"))
        assertTrue(report.contains("Supported Formats: HDR10, HDR10+, HLG"))
        assertTrue(report.contains("Camera #0 [Back] Level=LEVEL_3"))
        assertTrue(report.contains("OIS=Yes"))
        assertTrue(report.contains("c2.qti.hevc.decoder (DEC/HW): video/hevc [7680 × 4320 @ 120fps]"))

        val unsupportedReport = MediaLabEngine.buildTextReport(
            snapshot.copy(
                widevine = WidevineDrmInfo(supported = false, errorMessage = "Scheme unavailable"),
                hdr = DisplayHdrInfo(emptyList()),
                cameras = emptyList()
            )
        )
        assertTrue(unsupportedReport.contains("Supported: No"))
        assertTrue(unsupportedReport.contains("Detail: Scheme unavailable"))
        assertTrue(unsupportedReport.contains("Supported Formats: None (SDR only)"))
        assertTrue(unsupportedReport.contains("None detected"))
    }
}
