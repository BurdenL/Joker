package com.jerryteam.displayj.label

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jerryteam.displayj.R

/**
 * Shows the device label as a lock-screen-visible ongoing notification with
 * quick one-tap actions to copy the label or GAID directly to the clipboard.
 */
object LabelNotifier {

    private const val CHANNEL_ID = "device_label"
    private const val NOTIFICATION_ID = 1
    private const val REQ_COPY_LABEL = 101
    private const val REQ_COPY_GAID = 102

    fun notify(context: Context, config: LabelConfig): Boolean {
        if (!hasNotificationPermission(context)) return false
        val clean = config.sanitized()
        val fullText = clean.fullText()
        if (fullText.isEmpty()) return false

        ensureChannel(context)

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launchIntent?.let { intent ->
            PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notifTitle = clean.title.ifEmpty { context.getString(R.string.notification_title) }
        val notifBody = clean.body.ifEmpty { fullText }

        val copyLabelIntent = Intent(context, LabelActionReceiver::class.java).apply {
            action = LabelActionReceiver.ACTION_COPY_LABEL
            putExtra(LabelActionReceiver.EXTRA_COPY_TEXT, fullText)
        }
        val copyLabelPending = PendingIntent.getBroadcast(
            context,
            REQ_COPY_LABEL,
            copyLabelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(notifTitle)
            .setContentText(notifBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullText))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                0,
                context.getString(R.string.displayj_notif_action_copy_label),
                copyLabelPending
            )

        val gaid = clean.extractGaid()
        if (gaid != null) {
            val copyGaidIntent = Intent(context, LabelActionReceiver::class.java).apply {
                action = LabelActionReceiver.ACTION_COPY_GAID
                putExtra(LabelActionReceiver.EXTRA_COPY_TEXT, gaid)
            }
            val copyGaidPending = PendingIntent.getBroadcast(
                context,
                REQ_COPY_GAID,
                copyGaidIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                context.getString(R.string.displayj_notif_action_copy_gaid),
                copyGaidPending
            )
        }

        if (contentIntent != null) {
            builder.setContentIntent(contentIntent)
        }

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, builder.build())
        return true
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.cancel(NOTIFICATION_ID)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }
}
