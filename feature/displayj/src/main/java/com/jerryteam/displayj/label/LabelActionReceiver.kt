package com.jerryteam.displayj.label

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import com.jerryteam.displayj.R

/**
 * Handles quick-copy actions tapped directly on the ongoing device label notification.
 */
class LabelActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra(EXTRA_COPY_TEXT)?.takeIf { it.isNotBlank() } ?: return
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clipLabel = when (intent.action) {
            ACTION_COPY_GAID -> "GAID"
            ACTION_COPY_LABEL -> "DeviceLabel"
            else -> return
        }
        clipboard.setPrimaryClip(ClipData.newPlainText(clipLabel, text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val toastRes = if (intent.action == ACTION_COPY_GAID) {
                R.string.displayj_copied_gaid_toast
            } else {
                R.string.displayj_copied_label_toast
            }
            Toast.makeText(context, context.getString(toastRes), Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val ACTION_COPY_LABEL = "com.jerryteam.displayj.ACTION_COPY_LABEL"
        const val ACTION_COPY_GAID = "com.jerryteam.displayj.ACTION_COPY_GAID"
        const val EXTRA_COPY_TEXT = "copy_text"
    }
}
