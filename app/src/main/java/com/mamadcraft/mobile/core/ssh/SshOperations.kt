package com.mamadcraft.mobile.core.ssh

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SshSecurityException(message: String) : SecurityException(message)

/**
 * SSH operations for remote server management, built on jsch:
 *
 *  - Local port forwarding so plain-text RCON travels inside the encrypted
 *    SSH channel (SshTunnel).
 *  - Exec channel used to start a server process on the remote host.
 *  - Trust-on-first-use host key pinning: the first fingerprint seen for a
 *    host is stored; later connections fail loudly if it changes (possible
 *    man-in-the-middle). See CredentialStore.addSshFingerprint.
 */
class SshOperations(private val fingerprintStore: FingerprintStore) {

    private var session: Session? = null
    private var tunnelPort: Int = -1

    val activeTunnelPort: Int get() = if (session?.isConnected == true) tunnelPort else -1

    /**
     * Opens an SSH session with a local forward [bindPort] -> host:rconPort.
     * Returns the local port to point RCON at.
     */
    @Throws(Exception::class)
    suspend fun openTunnel(
        host: String,
        port: Int,
        user: String,
        password: String,
        rconPort: Int,
    ): Int = withContext(Dispatchers.IO) {
        close()
        val s = createSession(host, port, user, password)
        val local = findFreeLocalPort()
        s.setPortForwardingL("127.0.0.1", local, "127.0.0.1", rconPort)
        session = s
        tunnelPort = local
        local
    }

    /** Executes a command remotely, returning its exit status and output. */
    @Throws(Exception::class)
    suspend fun exec(host: String, port: Int, user: String, password: String, command: String): ExecResult =
        withContext(Dispatchers.IO) {
            createSession(host, port, user, password).use { s ->
                val channel = s.openChannel("exec") as ChannelExec
                channel.setCommand(command)
                channel.setPty(false)
                val stdout = ByteArrayOutputStream()
                val stderr = ByteArrayOutputStream()
                channel.setOutputStream(stdout)
                channel.setErrStream(stderr)
                channel.connect(EXEC_TIMEOUT_MS)
                val deadline = System.currentTimeMillis() + EXEC_TIMEOUT_MS
                while (!channel.isClosed && System.currentTimeMillis() < deadline) {
                    TimeUnit.MILLISECONDS.sleep(100)
                }
                val result = ExecResult(
                    exitCode = channel.exitStatus,
                    stdout = stdout.toString("UTF-8"),
                    stderr = stderr.toString("UTF-8"),
                )
                channel.disconnect()
                result
            }
        }

    fun close() {
        runCatching { session?.delPortForwardingL("127.0.0.1", tunnelPort) }
        runCatching { session?.disconnect() }
        session = null
        tunnelPort = -1
    }

    private fun createSession(host: String, port: Int, user: String, password: String): Session {
        val jsch = JSch()
        val s = jsch.getSession(user, host, port)
        s.setPassword(password)
        // We do NOT rely on the "no" mode for trust: after connect() the
        // session host key fingerprint is verified against the pinned set,
        // and changed keys abort the session immediately.
        s.setConfig("StrictHostKeyChecking", "no")
        s.setConfig("PreferredAuthentications", "password,keyboard-interactive")
        s.timeout = CONNECT_TIMEOUT_MS
        s.connect()
        verifyOrPinHostKey(s, host, jsch)
        return s
    }

    private fun verifyOrPinHostKey(session: Session, host: String, jsch: JSch) {
        val fingerprint = session.hostKey?.getFingerPrint(jsch) ?: return
        val known = fingerprintStore.fingerprintsFor(host)
        when {
            known.isEmpty() -> fingerprintStore.rememberFingerprint(host, fingerprint)
            fingerprint !in known -> {
                runCatching { session.disconnect() }
                throw SshSecurityException(
                    "SSH host key for $host changed (fingerprint $fingerprint). " +
                        "If the server was genuinely rebuilt, remove the old fingerprint in the app settings.",
                )
            }
        }
    }

    private fun findFreeLocalPort(): Int = ServerSocket(0).use { it.localPort }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val EXEC_TIMEOUT_MS = 20_000
    }
}

data class ExecResult(val exitCode: Int, val stdout: String, val stderr: String)

/** Read/write access to pinned SSH fingerprints (implemented over CredentialStore). */
interface FingerprintStore {
    fun fingerprintsFor(host: String): Set<String>
    fun rememberFingerprint(host: String, fingerprint: String)
}

private inline fun <T> Session.use(block: (Session) -> T): T {
    try {
        return block(this)
    } finally {
        runCatching { disconnect() }
    }
}
