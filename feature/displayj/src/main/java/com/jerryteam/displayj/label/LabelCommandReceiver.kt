package com.jerryteam.displayj.label

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Opt-in ADB batch-provisioning receiver for labeling test-farm devices from a host machine.
 * Must be enabled explicitly in DisplayJ's ADB Automation settings.
 */
class LabelCommandReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        if (!LabelStore.isAdbReceiverEnabled(appContext)) {
            if (isOrderedBroadcast) {
                setResult(
                    Activity.RESULT_CANCELED,
                    "ADB label receiver is disabled in Device Label settings",
                    null
                )
            }
            return
        }

        when (intent.action) {
            LabelAdbCommandBuilder.ACTION_CLEAR_LABEL -> {
                LabelNotifier.cancel(appContext)
                LabelStore.clear(appContext)
                if (isOrderedBroadcast) {
                    setResult(Activity.RESULT_OK, "Label cleared", null)
                }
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

                        if (!config.hasContent()) {
                            pendingResult.setResult(Activity.RESULT_CANCELED, "Label content is empty", null)
                        } else {
                            when (val res = LabelApplier.apply(appContext, config, persist = true)) {
                                is LabelApplier.ApplyResult.Success -> {
                                    val summary = buildString {
                                        append("wallpaper=").append(res.wallpaperApplied)
                                        append(",notification=").append(res.notificationShown)
                                        if (res.wallpaperError != null) {
                                            append(",wallpaperError=").append(res.wallpaperError)
                                        }
                                    }
                                    pendingResult.setResult(Activity.RESULT_OK, summary, null)
                                }
                                is LabelApplier.ApplyResult.Failure -> {
                                    pendingResult.setResult(Activity.RESULT_CANCELED, res.message, null)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        pendingResult.setResult(
                            Activity.RESULT_CANCELED,
                            e.message ?: e.javaClass.simpleName,
                            null
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }.start()
            }
        }
    }
}
