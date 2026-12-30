package com.jerryteam.displayj.label

import java.util.Locale

enum class LabelColor(
    val storageValue: String,
    val argbHex: Int
) {
    CHARCOAL("charcoal", 0xFF1A1A1A.toInt()),
    INDIGO("indigo", 0xFF343AB8.toInt()),
    EMERALD("emerald", 0xFF0D6E4E.toInt()),
    AMBER("amber", 0xFFB45309.toInt()),
    CORAL("coral", 0xFFBE123C.toInt()),
    SLATE("slate", 0xFF0F172A.toInt());

    companion object {
        fun fromStorage(value: String?): LabelColor {
            val normalized = value?.trim()?.lowercase(Locale.ROOT) ?: return CHARCOAL
            return entries.firstOrNull { it.storageValue == normalized } ?: CHARCOAL
        }
    }
}

enum class LabelPosition(val storageValue: String) {
    TOP("top"),
    CENTER("center"),
    BOTTOM("bottom");

    companion object {
        fun fromStorage(value: String?): LabelPosition {
            val normalized = value?.trim()?.lowercase(Locale.ROOT) ?: return CENTER
            return entries.firstOrNull { it.storageValue == normalized } ?: CENTER
        }
    }
}

enum class WallpaperTarget(val storageValue: String) {
    HOME_AND_LOCK("both"),
    LOCK_ONLY("lock"),
    HOME_ONLY("home");

    companion object {
        fun fromStorage(value: String?): WallpaperTarget {
            val normalized = value?.trim()?.lowercase(Locale.ROOT) ?: return HOME_AND_LOCK
            return entries.firstOrNull { it.storageValue == normalized } ?: HOME_AND_LOCK
        }
    }
}

data class LabelConfig(
    val title: String = "",
    val body: String = "",
    val color: LabelColor = LabelColor.CHARCOAL,
    val position: LabelPosition = LabelPosition.CENTER,
    val wallpaperTarget: WallpaperTarget = WallpaperTarget.HOME_AND_LOCK,
    val applyWallpaper: Boolean = true,
    val showNotification: Boolean = true,
    val includeQrCode: Boolean = false
) {
    fun hasContent(): Boolean = title.isNotBlank() || body.isNotBlank()

    fun fullText(): String = buildString {
        val t = title.trim()
        val b = body.trim()
        if (t.isNotEmpty()) append(t)
        if (t.isNotEmpty() && b.isNotEmpty()) append('\n')
        if (b.isNotEmpty()) append(b)
    }

    fun extractGaid(): String? = UUID_REGEX.find(fullText())?.value

    fun sanitized(): LabelConfig = copy(
        title = title.trim().take(MAX_TITLE_LENGTH),
        body = body.trim().take(MAX_BODY_LENGTH)
    )

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_BODY_LENGTH = 800
        private val UUID_REGEX = Regex(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"
        )
    }
}

object LabelAdbCommandBuilder {
    const val ACTION_SET_LABEL = "com.jerryteam.jokerbox.ACTION_SET_LABEL"
    const val ACTION_CLEAR_LABEL = "com.jerryteam.jokerbox.ACTION_CLEAR_LABEL"

    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"
    const val EXTRA_TEXT = "text"
    const val EXTRA_COLOR = "color"
    const val EXTRA_POSITION = "position"
    const val EXTRA_TARGET = "target"
    const val EXTRA_WALLPAPER = "wallpaper"
    const val EXTRA_NOTIFICATION = "notification"
    const val EXTRA_QR = "qr"
    const val EXTRA_APPEND_MODEL = "append_model"
    const val EXTRA_APPEND_OS = "append_os"
    const val EXTRA_APPEND_IP = "append_ip"
    const val EXTRA_APPEND_GAID = "append_gaid"

    fun decodeNewlines(raw: String): String = raw.replace("\\n", "\n")

    fun buildSetCommand(packageName: String, config: LabelConfig): String {
        val clean = config.sanitized()
        val remoteParts = mutableListOf(
            "am broadcast",
            "-p $packageName",
            "-a $ACTION_SET_LABEL"
        )
        if (clean.title.isNotEmpty()) {
            remoteParts += "--es $EXTRA_TITLE ${remoteSingleQuote(encodeNewlines(clean.title))}"
        }
        if (clean.body.isNotEmpty()) {
            remoteParts += "--es $EXTRA_BODY ${remoteSingleQuote(encodeNewlines(clean.body))}"
        }
        if (!clean.hasContent()) {
            remoteParts += "--es $EXTRA_TITLE ${remoteSingleQuote("QA-01")}"
            remoteParts += "--ez $EXTRA_APPEND_MODEL true"
            remoteParts += "--ez $EXTRA_APPEND_OS true"
            remoteParts += "--ez $EXTRA_APPEND_GAID true"
        }
        remoteParts += "--es $EXTRA_COLOR ${clean.color.storageValue}"
        remoteParts += "--es $EXTRA_POSITION ${clean.position.storageValue}"
        remoteParts += "--es $EXTRA_TARGET ${clean.wallpaperTarget.storageValue}"
        remoteParts += "--ez $EXTRA_WALLPAPER ${clean.applyWallpaper}"
        remoteParts += "--ez $EXTRA_NOTIFICATION ${clean.showNotification}"
        remoteParts += "--ez $EXTRA_QR ${clean.includeQrCode}"
        val remoteCmd = remoteParts.joinToString(" ")
        return "adb shell \"${escapeForHostDoubleQuotes(remoteCmd)}\""
    }

    fun buildClearCommand(packageName: String): String =
        "adb shell \"am broadcast -p $packageName -a $ACTION_CLEAR_LABEL\""

    private fun encodeNewlines(value: String): String =
        value.replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\\n")

    private fun remoteSingleQuote(value: String): String {
        val escaped = value.replace("'", "'\\''")
        return "'$escaped'"
    }

    private fun escapeForHostDoubleQuotes(value: String): String =
        value
            .replace("\"", "\\\"")
            .replace("$", "\\$")
            .replace("`", "\\`")
}
