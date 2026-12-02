package com.mamadcraft.mobile.core.rcon

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

open class RconException(message: String, cause: Throwable? = null) : Exception(message, cause)

class RconAuthException(message: String) : RconException(message)

/**
 * Minimal, correct Source RCON client (Java Edition, 1.7+).
 *
 * Note: RCON traffic is NOT encrypted. For untrusted networks, route the
 * connection through the built-in SSH tunnel instead — see SshTunnelManager.
 * Very long command outputs can be truncated by servers themselves; the
 * protocol fragments such responses and this client reads the first packet.
 */
class RconClient(
    private val host: String,
    private val port: Int,
    private val timeoutMillis: Int = 8_000,
) : Closeable {

    private var socket: Socket? = null
    private var input: DataInputStream? = null
    private var output: DataOutputStream? = null
    private val ids = AtomicInteger(0)

    val isConnected: Boolean
        get() = socket?.isClosed == false && socket?.isConnected == true

    /** Opens the socket and performs the RCON authentication handshake. */
    @Throws(RconException::class)
    fun connect(password: String) {
        closeQuietly()
        try {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), timeoutMillis)
            s.soTimeout = timeoutMillis
            socket = s
            input = DataInputStream(BufferedInputStream(s.getInputStream()))
            output = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
        } catch (e: Exception) {
            closeQuietly()
            throw RconException("Could not connect to $host:$port: ${e.message}", e)
        }

        val authId = ids.incrementAndGet()
        send(RconPacket(authId, RconPacket.SERVERDATA_AUTH, password.toByteArray(Charsets.UTF_8)))

        // Vanilla sends an empty RESPONSE_VALUE before AUTH_RESPONSE; some
        // implementations send only AUTH_RESPONSE. Tolerate both.
        var authResponse: RconPacket? = null
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (authResponse == null && System.currentTimeMillis() < deadline) {
            val packet = try {
                RconPacket.readFrom(input!!)
            } catch (e: IOException) {
                null
            } ?: break
            if (packet.type == RconPacket.SERVERDATA_AUTH_RESPONSE) {
                authResponse = packet
            }
        }

        val response = authResponse ?: run {
            closeQuietly()
            throw RconException("No authentication response from server")
        }
        if (response.id == -1) {
            closeQuietly()
            throw RconAuthException("Authentication failed — wrong RCON password")
        }
    }

    @Throws(RconException::class)
    fun sendCommand(command: String): String {
        if (!isConnected) throw RconException("RCON client is not connected")
        val id = ids.incrementAndGet()
        send(RconPacket(id, RconPacket.SERVERDATA_EXECCOMMAND, command.toByteArray(Charsets.UTF_8)))
        val response = try {
            RconPacket.readFrom(input!!)
        } catch (e: IOException) {
            closeQuietly()
            throw RconException("Connection lost while reading response: ${e.message}", e)
        } ?: run {
            closeQuietly()
            throw RconException("Server closed the connection")
        }
        if (response.id == -1) throw RconAuthException("Authentication failed — wrong RCON password")
        return response.payloadString.trimEnd('\n', '\r')
    }

    private fun send(packet: RconPacket) {
        try {
            output!!.write(packet.encode())
            output!!.flush()
        } catch (e: IOException) {
            closeQuietly()
            throw RconException("Failed to write RCON packet: ${e.message}", e)
        }
    }

    override fun close() {
        closeQuietly()
    }

    private fun closeQuietly() {
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
    }
}
