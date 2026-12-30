package com.jerryteam.displayj

import com.jerryteam.displayj.label.DeviceQuickFields
import com.jerryteam.displayj.label.LabelAdbCommandBuilder
import com.jerryteam.displayj.label.LabelColor
import com.jerryteam.displayj.label.LabelConfig
import com.jerryteam.displayj.label.LabelImageGenerator
import com.jerryteam.displayj.label.LabelPosition
import com.jerryteam.displayj.label.QrCodeGenerator
import com.jerryteam.displayj.label.WallpaperTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayJLabelTest {

    @Test
    fun labelConfig_formatsExtractsGaidAndRoundTripsEnums() {
        val gaid = "38400000-8cf0-11bd-b23e-10b96e40000d"
        val cfg = LabelConfig(
            title = "  QA-07  ",
            body = "Pixel 8\n$gaid  ",
            color = LabelColor.fromStorage("INDIGO"),
            position = LabelPosition.fromStorage("bottom"),
            wallpaperTarget = WallpaperTarget.fromStorage("lock")
        )
        assertTrue(cfg.hasContent())
        assertEquals("QA-07\nPixel 8\n$gaid", cfg.fullText())
        assertEquals(gaid, cfg.extractGaid())
        assertEquals(LabelColor.INDIGO, cfg.color)
        assertEquals(LabelPosition.BOTTOM, cfg.position)
        assertEquals(WallpaperTarget.LOCK_ONLY, cfg.wallpaperTarget)

        assertEquals(LabelColor.CHARCOAL, LabelColor.fromStorage("invalid"))
        assertEquals(LabelPosition.CENTER, LabelPosition.fromStorage(null))
        assertEquals(WallpaperTarget.HOME_AND_LOCK, WallpaperTarget.fromStorage(""))
        assertNull(LabelConfig(title = "QA-01").extractGaid())
        assertFalse(LabelConfig(title = "   ", body = "\n").hasContent())
    }

    @Test
    fun quickFields_appendsWithoutDuplicates() {
        var text = ""
        text = DeviceQuickFields.appendLineIfMissing(text, "Google Pixel 8")
        assertEquals("Google Pixel 8", text)

        text = DeviceQuickFields.appendLineIfMissing(text, "google pixel 8")
        assertEquals("Google Pixel 8", text)

        text = DeviceQuickFields.appendLineIfMissing(text, "Android 15 (API 35)")
        assertEquals("Google Pixel 8\nAndroid 15 (API 35)", text)
    }

    @Test
    fun adbCommandBuilder_buildsValidSetAndClearCommands() {
        val cfg = LabelConfig(
            title = "QA-12",
            body = "Pixel 8\nAndroid 15 (API 35)\nOwner: QA",
            color = LabelColor.EMERALD,
            position = LabelPosition.BOTTOM,
            wallpaperTarget = WallpaperTarget.LOCK_ONLY,
            applyWallpaper = true,
            showNotification = true,
            includeQrCode = true
        )
        val cmd = LabelAdbCommandBuilder.buildSetCommand("com.jerryteam.jokerbox", cfg)
        assertTrue(cmd.startsWith("adb shell \"am broadcast -p com.jerryteam.jokerbox -a com.jerryteam.jokerbox.ACTION_SET_LABEL"))
        assertTrue(cmd.endsWith("\""))
        assertTrue(cmd.contains("--es title 'QA-12'"))
        assertTrue(cmd.contains("--es body 'Pixel 8\\nAndroid 15 (API 35)\\nOwner: QA'"))
        assertTrue(cmd.contains("--es color emerald"))
        assertTrue(cmd.contains("--es position bottom"))
        assertTrue(cmd.contains("--es target lock"))
        assertTrue(cmd.contains("--ez qr true"))
        assertEquals("a\nb", LabelAdbCommandBuilder.decodeNewlines("a\\nb"))

        val clearCmd = LabelAdbCommandBuilder.buildClearCommand("com.jerryteam.jokerbox")
        assertEquals(
            "adb shell \"am broadcast -p com.jerryteam.jokerbox -a com.jerryteam.jokerbox.ACTION_CLEAR_LABEL\"",
            clearCmd
        )
    }

    @Test
    fun qrCodeGenerator_producesValidIsoStructureAcrossVersions() {
        // Verify ISO/IEC 18004 Table C.1 format bits for ECC Level M
        assertEquals(0x5412, QrCodeGenerator.computeFormatBitsLevelM(0))
        assertEquals(0x5125, QrCodeGenerator.computeFormatBitsLevelM(1))

        assertNull(QrCodeGenerator.encode("   "))

        // Short payload -> Version 1 (21x21)
        val v1 = QrCodeGenerator.encode("QA-01")
        assertNotNull(v1)
        assertEquals(21, v1!!.size)
        // Top-left finder center & border
        assertTrue(v1.get(0, 0))
        assertTrue(v1.get(3, 3))
        assertFalse(v1.get(1, 1))
        // Dark module at (8, size - 8)
        assertTrue(v1.get(8, v1.size - 8))
        // Top-right & bottom-left finder centers
        assertTrue(v1.get(v1.size - 4, 3))
        assertTrue(v1.get(3, v1.size - 4))

        // Medium payload (typical device label + GAID)
        val medium = QrCodeGenerator.encode("QA-07\nGoogle Pixel 8\n38400000-8cf0-11bd-b23e-10b96e40000d")
        assertNotNull(medium)
        assertTrue(medium!!.size >= 29)
        assertTrue(medium.get(8, medium.size - 8))

        // Oversized UTF-8 payload truncates safely to Version 10 (57x57) without throwing
        val huge = QrCodeGenerator.encode("测试设备标签-".repeat(60))
        assertNotNull(huge)
        assertEquals(57, huge!!.size)
    }

    @Test
    fun shrinkLoopCondition_terminatesWhenOnlyOneFieldPresent() {
        val minSize = 25f
        // Body-only at minSize must NOT keep looping just because unused titleSize > minSize
        assertFalse(
            LabelImageGenerator.shouldContinueShrinking(
                hasTitle = false,
                titleSize = 150f,
                hasBody = true,
                bodySize = minSize,
                minTextSize = minSize
            )
        )
        // Title-only at minSize must NOT keep looping just because unused bodySize > minSize
        assertFalse(
            LabelImageGenerator.shouldContinueShrinking(
                hasTitle = true,
                titleSize = minSize,
                hasBody = false,
                bodySize = 90f,
                minTextSize = minSize
            )
        )
        assertTrue(
            LabelImageGenerator.shouldContinueShrinking(
                hasTitle = false,
                titleSize = 150f,
                hasBody = true,
                bodySize = 40f,
                minTextSize = minSize
            )
        )
    }
}
