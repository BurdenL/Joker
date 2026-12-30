package com.jerryteam.medialab.engine

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.media.MediaDrm
import android.media.UnsupportedSchemeException
import android.os.Build
import android.view.Display
import java.util.UUID

object MediaLabCollector {

    // Widevine UUID: edef8ba9-79d6-4ace-a3c8-27dcd51d21ed
    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)

    fun collectSnapshot(context: Context): MediaLabSnapshot {
        return MediaLabSnapshot(
            codecs = collectCodecs(),
            widevine = collectWidevineDrm(),
            hdr = collectDisplayHdr(context),
            cameras = collectCameras(context)
        )
    }

    fun collectCodecs(): List<CodecCapabilityInfo> {
        val codecInfos = runCatching {
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
        }.getOrElse { return emptyList() }

        return codecInfos.map { info ->
            val mimeTypes = runCatching { info.supportedTypes.toList() }.getOrElse { emptyList() }
            val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                MediaLabEngine.inferHardwareAccelerated(info.name)
            }
            val isSw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isSoftwareOnly
            } else {
                !isHw
            }
            val isVendor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isVendor
            } else {
                null
            }

            var maxWidth: Int? = null
            var maxHeight: Int? = null
            var maxArea = 0L
            var maxFps: Int? = null

            mimeTypes
                .filter { it.startsWith("video/", ignoreCase = true) }
                .forEach { mime ->
                    runCatching {
                        val videoCaps = info.getCapabilitiesForType(mime).videoCapabilities
                        if (videoCaps != null) {
                            val w = videoCaps.supportedWidths?.upper
                            val h = if (w != null) {
                                runCatching { videoCaps.getSupportedHeightsFor(w).upper }.getOrNull()
                                    ?: videoCaps.supportedHeights?.upper
                            } else {
                                videoCaps.supportedHeights?.upper
                            }
                            if (w != null && h != null) {
                                val area = w.toLong() * h.toLong()
                                if (area > maxArea) {
                                    maxArea = area
                                    maxWidth = w
                                    maxHeight = h
                                }
                            }
                            val fps = videoCaps.supportedFrameRates?.upper
                            val curFps = maxFps
                            if (fps != null && (curFps == null || fps > curFps)) maxFps = fps
                        }
                    }
                }

            CodecCapabilityInfo(
                name = info.name,
                isEncoder = info.isEncoder,
                isHardwareAccelerated = isHw,
                isSoftwareOnly = isSw,
                isVendor = isVendor,
                mimeTypes = mimeTypes,
                maxVideoWidth = maxWidth,
                maxVideoHeight = maxHeight,
                maxVideoFrameRate = maxFps
            )
        }.sortedWith(
            compareByDescending<CodecCapabilityInfo> { it.isHardwareAccelerated }
                .thenBy { it.name.lowercase() }
        )
    }

    fun collectWidevineDrm(): WidevineDrmInfo {
        val schemeSupported = runCatching {
            MediaDrm.isCryptoSchemeSupported(WIDEVINE_UUID)
        }.getOrElse { false }
        if (!schemeSupported) {
            return WidevineDrmInfo(supported = false)
        }

        var drm: MediaDrm? = null
        return try {
            drm = MediaDrm(WIDEVINE_UUID)
            val securityLevel = safeDrmString(drm, "securityLevel")
            val vendor = safeDrmString(drm, MediaDrm.PROPERTY_VENDOR)
            val version = safeDrmString(drm, MediaDrm.PROPERTY_VERSION)
            val algorithms = safeDrmString(drm, MediaDrm.PROPERTY_ALGORITHMS)
            val systemId = safeDrmString(drm, "systemId")

            val maxHdcpProp = safeDrmString(drm, "maxHdcpLevel")
            val maxHdcp = if (!maxHdcpProp.isNullOrBlank()) {
                maxHdcpProp
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { MediaLabEngine.formatHdcpLevelCode(drm.maxHdcpLevel) }.getOrNull()
            } else {
                null
            }

            val connectedHdcpProp = safeDrmString(drm, "hdcpLevel")
            val connectedHdcp = if (!connectedHdcpProp.isNullOrBlank()) {
                connectedHdcpProp
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { MediaLabEngine.formatHdcpLevelCode(drm.connectedHdcpLevel) }.getOrNull()
            } else {
                null
            }

            WidevineDrmInfo(
                supported = true,
                securityLevel = securityLevel,
                vendor = vendor,
                version = version,
                algorithms = algorithms,
                maxHdcpLevel = maxHdcp,
                connectedHdcpLevel = connectedHdcp,
                systemId = systemId
            )
        } catch (e: UnsupportedSchemeException) {
            WidevineDrmInfo(
                supported = false,
                errorMessage = e.message
            )
        } catch (t: Throwable) {
            WidevineDrmInfo(
                supported = false,
                errorMessage = t.message
            )
        } finally {
            drm?.let { instance ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        instance.close()
                    } else {
                        @Suppress("DEPRECATION")
                        instance.release()
                    }
                }
            }
        }
    }

    private fun safeDrmString(drm: MediaDrm, propertyName: String): String? {
        return runCatching {
            drm.getPropertyString(propertyName)?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun collectDisplayHdr(context: Context): DisplayHdrInfo {
        val display = resolveDisplay(context) ?: return DisplayHdrInfo(emptyList())

        @Suppress("DEPRECATION")
        val hdrCaps = runCatching { display.hdrCapabilities }.getOrNull()

        val rawTypes: IntArray = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val modeTypes = runCatching { display.mode?.supportedHdrTypes }.getOrNull()
            if (modeTypes != null && modeTypes.isNotEmpty()) {
                modeTypes
            } else {
                @Suppress("DEPRECATION")
                hdrCaps?.supportedHdrTypes ?: IntArray(0)
            }
        } else {
            @Suppress("DEPRECATION")
            hdrCaps?.supportedHdrTypes ?: IntArray(0)
        }

        val mappedTypes = rawTypes
            .map { MediaLabEngine.mapHdrType(it) }
            .distinct()

        val maxLum = hdrCaps?.desiredMaxLuminance?.takeIf { it.isFinite() && it > 0f }
        val avgLum = hdrCaps?.desiredMaxAverageLuminance?.takeIf { it.isFinite() && it > 0f }
        val minLum = hdrCaps?.desiredMinLuminance?.takeIf { it.isFinite() && it >= 0f && maxLum != null }

        return DisplayHdrInfo(
            supportedTypes = mappedTypes,
            maxLuminanceNits = maxLum,
            maxAverageLuminanceNits = avgLum,
            minLuminanceNits = minLum
        )
    }

    private fun resolveDisplay(context: Context): Display? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val attached = runCatching { context.display }.getOrNull()
            if (attached != null) return attached
        }
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    fun collectCameras(context: Context): List<CameraCapabilityInfo> {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return emptyList()

        val cameraIds = runCatching { cameraManager.cameraIdList }.getOrElse { return emptyList() }
        return cameraIds.mapNotNull { id ->
            runCatching {
                val chars = cameraManager.getCameraCharacteristics(id)
                val lensFacing = MediaLabEngine.mapCameraLensFacing(
                    chars.get(CameraCharacteristics.LENS_FACING)
                )
                val hwLevel = MediaLabEngine.mapCameraHardwareLevel(
                    chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
                )
                val physicalSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                val pixelArray = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val maxJpeg = runCatching {
                    streamMap?.getOutputSizes(ImageFormat.JPEG)
                        ?.maxByOrNull { it.width.toLong() * it.height.toLong() }
                }.getOrNull()

                val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    ?.toList()
                    ?: emptyList()
                val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                    ?.toList()
                    ?: emptyList()
                val flashAvailable = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                val oisSupported = oisModes?.contains(
                    CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON
                ) == true

                CameraCapabilityInfo(
                    cameraId = id,
                    lensFacing = lensFacing,
                    hardwareLevel = hwLevel,
                    sensorWidthMm = physicalSize?.width,
                    sensorHeightMm = physicalSize?.height,
                    pixelArrayWidth = pixelArray?.width,
                    pixelArrayHeight = pixelArray?.height,
                    maxJpegWidth = maxJpeg?.width,
                    maxJpegHeight = maxJpeg?.height,
                    focalLengthsMm = focalLengths,
                    apertures = apertures,
                    flashAvailable = flashAvailable,
                    oisSupported = oisSupported
                )
            }.getOrNull()
        }
    }
}
