package com.jerryteam.displayj.label

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect

/**
 * Applies a generated label bitmap to the requested wallpaper target
 * (home screen, lock screen, or both).
 */
object WallpaperApplier {

    fun apply(
        context: Context,
        bitmap: Bitmap,
        target: WallpaperTarget = WallpaperTarget.HOME_AND_LOCK
    ) {
        val fullBitmapCrop = Rect(0, 0, bitmap.width, bitmap.height)
        val flags = when (target) {
            WallpaperTarget.HOME_AND_LOCK -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            WallpaperTarget.LOCK_ONLY -> WallpaperManager.FLAG_LOCK
            WallpaperTarget.HOME_ONLY -> WallpaperManager.FLAG_SYSTEM
        }
        WallpaperManager.getInstance(context).setBitmap(bitmap, fullBitmapCrop, true, flags)
    }
}
