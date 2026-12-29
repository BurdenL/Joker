package com.jerryteam.displayj.label

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores the wallpaper and notification after a reboot using the last
 * label text saved by [LabelStore].
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val appContext = context.applicationContext
        val text = LabelStore.load(appContext)?.takeIf { it.isNotBlank() } ?: return
        val pendingResult = goAsync()
        Thread {
            try {
                LabelApplier.apply(appContext, text, persist = false)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
