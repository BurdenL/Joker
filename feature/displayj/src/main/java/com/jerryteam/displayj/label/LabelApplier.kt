package com.jerryteam.displayj.label

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Single entry point that applies a [LabelConfig] to wallpaper and/or ongoing notification,
 * shared by the UI and [LabelCommandReceiver].
 */
object LabelApplier {

    sealed class ApplyResult {
        data class Success(
            val wallpaperApplied: Boolean,
            val notificationShown: Boolean,
            val notificationPermissionDenied: Boolean,
            val wallpaperError: String? = null
        ) : ApplyResult()

        data class Failure(val message: String) : ApplyResult()
    }

    suspend fun applyAsync(
        context: Context,
        config: LabelConfig,
        persist: Boolean = true
    ): ApplyResult = withContext(Dispatchers.IO) {
        apply(context.applicationContext, config, persist)
    }

    fun apply(context: Context, config: LabelConfig, persist: Boolean = true): ApplyResult {
        val appContext = context.applicationContext
        val clean = config.sanitized()
        if (!clean.hasContent()) {
            return ApplyResult.Failure("Label text is empty")
        }

        var wallpaperApplied = false
        var wallpaperError: String? = null
        if (clean.applyWallpaper) {
            val bitmap = try {
                LabelImageGenerator.generate(appContext, clean)
            } catch (e: OutOfMemoryError) {
                wallpaperError = e.message ?: "OutOfMemoryError"
                null
            } catch (e: Exception) {
                wallpaperError = e.message ?: e.javaClass.simpleName
                null
            }

            if (bitmap != null) {
                try {
                    WallpaperApplier.apply(appContext, bitmap, clean.wallpaperTarget)
                    wallpaperApplied = true
                } catch (e: IOException) {
                    wallpaperError = e.message ?: "IOException"
                } catch (e: SecurityException) {
                    wallpaperError = e.message ?: "SecurityException"
                } catch (e: Exception) {
                    wallpaperError = e.message ?: e.javaClass.simpleName
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
            }

            if (!wallpaperApplied && !clean.showNotification) {
                return ApplyResult.Failure(wallpaperError ?: "Wallpaper update failed")
            }
        }

        var notificationShown = false
        var notificationDenied = false
        if (clean.showNotification) {
            if (LabelNotifier.hasNotificationPermission(appContext)) {
                notificationShown = runCatching { LabelNotifier.notify(appContext, clean) }
                    .getOrDefault(false)
            } else {
                notificationDenied = true
            }
        } else {
            LabelNotifier.cancel(appContext)
        }

        if (!wallpaperApplied && !notificationShown && wallpaperError != null) {
            return ApplyResult.Failure(wallpaperError)
        }

        if (persist) {
            LabelStore.saveConfig(appContext, clean)
        }

        return ApplyResult.Success(
            wallpaperApplied = wallpaperApplied,
            notificationShown = notificationShown,
            notificationPermissionDenied = notificationDenied,
            wallpaperError = wallpaperError
        )
    }
}
