package com.jerryteam.deviceinfo

import com.jerryteam.deviceinfo.collector.NetworkLocaleCollector
import com.jerryteam.deviceinfo.model.DeviceInfoFormatter
import com.jerryteam.deviceinfo.model.DeviceInfoItem
import com.jerryteam.deviceinfo.model.DeviceInfoSection
import com.jerryteam.deviceinfo.model.DeviceInfoSnapshot
import com.jerryteam.deviceinfo.model.DurationUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceInfoModelsTest {

    @Test
    fun formatUtcOffset_handlesWholeAndFractionalOffsets() {
        assertEquals("UTC+0", NetworkLocaleCollector.formatUtcOffset(0))
        assertEquals("UTC+8", NetworkLocaleCollector.formatUtcOffset(8 * 3_600_000))
        assertEquals("UTC-5", NetworkLocaleCollector.formatUtcOffset(-5 * 3_600_000))
        assertEquals("UTC+05:30", NetworkLocaleCollector.formatUtcOffset((5 * 60 + 30) * 60_000))
        assertEquals("UTC+05:45", NetworkLocaleCollector.formatUtcOffset((5 * 60 + 45) * 60_000))
        assertEquals("UTC-03:30", NetworkLocaleCollector.formatUtcOffset(-(3 * 60 + 30) * 60_000))
    }

    @Test
    fun formatBytes_handlesUnitsAndNegative() {
        assertEquals("Unknown", DeviceInfoFormatter.formatBytes(-1L))
        assertEquals("未知", DeviceInfoFormatter.formatBytes(-1L, "未知"))
        assertEquals("512 B", DeviceInfoFormatter.formatBytes(512L))
        assertEquals("1.00 KB", DeviceInfoFormatter.formatBytes(1024L))
        assertEquals("1.50 MB", DeviceInfoFormatter.formatBytes(1024L * 1024L + 512L * 1024L))
        assertEquals("2.00 GB", DeviceInfoFormatter.formatBytes(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun formatDuration_handlesDefaultEnglishAndLocalizedUnits() {
        assertEquals("Unknown", DeviceInfoFormatter.formatDuration(-5L))
        assertEquals("45s", DeviceInfoFormatter.formatDuration(45_000L))
        assertEquals("2m 5s", DeviceInfoFormatter.formatDuration(125_000L))
        assertEquals("1d 2h 3m 4s", DeviceInfoFormatter.formatDuration((86_400L + 7_200L + 180L + 4L) * 1000L))

        val zhUnits = DurationUnits(day = "天", hour = "小时", minute = "分", second = "秒", unknown = "未知")
        assertEquals("未知", DeviceInfoFormatter.formatDuration(-1L, zhUnits))
        assertEquals("1天 2小时 3分 4秒", DeviceInfoFormatter.formatDuration((86_400L + 7_200L + 180L + 4L) * 1000L, zhUnits))
    }

    @Test
    fun snapshot_filterAndPlainTextWork() {
        val snapshot = DeviceInfoSnapshot(
            sections = listOf(
                DeviceInfoSection(
                    id = "sys",
                    title = "System & Hardware",
                    items = listOf(
                        DeviceInfoItem("Model", "Pixel 9"),
                        DeviceInfoItem("Android Version", "15")
                    )
                ),
                DeviceInfoSection(
                    id = "id",
                    title = "Device Identifiers",
                    items = listOf(
                        DeviceInfoItem("GAID", "1234-5678")
                    )
                )
            ),
            collectedAtMillis = 0L
        )

        val matched = snapshot.filter("gaid")
        assertEquals(1, matched.size)
        assertEquals("id", matched.first().id)
        assertEquals(1, matched.first().items.size)

        val empty = snapshot.filter("nonexistent")
        assertTrue(empty.isEmpty())

        val text = snapshot.toPlainText()
        assertTrue(text.contains("[System & Hardware]"))
        assertTrue(text.contains("Model: Pixel 9"))
        assertTrue(text.contains("GAID: 1234-5678"))
    }
}
