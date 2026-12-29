package com.jerryteam.appinspector

import com.jerryteam.appinspector.inspector.AppFilter
import com.jerryteam.appinspector.inspector.AppInspectorFormatters
import com.jerryteam.appinspector.inspector.AppSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.charset.StandardCharsets

class AppInspectorFormattersTest {

    @Test
    fun formatDigestHex_formatsUppercaseColonSeparated() {
        val bytes = byteArrayOf(0x00, 0x0A, 0x7F, 0x80.toByte(), 0xFF.toByte())
        assertEquals("00:0A:7F:80:FF", AppInspectorFormatters.formatDigestHex(bytes))
        assertEquals("", AppInspectorFormatters.formatDigestHex(byteArrayOf()))
    }

    @Test
    fun computeDigestHex_matchesKnownMd5Sha1Sha256Vectors() {
        val input = "hello".toByteArray(StandardCharsets.UTF_8)

        assertEquals(
            "5D:41:40:2A:BC:4B:2A:76:B9:71:9D:91:10:17:C5:92",
            AppInspectorFormatters.computeDigestHex(input, "MD5")
        )
        assertEquals(
            "AA:F4:C6:1D:DC:C5:E8:A2:DA:BE:DE:0F:3B:48:2C:D9:AE:A9:43:4D",
            AppInspectorFormatters.computeDigestHex(input, "SHA-1")
        )
        assertEquals(
            "2C:F2:4D:BA:5F:B0:A3:0E:26:E8:3B:2A:C5:B9:E2:9E:1B:16:1E:5C:1F:A7:42:5E:73:04:33:62:93:8B:98:24",
            AppInspectorFormatters.computeDigestHex(input, "SHA-256")
        )
    }

    @Test
    fun formatApkSize_formatsAllUnits() {
        assertEquals("0 B", AppInspectorFormatters.formatApkSize(-10L))
        assertEquals("0 B", AppInspectorFormatters.formatApkSize(0L))
        assertEquals("512 B", AppInspectorFormatters.formatApkSize(512L))
        assertEquals("1.5 KB", AppInspectorFormatters.formatApkSize(1536L))
        assertEquals("2.50 MB", AppInspectorFormatters.formatApkSize(2_621_440L))
        assertEquals("1.50 GB", AppInspectorFormatters.formatApkSize(1_610_612_736L))
    }

    @Test
    fun filterApps_filtersByCategoryAndQuery() {
        val sampleApps = listOf(
            sampleApp("com.jerryteam.appinspector", "App Inspector", isSystem = false),
            sampleApp("com.jerryteam.nettest", "NetTest", isSystem = false),
            sampleApp("com.android.settings", "Settings", isSystem = true),
            sampleApp("com.android.systemui", "System UI", isSystem = true)
        )

        assertEquals(4, AppInspectorFormatters.filterApps(sampleApps, "", AppFilter.ALL).size)
        assertEquals(2, AppInspectorFormatters.filterApps(sampleApps, "", AppFilter.USER).size)
        assertEquals(2, AppInspectorFormatters.filterApps(sampleApps, "", AppFilter.SYSTEM).size)

        val byName = AppInspectorFormatters.filterApps(sampleApps, "  inspector ", AppFilter.USER)
        assertEquals(listOf("com.jerryteam.appinspector"), byName.map { it.packageName })

        val byPkg = AppInspectorFormatters.filterApps(sampleApps, "COM.ANDROID.SET", AppFilter.SYSTEM)
        assertEquals(listOf("com.android.settings"), byPkg.map { it.packageName })

        val mismatchCategory = AppInspectorFormatters.filterApps(sampleApps, "Settings", AppFilter.USER)
        assertEquals(emptyList<AppSummary>(), mismatchCategory)
    }

    private fun sampleApp(pkg: String, name: String, isSystem: Boolean): AppSummary {
        return AppSummary(
            packageName = pkg,
            appName = name,
            versionName = "1.0.0",
            versionCode = 1000090L,
            isSystemApp = isSystem,
            apkSizeBytes = 1024L,
            lastUpdateTime = 0L,
            minSdk = 24,
            targetSdk = 36,
            sourceDir = "/data/app/$pkg/base.apk"
        )
    }
}
