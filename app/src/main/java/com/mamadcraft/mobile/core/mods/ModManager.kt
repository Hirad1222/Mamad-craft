package com.mamadcraft.mobile.core.mods

import com.mamadcraft.mobile.core.backup.BackupManager
import com.mamadcraft.mobile.core.model.BackupEntry
import com.mamadcraft.mobile.core.model.ModFileInfo
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Lists, imports and removes mod/plugin jars. Import is manual (SAF file
 * picker), deletion always creates a backup zip first. Nothing here executes
 * downloaded code — jars are only inspected via their zip metadata.
 */
class ModManager(private val backupManager: BackupManager) {

    fun listMods(targetDir: File): List<ModFileInfo> {
        if (!targetDir.exists()) return emptyList()
        return targetDir.listFiles { f -> f.isFile && f.name.endsWith(".jar") }
            ?.map { file ->
                ModFileInfo(
                    fileName = file.name,
                    absolutePath = file.absolutePath,
                    sizeBytes = file.length(),
                    manifest = runCatching {
                        com.mamadcraft.mobile.core.mods.ModManifestParser.parseJar(file)
                    }.getOrNull(),
                )
            }
            ?.sortedBy { it.fileName.lowercase() }
            ?: emptyList()
    }

    @Throws(IOException::class)
    fun importMod(targetDir: File, source: InputStream, suggestedName: String?): ModFileInfo {
        if (!targetDir.exists()) targetDir.mkdirs()
        val fileName = sanitizeJarName(suggestedName)
        val target = uniqueTarget(File(targetDir, fileName))
        target.outputStream().use { output -> source.copyTo(output) }
        val manifest = ModManifestParser.parseJar(target)
        return ModFileInfo(target.name, target.absolutePath, target.length(), manifest)
    }

    /** Deletes a jar after zipping it into the backups directory. */
    fun deleteWithBackup(serverId: String, file: File, serverDir: File): Result<BackupEntry> {
        if (!file.exists()) return Result.failure(IOException("File no longer exists"))
        return try {
            val entry = backupManager.createBackup(
                serverDir = serverDir,
                serverId = serverId,
                includePaths = listOf(file.relativeTo(serverDir).invariantSeparatorsPath),
                label = "mod-" + file.nameWithoutExtension,
            )
            if (file.delete()) {
                Result.success(entry)
            } else {
                Result.failure(IOException("Delete failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sanitizeJarName(name: String?): String {
        val base = name?.substringAfterLast('/')?.substringAfterLast('\\') ?: "imported-mod.jar"
        val cleaned = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (cleaned.endsWith(".jar")) cleaned else "$cleaned.jar"
    }

    private fun uniqueTarget(target: File): File {
        if (!target.exists()) return target
        val stem = target.nameWithoutExtension
        var counter = 1
        var candidate = File(target.parentFile, "$stem-$counter.jar")
        while (candidate.exists()) {
            counter++
            candidate = File(target.parentFile, "$stem-$counter.jar")
        }
        return candidate
    }
}
