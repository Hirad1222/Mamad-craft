package com.mamadcraft.mobile.core.backup

import com.mamadcraft.mobile.core.model.BackupEntry
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Creates and restores zip backups of world directories and server.properties.
 *
 * Restore is protected against zip-slip: entries whose canonical path escapes
 * the target directory are rejected (see SECURITY.md).
 */
class BackupManager(private val backupsRoot: File) {

    @Throws(IOException::class)
    fun createBackup(serverDir: File, serverId: String, includePaths: List<String>, label: String? = null): BackupEntry {
        if (!serverDir.exists()) throw IOException("Server directory does not exist: ${serverDir.path}")
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val safeLabel = sanitizeFileName(label ?: "backup")
        val targetDir = File(backupsRoot, serverId)
        if (!targetDir.exists() && !targetDir.mkdirs()) throw IOException("Cannot create backup directory")
        val target = File(targetDir, "$safeLabel-$stamp.zip")

        ZipOutputStream(BufferedOutputStream(FileOutputStream(target))).use { zip ->
            for (relative in includePaths) {
                val source = File(serverDir, relative)
                if (source.isDirectory) {
                    zipDirectory(source, relative, zip)
                } else if (source.isFile) {
                    zipFile(source, relative, zip)
                }
            }
        }
        return entryFrom(target)
    }

    fun listBackups(serverId: String): List<BackupEntry> {
        val dir = File(backupsRoot, serverId)
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".zip") }
            ?.map { entryFrom(it) }
            ?.sortedByDescending { it.timestampMs }
            ?: emptyList()
    }

    @Throws(IOException::class, SecurityException::class)
    fun restore(archive: File, targetDir: File) {
        val canonicalTarget = targetDir.canonicalFile
        ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val outFile = File(targetDir, entry.name)
                val canonicalOut = outFile.canonicalFile
                if (canonicalOut.path != canonicalTarget.path && !canonicalOut.path.startsWith(canonicalTarget.path + File.separator)) {
                    throw SecurityException("Blocked archive path outside target directory: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { output -> zip.copyTo(output) }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }

    fun delete(archive: File): Boolean = archive.delete()

    /** Removes every backup belonging to a server (used when deleting it). */
    fun deleteAllBackups(serverId: String): Boolean {
        val dir = File(backupsRoot, serverId)
        return dir.deleteRecursively()
    }

    private fun entryFrom(file: File): BackupEntry = BackupEntry(
        fileName = file.name,
        absolutePath = file.absolutePath,
        sizeBytes = file.length(),
        timestampMs = file.lastModified(),
    )

    private fun zipFile(file: File, entryName: String, zip: ZipOutputStream) {
        zip.putNextEntry(ZipEntry(entryName.replace("\\", "/")))
        FileInputStream(file).use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun zipDirectory(dir: File, prefix: String, zip: ZipOutputStream) {
        val canonicalRoot = dir.canonicalFile
        dir.walkTopDown().forEach { file ->
            if (file.isFile) {
                val relative = file.canonicalFile.relativeToOrNull(canonicalRoot)?.invariantSeparatorsPath
                    ?: return@forEach
                zipFile(file, (prefix.trimEnd('/') + "/" + relative).trimStart('/'), zip)
            }
        }
    }

    private fun sanitizeFileName(name: String): String =
        name.trim()
            .replace(Regex("\\s+"), "-")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(40)
            .ifEmpty { "backup" }

    companion object {
        /** Exposed for tests: sha-256 of a file, used to verify restore fidelity. */
        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(8192)
                var read = input.read(buffer)
                while (read >= 0) {
                    digest.update(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
