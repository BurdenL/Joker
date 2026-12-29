package com.jerryteam.screentest.engine

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.View
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.jerryteam.screentest.R

data class DisplayModeInfo(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRate: Float,
    val isActive: Boolean
)

data class DisplayHardwareInfo(
    val currentRefreshRate: Float,
    val activeMode: DisplayModeInfo?,
    val supportedModes: List<DisplayModeInfo>
)

data class SafeAreaSnapshot(
    val windowWidthPx: Int,
    val windowHeightPx: Int,
    val density: Float,
    val densityDpi: Int,
    val statusBar: InsetEdges,
    val navBar: InsetEdges,
    val cutout: InsetEdges,
    val cutoutSupported: Boolean,
    val cutoutRects: List<CutoutRectBounds>,
    val safeArea: SafeAreaBounds,
    val coveragePercent: Float
)

object DisplayInfoCollector {

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun collectDisplayHardwareInfo(context: Context): DisplayHardwareInfo {
        val display = resolveDisplay(context)
        if (display == null) {
            return DisplayHardwareInfo(
                currentRefreshRate = 0f,
                activeMode = null,
                supportedModes = emptyList()
            )
        }

        val activeModeObj = display.mode
        val activeModeId = activeModeObj.modeId
        val modes = display.supportedModes
            .map { mode ->
                DisplayModeInfo(
                    modeId = mode.modeId,
                    physicalWidth = mode.physicalWidth,
                    physicalHeight = mode.physicalHeight,
                    refreshRate = mode.refreshRate,
                    isActive = mode.modeId == activeModeId
                )
            }
            .sortedWith(
                compareByDescending<DisplayModeInfo> { it.refreshRate }
                    .thenByDescending { it.physicalWidth * it.physicalHeight }
            )

        val activeMode = modes.firstOrNull { it.isActive } ?: DisplayModeInfo(
            modeId = activeModeObj.modeId,
            physicalWidth = activeModeObj.physicalWidth,
            physicalHeight = activeModeObj.physicalHeight,
            refreshRate = activeModeObj.refreshRate,
            isActive = true
        )

        return DisplayHardwareInfo(
            currentRefreshRate = display.refreshRate,
            activeMode = activeMode,
            supportedModes = modes
        )
    }

    private fun resolveDisplay(context: Context): Display? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activity = findActivity(context)
            val activityDisplay = try {
                activity?.display
            } catch (_: UnsupportedOperationException) {
                null
            }
            if (activityDisplay != null) return activityDisplay
        }
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    fun collectSafeAreaSnapshot(context: Context, view: View): SafeAreaSnapshot {
        val metrics = context.resources.displayMetrics
        val density = metrics.density
        val densityDpi = metrics.densityDpi

        val (windowWidthPx, windowHeightPx) = resolveWindowSizePx(context, view)
        val rootInsets = ViewCompat.getRootWindowInsets(view)

        val statusRaw = rootInsets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
        val navRaw = rootInsets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
        val cutoutRaw = rootInsets?.getInsets(WindowInsetsCompat.Type.displayCutout())

        val statusBar = InsetEdges(
            left = statusRaw?.left ?: 0,
            top = statusRaw?.top ?: 0,
            right = statusRaw?.right ?: 0,
            bottom = statusRaw?.bottom ?: 0
        )
        val navBar = InsetEdges(
            left = navRaw?.left ?: 0,
            top = navRaw?.top ?: 0,
            right = navRaw?.right ?: 0,
            bottom = navRaw?.bottom ?: 0
        )
        val cutout = InsetEdges(
            left = cutoutRaw?.left ?: 0,
            top = cutoutRaw?.top ?: 0,
            right = cutoutRaw?.right ?: 0,
            bottom = cutoutRaw?.bottom ?: 0
        )

        val cutoutSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        val cutoutRects = if (cutoutSupported) {
            rootInsets?.displayCutout?.boundingRects.orEmpty().map { rect ->
                CutoutRectBounds(
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom
                )
            }
        } else {
            emptyList()
        }

        val safeArea = SafeAreaCalculator.computeSafeArea(
            screenWidthPx = windowWidthPx,
            screenHeightPx = windowHeightPx,
            statusBar = statusBar,
            navBar = navBar,
            cutout = cutout
        )
        val coverage = SafeAreaCalculator.computeSafeAreaCoveragePercent(
            screenWidthPx = windowWidthPx,
            screenHeightPx = windowHeightPx,
            safeArea = safeArea
        )

        return SafeAreaSnapshot(
            windowWidthPx = windowWidthPx,
            windowHeightPx = windowHeightPx,
            density = density,
            densityDpi = densityDpi,
            statusBar = statusBar,
            navBar = navBar,
            cutout = cutout,
            cutoutSupported = cutoutSupported,
            cutoutRects = cutoutRects,
            safeArea = safeArea,
            coveragePercent = coverage
        )
    }

    private fun resolveWindowSizePx(context: Context, view: View): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val bounds = wm?.currentWindowMetrics?.bounds
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val root = view.rootView
        if (root != null && root.width > 0 && root.height > 0) {
            return root.width to root.height
        }
        val dm = context.resources.displayMetrics
        return dm.widthPixels to dm.heightPixels
    }

    fun formatSafeAreaReport(context: Context, snapshot: SafeAreaSnapshot): String {
        val d = snapshot.density
        fun pxDp(px: Int): String = context.getString(
            R.string.px_dp_format,
            px,
            SafeAreaCalculator.pxToDp(px, d)
        )

        val sb = StringBuilder()
        sb.appendLine(context.getString(R.string.screentest_report_header))
        sb.appendLine(
            "${context.getString(R.string.label_dimensions)}: " + context.getString(
                R.string.size_px_dp_format,
                snapshot.windowWidthPx,
                snapshot.windowHeightPx,
                SafeAreaCalculator.pxToDp(snapshot.windowWidthPx, d),
                SafeAreaCalculator.pxToDp(snapshot.windowHeightPx, d)
            )
        )
        sb.appendLine(
            "${context.getString(R.string.label_density)}: " + context.getString(
                R.string.density_format,
                snapshot.density,
                snapshot.densityDpi
            )
        )
        sb.appendLine()

        fun appendEdges(titleRes: Int, edges: InsetEdges) {
            sb.appendLine("[${context.getString(titleRes)}]")
            sb.appendLine("  ${context.getString(R.string.label_insets_top)}: ${pxDp(edges.top)}")
            sb.appendLine("  ${context.getString(R.string.label_insets_bottom)}: ${pxDp(edges.bottom)}")
            sb.appendLine("  ${context.getString(R.string.label_insets_left)}: ${pxDp(edges.left)}")
            sb.appendLine("  ${context.getString(R.string.label_insets_right)}: ${pxDp(edges.right)}")
        }

        appendEdges(R.string.safe_area_status_bar_title, snapshot.statusBar)
        appendEdges(R.string.safe_area_nav_bar_title, snapshot.navBar)
        appendEdges(R.string.safe_area_cutout_title, snapshot.cutout)

        if (!snapshot.cutoutSupported) {
            sb.appendLine("  ${context.getString(R.string.label_cutout_rects)}: ${context.getString(R.string.cutout_unsupported_api)}")
        } else if (snapshot.cutoutRects.isEmpty()) {
            sb.appendLine("  ${context.getString(R.string.label_cutout_rects)}: ${context.getString(R.string.cutout_none)}")
        } else {
            sb.appendLine("  ${context.getString(R.string.label_cutout_rects)}:")
            snapshot.cutoutRects.forEachIndexed { index, rect ->
                sb.appendLine(
                    "    " + context.getString(
                        R.string.cutout_rect_item_format,
                        index + 1,
                        rect.left,
                        rect.top,
                        rect.right,
                        rect.bottom,
                        rect.width,
                        rect.height
                    )
                )
            }
        }

        sb.appendLine()
        sb.appendLine("[${context.getString(R.string.safe_area_usable_title)}]")
        sb.appendLine(
            "  ${context.getString(R.string.label_safe_bounds)}: " + context.getString(
                R.string.bounds_px_format,
                snapshot.safeArea.left,
                snapshot.safeArea.top,
                snapshot.safeArea.right,
                snapshot.safeArea.bottom
            )
        )
        sb.appendLine(
            "  ${context.getString(R.string.label_safe_size)}: " + context.getString(
                R.string.size_px_dp_format,
                snapshot.safeArea.width,
                snapshot.safeArea.height,
                SafeAreaCalculator.pxToDp(snapshot.safeArea.width, d),
                SafeAreaCalculator.pxToDp(snapshot.safeArea.height, d)
            )
        )
        sb.appendLine(
            "  ${context.getString(R.string.label_safe_coverage)}: " + context.getString(
                R.string.percent_format,
                snapshot.coveragePercent
            )
        )
        return sb.toString().trimEnd()
    }
}
