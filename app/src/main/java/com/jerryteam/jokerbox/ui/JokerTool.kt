package com.jerryteam.jokerbox.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jerryteam.jokerbox.R
import java.util.Locale

enum class ToolCategory(@get:StringRes val labelRes: Int) {
    ALL(R.string.joker_category_all),
    DEVICE(R.string.joker_category_device),
    NETWORK(R.string.joker_category_network),
    DEBUG(R.string.joker_category_debug)
}

enum class JokerTool(
    val id: String,
    @get:StringRes val titleRes: Int,
    @get:StringRes val descRes: Int,
    @get:DrawableRes val iconRes: Int,
    val category: ToolCategory,
    val keywords: String
) {
    DISPLAYJ(
        id = "displayj",
        titleRes = R.string.joker_tool_displayj_title,
        descRes = R.string.joker_tool_displayj_desc,
        iconRes = com.jerryteam.displayj.R.drawable.ic_displayj,
        category = ToolCategory.DEBUG,
        keywords = "displayj wallpaper label notification gaid"
    ),
    DEVICE_INFO(
        id = "deviceinfo",
        titleRes = R.string.joker_tool_deviceinfo_title,
        descRes = R.string.joker_tool_deviceinfo_desc,
        iconRes = com.jerryteam.deviceinfo.R.drawable.ic_deviceinfo,
        category = ToolCategory.DEVICE,
        keywords = "deviceinfo hardware cpu ram battery storage gaid android id"
    ),
    NET_TEST(
        id = "nettest",
        titleRes = R.string.joker_tool_nettest_title,
        descRes = R.string.joker_tool_nettest_desc,
        iconRes = com.jerryteam.nettest.R.drawable.ic_nettest,
        category = ToolCategory.NETWORK,
        keywords = "nettest network ping tcp http dns ip speed"
    ),
    APP_INSPECTOR(
        id = "appinspector",
        titleRes = R.string.joker_tool_appinspector_title,
        descRes = R.string.joker_tool_appinspector_desc,
        iconRes = com.jerryteam.appinspector.R.drawable.ic_appinspector,
        category = ToolCategory.DEBUG,
        keywords = "appinspector apk package sha1 sha256 md5 signature certificate"
    ),
    INTENT_LAB(
        id = "intentlab",
        titleRes = R.string.joker_tool_intentlab_title,
        descRes = R.string.joker_tool_intentlab_desc,
        iconRes = com.jerryteam.intentlab.R.drawable.ic_intentlab,
        category = ToolCategory.DEBUG,
        keywords = "intentlab deeplink scheme uri adb am start activity"
    ),
    SCREEN_TEST(
        id = "screentest",
        titleRes = R.string.joker_tool_screentest_title,
        descRes = R.string.joker_tool_screentest_desc,
        iconRes = com.jerryteam.screentest.R.drawable.ic_screentest,
        category = ToolCategory.DEVICE,
        keywords = "screentest display pixel color multitouch fps refresh cutout insets"
    ),
    STRESS_TEST(
        id = "stresstest",
        titleRes = R.string.joker_tool_stresstest_title,
        descRes = R.string.joker_tool_stresstest_desc,
        iconRes = com.jerryteam.stresstest.R.drawable.ic_stresstest,
        category = ToolCategory.DEVICE,
        keywords = "stresstest keepawake screen ram memory storage cache oom"
    ),
    SENSOR_LAB(
        id = "sensorlab",
        titleRes = R.string.joker_tool_sensorlab_title,
        descRes = R.string.joker_tool_sensorlab_desc,
        iconRes = com.jerryteam.sensorlab.R.drawable.ic_sensorlab,
        category = ToolCategory.DEVICE,
        keywords = "sensorlab gyro accelerometer compass level gps gnss satellite"
    ),
    LAN_BRIDGE(
        id = "lanbridge",
        titleRes = R.string.joker_tool_lanbridge_title,
        descRes = R.string.joker_tool_lanbridge_desc,
        iconRes = com.jerryteam.lanbridge.R.drawable.ic_lanbridge,
        category = ToolCategory.NETWORK,
        keywords = "lanbridge wifi http server transfer clipboard file share"
    ),
    NOTIF_LOG(
        id = "notiflog",
        titleRes = R.string.joker_tool_notiflog_title,
        descRes = R.string.joker_tool_notiflog_desc,
        iconRes = com.jerryteam.notiflog.R.drawable.ic_notiflog,
        category = ToolCategory.DEBUG,
        keywords = "notiflog notification listener push history log export"
    ),
    DEV_CODEC(
        id = "devcodec",
        titleRes = R.string.joker_tool_devcodec_title,
        descRes = R.string.joker_tool_devcodec_desc,
        iconRes = com.jerryteam.devcodec.R.drawable.ic_devcodec,
        category = ToolCategory.DEBUG,
        keywords = "devcodec base64 url hash md5 sha256 jwt timestamp uuid json"
    ),
    MEDIA_LAB(
        id = "medialab",
        titleRes = R.string.joker_tool_medialab_title,
        descRes = R.string.joker_tool_medialab_desc,
        iconRes = com.jerryteam.medialab.R.drawable.ic_medialab,
        category = ToolCategory.DEVICE,
        keywords = "medialab codec h264 hevc av1 vp9 drm widevine l1 l3 hdr camera2"
    ),
    AUDIO_TEST(
        id = "audiotest",
        titleRes = R.string.joker_tool_audiotest_title,
        descRes = R.string.joker_tool_audiotest_desc,
        iconRes = com.jerryteam.audiotest.R.drawable.ic_audiotest,
        category = ToolCategory.DEVICE,
        keywords = "audiotest speaker stereo left right earpiece haptics vibrate mic db loopback"
    ),
    LAN_SCAN(
        id = "lanscan",
        titleRes = R.string.joker_tool_lanscan_title,
        descRes = R.string.joker_tool_lanscan_desc,
        iconRes = com.jerryteam.lanscan.R.drawable.ic_lanscan,
        category = ToolCategory.NETWORK,
        keywords = "lanscan subnet scan hosts port 5555 adb mdns bonjour nsd"
    ),
    WEBVIEW_LAB(
        id = "webviewlab",
        titleRes = R.string.joker_tool_webviewlab_title,
        descRes = R.string.joker_tool_webviewlab_desc,
        iconRes = com.jerryteam.webviewlab.R.drawable.ic_webviewlab,
        category = ToolCategory.DEBUG,
        keywords = "webviewlab webview h5 hybrid browser useragent ua cookie console js repl"
    ),
    REGEX_DIFF(
        id = "regexdiff",
        titleRes = R.string.joker_tool_regexdiff_title,
        descRes = R.string.joker_tool_regexdiff_desc,
        iconRes = com.jerryteam.regexdiff.R.drawable.ic_regexdiff,
        category = ToolCategory.DEBUG,
        keywords = "regexdiff regex regexp pattern match group diff compare text json"
    ),
    FILE_HASH(
        id = "filehash",
        titleRes = R.string.joker_tool_filehash_title,
        descRes = R.string.joker_tool_filehash_desc,
        iconRes = com.jerryteam.filehash.R.drawable.ic_filehash,
        category = ToolCategory.DEBUG,
        keywords = "filehash file hash checksum md5 sha1 sha256 sha512 apk cert hex saf"
    ),
    TEST_DATA(
        id = "testdata",
        titleRes = R.string.joker_tool_testdata_title,
        descRes = R.string.joker_tool_testdata_desc,
        iconRes = com.jerryteam.testdata.R.drawable.ic_testdata,
        category = ToolCategory.DEBUG,
        keywords = "testdata boundary string emoji rtl xss sql mock email password snippet vault"
    ),
    QR_BOX(
        id = "qrbox",
        titleRes = R.string.joker_tool_qrbox_title,
        descRes = R.string.joker_tool_qrbox_desc,
        iconRes = com.jerryteam.qrbox.R.drawable.ic_qrbox,
        category = ToolCategory.DEBUG,
        keywords = "qrbox qr qrcode wifi mecard deeplink uri share png parser"
    );

    companion object {
        fun byId(id: String): JokerTool? = entries.firstOrNull { it.id == id }

        fun filter(
            query: String,
            titleOf: (JokerTool) -> String,
            descOf: (JokerTool) -> String,
            category: ToolCategory = ToolCategory.ALL
        ): List<JokerTool> {
            val base = if (category == ToolCategory.ALL) {
                entries
            } else {
                entries.filter { it.category == category }
            }
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return base
            val lower = trimmed.lowercase(Locale.ROOT)
            return base.filter { tool ->
                titleOf(tool).lowercase(Locale.ROOT).contains(lower) ||
                    descOf(tool).lowercase(Locale.ROOT).contains(lower) ||
                    tool.keywords.contains(lower)
            }
        }
    }
}
