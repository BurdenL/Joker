package com.jerryteam.displayj.label

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores the ongoing device-label notification after a reboot using the last
 * [LabelConfig] saved by [LabelStore]. Wallpapers are already persisted by the system.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val appContext = context.applicationContext
        val config = LabelStore.loadConfig(appContext)?.takeIf { it.hasContent() } ?: return
        if (!config.showNotification) return

        val pendingResult = goAsync()
        Thread {
            try {
                if (LabelNotifier.hasNotificationPermission(appContext)) {
                    runCatching { LabelNotifier.notify(appContext, config) }
                }
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
