package com.jerryteam.qrbox.engine

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object QrPngExporter {

    const val EXPORT_SIZE_PX: Int = 1024
    private const val QUIET_ZONE_MODULES: Int = 4
    private const val EXPORT_DIR_NAME: String = "qrbox_exports"
    private const val EXPORT_FILE_NAME: String = "qr_export.png"

    fun renderBitmap(
        qrMatrix: QrMatrix,
        foregroundArgb: Int,
        imageSizePx: Int = EXPORT_SIZE_PX
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(imageSizePx, imageSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val totalModules = qrMatrix.size + QUIET_ZONE_MODULES * 2
        val moduleSizePx = imageSizePx / totalModules
        val contentSizePx = moduleSizePx * qrMatrix.size
        val offsetPx = (imageSizePx - contentSizePx) / 2f

        val paint = Paint().apply {
            color = foregroundArgb
            style = Paint.Style.FILL
            isAntiAlias = false
        }

        for (r in 0 until qrMatrix.size) {
            val top = offsetPx + r * moduleSizePx
            val bottom = top + moduleSizePx
            for (c in 0 until qrMatrix.size) {
                if (qrMatrix.get(r, c)) {
                    val left = offsetPx + c * moduleSizePx
                    canvas.drawRect(left, top, left + moduleSizePx, bottom, paint)
                }
            }
        }
        return bitmap
    }

    suspend fun exportAndSharePng(
        context: Context,
        qrMatrix: QrMatrix,
        foregroundArgb: Int,
        chooserTitle: String
    ): Result<File> {
        return runCatching {
            val outFile = withContext(Dispatchers.IO) {
                val exportDir = File(context.cacheDir, EXPORT_DIR_NAME)
                if (!exportDir.exists()) {
                    exportDir.mkdirs()
                }
                val target = File(exportDir, EXPORT_FILE_NAME)
                val bitmap = renderBitmap(qrMatrix, foregroundArgb, EXPORT_SIZE_PX)
                try {
                    FileOutputStream(target).use { fos ->
                        val compressed = bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                        if (!compressed) {
                            throw IOException("Failed to encode QR PNG")
                        }
                        fos.flush()
                    }
                } finally {
                    bitmap.recycle()
                }
                target
            }

            withContext(Dispatchers.Main) {
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    clipData = ClipData.newRawUri("QR Code PNG", contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(chooser)
            }
            outFile
        }
    }
}
