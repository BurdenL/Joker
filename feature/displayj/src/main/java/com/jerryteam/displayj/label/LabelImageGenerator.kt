package com.jerryteam.displayj.label

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Display

/**
 * Renders a label's text centered on a solid-color bitmap sized to the
 * device's wallpaper dimensions, auto-wrapping and auto-shrinking the font
 * so arbitrary-length text always fits on screen.
 */
object LabelImageGenerator {

    private const val BACKGROUND_COLOR = "#1A1A1A"
    private const val MAX_TEXT_SIZE_RATIO = 1f / 8f
    private const val MIN_TEXT_SIZE_RATIO = 1f / 40f
    private const val HORIZONTAL_PADDING_RATIO = 0.08f
    private const val MAX_CONTENT_HEIGHT_RATIO = 0.7f
    private const val TEXT_SIZE_STEP_RATIO = 0.92f

    fun generate(context: Context, text: String): Bitmap {
        val (width, height) = screenSize(context)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor(BACKGROUND_COLOR))

        val horizontalPadding = width * HORIZONTAL_PADDING_RATIO
        val layoutWidth = (width - horizontalPadding * 2).toInt().coerceAtLeast(1)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.DEFAULT_BOLD
        }

        val maxTextSize = width * MAX_TEXT_SIZE_RATIO
        val minTextSize = width * MIN_TEXT_SIZE_RATIO
        val maxContentHeight = height * MAX_CONTENT_HEIGHT_RATIO

        var textSize = maxTextSize
        var layout = buildStaticLayout(text, textPaint, layoutWidth, textSize)
        while (layout.height > maxContentHeight && textSize > minTextSize) {
            textSize = (textSize * TEXT_SIZE_STEP_RATIO).coerceAtLeast(minTextSize)
            layout = buildStaticLayout(text, textPaint, layoutWidth, textSize)
        }

        val verticalPadding = height * 0.05f
        val topY = ((height - layout.height) / 2f).coerceAtLeast(verticalPadding)
        canvas.save()
        canvas.translate(horizontalPadding, topY)
        layout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        textSize: Float
    ): StaticLayout {
        paint.textSize = textSize
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.1f)
            .build()
    }

    /**
     * Returns the real physical screen size, in pixels.
     *
     * Deliberately NOT [WallpaperManager.getDesiredMinimumWidth]/[WallpaperManager.getDesiredMinimumHeight]:
     * launchers report those as wider than the display (to support panning
     * across multiple home screen pages), which is why a bitmap sized to
     * them scrolls sideways as the user swipes and never shows fully on one
     * page. Sizing to the actual display makes width == one screen's worth,
     * so there is nothing left to pan.
     */
    private fun screenSize(context: Context): Pair<Int, Int> {
        val displayManager = context.applicationContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val mode = runCatching {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.mode
        }.getOrNull()
        if (mode != null && mode.physicalWidth > 0 && mode.physicalHeight > 0) {
            return mode.physicalWidth to mode.physicalHeight
        }
        val sysMetrics = Resources.getSystem().displayMetrics
        return sysMetrics.widthPixels.coerceAtLeast(1) to sysMetrics.heightPixels.coerceAtLeast(1)
    }
}
