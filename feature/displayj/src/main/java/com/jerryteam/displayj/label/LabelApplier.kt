package com.jerryteam.displayj.label

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Single entry point that turns label text into the wallpaper + notification
 * pair, shared by the UI (manual apply) and the boot receiver (auto-restore).
 */
object LabelApplier {

    sealed class ApplyResult {
        data class Success(val notificationShown: Boolean) : ApplyResult()
        data class Failure(val message: String) : ApplyResult()
    }

    suspend fun applyAsync(
        context: Context,
        text: String,
        persist: Boolean = true
    ): ApplyResult = withContext(Dispatchers.IO) {
        apply(context.applicationContext, text, persist)
    }

    fun apply(context: Context, text: String, persist: Boolean = true): ApplyResult {
        val appContext = context.applicationContext
        val bitmap = try {
            LabelImageGenerator.generate(appContext, text)
        } catch (e: OutOfMemoryError) {
            return ApplyResult.Failure(e.message ?: "OutOfMemoryError")
        } catch (e: Exception) {
            return ApplyResult.Failure(e.message ?: e.javaClass.simpleName)
        }

        try {
            WallpaperApplier.apply(appContext, bitmap)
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

        if (persist) {
            LabelStore.save(appContext, text)
        }
        val shown = runCatching { LabelNotifier.notify(appContext, text) }.getOrDefault(false)
        return ApplyResult.Success(notificationShown = shown)
    }
}
