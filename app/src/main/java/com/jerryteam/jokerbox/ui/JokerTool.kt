package com.jerryteam.jokerbox.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jerryteam.jokerbox.R
import java.util.Locale

enum class JokerTool(
    val id: String,
    @get:StringRes val titleRes: Int,
    @get:StringRes val descRes: Int,
    @get:DrawableRes val iconRes: Int,
    val keywords: String
) {
    DISPLAYJ(
        id = "displayj",
        titleRes = R.string.joker_tool_displayj_title,
        descRes = R.string.joker_tool_displayj_desc,
        iconRes = com.jerryteam.displayj.R.drawable.ic_displayj,
        keywords = "displayj wallpaper label notification gaid"
    ),
    DEVICE_INFO(
        id = "deviceinfo",
        titleRes = R.string.joker_tool_deviceinfo_title,
        descRes = R.string.joker_tool_deviceinfo_desc,
        iconRes = com.jerryteam.deviceinfo.R.drawable.ic_deviceinfo,
        keywords = "deviceinfo hardware cpu ram battery storage gaid android id"
    ),
    NET_TEST(
        id = "nettest",
        titleRes = R.string.joker_tool_nettest_title,
        descRes = R.string.joker_tool_nettest_desc,
        iconRes = com.jerryteam.nettest.R.drawable.ic_nettest,
        keywords = "nettest network ping tcp http dns ip speed"
    ),
    APP_INSPECTOR(
        id = "appinspector",
        titleRes = R.string.joker_tool_appinspector_title,
        descRes = R.string.joker_tool_appinspector_desc,
        iconRes = com.jerryteam.appinspector.R.drawable.ic_appinspector,
        keywords = "appinspector apk package sha1 sha256 md5 signature certificate"
    ),
    INTENT_LAB(
        id = "intentlab",
        titleRes = R.string.joker_tool_intentlab_title,
        descRes = R.string.joker_tool_intentlab_desc,
        iconRes = com.jerryteam.intentlab.R.drawable.ic_intentlab,
        keywords = "intentlab deeplink scheme uri adb am start activity"
    ),
    SCREEN_TEST(
        id = "screentest",
        titleRes = R.string.joker_tool_screentest_title,
        descRes = R.string.joker_tool_screentest_desc,
        iconRes = com.jerryteam.screentest.R.drawable.ic_screentest,
        keywords = "screentest display pixel color multitouch fps refresh cutout insets"
    ),
    STRESS_TEST(
        id = "stresstest",
        titleRes = R.string.joker_tool_stresstest_title,
        descRes = R.string.joker_tool_stresstest_desc,
        iconRes = com.jerryteam.stresstest.R.drawable.ic_stresstest,
        keywords = "stresstest keepawake screen ram memory storage cache oom"
    ),
    SENSOR_LAB(
        id = "sensorlab",
        titleRes = R.string.joker_tool_sensorlab_title,
        descRes = R.string.joker_tool_sensorlab_desc,
        iconRes = com.jerryteam.sensorlab.R.drawable.ic_sensorlab,
        keywords = "sensorlab gyro accelerometer compass level gps gnss satellite"
    ),
    LAN_BRIDGE(
        id = "lanbridge",
        titleRes = R.string.joker_tool_lanbridge_title,
        descRes = R.string.joker_tool_lanbridge_desc,
        iconRes = com.jerryteam.lanbridge.R.drawable.ic_lanbridge,
        keywords = "lanbridge wifi http server transfer clipboard file share"
    ),
    NOTIF_LOG(
        id = "notiflog",
        titleRes = R.string.joker_tool_notiflog_title,
        descRes = R.string.joker_tool_notiflog_desc,
        iconRes = com.jerryteam.notiflog.R.drawable.ic_notiflog,
        keywords = "notiflog notification listener push history log export"
    ),
    DEV_CODEC(
        id = "devcodec",
        titleRes = R.string.joker_tool_devcodec_title,
        descRes = R.string.joker_tool_devcodec_desc,
        iconRes = com.jerryteam.devcodec.R.drawable.ic_devcodec,
        keywords = "devcodec base64 url hash md5 sha256 jwt timestamp uuid json"
    );

    companion object {
        fun filter(
            query: String,
            titleOf: (JokerTool) -> String,
            descOf: (JokerTool) -> String
        ): List<JokerTool> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return entries
            val lower = trimmed.lowercase(Locale.ROOT)
            return entries.filter { tool ->
                titleOf(tool).lowercase(Locale.ROOT).contains(lower) ||
                    descOf(tool).lowercase(Locale.ROOT).contains(lower) ||
                    tool.keywords.contains(lower)
            }
        }
    }
}
