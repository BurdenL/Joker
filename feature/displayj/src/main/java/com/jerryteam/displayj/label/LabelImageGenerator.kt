package com.jerryteam.displayj.label

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.Display

/**
 * Renders a [LabelConfig] onto a bitmap sized to the device's physical screen dimensions,
 * supporting structured headline + body typography, status background colors, vertical alignment
 * (to avoid lock-screen clocks or home docks), and an optional locally encoded QR code.
 */
object LabelImageGenerator {

    private const val HORIZONTAL_PADDING_RATIO = 0.08f
    private const val MAX_TITLE_SIZE_RATIO = 1f / 6.8f
    private const val MAX_BODY_SIZE_RATIO = 1f / 12.5f
    private const val MIN_TEXT_SIZE_RATIO = 1f / 42f
    private const val TEXT_SIZE_STEP_RATIO = 0.90f
    private const val QR_CARD_WIDTH_RATIO = 0.38f

    fun generate(context: Context, config: LabelConfig): Bitmap {
        val clean = config.sanitized()
        val (width, height) = screenSize(context)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(clean.color.argbHex)

        val horizontalPadding = width * HORIZONTAL_PADDING_RATIO
        val layoutWidth = (width - horizontalPadding * 2).toInt().coerceAtLeast(1)

        val hasTitle = clean.title.isNotEmpty()
        val hasBody = clean.body.isNotEmpty()

        val qrMatrix = if (clean.includeQrCode && clean.hasContent()) {
            QrCodeGenerator.encode(clean.fullText())
        } else {
            null
        }
        val qrCardSize = if (qrMatrix != null) (width * QR_CARD_WIDTH_RATIO) else 0f
        val qrTopGap = if (qrMatrix != null) (height * 0.032f) else 0f

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.DEFAULT_BOLD
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            typeface = if (hasTitle) Typeface.DEFAULT else Typeface.DEFAULT_BOLD
        }

        val maxContentHeight = height * (if (qrMatrix != null) 0.72f else 0.70f)
        val minTextSize = width * MIN_TEXT_SIZE_RATIO
        var titleSize = width * MAX_TITLE_SIZE_RATIO
        var bodySize = if (hasTitle) width * MAX_BODY_SIZE_RATIO else width * (1f / 8.5f)
        val titleBodyGap = if (hasTitle && hasBody) height * 0.022f else 0f

        var titleLayout = if (hasTitle) buildStaticLayout(clean.title, titlePaint, layoutWidth, titleSize) else null
        var bodyLayout = if (hasBody) buildStaticLayout(clean.body, bodyPaint, layoutWidth, bodySize) else null

        fun totalBlockHeight(): Float {
            val tH = titleLayout?.height?.toFloat() ?: 0f
            val bH = bodyLayout?.height?.toFloat() ?: 0f
            return tH + titleBodyGap + bH + qrTopGap + qrCardSize
        }

        var iterations = 0
        while (
            totalBlockHeight() > maxContentHeight &&
            shouldContinueShrinking(hasTitle, titleSize, hasBody, bodySize, minTextSize) &&
            iterations < 64
        ) {
            iterations++
            if (hasTitle && titleSize > minTextSize) {
                titleSize = (titleSize * TEXT_SIZE_STEP_RATIO).coerceAtLeast(minTextSize)
                titleLayout = buildStaticLayout(clean.title, titlePaint, layoutWidth, titleSize)
            }
            if (hasBody && bodySize > minTextSize) {
                bodySize = (bodySize * TEXT_SIZE_STEP_RATIO).coerceAtLeast(minTextSize)
                bodyLayout = buildStaticLayout(clean.body, bodyPaint, layoutWidth, bodySize)
            }
        }

        // If still taller than maxContentHeight at minTextSize, ellipsize lines so QR & text stay on screen
        if (totalBlockHeight() > maxContentHeight) {
            val reserved = qrTopGap + qrCardSize + titleBodyGap
            if (hasBody && bodyLayout != null) {
                val availBody = (maxContentHeight - reserved - (titleLayout?.height?.toFloat() ?: 0f))
                    .coerceAtLeast(bodySize * 1.4f)
                val lineHeight = (bodyLayout.height.toFloat() / bodyLayout.lineCount.coerceAtLeast(1))
                    .coerceAtLeast(1f)
                val maxLines = (availBody / lineHeight).toInt().coerceAtLeast(1)
                bodyLayout = buildStaticLayout(clean.body, bodyPaint, layoutWidth, bodySize, maxLines)
            } else if (hasTitle && titleLayout != null) {
                val availTitle = (maxContentHeight - reserved).coerceAtLeast(titleSize * 1.4f)
                val lineHeight = (titleLayout.height.toFloat() / titleLayout.lineCount.coerceAtLeast(1))
                    .coerceAtLeast(1f)
                val maxLines = (availTitle / lineHeight).toInt().coerceAtLeast(1)
                titleLayout = buildStaticLayout(clean.title, titlePaint, layoutWidth, titleSize, maxLines)
            }
        }

        val totalHeight = totalBlockHeight()
        val safeMargin = height * 0.11f
        val startY = when (clean.position) {
            LabelPosition.TOP -> safeMargin
            LabelPosition.CENTER -> ((height - totalHeight) / 2f).coerceAtLeast(safeMargin * 0.6f)
            LabelPosition.BOTTOM -> (height - safeMargin - totalHeight).coerceAtLeast(safeMargin * 0.6f)
        }

        var cursorY = startY
        if (titleLayout != null) {
            canvas.save()
            canvas.translate(horizontalPadding, cursorY)
            titleLayout.draw(canvas)
            canvas.restore()
            cursorY += titleLayout.height + titleBodyGap
        }
        if (bodyLayout != null) {
            canvas.save()
            canvas.translate(horizontalPadding, cursorY)
            bodyLayout.draw(canvas)
            canvas.restore()
            cursorY += bodyLayout.height
        }
        if (qrMatrix != null && qrCardSize > 0f) {
            cursorY += qrTopGap
            drawQrCard(
                canvas = canvas,
                matrix = qrMatrix,
                left = (width - qrCardSize) / 2f,
                top = cursorY,
                cardSize = qrCardSize
            )
        }

        return bitmap
    }

    private fun drawQrCard(
        canvas: Canvas,
        matrix: QrCodeGenerator.QrMatrix,
        left: Float,
        top: Float,
        cardSize: Float
    ) {
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val cornerRadius = cardSize * 0.08f
        canvas.drawRoundRect(
            RectF(left, top, left + cardSize, top + cardSize),
            cornerRadius,
            cornerRadius,
            cardPaint
        )

        val quietModules = 3
        val totalModules = matrix.size + quietModules * 2
        val moduleSize = cardSize / totalModules.toFloat()
        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            style = Paint.Style.FILL
        }
        val originX = left + quietModules * moduleSize
        val originY = top + quietModules * moduleSize
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.get(x, y)) {
                    val mx = originX + x * moduleSize
                    val my = originY + y * moduleSize
                    // Overlap by 0.5px to prevent sub-pixel hairline cracks
                    canvas.drawRect(mx, my, mx + moduleSize + 0.5f, my + moduleSize + 0.5f, darkPaint)
                }
            }
        }
    }

    internal fun shouldContinueShrinking(
        hasTitle: Boolean,
        titleSize: Float,
        hasBody: Boolean,
        bodySize: Float,
        minTextSize: Float
    ): Boolean = (hasTitle && titleSize > minTextSize) || (hasBody && bodySize > minTextSize)

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        textSize: Float,
        maxLines: Int = Int.MAX_VALUE
    ): StaticLayout {
        paint.textSize = textSize
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.15f)
            .apply {
                if (maxLines < Int.MAX_VALUE) {
                    setMaxLines(maxLines)
                    setEllipsize(TextUtils.TruncateAt.END)
                }
            }
            .build()
    }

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
