package com.jerryteam.notiflog

import com.jerryteam.notiflog.data.ExportLabels
import com.jerryteam.notiflog.data.NotificationLogProcessor
import com.jerryteam.notiflog.data.NotificationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class NotificationLogProcessorTest {

    private val testLabels = ExportLabels(
        app = "App",
        packageName = "Package",
        time = "Time",
        channel = "Channel",
        category = "Category",
        ongoing = "Ongoing",
        title = "Title",
        text = "Text",
        subText = "SubText",
        yes = "Yes",
        no = "No",
        none = "-"
    )

    private fun sampleRecord(
        id: String,
        pkg: String = "com.example.chat",
        appName: String = "ChatApp",
        title: String = "New message",
        text: String = "Hello world",
        subText: String = "",
        channelId: String = "messages",
        postTime: Long = 1_700_000_000_000L,
        isOngoing: Boolean = false,
        category: String = "msg"
    ): NotificationRecord {
        return NotificationRecord(
            id = id,
            packageName = pkg,
            appName = appName,
            title = title,
            text = text,
            subText = subText,
            channelId = channelId,
            postTime = postTime,
            isOngoing = isOngoing,
            category = category
        )
    }

    @Test
    fun appendWithCap_prependsNewestAndEnforcesMaxSize() {
        var list = emptyList<NotificationRecord>()
        for (i in 1..305) {
            list = NotificationLogProcessor.appendWithCap(
                existing = list,
                incoming = sampleRecord(id = "id_$i", postTime = i.toLong()),
                maxSize = NotificationLogProcessor.MAX_RECORDS
            )
        }

        assertEquals(NotificationLogProcessor.MAX_RECORDS, list.size)
        assertEquals("id_305", list.first().id)
        assertEquals("id_6", list.last().id)
    }

    @Test
    fun appendWithCap_smallCapDropsOldest() {
        val initial = listOf(sampleRecord(id = "second"), sampleRecord(id = "first"))
        val updated = NotificationLogProcessor.appendWithCap(
            existing = initial,
            incoming = sampleRecord(id = "third"),
            maxSize = 2
        )

        assertEquals(listOf("third", "second"), updated.map { it.id })
    }

    @Test
    fun filterRecords_matchesAcrossFieldsCaseInsensitively() {
        val records = listOf(
            sampleRecord(
                id = "1",
                pkg = "com.bank.app",
                appName = "MyBank",
                title = "Payment Received",
                text = "You received $50",
                channelId = "txn_alerts"
            ),
            sampleRecord(
                id = "2",
                pkg = "com.mail.client",
                appName = "FastMail",
                title = "Weekly Digest",
                text = "Top engineering articles",
                channelId = "newsletter"
            )
        )

        assertEquals(listOf("1"), NotificationLogProcessor.filterRecords(records, "payment", null).map { it.id })
        assertEquals(listOf("1"), NotificationLogProcessor.filterRecords(records, "TXN_ALERTS", null).map { it.id })
        assertEquals(listOf("2"), NotificationLogProcessor.filterRecords(records, "com.mail", null).map { it.id })
        assertEquals(listOf("2"), NotificationLogProcessor.filterRecords(records, "engineering", null).map { it.id })
        assertEquals(listOf("1"), NotificationLogProcessor.filterRecords(records, "", "com.bank.app").map { it.id })
        assertTrue(NotificationLogProcessor.filterRecords(records, "payment", "com.mail.client").isEmpty())
    }

    @Test
    fun extractPackageFilters_countsAndSortsByFrequency() {
        val records = listOf(
            sampleRecord(id = "1", pkg = "com.a", appName = "Alpha"),
            sampleRecord(id = "2", pkg = "com.b", appName = "Beta"),
            sampleRecord(id = "3", pkg = "com.b", appName = "Beta")
        )

        val filters = NotificationLogProcessor.extractPackageFilters(records)
        assertEquals(2, filters.size)
        assertEquals("com.b", filters[0].packageName)
        assertEquals(2, filters[0].count)
        assertEquals("com.a", filters[1].packageName)
        assertEquals(1, filters[1].count)
    }

    @Test
    fun formatAllPlainText_formatsRecordsDeterministicallyInUtc() {
        val utc = TimeZone.getTimeZone("UTC")
        val r1 = sampleRecord(
            id = "1",
            pkg = "com.demo.push",
            appName = "DemoPush",
            title = "Build Ready",
            text = "Version 1.0.0 published",
            subText = "CI Pipeline",
            channelId = "release",
            postTime = 1_700_000_000_000L,
            isOngoing = false,
            category = "status"
        )
        val r2 = sampleRecord(
            id = "2",
            pkg = "com.demo.sync",
            appName = "DemoSync",
            title = "",
            text = "Syncing...",
            channelId = "",
            postTime = 1_700_000_060_000L,
            isOngoing = true,
            category = ""
        )

        val exported = NotificationLogProcessor.formatAllPlainText(listOf(r1, r2), testLabels, utc)
        assertTrue(exported.contains("Time: 2023-11-14 22:13:20"))
        assertTrue(exported.contains("App: DemoPush"))
        assertTrue(exported.contains("Channel: release"))
        assertTrue(exported.contains("SubText: CI Pipeline"))
        assertTrue(exported.contains("\n\n---\n\n"))
        assertTrue(exported.contains("Ongoing: Yes"))
        assertTrue(exported.contains("Title: -"))
    }

    @Test
    fun formatAllJson_escapesSpecialCharactersProperly() {
        val utc = TimeZone.getTimeZone("UTC")
        val record = sampleRecord(
            id = "id_quote",
            title = "Hello \"World\"",
            text = "Line1\nLine2\\end"
        )

        val json = NotificationLogProcessor.formatAllJson(listOf(record), utc)
        assertTrue(json.startsWith("["))
        assertTrue(json.endsWith("]"))
        assertTrue(json.contains("\"title\": \"Hello \\\"World\\\"\""))
        assertTrue(json.contains("\"text\": \"Line1\\nLine2\\\\end\""))
    }
}
