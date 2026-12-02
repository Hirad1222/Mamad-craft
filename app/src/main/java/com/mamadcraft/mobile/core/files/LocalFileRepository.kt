package com.mamadcraft.mobile.core.files

import com.mamadcraft.mobile.core.model.FileEntry
import java.io.File

/**
 * Local server file browser rooted at a server directory, with strict
 * canonical-path containment so the UI can never escape the server root.
 */
class LocalFileRepository(private val root: File) : ServerFileRepository {

    override val rootLabel: String = root.absolutePath

    private fun resolve(path: String): File {
        if (FilePaths.containsParentTraversal(path)) {
            throw SecurityException("Path traversal rejected: $path")
        }
        val base = root.canonicalFile
        val candidate = File(base, path.ifBlank { "." }).canonicalFile
        if (candidate.path != base.path && !candidate.path.startsWith(base.path + File.separator)) {
            throw SecurityException("Path escapes server root: $path")
        }
        return candidate
    }

    private fun relativePathOf(file: File): String {
        val base = root.canonicalFile
        val relative = file.canonicalFile.relativeToOrNull(base)
        return relative?.invariantSeparatorsPath ?: ""
    }

    override fun list(path: String): List<FileEntry> {
        val dir = try {
            resolve(path)
        } catch (e: SecurityException) {
            return emptyList()
        }
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.map { file ->
                FileEntry(
                    name = file.name,
                    path = relativePathOf(file),
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isFile) file.length() else 0,
                )
            }
            ?.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            ?: emptyList()
    }

    override fun readText(path: String, maxBytes: Int): String? {
        val file = try {
            resolve(path)
        } catch (e: SecurityException) {
            return null
        }
        if (!file.isFile) return null
        if (file.length() > maxBytes) return null
        return try {
            file.readText()
        } catch (e: Exception) {
            null
        }
    }

    override fun writeText(path: String, content: String): Boolean = try {
        val file = resolve(path)
        file.parentFile?.mkdirs()
        file.writeText(content)
        true
    } catch (e: Exception) {
        false
    }

    override fun mkdir(path: String): Boolean = try {
        resolve(path).mkdirs()
    } catch (e: Exception) {
        false
    }

    override fun delete(path: String): Boolean = try {
        val file = resolve(path)
        if (file == root.canonicalFile || file.path == root.canonicalFile.path) {
            false
        } else {
            file.deleteRecursively()
        }
    } catch (e: Exception) {
        false
    }
}
