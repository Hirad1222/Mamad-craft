package com.mamadcraft.mobile.core.rcon

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RconPacketTest {

    private fun littleInt(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    @Test
    fun `encode produces correct wire format`() {
        val packet = RconPacket(id = 7, type = RconPacket.SERVERDATA_AUTH, payload = "pass".toByteArray())
        val bytes = packet.encode()

        val expectedBody = littleInt(7) +
            littleInt(RconPacket.SERVERDATA_AUTH) +
            "pass".toByteArray() +
            byteArrayOf(0, 0)
        val expected = littleInt(expectedBody.size) + expectedBody
        assertArrayEquals(expected, bytes)
    }

    @Test
    fun `encode decode round trip`() {
        val original = RconPacket(42, RconPacket.SERVERDATA_EXECCOMMAND, "list".toByteArray())
        val decoded = RconPacket.readFrom(ByteArrayInputStream(original.encode()))
        assertNotNull(decoded)
        assertEquals(42, decoded!!.id)
        assertEquals(RconPacket.SERVERDATA_EXECCOMMAND, decoded.type)
        assertEquals("list", decoded.payloadString)
    }

    @Test
    fun `decode rejects invalid lengths`() {
        // Length below the protocol minimum (10).
        val tooShort = littleInt(5) + ByteArray(5)
        try {
            RconPacket.readFrom(ByteArrayInputStream(tooShort))
            org.junit.Assert.fail("Expected IOException")
        } catch (expected: java.io.IOException) {
            // ok
        }

        // Length beyond the practical cap.
        val tooLong = littleInt(RconPacket.MAX_PACKET_BODY + 100)
        try {
            RconPacket.readFrom(ByteArrayInputStream(tooLong))
            org.junit.Assert.fail("Expected IOException")
        } catch (expected: java.io.IOException) {
            // ok
        }
    }

    @Test
    fun `clean EOF at packet boundary returns null`() {
        assertNull(RconPacket.readFrom(ByteArrayInputStream(ByteArray(0))))
    }

    @Test
    fun `empty payload packet survives round trip`() {
        val original = RconPacket(1, RconPacket.SERVERDATA_RESPONSE_VALUE, ByteArray(0))
        val decoded = RconPacket.readFrom(ByteArrayInputStream(original.encode()))!!
        assertEquals(0, decoded.payload.size)
    }
}

private operator fun ByteArray.plus(other: ByteArray): ByteArray {
    val result = ByteArray(this.size + other.size)
    System.arraycopy(this, 0, result, 0, this.size)
    System.arraycopy(other, 0, result, this.size, other.size)
    return result
}
