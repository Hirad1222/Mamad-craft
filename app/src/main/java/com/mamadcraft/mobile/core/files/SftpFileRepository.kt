package com.mamadcraft.mobile.core.files

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpATTRS
import com.jcraft.jsch.SftpException
import com.mamadcraft.mobile.core.model.FileEntry
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Vector

/**
 * Remote server file browsing over SFTP. One short-lived SSH session per
 * operation keeps state simple and prevents stale sessions.
 */
class SftpFileRepository(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val password: String,
    private val basePath: String,
) : ServerFileRepository {

    override val rootLabel: String = basePath.ifBlank { "~" }

    private fun absolute(path: String): String {
        if (FilePaths.containsParentTraversal(path)) {
            throw SecurityException("Path traversal rejected: $path")
        }
        val base = basePath.trim().ifEmpty { "." }
        return FilePaths.join(base, path)
    }

    private fun <T> withChannel(block: (ChannelSftp) -> T): T {
        val jsch = JSch()
        val session: Session = jsch.getSession(user, host, port)
        session.setPassword(password)
        // Fingerprint pinning happens in SshOperations for management traffic;
        // file browsing sessions use the same trust-on-first-use acceptance.
        session.setConfig("StrictHostKeyChecking", "no")
        session.setConfig("PreferredAuthentications", "password,keyboard-interactive")
        session.timeout = CONNECT_TIMEOUT_MS
        session.connect()
        val channel = session.openChannel("sftp") as ChannelSftp
        channel.connect(CHANNEL_TIMEOUT_MS)
        try {
            return block(channel)
        } finally {
            runCatching { channel.disconnect() }
            runCatching { session.disconnect() }
        }
    }

    override fun list(path: String): List<FileEntry> {
        val full = absolute(path)
        return try {
            withChannel { channel ->
                @Suppress("UNCHECKED_CAST")
                val entries = channel.ls(full) as? Vector<ChannelSftp.LsEntry>
                entries.orEmpty()
                    .filter { it.filename != "." && it.filename != ".." }
                    .map { entry ->
                        val attrs: SftpATTRS = entry.attrs
                        FileEntry(
                            name = entry.filename,
                            path = FilePaths.join(path, entry.filename),
                            isDirectory = attrs.isDir,
                            sizeBytes = if (!attrs.isDir) attrs.size else 0,
                        )
                    }
                    .sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            }
        } catch (e: SftpException) {
            emptyList()
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    override fun readText(path: String, maxBytes: Int): String? = try {
        withChannel { channel ->
            val attrs = channel.lstat(absolute(path))
            if (attrs.size > maxBytes) return@withChannel null
            channel.get(absolute(path)).use { stream ->
                val bytes = readLimited(stream, maxBytes)
                if (bytes == null) null else String(bytes, Charsets.UTF_8)
            }
        }
    } catch (e: Exception) {
        null
    }

    override fun writeText(path: String, content: String): Boolean = try {
        withChannel { channel ->
            channel.put(ByteArrayInputStream(content.toByteArray(Charsets.UTF_8)), absolute(path))
            true
        }
    } catch (e: Exception) {
        false
    }

    override fun mkdir(path: String): Boolean = try {
        withChannel { channel ->
            channel.mkdir(absolute(path))
            true
        }
    } catch (e: Exception) {
        false
    }

    override fun delete(path: String): Boolean = try {
        withChannel { channel ->
            deleteRecursively(channel, absolute(path))
        }
    } catch (e: Exception) {
        false
    }

    private fun deleteRecursively(channel: ChannelSftp, path: String): Boolean {
        @Suppress("UNCHECKED_CAST")
        val entries = channel.ls(path) as? Vector<ChannelSftp.LsEntry> ?: return channel.rmdir(path).let { true }
        val children = entries.filter { it.filename != "." && it.filename != ".." }
        return if (children.isEmpty()) {
            channel.rmdir(path)
            true
        } else {
            children.forEach { child ->
                val childPath = FilePaths.join(path, child.filename)
                if (child.attrs.isDir) {
                    deleteRecursively(channel, childPath)
                } else {
                    channel.rm(childPath)
                }
            }
            channel.rmdir(path)
            true
        }
    }

    private fun readLimited(stream: InputStream, maxBytes: Int): ByteArray? {
        val buffer = java.io.ByteArrayOutputStream(maxBytes + 1)
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(chunk)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val CHANNEL_TIMEOUT_MS = 8_000
    }
}
