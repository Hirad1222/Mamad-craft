package com.mamadcraft.mobile.core.files

import com.mamadcraft.mobile.core.model.FileEntry

/**
 * Unified file browsing contract for local server directories and remote
 * hosts (SFTP). Paths are relative to the repository root; implementations
 * MUST reject paths that escape the root.
 */
interface ServerFileRepository {
    val rootLabel: String

    fun list(path: String): List<FileEntry>

    /** Returns null when the file is too large to open as text. */
    fun readText(path: String, maxBytes: Int = MAX_TEXT_BYTES): String?

    fun writeText(path: String, content: String): Boolean

    fun mkdir(path: String): Boolean

    fun delete(path: String): Boolean

    companion object {
        const val MAX_TEXT_BYTES = 256 * 1024
    }
}

/** Shared path helpers for both backends. */
object FilePaths {

    fun normalize(path: String): String = path
        .replace("\\", "/")
        .split('/')
        .filter { it.isNotEmpty() && it != "." }
        .joinToString("/")

    /** True when any segment is ".." — such paths must be rejected outright. */
    fun containsParentTraversal(path: String): Boolean =
        normalize(path).split('/').contains("..")

    fun join(base: String, child: String): String {
        val b = normalize(base)
        val c = normalize(child)
        return if (b.isEmpty()) c else "$b/$c"
    }
}
