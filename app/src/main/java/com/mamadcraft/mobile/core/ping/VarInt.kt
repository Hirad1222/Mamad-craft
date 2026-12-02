package com.mamadcraft.mobile.core.ping

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * VarInt encoding used by the Minecraft protocol (big-endian bit packing,
 * 7 bits per byte, continuation bit 0x80).
 */
object VarInt {

    const val MAX_BYTES = 5

    @Throws(IOException::class)
    fun write(value: Int, out: OutputStream) {
        var v = value
        while (true) {
            if (v and 0x7F.inv() == 0) {
                out.write(v)
                return
            }
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
    }

    @Throws(IOException::class)
    fun read(input: InputStream): Int {
        var value = 0
        var shift = 0
        while (true) {
            val b = input.read()
            if (b < 0) throw EOFException("Unexpected end of stream in VarInt")
            value = value or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0) return value
            shift += 7
            if (shift >= 32) throw IOException("VarInt is too large")
        }
    }

    fun encodedSize(value: Int): Int {
        var v = value
        var size = 1
        while (v and 0x7F.inv() != 0) {
            v = v ushr 7
            size++
        }
        return size
    }
}
