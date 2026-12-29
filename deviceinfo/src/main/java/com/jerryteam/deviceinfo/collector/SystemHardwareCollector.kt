package com.jerryteam.deviceinfo.collector

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.jerryteam.deviceinfo.R
import com.jerryteam.deviceinfo.model.DeviceInfoFormatter
import com.jerryteam.deviceinfo.model.DeviceInfoItem
import com.jerryteam.deviceinfo.model.DeviceInfoSection
import java.util.Locale
import kotlin.math.roundToInt

object SystemHardwareCollector {

    fun collect(context: Context): DeviceInfoSection {
        val display = readDisplayInfo(context)
        val unknown = context.getString(R.string.deviceinfo_value_unknown)
        val items = buildList {
            add(DeviceInfoItem(context.getString(R.string.label_brand), Build.BRAND))
            add(DeviceInfoItem(context.getString(R.string.label_manufacturer), Build.MANUFACTURER))
            add(DeviceInfoItem(context.getString(R.string.label_model), Build.MODEL))
            add(DeviceInfoItem(context.getString(R.string.label_device), Build.DEVICE))
            add(DeviceInfoItem(context.getString(R.string.label_product), Build.PRODUCT))
            add(DeviceInfoItem(context.getString(R.string.label_hardware_board), "${Build.HARDWARE} / ${Build.BOARD}"))
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_android_version),
                    "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                )
            )
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_security_patch),
                    Build.VERSION.SECURITY_PATCH.ifBlank { unknown }
                )
            )
            add(DeviceInfoItem(context.getString(R.string.label_build_display), Build.DISPLAY))
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_kernel_version),
                    System.getProperty("os.version") ?: unknown
                )
            )
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_cpu_cores),
                    context.getString(R.string.value_cpu_cores, Runtime.getRuntime().availableProcessors())
                )
            )
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_supported_abis),
                    Build.SUPPORTED_ABIS.joinToString(", ")
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val soc = listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
                    .filter { it.isNotBlank() && it != Build.UNKNOWN }
                    .joinToString(" ")
                if (soc.isNotBlank()) {
                    add(DeviceInfoItem(context.getString(R.string.label_soc), soc))
                }
            }
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_screen_resolution_px),
                    "${display.widthPx} × ${display.heightPx}"
                )
            )
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_screen_resolution_dp),
                    "${display.widthDp} × ${display.heightDp} dp"
                )
            )
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_screen_density),
                    String.format(Locale.US, "%d dpi (%.2fx)", display.densityDpi, display.density)
                )
            )
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_refresh_rate),
                    String.format(Locale.US, "%.1f Hz", display.refreshRate)
                )
            )
            add(
                DeviceInfoItem(
                    context.getString(R.string.label_uptime),
                    DeviceInfoFormatter.formatDuration(context, SystemClock.elapsedRealtime())
                )
            )
            add(DeviceInfoItem(context.getString(R.string.label_fingerprint), Build.FINGERPRINT))
        }
        return DeviceInfoSection(
            id = "system_hardware",
            title = context.getString(R.string.section_system_hardware),
            items = items
        )
    }

    private data class DisplayInfo(
        val widthPx: Int,
        val heightPx: Int,
        val widthDp: Int,
        val heightDp: Int,
        val densityDpi: Int,
        val density: Float,
        val refreshRate: Float
    )

    private fun readDisplayInfo(context: Context): DisplayInfo {
        val resourcesMetrics = context.resources.displayMetrics
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val widthPx: Int
        val heightPx: Int
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val refreshRate: Float = runCatching {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate
        }.getOrNull() ?: 60f

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            widthPx = bounds.width()
            heightPx = bounds.height()
        } else {
            val realMetrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            val defaultDisplay = windowManager.defaultDisplay
            @Suppress("DEPRECATION")
            defaultDisplay.getRealMetrics(realMetrics)
            widthPx = realMetrics.widthPixels
            heightPx = realMetrics.heightPixels
        }

        val density = resourcesMetrics.density.takeIf { it > 0f } ?: 1f
        return DisplayInfo(
            widthPx = widthPx,
            heightPx = heightPx,
            widthDp = (widthPx / density).roundToInt(),
            heightDp = (heightPx / density).roundToInt(),
            densityDpi = resourcesMetrics.densityDpi,
            density = density,
            refreshRate = refreshRate
        )
    }
}
