package com.jerryteam.jokerbox

import com.jerryteam.jokerbox.ui.JokerTool
import com.jerryteam.jokerbox.ui.ToolCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JokerToolRegistryTest {

    @Test
    fun registry_containsAllNineteenFeatureModules() {
        assertEquals(19, JokerTool.entries.size)
        assertEquals(19, JokerTool.entries.map { it.id }.distinct().size)
    }

    @Test
    fun filter_matchesByTitleDescriptionAndKeywords() {
        val all = JokerTool.filter("", { it.name }, { "" })
        assertEquals(19, all.size)

        val jwtMatches = JokerTool.filter("jwt", { it.name }, { "" })
        assertEquals(listOf(JokerTool.DEV_CODEC), jwtMatches)

        val pingMatches = JokerTool.filter("PING", { it.name }, { "" })
        assertEquals(listOf(JokerTool.NET_TEST), pingMatches)

        val drmMatches = JokerTool.filter("widevine", { it.name }, { "" })
        assertEquals(listOf(JokerTool.MEDIA_LAB), drmMatches)

        val mdnsMatches = JokerTool.filter("mdns", { it.name }, { "" })
        assertEquals(listOf(JokerTool.LAN_SCAN), mdnsMatches)

        val localizedMatches = JokerTool.filter(
            query = "签名",
            titleOf = { if (it == JokerTool.APP_INSPECTOR) "应用分析" else it.name },
            descOf = { if (it == JokerTool.APP_INSPECTOR) "SHA-256 签名指纹" else "" }
        )
        assertEquals(listOf(JokerTool.APP_INSPECTOR), localizedMatches)

        val none = JokerTool.filter("nonexistent-xyz", { it.name }, { "" })
        assertTrue(none.isEmpty())
    }

    @Test
    fun filter_respectsCategoriesAndById() {
        val network = JokerTool.filter("", { it.name }, { "" }, ToolCategory.NETWORK)
        assertEquals(listOf(JokerTool.NET_TEST, JokerTool.LAN_BRIDGE, JokerTool.LAN_SCAN), network)

        val device = JokerTool.filter("", { it.name }, { "" }, ToolCategory.DEVICE)
        assertEquals(6, device.size)

        val debug = JokerTool.filter("", { it.name }, { "" }, ToolCategory.DEBUG)
        assertEquals(10, debug.size)

        assertEquals(19, network.size + device.size + debug.size)

        val crossFiltered = JokerTool.filter("jwt", { it.name }, { "" }, ToolCategory.NETWORK)
        assertTrue(crossFiltered.isEmpty())

        assertEquals(JokerTool.DEV_CODEC, JokerTool.byId("devcodec"))
        assertEquals(JokerTool.QR_BOX, JokerTool.byId("qrbox"))
        assertNull(JokerTool.byId("unknown"))
    }
}
