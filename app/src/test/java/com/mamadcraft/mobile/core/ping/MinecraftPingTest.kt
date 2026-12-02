package com.mamadcraft.mobile.core.ping

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class VarIntTest {

    @Test
    fun `encodes small values as single byte`() {
        val out = ByteArrayOutputStream()
        VarInt.write(5, out)
        assertArrayEquals(byteArrayOf(0x05), out.toByteArray())
    }

    @Test
    fun `encodes multi byte values`() {
        val out = ByteArrayOutputStream()
        VarInt.write(300, out)
        assertArrayEquals(byteArrayOf(0xAC.toByte(), 0x02), out.toByteArray())
    }

    @Test
    fun `encodes negative values as five bytes`() {
        val out = ByteArrayOutputStream()
        VarInt.write(-1, out)
        assertArrayEquals(
            byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x0F),
            out.toByteArray(),
        )
        assertEquals(5, VarInt.encodedSize(-1))
    }

    @Test
    fun `round trips values`() {
        val values = intArrayOf(0, 1, 127, 128, 255, 300, 2097151, 2097152, Int.MAX_VALUE, -1, -123456)
        val out = ByteArrayOutputStream()
        values.forEach { VarInt.write(it, out) }
        val input = ByteArrayInputStream(out.toByteArray())
        values.forEach { expected -> assertEquals(expected, VarInt.read(input)) }
    }

    @Test(expected = java.io.EOFException::class)
    fun `reading empty stream throws EOF`() {
        VarInt.read(ByteArrayInputStream(ByteArray(0)))
    }
}

class MinecraftPingTest {

    @Test
    fun `handshake payload matches protocol`() {
        val payload = MinecraftPing.handshakePayload("localhost", 25565)
        // packet id 0x00, protocol 0, host len 9 "localhost", port 25565 BE, next state 1
        val expected = byteArrayOf(
            0x00,
            0x00,
            0x09,
        ) + "localhost".toByteArray(Charsets.UTF_8) + byteArrayOf(0x63, 0xDD.toByte()) + byteArrayOf(0x01)
        assertArrayEquals(expected, payload)
    }

    @Test
    fun `frame prefixes varint length`() {
        val payload = byteArrayOf(0x00, 0x01, 0x02)
        val framed = MinecraftPing.frame(payload)
        assertArrayEquals(byteArrayOf(0x03, 0x00, 0x01, 0x02), framed)
    }

    @Test
    fun `parses vanilla style status json`() {
        val json = """
            {"version":{"name":"1.21.4","protocol":769},
             "players":{"max":20,"online":7,"sample":[]},
             "description":"A Mamad Craft Server"}
        """.trimIndent()
        val status = MinecraftPing.parseStatusJson(json, latencyMs = 42)
        assertNotNull(status)
        assertEquals(true, status!!.online)
        assertEquals("1.21.4", status.versionName)
        assertEquals(769, status.protocolVersion)
        assertEquals(7, status.playersOnline)
        assertEquals(20, status.playersMax)
        assertEquals("A Mamad Craft Server", status.motd)
        assertEquals(42L, status.latencyMs)
        assertEquals("ping", status.source)
    }

    @Test
    fun `parses component style motd with extra`() {
        val json = """
            {"description":{"text":"Hello ","extra":[{"text":"Mamad"},{"text":"!"}]},"players":{"max":10,"online":0}}
        """.trimIndent()
        val status = MinecraftPing.parseStatusJson(json, 1)!!
        assertEquals("Hello Mamad!", status.motd)
    }

    @Test
    fun `malformed json yields null`() {
        assertEquals(null, MinecraftPing.parseStatusJson("{not json", 0))
    }
}
