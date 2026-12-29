package com.jerryteam.jokerbox

import com.jerryteam.jokerbox.ui.JokerTool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JokerToolRegistryTest {

    @Test
    fun registry_containsAllElevenFeatureModules() {
        assertEquals(11, JokerTool.entries.size)
        assertEquals(11, JokerTool.entries.map { it.id }.distinct().size)
    }

    @Test
    fun filter_matchesByTitleDescriptionAndKeywords() {
        val all = JokerTool.filter("", { it.name }, { "" })
        assertEquals(11, all.size)

        val jwtMatches = JokerTool.filter("jwt", { it.name }, { "" })
        assertEquals(listOf(JokerTool.DEV_CODEC), jwtMatches)

        val pingMatches = JokerTool.filter("PING", { it.name }, { "" })
        assertEquals(listOf(JokerTool.NET_TEST), pingMatches)

        val localizedMatches = JokerTool.filter(
            query = "签名",
            titleOf = { if (it == JokerTool.APP_INSPECTOR) "应用分析" else it.name },
            descOf = { if (it == JokerTool.APP_INSPECTOR) "SHA-256 签名指纹" else "" }
        )
        assertEquals(listOf(JokerTool.APP_INSPECTOR), localizedMatches)

        val none = JokerTool.filter("nonexistent-xyz", { it.name }, { "" })
        assertTrue(none.isEmpty())
    }
}
