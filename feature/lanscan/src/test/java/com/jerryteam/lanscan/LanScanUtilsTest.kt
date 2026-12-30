package com.jerryteam.lanscan

import com.jerryteam.lanscan.engine.LanScanUtils
import com.jerryteam.lanscan.engine.PortRangeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanScanUtilsTest {

    @Test
    fun parseSubnet24_validatesAndExtractsPrefixAndHosts() {
        val subnet = LanScanUtils.parseSubnet24("192.168.1.42")
        assertNotNull(subnet)
        assertEquals("192.168.1.42", subnet!!.localIp)
        assertEquals("192.168.1", subnet.prefix)
        assertEquals(42, subnet.localOctet)
        assertEquals("192.168.1.0/24", subnet.cidrLabel)

        val hosts = subnet.hostIps()
        assertEquals(254, hosts.size)
        assertEquals("192.168.1.1", hosts.first())
        assertEquals("192.168.1.254", hosts.last())

        assertNull(LanScanUtils.parseSubnet24("192.168.1.256"))
        assertNull(LanScanUtils.parseSubnet24("192.168.1"))
        assertNull(LanScanUtils.parseSubnet24("192.168.01.1"))
        assertNull(LanScanUtils.parseSubnet24("not-an-ip"))
        assertNull(LanScanUtils.parseSubnet24(""))
    }

    @Test
    fun parseSubnetPrefix_acceptsMultipleCidrFormats() {
        assertEquals("192.168.1", LanScanUtils.parseSubnetPrefix("192.168.1"))
        assertEquals("192.168.1", LanScanUtils.parseSubnetPrefix("192.168.1."))
        assertEquals("192.168.1", LanScanUtils.parseSubnetPrefix("192.168.1.x"))
        assertEquals("192.168.1", LanScanUtils.parseSubnetPrefix("192.168.1.*"))
        assertEquals("192.168.1", LanScanUtils.parseSubnetPrefix("192.168.1.0/24"))
        assertEquals("10.0.2", LanScanUtils.parseSubnetPrefix("10.0.2.15"))

        assertNull(LanScanUtils.parseSubnetPrefix("192.168.1.0/16"))
        assertNull(LanScanUtils.parseSubnetPrefix("192.168.300"))
        assertNull(LanScanUtils.parseSubnetPrefix("192.168"))
        assertNull(LanScanUtils.parseSubnetPrefix(""))
    }

    @Test
    fun isPrivateLanIpv4_identifiesRfc1918AndLinkLocal() {
        assertTrue(LanScanUtils.isPrivateLanIpv4("10.0.0.1"))
        assertTrue(LanScanUtils.isPrivateLanIpv4("172.16.5.2"))
        assertTrue(LanScanUtils.isPrivateLanIpv4("172.31.255.1"))
        assertTrue(LanScanUtils.isPrivateLanIpv4("192.168.0.100"))
        assertTrue(LanScanUtils.isPrivateLanIpv4("169.254.1.2"))

        assertFalse(LanScanUtils.isPrivateLanIpv4("8.8.8.8"))
        assertFalse(LanScanUtils.isPrivateLanIpv4("172.15.0.1"))
        assertFalse(LanScanUtils.isPrivateLanIpv4("172.32.0.1"))
        assertFalse(LanScanUtils.isPrivateLanIpv4("192.169.1.1"))
        assertFalse(LanScanUtils.isPrivateLanIpv4("invalid"))
    }

    @Test
    fun parsePortRange_enforcesBoundsAndMaxCap() {
        val valid = LanScanUtils.parsePortRange("80", "85")
        assertTrue(valid is PortRangeResult.Valid)
        assertEquals(listOf(80, 81, 82, 83, 84, 85), (valid as PortRangeResult.Valid).ports)

        val single = LanScanUtils.parsePortRange("5555", "5555")
        assertTrue(single is PortRangeResult.Valid)
        assertEquals(listOf(5555), (single as PortRangeResult.Valid).ports)

        val exactMax = LanScanUtils.parsePortRange("1001", "1500")
        assertTrue(exactMax is PortRangeResult.Valid)
        assertEquals(500, (exactMax as PortRangeResult.Valid).ports.size)

        val tooLarge = LanScanUtils.parsePortRange("1000", "1500")
        assertEquals(
            PortRangeResult.Invalid(PortRangeResult.ErrorReason.TOO_LARGE),
            tooLarge
        )

        assertEquals(
            PortRangeResult.Invalid(PortRangeResult.ErrorReason.EMPTY),
            LanScanUtils.parsePortRange("", "80")
        )
        assertEquals(
            PortRangeResult.Invalid(PortRangeResult.ErrorReason.INVALID_FORMAT),
            LanScanUtils.parsePortRange("abc", "80")
        )
        assertEquals(
            PortRangeResult.Invalid(PortRangeResult.ErrorReason.OUT_OF_RANGE),
            LanScanUtils.parsePortRange("0", "80")
        )
        assertEquals(
            PortRangeResult.Invalid(PortRangeResult.ErrorReason.OUT_OF_RANGE),
            LanScanUtils.parsePortRange("80", "65536")
        )
        assertEquals(
            PortRangeResult.Invalid(PortRangeResult.ErrorReason.INVERTED_RANGE),
            LanScanUtils.parsePortRange("8080", "80")
        )
    }

    @Test
    fun serviceNameForPort_mapsKnownDevAndInfraPorts() {
        assertEquals("FTP", LanScanUtils.serviceNameForPort(21))
        assertEquals("SSH", LanScanUtils.serviceNameForPort(22))
        assertEquals("DNS", LanScanUtils.serviceNameForPort(53))
        assertEquals("HTTP", LanScanUtils.serviceNameForPort(80))
        assertEquals("HTTPS", LanScanUtils.serviceNameForPort(443))
        assertEquals("MySQL", LanScanUtils.serviceNameForPort(3306))
        assertEquals("PostgreSQL", LanScanUtils.serviceNameForPort(5432))
        assertEquals("ADB", LanScanUtils.serviceNameForPort(5555))
        assertEquals("Redis", LanScanUtils.serviceNameForPort(6379))
        assertEquals("HTTP Proxy", LanScanUtils.serviceNameForPort(8080))
        assertEquals("", LanScanUtils.serviceNameForPort(54321))
    }

    @Test
    fun sortByIp_ordersNumericallyByOctets() {
        val unsorted = listOf(
            "192.168.1.100",
            "192.168.1.2",
            "192.168.1.10",
            "192.168.1.1",
            "192.168.1.254",
            "192.168.1.25"
        )
        val sorted = LanScanUtils.sortByIp(unsorted) { it }
        assertEquals(
            listOf(
                "192.168.1.1",
                "192.168.1.2",
                "192.168.1.10",
                "192.168.1.25",
                "192.168.1.100",
                "192.168.1.254"
            ),
            sorted
        )
        assertEquals(42, LanScanUtils.lastOctet("192.168.1.42"))
        assertEquals(Int.MAX_VALUE, LanScanUtils.lastOctet("invalid"))
    }

    @Test
    fun sanitizeHostInput_extractsHostAndRejectsInvalid() {
        assertEquals("192.168.1.1", LanScanUtils.sanitizeHostInput(" 192.168.1.1 "))
        assertEquals("192.168.1.1", LanScanUtils.sanitizeHostInput("http://192.168.1.1:8080/api"))
        assertEquals("192.168.1.1", LanScanUtils.sanitizeHostInput("HTTP://192.168.1.1:8080/api"))
        assertEquals("my-server.local", LanScanUtils.sanitizeHostInput("HTTPS://my-server.local/path"))
        assertEquals("my-server.local", LanScanUtils.sanitizeHostInput("my-server.local"))
        assertNull(LanScanUtils.sanitizeHostInput(""))
        assertNull(LanScanUtils.sanitizeHostInput("host; rm -rf /"))
        assertNull(LanScanUtils.sanitizeHostInput("-flag"))
    }
}
