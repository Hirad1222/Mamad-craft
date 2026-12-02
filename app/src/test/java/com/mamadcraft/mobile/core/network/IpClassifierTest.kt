package com.mamadcraft.mobile.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IpClassifierTest {

    @Test
    fun `classifies private ranges`() {
        for (ip in listOf("10.0.0.1", "172.16.0.1", "172.31.255.254", "192.168.1.5")) {
            assertEquals(IpClass.PRIVATE_RFC1918, IpClassifier.classify(ip))
        }
    }

    @Test
    fun `classifies cgnat range`() {
        for (ip in listOf("100.64.0.1", "100.100.10.10", "100.127.255.254")) {
            assertEquals(IpClass.CGNAT_RFC6598, IpClassifier.classify(ip))
        }
    }

    @Test
    fun `classifies public addresses`() {
        for (ip in listOf("8.8.8.8", "203.0.113.10", "1.2.3.4")) {
            assertEquals(IpClass.IPV4_PUBLIC, IpClassifier.classify(ip))
        }
    }

    @Test
    fun `classifies special ranges`() {
        assertEquals(IpClass.LOOPBACK, IpClassifier.classify("127.0.0.1"))
        assertEquals(IpClass.LINK_LOCAL, IpClassifier.classify("169.254.1.1"))
        assertEquals(IpClass.IPV6, IpClassifier.classify("2001:db8::1"))
    }

    @Test
    fun `rejects invalid literals`() {
        for (ip in listOf("256.1.1.1", "1.2.3", "1.2.3.4.5", "abc", "192.168.001.1", "")) {
            assertEquals(IpClass.INVALID, IpClassifier.classify(ip))
        }
        assertNull(IpClassifier.octets("999.999.999.999"))
    }

    @Test
    fun `verdicts follow nat assessment rules`() {
        // CGNAT public IP wins.
        assertEquals(
            NatVerdict.CGNAT_LIKELY,
            IpClassifier.assess("100.66.1.2", listOf("192.168.1.10")).verdict,
        )
        // Private "public" IP means double NAT.
        assertEquals(
            NatVerdict.DOUBLE_NAT,
            IpClassifier.assess("10.44.1.2", listOf("192.168.1.10")).verdict,
        )
        // Public IP + private LAN means port forwarding is possible.
        assertEquals(
            NatVerdict.PORT_FORWARDING_POSSIBLE,
            IpClassifier.assess("85.15.44.2", listOf("192.168.1.10", "10.8.0.2")).verdict,
        )
        // Failed public IP fetch -> unknown.
        assertEquals(
            NatVerdict.UNKNOWN,
            IpClassifier.assess(null, listOf("192.168.1.10")).verdict,
        )
    }
}
