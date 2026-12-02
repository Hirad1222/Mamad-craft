package com.mamadcraft.mobile.core.rcon

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Full RCON handshake and command round trip against an in-process fake
 * server speaking the Source RCON protocol.
 */
class RconClientTest {

    private val server = FakeRconServer(password = "craft-secret")

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `auth and command round trip`() {
        RconClient("127.0.0.1", server.port, timeoutMillis = 3000).use { client ->
            client.connect("craft-secret")
            assertEquals("OK: list", client.sendCommand("list"))
            assertEquals("OK: say hello", client.sendCommand("say hello"))
        }
    }

    @Test
    fun `wrong password fails authentication`() {
        val client = RconClient("127.0.0.1", server.port, timeoutMillis = 3000)
        try {
            client.connect("wrong-password")
            org.junit.Assert.fail("Expected RconAuthException")
        } catch (expected: RconAuthException) {
            assertTrue(expected.message!!.contains("wrong"))
        } finally {
            client.close()
        }
    }

    @Test
    fun `connection refused surfaces as RconException`() {
        val closedPort = ClosedPort.port()
        val client = RconClient("127.0.0.1", closedPort, timeoutMillis = 1500)
        try {
            client.connect("anything")
            org.junit.Assert.fail("Expected RconException")
        } catch (expected: RconException) {
            // ok — message mentions the failure
        } finally {
            client.close()
        }
    }
}

/** Minimal RCON server used to exercise the client deterministically. */
private class FakeRconServer(private val password: String) : java.io.Closeable {

    private val serverSocket = ServerSocket(0, 4, InetAddress.getLoopbackAddress())
    val port: Int get() = serverSocket.localPort

    private val thread = Thread {
        try {
            serverSocket.accept().use { socket ->
                socket.soTimeout = 5000
                val input = BufferedInputStream(socket.getInputStream())
                val output = BufferedOutputStream(socket.getOutputStream())
                var authenticated = false
                while (true) {
                    val packet = RconPacket.readFrom(input) ?: break
                    when (packet.type) {
                        RconPacket.SERVERDATA_AUTH -> {
                            val ok = String(packet.payload, Charsets.UTF_8) == password
                            output.write(
                                RconPacket(packet.id, RconPacket.SERVERDATA_RESPONSE_VALUE, ByteArray(0)).encode(),
                            )
                            output.write(
                                RconPacket(if (ok) packet.id else -1, RconPacket.SERVERDATA_AUTH_RESPONSE, ByteArray(0)).encode(),
                            )
                            output.flush()
                            if (!ok) break
                            authenticated = true
                        }

                        RconPacket.SERVERDATA_EXECCOMMAND -> if (authenticated) {
                            output.write(
                                RconPacket(
                                    packet.id,
                                    RconPacket.SERVERDATA_RESPONSE_VALUE,
                                    ("OK: " + packet.payloadString).toByteArray(Charsets.UTF_8),
                                ).encode(),
                            )
                            output.flush()
                        }

                        else -> break
                    }
                }
            }
        } catch (e: Exception) {
            // socket closed by the test
        }
    }.apply {
        isDaemon = true
        start()
    }

    override fun close() {
        serverSocket.close()
    }
}

private object ClosedPort {
    fun port(): Int {
        val socket = ServerSocket(0)
        val port = socket.localPort
        socket.close()
        return port
    }
}
