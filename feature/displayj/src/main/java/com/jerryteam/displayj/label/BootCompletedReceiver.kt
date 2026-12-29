package com.jerryteam.displayj.label

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores the wallpaper and/or notification after a reboot using the last
 * [LabelConfig] saved by [LabelStore].
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val appContext = context.applicationContext
        val config = LabelStore.loadConfig(appContext)?.takeIf { it.hasContent() } ?: return
        val pendingResult = goAsync()
        Thread {
            try {
                LabelApplier.apply(appContext, config, persist = false)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
