package com.mamadcraft.mobile.core.ping

import com.mamadcraft.mobile.core.model.StatusInfo
import com.mamadcraft.mobile.util.MiniJson
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket

/**
 * Live server status probes.
 *
 * Java Edition: Server List Ping (protocol 1.7+; the legacy pre-1.7 0xFE
 * handshake is intentionally not supported).
 * Bedrock Edition: RakNet unconnected ping.
 */
object MinecraftPing {

    /** RakNet offline message magic (OFFLINE_MESSAGE_DATA_ID). */
    private val RAKNET_MAGIC = byteArrayOf(
        0x00.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00.toByte(),
        0xFE.toByte(), 0xFE.toByte(), 0xFE.toByte(), 0xFE.toByte(),
        0xFD.toByte(), 0xFD.toByte(), 0xFD.toByte(), 0xFD.toByte(),
        0x12.toByte(), 0x34.toByte(), 0x56.toByte(), 0x78.toByte(),
    )

    /** Pings a Java Edition server and returns parsed status. Blocking; call from IO. */
    @Throws(IOException::class)
    fun pingJava(host: String, port: Int, timeoutMillis: Int = 5_000): StatusInfo {
        val started = System.currentTimeMillis()
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), timeoutMillis)
            socket.soTimeout = timeoutMillis
            val out = socket.getOutputStream()
            out.write(frame(handshakePayload(host, port)))
            out.write(frame(byteArrayOf(0x00))) // Status Request: packet id 0, empty body
            out.flush()
            val input = BufferedInputStream(socket.getInputStream())
            val length = VarInt.read(input)
            if (length <= 0 || length > 1_048_576) throw IOException("Invalid status packet length $length")
            val payload = ByteArray(length)
            readFully(input, payload)
            val body = ByteArrayInputStream(payload)
            val packetId = VarInt.read(body)
            if (packetId != 0x00) throw IOException("Unexpected status packet id $packetId")
            val strLength = VarInt.read(body)
            if (strLength < 0 || strLength > payload.size) throw IOException("Invalid status string length $strLength")
            val json = String(readN(body, strLength), Charsets.UTF_8)
            val latency = System.currentTimeMillis() - started
            return parseStatusJson(json, latency)
                ?: throw IOException("Malformed status response")
        }
    }

    /**
     * Pings a Bedrock server via RakNet. Returns online status with the raw
     * MOTD parsed from the pong string; Bedrock reports no detailed version
     * metadata in this lightweight probe beyond the semicolon fields.
     */
    fun pingBedrock(host: String, port: Int, timeoutMillis: Int = 5_000): StatusInfo {
        val started = System.currentTimeMillis()
        DatagramSocket().use { socket ->
            socket.soTimeout = timeoutMillis
            val address = InetAddress.getByName(host)
            val ping = ByteArray(33)
            ping[0] = 0x01
            writeLongBE(ping, 1, System.currentTimeMillis())
            System.arraycopy(RAKNET_MAGIC, 0, ping, 9, 16)
            writeLongBE(ping, 25, 0L) // client guid
            socket.send(DatagramPacket(ping, ping.size, address, port))
            val buffer = ByteArray(4096)
            val packet = DatagramPacket(buffer, buffer.size)
            socket.receive(packet)
            if (packet.length < 35 || buffer[0] != 0x1C.toByte()) throw IOException("Unexpected RakNet pong")
            val latency = System.currentTimeMillis() - started
            val strStart = 33
            val strLength = ((buffer[33].toInt() and 0xFF) shl 8) or (buffer[34].toInt() and 0xFF)
            if (strStart + strLength > packet.length) throw IOException("Truncated RakNet pong")
            val text = String(buffer, strStart, strLength, Charsets.UTF_8)
            // Format: Edition;MOTD;protocol;version;players;max;serverId;subMOTD;gamemode;...
            val parts = text.split(";")
            val online = parts.getOrNull(4)?.toIntOrNull()
            val max = parts.getOrNull(5)?.toIntOrNull()
            val version = parts.getOrNull(3)
            return StatusInfo(
                online = true,
                versionName = version,
                protocolVersion = parts.getOrNull(2)?.toIntOrNull(),
                motd = parts.getOrNull(1),
                playersOnline = online,
                playersMax = max,
                latencyMs = latency,
                source = "ping",
            )
        }
    }

    /** Parses a Server List Ping JSON document. Internal for unit testing. */
    internal fun parseStatusJson(json: String, latencyMs: Long): StatusInfo? {
        val root = try {
            MiniJson.asMap(MiniJson.parse(json))
        } catch (e: Exception) {
            return null
        } ?: return null
        val version = MiniJson.asMap(root["version"])
        val players = MiniJson.asMap(root["players"])
        return StatusInfo(
            online = true,
            versionName = MiniJson.str(version, "name"),
            protocolVersion = MiniJson.int(version, "protocol"),
            motd = extractMotd(root["description"]),
            playersOnline = MiniJson.int(players, "online"),
            playersMax = MiniJson.int(players, "max"),
            latencyMs = latencyMs,
            source = "ping",
        )
    }

    /** Flattens the description field (plain string or {"text","extra":[…]}). */
    internal fun extractMotd(node: Any?): String? {
        return when (node) {
            is String -> node
            else -> {
                val map = MiniJson.asMap(node) ?: return null
                val sb = StringBuilder()
                sb.append(MiniJson.str(map, "text").orEmpty())
                MiniJson.asList(map["extra"])?.forEach { child -> sb.append(extractMotd(child).orEmpty()) }
                sb.toString().ifEmpty { null }
            }
        }
    }

    /** Builds the handshake packet payload. Internal for unit testing. */
    internal fun handshakePayload(host: String, port: Int): ByteArray = ByteArrayOutputStream().apply {
        write(0x00) // packet id
        VarInt.write(0, this) // protocol version placeholder, accepted for status pings
        val hostBytes = host.toByteArray(Charsets.UTF_8)
        VarInt.write(hostBytes.size, this)
        write(hostBytes)
        write((port shr 8) and 0xFF)
        write(port and 0xFF)
        VarInt.write(1, this) // next state: 1 = status
    }.toByteArray()

    /** Wraps a payload in the varint length prefix. Internal for unit testing. */
    internal fun frame(payload: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        VarInt.write(payload.size, this)
        write(payload)
    }.toByteArray()

    private fun readN(input: InputStream, count: Int): ByteArray {
        val result = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(result, offset, count - offset)
            if (read < 0) throw IOException("Unexpected end of status stream")
            offset += read
        }
        return result
    }

    private fun readFully(input: InputStream, target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val read = input.read(target, offset, target.size - offset)
            if (read < 0) throw IOException("Unexpected end of ping stream")
            offset += read
        }
    }

    private fun writeLongBE(target: ByteArray, offset: Int, value: Long) {
        for (i in 0 until 8) {
            target[offset + i] = (value ushr (8 * (7 - i))).toByte()
        }
    }
}
