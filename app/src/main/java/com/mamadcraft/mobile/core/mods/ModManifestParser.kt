package com.mamadcraft.mobile.core.mods

import com.mamadcraft.mobile.core.model.ModManifest
import com.mamadcraft.mobile.core.model.ModType
import com.mamadcraft.mobile.util.MiniJson
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * Reads metadata from mod/plugin jars WITHOUT ever executing or downloading
 * anything. Supported manifests:
 *  - fabric.mod.json            (Fabric)
 *  - META-INF/mods.toml         (Forge)
 *  - META-INF/neoforge.mods.toml (NeoForge)
 *  - plugin.yml / paper-plugin.yml (Bukkit/Paper/Spigot)
 *
 * TOML and YAML parsing is deliberately minimal (regex over scalar fields) —
 * enough for manifest identification, never a full parser.
 */
object ModManifestParser {

    private val FORGE_FIELDS = listOf("modId", "displayName", "version", "versionRange")
    private val FORGE_FIELD_REGEX = Regex("(\\w+)\\s*=\\s*\"([^\"]*)\"")
    private val FORGE_DEPENDENCY_HEADER = Regex("^\\s*\\[\\[?dependencies\\.(\\S+?)\\]?]\\s*$", RegexOption.MULTILINE)

    fun parseJar(file: File): ModManifest? = try {
        file.inputStream().use { parseJarStream(it) }
    } catch (e: Exception) {
        null
    }

    fun parseJarStream(input: InputStream): ModManifest? {
        ZipInputStream(BufferedInput(input)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                when (entry.name) {
                    "fabric.mod.json" -> return parseFabricJson(readText(zip))
                    "META-INF/mods.toml" -> return parseForgeToml(readText(zip), ModType.FORGE)
                    "META-INF/neoforge.mods.toml" -> return parseForgeToml(readText(zip), ModType.NEOFORGE)
                    "plugin.yml" -> return parsePluginYaml(readText(zip), ModType.BUKKIT)
                    "paper-plugin.yml" -> return parsePluginYaml(readText(zip), ModType.BUKKIT)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return null
    }

    internal fun parseFabricJson(text: String): ModManifest? {
        val root = try {
            MiniJson.asMap(MiniJson.parse(text))
        } catch (e: Exception) {
            return null
        } ?: return null
        val depends = MiniJson.asMap(root["depends"])
        return ModManifest(
            type = ModType.FABRIC,
            modId = MiniJson.str(root, "id"),
            name = MiniJson.str(root, "name") ?: MiniJson.str(root, "id"),
            version = MiniJson.str(root, "version"),
            mcVersionConstraint = MiniJson.str(depends, "minecraft"),
        )
    }

    internal fun parseForgeToml(text: String, type: ModType = ModType.FORGE): ModManifest? {
        // Keep the FIRST occurrence of each field: the [[mods]] section (the
        // real mod identity) always precedes [[dependencies.*]] blocks whose
        // own modId keys would otherwise overwrite it.
        val fields = LinkedHashMap<String, String>()
        FORGE_FIELD_REGEX.findAll(text).forEach { match ->
            fields.putIfAbsent(match.groupValues[1], match.groupValues[2])
        }
        val modId = fields["modId"] ?: return null
        // The minecraft dependency block carries the supported version range.
        // Scan each [[dependencies.*]] block separately; the block is the
        // minecraft constraint when its header name or its modId field says
        // "minecraft". Modern Forge/NeoForge files use versionRange, legacy
        // ones may use minecraftVersion.
        var mcConstraint: String? = null
        val headers = FORGE_DEPENDENCY_HEADER.findAll(text).toList()
        headers.forEachIndexed { index, match ->
            val blockStart = match.range.last + 1
            val blockEnd = headers.getOrNull(index + 1)?.range?.first
                ?: minOf(blockStart + 500, text.length)
            val blockText = text.substring(blockStart, blockEnd)
            val blockFields = LinkedHashMap<String, String>()
            FORGE_FIELD_REGEX.findAll(blockText).forEach { m ->
                blockFields.putIfAbsent(m.groupValues[1], m.groupValues[2])
            }
            val isMinecraft = match.groupValues[1] == "minecraft" ||
                blockFields["modId"] == "minecraft"
            if (isMinecraft && mcConstraint == null) {
                mcConstraint = blockFields["minecraftVersion"] ?: blockFields["versionRange"]
            }
        }
        return ModManifest(
            type = type,
            modId = modId,
            name = fields["displayName"] ?: modId,
            version = fields["version"],
            mcVersionConstraint = mcConstraint ?: fields["versionRange"],
        )
    }

    internal fun parsePluginYaml(text: String, type: ModType = ModType.BUKKIT): ModManifest? {
        val fields = parseSimpleYamlTopLevel(text)
        val name = fields["name"] ?: return null
        return ModManifest(
            type = type,
            modId = name,
            name = name,
            version = fields["version"],
            mcVersionConstraint = fields["api-version"],
        )
    }

    /** Top-level `key: value` scalars only; blocks/lists are ignored. */
    internal fun parseSimpleYamlTopLevel(text: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        text.lineSequence().forEach { raw ->
            if (raw.startsWith(" ") || raw.startsWith("\t") || raw.startsWith("#")) return@forEach
            val idx = raw.indexOf(':')
            if (idx <= 0) return@forEach
            val key = raw.substring(0, idx).trim()
            val value = raw.substring(idx + 1).trim()
            if (value.isNotEmpty() && !value.contains(": ")) {
                result[key] = value.trim('"', '\'')
            }
        }
        return result
    }

    private fun readText(zip: ZipInputStream): String {
        val bytes = zip.readBytes()
        return String(bytes, Charsets.UTF_8)
    }

    private class BufferedInput(input: InputStream) : java.io.BufferedInputStream(input, 8192)
}
