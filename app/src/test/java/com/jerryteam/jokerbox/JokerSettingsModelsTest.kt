package com.jerryteam.jokerbox

import com.jerryteam.jokerbox.settings.AppLanguage
import com.jerryteam.jokerbox.settings.DashboardLayout
import com.jerryteam.jokerbox.settings.JokerRecentTools
import com.jerryteam.jokerbox.settings.JokerSettingsFormatters
import com.jerryteam.jokerbox.settings.JokerSettingsState
import com.jerryteam.jokerbox.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JokerSettingsModelsTest {

    @Test
    fun themeMode_andLayout_roundTripAndFallback() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("unknown"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorage("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorage("dark"))

        assertEquals(DashboardLayout.TWO_COLUMNS, DashboardLayout.fromStorage(null))
        assertEquals(2, DashboardLayout.TWO_COLUMNS.columns)
        assertEquals(DashboardLayout.ONE_COLUMN, DashboardLayout.fromStorage("list_1"))
        assertEquals(1, DashboardLayout.ONE_COLUMN.columns)
    }

    @Test
    fun appLanguage_parsesTagsAccurately() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en-US"))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.fromTag("zh-CN"))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.fromTag("zh_CN"))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.fromTag("zh-TW"))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.fromTag("zh-Hant-TW"))
    }

    @Test
    fun formatters_formatBytesHexAndTimestamp() {
        assertEquals("0 B", JokerSettingsFormatters.formatBytes(0L))
        assertEquals("0 B", JokerSettingsFormatters.formatBytes(-10L))
        assertEquals("512 B", JokerSettingsFormatters.formatBytes(512L))
        assertEquals("1.00 KB", JokerSettingsFormatters.formatBytes(1024L))
        assertEquals("2.50 MB", JokerSettingsFormatters.formatBytes(2L * 1024L * 1024L + 512L * 1024L))

        assertEquals("0A:FF:10", JokerSettingsFormatters.formatColonHex(byteArrayOf(0x0A, 0xFF.toByte(), 0x10)))
        assertEquals("-", JokerSettingsFormatters.formatTimestamp(0L))
        assertTrue(JokerSettingsFormatters.formatTimestamp(1_700_000_000_000L).matches(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}")))
    }

    @Test
    fun recentTools_recordsDeduplicatesAndCapsOrder() {
        assertFalse(JokerSettingsState().dynamicColor)

        var list = emptyList<String>()
        list = JokerRecentTools.record(list, "nettest")
        list = JokerRecentTools.record(list, "devcodec")
        list = JokerRecentTools.record(list, "deviceinfo")
        list = JokerRecentTools.record(list, "nettest")
        assertEquals(listOf("nettest", "deviceinfo", "devcodec"), list)

        list = JokerRecentTools.record(list, "lanbridge")
        list = JokerRecentTools.record(list, "appinspector")
        assertEquals(listOf("appinspector", "lanbridge", "nettest", "deviceinfo"), list)

        val raw = JokerRecentTools.serialize(list)
        assertEquals(list, JokerRecentTools.parse(raw))
        assertEquals(emptyList<String>(), JokerRecentTools.parse("  "))
    }
}
