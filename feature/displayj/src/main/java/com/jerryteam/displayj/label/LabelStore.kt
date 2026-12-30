package com.jerryteam.displayj.label

import android.content.Context

/**
 * Persists the last-applied [LabelConfig] so it can be restored in the UI and after reboot.
 * Backward-compatible with legacy single-field `label_text` storage.
 */
object LabelStore {

    private const val PREFS_NAME = "device_label_prefs"
    private const val KEY_LABEL_TEXT = "label_text"
    private const val KEY_TITLE = "label_title"
    private const val KEY_BODY = "label_body"
    private const val KEY_COLOR = "label_color"
    private const val KEY_POSITION = "label_position"
    private const val KEY_TARGET = "label_target"
    private const val KEY_APPLY_WALLPAPER = "label_apply_wallpaper"
    private const val KEY_SHOW_NOTIFICATION = "label_show_notification"
    private const val KEY_INCLUDE_QR = "label_include_qr"
    private const val KEY_CONFIG_SAVED = "label_config_saved"
    private const val KEY_ADB_RECEIVER_ENABLED = "adb_receiver_enabled"

    fun isAdbReceiverEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ADB_RECEIVER_ENABLED, false)

    fun setAdbReceiverEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ADB_RECEIVER_ENABLED, enabled).apply()
    }

    fun saveConfig(context: Context, config: LabelConfig) {
        val clean = config.sanitized()
        prefs(context).edit()
            .putBoolean(KEY_CONFIG_SAVED, true)
            .putString(KEY_TITLE, clean.title)
            .putString(KEY_BODY, clean.body)
            .putString(KEY_LABEL_TEXT, clean.fullText())
            .putString(KEY_COLOR, clean.color.storageValue)
            .putString(KEY_POSITION, clean.position.storageValue)
            .putString(KEY_TARGET, clean.wallpaperTarget.storageValue)
            .putBoolean(KEY_APPLY_WALLPAPER, clean.applyWallpaper)
            .putBoolean(KEY_SHOW_NOTIFICATION, clean.showNotification)
            .putBoolean(KEY_INCLUDE_QR, clean.includeQrCode)
            .apply()
    }

    fun loadConfig(context: Context): LabelConfig? {
        val p = prefs(context)
        if (!p.getBoolean(KEY_CONFIG_SAVED, false)) {
            val legacy = p.getString(KEY_LABEL_TEXT, null)?.takeIf { it.isNotBlank() } ?: return null
            val lines = legacy.lines()
            return if (lines.size == 1) {
                LabelConfig(title = lines.first())
            } else {
                LabelConfig(title = lines.first(), body = lines.drop(1).joinToString("\n"))
            }
        }
        val config = LabelConfig(
            title = p.getString(KEY_TITLE, "").orEmpty(),
            body = p.getString(KEY_BODY, "").orEmpty(),
            color = LabelColor.fromStorage(p.getString(KEY_COLOR, null)),
            position = LabelPosition.fromStorage(p.getString(KEY_POSITION, null)),
            wallpaperTarget = WallpaperTarget.fromStorage(p.getString(KEY_TARGET, null)),
            applyWallpaper = p.getBoolean(KEY_APPLY_WALLPAPER, true),
            showNotification = p.getBoolean(KEY_SHOW_NOTIFICATION, true),
            includeQrCode = p.getBoolean(KEY_INCLUDE_QR, false)
        )
        return config.takeIf { it.hasContent() }
    }

    fun clear(context: Context) {
        prefs(context).edit()
            .remove(KEY_CONFIG_SAVED)
            .remove(KEY_LABEL_TEXT)
            .remove(KEY_TITLE)
            .remove(KEY_BODY)
            .remove(KEY_COLOR)
            .remove(KEY_POSITION)
            .remove(KEY_TARGET)
            .remove(KEY_APPLY_WALLPAPER)
            .remove(KEY_SHOW_NOTIFICATION)
            .remove(KEY_INCLUDE_QR)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
