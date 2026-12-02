package com.mamadcraft.mobile.core.rcon

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * One packet of the Source RCON protocol used by Java Edition servers.
 *
 * Wire format (little-endian):
 * [4-byte length][4-byte id][4-byte type][payload][2 zero bytes]
 */
class RconPacket(val id: Int, val type: Int, val payload: ByteArray) {

    val payloadString: String get() = String(payload, Charsets.UTF_8)

    fun encode(): ByteArray {
        val bodySize = 4 + 4 + payload.size + 2
        val buffer = ByteBuffer.allocate(4 + bodySize).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(bodySize)
        buffer.putInt(id)
        buffer.putInt(type)
        buffer.put(payload)
        buffer.put(0)
        buffer.put(0)
        return buffer.array()
    }

    companion object {
        const val SERVERDATA_AUTH = 3
        const val SERVERDATA_AUTH_RESPONSE = 2
        const val SERVERDATA_EXECCOMMAND = 2
        const val SERVERDATA_RESPONSE_VALUE = 0

        const val MAX_PACKET_BODY = 4106

        /**
         * Reads one packet from [input]. Returns null on a clean EOF at a
         * packet boundary; throws [IOException] on truncation or malformed data.
         */
        @Throws(IOException::class)
        fun readFrom(input: InputStream): RconPacket? {
            val header = ByteArray(4)
            if (!readFully(input, header)) return null
            val length = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).int
            if (length < 10 || length > MAX_PACKET_BODY) {
                throw IOException("Invalid RCON packet length: $length")
            }
            val body = ByteArray(length)
            if (!readFully(input, body)) throw IOException("Truncated RCON packet body")
            val bodyBuffer = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
            val id = bodyBuffer.int
            val type = bodyBuffer.int
            val payload = ByteArray(length - 10)
            bodyBuffer.get(payload)
            return RconPacket(id, type, payload)
        }

        /** Returns false only when EOF occurred before any byte was read. */
        private fun readFully(input: InputStream, target: ByteArray): Boolean {
            var offset = 0
            while (offset < target.size) {
                val read = input.read(target, offset, target.size - offset)
                if (read < 0) {
                    if (offset == 0) return false
                    throw IOException("Unexpected end of RCON stream")
                }
                offset += read
            }
            return true
        }
    }
}
