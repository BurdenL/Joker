package com.jerryteam.displayj.label

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * ADB batch-provisioning receiver for labeling test-farm devices from a host machine.
 *
 * Example:
 * adb shell am broadcast -p com.jerryteam.jokerbox -a com.jerryteam.jokerbox.ACTION_SET_LABEL \
 *   --es title 'QA-01' --es color indigo --es target lock --ez qr true --ez append_model true --ez append_gaid true
 */
class LabelCommandReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            LabelAdbCommandBuilder.ACTION_CLEAR_LABEL -> {
                LabelNotifier.cancel(appContext)
                LabelStore.clear(appContext)
            }
            LabelAdbCommandBuilder.ACTION_SET_LABEL -> {
                val pendingResult = goAsync()
                Thread {
                    try {
                        val existing = LabelStore.loadConfig(appContext) ?: LabelConfig()
                        val rawTitle = intent.getStringExtra(LabelAdbCommandBuilder.EXTRA_TITLE)
                        val rawBody = intent.getStringExtra(LabelAdbCommandBuilder.EXTRA_BODY)
                            ?: intent.getStringExtra(LabelAdbCommandBuilder.EXTRA_TEXT)

                        val title = rawTitle?.let { LabelAdbCommandBuilder.decodeNewlines(it) } ?: ""
                        var body = rawBody?.let { LabelAdbCommandBuilder.decodeNewlines(it) } ?: ""

                        if (intent.getBooleanExtra(LabelAdbCommandBuilder.EXTRA_APPEND_MODEL, false)) {
                            body = DeviceQuickFields.appendLineIfMissing(body, DeviceQuickFields.deviceModel())
                        }
                        if (intent.getBooleanExtra(LabelAdbCommandBuilder.EXTRA_APPEND_OS, false)) {
                            body = DeviceQuickFields.appendLineIfMissing(body, DeviceQuickFields.androidVersion())
                        }
                        if (intent.getBooleanExtra(LabelAdbCommandBuilder.EXTRA_APPEND_IP, false)) {
                            DeviceQuickFields.lanIpAddress()?.let { ip ->
                                body = DeviceQuickFields.appendLineIfMissing(body, "IP: $ip")
                            }
                        }
                        if (intent.getBooleanExtra(LabelAdbCommandBuilder.EXTRA_APPEND_GAID, false)) {
                            val gaidRes = GaidProvider.fetchBlocking(appContext)
                            if (gaidRes is GaidProvider.Result.Success) {
                                body = DeviceQuickFields.appendLineIfMissing(body, gaidRes.gaid)
                            }
                        }

                        val color = if (intent.hasExtra(LabelAdbCommandBuilder.EXTRA_COLOR)) {
                            LabelColor.fromStorage(intent.getStringExtra(LabelAdbCommandBuilder.EXTRA_COLOR))
                        } else {
                            existing.color
                        }
                        val position = if (intent.hasExtra(LabelAdbCommandBuilder.EXTRA_POSITION)) {
                            LabelPosition.fromStorage(intent.getStringExtra(LabelAdbCommandBuilder.EXTRA_POSITION))
                        } else {
                            existing.position
                        }
                        val target = if (intent.hasExtra(LabelAdbCommandBuilder.EXTRA_TARGET)) {
                            WallpaperTarget.fromStorage(intent.getStringExtra(LabelAdbCommandBuilder.EXTRA_TARGET))
                        } else {
                            existing.wallpaperTarget
                        }
                        val applyWallpaper = intent.getBooleanExtra(
                            LabelAdbCommandBuilder.EXTRA_WALLPAPER,
                            existing.applyWallpaper
                        )
                        val showNotification = intent.getBooleanExtra(
                            LabelAdbCommandBuilder.EXTRA_NOTIFICATION,
                            existing.showNotification
                        )
                        val includeQr = intent.getBooleanExtra(
                            LabelAdbCommandBuilder.EXTRA_QR,
                            existing.includeQrCode
                        )

                        val config = LabelConfig(
                            title = title,
                            body = body,
                            color = color,
                            position = position,
                            wallpaperTarget = target,
                            applyWallpaper = applyWallpaper,
                            showNotification = showNotification,
                            includeQrCode = includeQr
                        ).sanitized()

                        if (config.hasContent()) {
                            LabelApplier.apply(appContext, config, persist = true)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }.start()
            }
        }
    }
}
