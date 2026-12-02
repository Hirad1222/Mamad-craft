package com.mamadcraft.mobile.core.server

import com.mamadcraft.mobile.core.model.ServerInstance
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Runs a local Java Edition server process when a JVM is available on the
 * device (for example Termux with OpenJDK). This is intentionally honest
 * about capability: without a JVM, [findJavaExecutable] returns null and the
 * UI explains the options instead of pretending to run a server.
 */
class LocalServerManager(private val scope: CoroutineScope) {

    private val processes = ConcurrentHashMap<String, java.lang.Process>()
    private val _runningIds = MutableStateFlow<Set<String>>(emptySet())
    val runningIds: StateFlow<Set<String>> = _runningIds.asStateFlow()

    fun isRunning(serverId: String): Boolean = processes.containsKey(serverId)

    /**
     * Looks for a `java` binary on PATH or in well-known Termux locations.
     * Returns the executable path or null.
     */
    fun findJavaExecutable(): String? {
        val termuxCandidates = listOf(
            "/data/data/com.termux/files/usr/bin/java",
            "/system/bin/java",
        )
        for (candidate in termuxCandidates) {
            val file = File(candidate)
            if (file.exists() && file.canExecute()) return candidate
        }
        return try {
            val process = ProcessBuilder("sh", "-c", "command -v java")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText().trim()
            process.waitFor(5, TimeUnit.SECONDS)
            if (process.exitValue() == 0 && output.isNotBlank()) output else null
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Starts the server jar found in [workDir]. Appends console output to
     * [buffer]. Returns failure with an actionable message when preconditions
     * are missing (no jar, EULA not accepted, already running).
     */
    suspend fun start(
        instance: ServerInstance,
        workDir: File,
        javaExecutable: String,
        buffer: ConsoleLogBuffer,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (processes.containsKey(instance.id)) {
            return@withContext Result.failure(IllegalStateException("Server is already running"))
        }
        val jar = findServerJar(workDir)
            ?: return@withContext Result.failure(IllegalStateException("No server jar found in ${workDir.path}"))
        val eulaFile = File(workDir, "eula.txt")
        if (!eulaFile.exists() || !eulaFile.readText().contains("eula=true")) {
            return@withContext Result.failure(IllegalStateException("EULA is not accepted in eula.txt"))
        }
        try {
            val process = ProcessBuilder(
                javaExecutable,
                "-Xmx${instance.memoryMb}M",
                "-Xms${minOf(instance.memoryMb, 1024)}M",
                "-jar",
                jar.name,
                "nogui",
            )
                .directory(workDir)
                .redirectErrorStream(true)
                .start()
            processes[instance.id] = process
            publishRunning()

            buffer.append("[Mamad Craft] Starting ${jar.name} (Xmx ${instance.memoryMb} MB)")
            scope.launch(Dispatchers.IO) {
                try {
                    process.inputStream.bufferedReader().forEachLine { line -> buffer.append(line) }
                } catch (e: Exception) {
                    buffer.append("[Mamad Craft] Output stream closed: ${e.message}")
                }
                val exitCode = process.waitFor()
                buffer.append("[Mamad Craft] Server process exited with code $exitCode")
                processes.remove(instance.id)
                publishRunning()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            processes.remove(instance.id)
            publishRunning()
            Result.failure(e)
        }
    }

    /** Sends "stop" to stdin, waits, then force-kills as a last resort. */
    suspend fun stop(serverId: String, buffer: ConsoleLogBuffer): Result<Unit> = withContext(Dispatchers.IO) {
        val process = processes[serverId]
            ?: return@withContext Result.failure(IllegalStateException("Server is not running"))
        try {
            runCatching {
                process.outputStream.write("stop\n".toByteArray())
                process.outputStream.flush()
            }
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                buffer.append("[Mamad Craft] Process did not stop in time — destroyed forcibly")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Writes an arbitrary command to the running server's stdin. */
    suspend fun sendCommand(serverId: String, command: String): Boolean = withContext(Dispatchers.IO) {
        val process = processes[serverId] ?: return@withContext false
        runCatching {
            process.outputStream.write((command + "\n").toByteArray())
            process.outputStream.flush()
        }.isSuccess
    }

    private fun findServerJar(workDir: File): File? {
        val files = workDir.listFiles { f -> f.isFile && f.extension == "jar" } ?: return null
        val preferred = files.firstOrNull { it.name.endsWith("-server.jar") || it.name.startsWith("server") }
        return preferred ?: files.firstOrNull()
    }

    private fun publishRunning() {
        _runningIds.value = processes.keys.toSet()
    }
}
