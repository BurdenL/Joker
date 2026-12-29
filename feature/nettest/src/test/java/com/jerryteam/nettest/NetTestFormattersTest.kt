package com.jerryteam.nettest

import com.jerryteam.nettest.engine.NetTestFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetTestFormattersTest {

    @Test
    fun sanitizeHost_validatesAndRejectsInjection() {
        assertEquals("1.1.1.1", NetTestFormatters.sanitizeHost(" 1.1.1.1 "))
        assertEquals("www.cloudflare.com", NetTestFormatters.sanitizeHost("https://www.cloudflare.com/cdn-cgi/trace"))
        assertEquals("example.com", NetTestFormatters.sanitizeHost("example.com/path?a=1"))
        assertEquals("2606:4700:4700::1111", NetTestFormatters.sanitizeHost("[2606:4700:4700::1111]"))
        assertEquals("2606:4700:4700::1111", NetTestFormatters.sanitizeHost("[2606:4700:4700::1111]:443"))
        assertEquals("::1", NetTestFormatters.sanitizeHost("::1"))

        assertNull(NetTestFormatters.sanitizeHost(""))
        assertNull(NetTestFormatters.sanitizeHost("   "))
        assertNull(NetTestFormatters.sanitizeHost("example.com:8080"))
        assertNull(NetTestFormatters.sanitizeHost("1.1.1.1:443"))
        assertNull(NetTestFormatters.sanitizeHost("2606:::1"))
        assertNull(NetTestFormatters.sanitizeHost("-c 1 1.1.1.1"))
        assertNull(NetTestFormatters.sanitizeHost("1.1.1.1; id"))
        assertNull(NetTestFormatters.sanitizeHost("1.1.1.1 && echo hi"))
    }

    @Test
    fun normalizeHttpUrl_addsSchemeAndRejectsUnsupportedSchemes() {
        assertEquals("https://example.com", NetTestFormatters.normalizeHttpUrl("example.com"))
        assertEquals("http://192.168.1.1:8080/test", NetTestFormatters.normalizeHttpUrl("http://192.168.1.1:8080/test"))
        assertEquals("https://speed.cloudflare.com/__down?bytes=10", NetTestFormatters.normalizeHttpUrl("https://speed.cloudflare.com/__down?bytes=10"))

        assertNull(NetTestFormatters.normalizeHttpUrl(""))
        assertNull(NetTestFormatters.normalizeHttpUrl("ftp://example.com"))
        assertNull(NetTestFormatters.normalizeHttpUrl("https://"))
    }

    @Test
    fun formatters_formatBytesSpeedBandwidthLatency() {
        assertEquals("-", NetTestFormatters.formatBytes(-1L))
        assertEquals("512 B", NetTestFormatters.formatBytes(512L))
        assertEquals("1.00 MB", NetTestFormatters.formatBytes(1024L * 1024L))

        assertEquals("500 Kbps", NetTestFormatters.formatBandwidthKbps(500))
        assertEquals("150.5 Mbps", NetTestFormatters.formatBandwidthKbps(150_500))

        assertEquals("80.00 Mbps", NetTestFormatters.formatSpeedMbps(10_000_000.0))
        assertEquals("1.00 MB/s", NetTestFormatters.formatBytesPerSec(1024.0 * 1024.0))
        assertEquals("12.3 ms", NetTestFormatters.formatLatencyMs(12.34))
        assertEquals("-", NetTestFormatters.formatLatencyMs(null))
        assertEquals("25%", NetTestFormatters.formatPercent(25.0))
        assertEquals("12.5%", NetTestFormatters.formatPercent(12.5))
    }

    @Test
    fun parsePingOutput_extractsSummaryAndRtt() {
        val sample = """
            PING 1.1.1.1 (1.1.1.1) 56(84) bytes of data.
            64 bytes from 1.1.1.1: icmp_seq=1 ttl=58 time=12.4 ms
            64 bytes from 1.1.1.1: icmp_seq=2 ttl=58 time=15.0 ms
            64 bytes from 1.1.1.1: icmp_seq=3 ttl=58 time=10.6 ms

            --- 1.1.1.1 ping statistics ---
            4 packets transmitted, 3 received, 25% packet loss, time 3005ms
            rtt min/avg/max/mdev = 10.600/12.667/15.000/1.806 ms
        """.trimIndent()

        val stats = NetTestFormatters.parsePingOutput(sample, fallbackSent = 4)
        assertEquals(4, stats.transmitted)
        assertEquals(3, stats.received)
        assertEquals(25.0, stats.lossPercent, 0.01)
        assertEquals(10.6, stats.minMs!!, 0.01)
        assertEquals(12.667, stats.avgMs!!, 0.01)
        assertEquals(15.0, stats.maxMs!!, 0.01)
    }
}
