package com.jerryteam.notiflog.service

import android.app.Notification
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jerryteam.notiflog.data.NotificationLogStore
import com.jerryteam.notiflog.data.NotificationRecord

class NotifLogListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationLogStore.initialize(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val extras = notification.extras

        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty().trim()
        val plainText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        val textLines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            ?.joinToString("\n")
            .orEmpty()
        val resolvedText = when {
            bigText.isNotEmpty() -> bigText
            textLines.isNotEmpty() && textLines.length > plainText.length -> textLines
            plainText.isNotEmpty() -> plainText
            else -> textLines
        }
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty().trim()

        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty()
        } else {
            ""
        }
        val category = notification.category.orEmpty()
        val pkg = sbn.packageName.orEmpty()
        val appName = resolveAppName(pkg)

        val record = NotificationRecord(
            id = "${sbn.key}_${sbn.postTime}_${System.nanoTime()}",
            packageName = pkg,
            appName = appName,
            title = title,
            text = resolvedText,
            subText = subText,
            channelId = channelId,
            postTime = sbn.postTime,
            isOngoing = sbn.isOngoing,
            category = category
        )

        NotificationLogStore.addRecord(
            context = applicationContext,
            record = record,
            dedupeOngoingKey = if (sbn.isOngoing) sbn.key else null
        )
    }

    private fun resolveAppName(packageName: String): String {
        if (packageName.isBlank()) return ""
        return runCatching {
            val pm = applicationContext.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString().ifBlank { packageName }
        }.getOrDefault(packageName)
    }
}
