package com.mamadcraft.mobile.core.server

import com.mamadcraft.mobile.core.model.RemoteCredentials
import com.mamadcraft.mobile.core.model.ServerEdition
import com.mamadcraft.mobile.core.model.ServerInstance
import com.mamadcraft.mobile.core.model.StatusInfo
import com.mamadcraft.mobile.core.ping.MinecraftPing
import com.mamadcraft.mobile.core.rcon.RconAuthException
import com.mamadcraft.mobile.core.rcon.RconClient
import com.mamadcraft.mobile.core.rcon.RconException
import com.mamadcraft.mobile.core.ssh.SshOperations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lifecycle + console operations for servers that run on a PC or VPS.
 *
 * Honest capability model:
 *  - Status  : Server List Ping on the game port (works for any server).
 *  - Commands: RCON (Java Edition only; Bedrock has no RCON).
 *  - Start   : via SSH exec (nohup java …) when credentials and paths exist.
 *  - Stop    : via RCON `stop` when reachable, otherwise impossible to do
 *              remotely without host access — surfaced to the UI as such.
 */
class RemoteServerController(private val ssh: SshOperations) {

    /** Opens a fresh RCON connection, runs one command, closes it. */
    suspend fun runRconCommand(
        instance: ServerInstance,
        credentials: RemoteCredentials,
        command: String,
        viaTunnel: Boolean = false,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (instance.edition == ServerEdition.BEDROCK) {
            return@withContext Result.failure(UnsupportedOperationException("Bedrock servers have no RCON console"))
        }
        val password = credentials.rconPassword
            ?: return@withContext Result.failure(IllegalStateException("No RCON password saved"))
        val rconHost: String
        val rconPort: Int
        if (viaTunnel) {
            val sshPassword = credentials.sshPassword
                ?: return@withContext Result.failure(IllegalStateException("SSH password required for tunnel"))
            val host = instance.hostAddress
                ?: return@withContext Result.failure(IllegalStateException("No host configured"))
            try {
                val localPort = ssh.openTunnel(host, instance.sshPort, instance.sshUser ?: "root", sshPassword, instance.rconPort)
                rconHost = "127.0.0.1"
                rconPort = localPort
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            }
        } else {
            rconHost = instance.hostAddress ?: return@withContext Result.failure(IllegalStateException("No host configured"))
            rconPort = instance.rconPort
        }
        try {
            RconClient(rconHost, rconPort).use { client ->
                client.connect(password)
                Result.success(client.sendCommand(command))
            }
        } catch (e: RconAuthException) {
            Result.failure(e)
        } catch (e: RconException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Keeps a session open for interactive console use. */
    class RconSession(
        private val client: RconClient,
    ) {
        suspend fun send(command: String): Result<String> = withContext(Dispatchers.IO) {
            runCatching { client.sendCommand(command) }
        }

        fun close() {
            runCatching { client.close() }
        }
    }

    suspend fun openConsoleSession(
        instance: ServerInstance,
        credentials: RemoteCredentials,
        viaTunnel: Boolean,
    ): Result<RconSession> = withContext(Dispatchers.IO) {
        if (instance.edition == ServerEdition.BEDROCK) {
            return@withContext Result.failure(UnsupportedOperationException("Bedrock servers have no RCON console"))
        }
        val password = credentials.rconPassword
            ?: return@withContext Result.failure(IllegalStateException("No RCON password saved"))
        val host: String
        val port: Int
        if (viaTunnel) {
            val sshPassword = credentials.sshPassword
                ?: return@withContext Result.failure(IllegalStateException("SSH password required for tunnel"))
            host = "127.0.0.1"
            try {
                port = ssh.openTunnel(
                    instance.hostAddress ?: return@withContext Result.failure(IllegalStateException("No host configured")),
                    instance.sshPort,
                    instance.sshUser ?: "root",
                    sshPassword,
                    instance.rconPort,
                )
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            }
        } else {
            host = instance.hostAddress ?: return@withContext Result.failure(IllegalStateException("No host configured"))
            port = instance.rconPort
        }
        try {
            val client = RconClient(host, port)
            client.connect(password)
            Result.success(RconSession(client))
        } catch (e: RconAuthException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Live status via Server List Ping (Java or Bedrock). Blocking IO inside. */
    suspend fun fetchStatus(instance: ServerInstance): StatusInfo = withContext(Dispatchers.IO) {
        val host = instance.hostAddress
            ?: return@withContext StatusInfo(online = false, error = "No host configured", source = "ping")
        runCatching {
            when (instance.edition) {
                ServerEdition.JAVA -> MinecraftPing.pingJava(host, instance.port)
                ServerEdition.BEDROCK -> MinecraftPing.pingBedrock(host, instance.port)
            }
        }.getOrElse { e ->
            StatusInfo(online = false, error = e.message ?: e.javaClass.simpleName, source = "ping")
        }
    }

    /**
     * Starts the remote server via SSH exec. Requires SSH credentials and a
     * configured work directory. Runs detached with nohup so the process
     * survives session close.
     */
    suspend fun startViaSsh(
        instance: ServerInstance,
        credentials: RemoteCredentials,
        eulaAccepted: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val host = instance.hostAddress
            ?: return@withContext Result.failure(IllegalStateException("No host configured"))
        val user = instance.sshUser
            ?: return@withContext Result.failure(IllegalStateException("No SSH user configured"))
        val password = credentials.sshPassword
            ?: return@withContext Result.failure(IllegalStateException("No SSH password saved"))
        val workDir = instance.remoteWorkDir
            ?: return@withContext Result.failure(IllegalStateException("No remote work directory configured"))
        if (!eulaAccepted) {
            return@withContext Result.failure(IllegalStateException("EULA is not accepted in eula.txt"))
        }
        val jar = instance.remoteJarName ?: "server.jar"
        val command = "cd '${shellQuote(workDir)}' && nohup java -Xmx${instance.memoryMb}M -jar '${shellQuote(jar)}' nogui > console.log 2>&1 &"
        try {
            val result = ssh.exec(host, instance.sshPort, user, password, command)
            if (result.exitCode == 0) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("SSH start failed: ${result.stderr.ifBlank { result.stdout }}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Stops via RCON when possible; without RCON there is no safe remote stop. */
    suspend fun stop(instance: ServerInstance, credentials: RemoteCredentials): Result<Unit> =
        runRconCommand(instance, credentials, "stop", viaTunnel = false).map { }

    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"
}
