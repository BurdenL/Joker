package com.jerryteam.displayj.label

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Single entry point that applies a [LabelConfig] to wallpaper and/or ongoing notification,
 * shared by the UI, [BootCompletedReceiver], and [LabelCommandReceiver].
 */
object LabelApplier {

    sealed class ApplyResult {
        data class Success(
            val wallpaperApplied: Boolean,
            val notificationShown: Boolean,
            val notificationPermissionDenied: Boolean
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
        if (clean.applyWallpaper) {
            val bitmap = try {
                LabelImageGenerator.generate(appContext, clean)
            } catch (e: OutOfMemoryError) {
                return ApplyResult.Failure(e.message ?: "OutOfMemoryError")
            } catch (e: Exception) {
                return ApplyResult.Failure(e.message ?: e.javaClass.simpleName)
            }

            try {
                WallpaperApplier.apply(appContext, bitmap, clean.wallpaperTarget)
                wallpaperApplied = true
            } catch (e: IOException) {
                return ApplyResult.Failure(e.message ?: "IOException")
            } catch (e: SecurityException) {
                return ApplyResult.Failure(e.message ?: "SecurityException")
            } catch (e: Exception) {
                return ApplyResult.Failure(e.message ?: e.javaClass.simpleName)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }

        if (persist) {
            LabelStore.saveConfig(appContext, clean)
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

        return ApplyResult.Success(
            wallpaperApplied = wallpaperApplied,
            notificationShown = notificationShown,
            notificationPermissionDenied = notificationDenied
        )
    }
}
