package com.mamadcraft.mobile.core.model

/**
 * Curated version catalog. These lists are metadata only: the app never
 * downloads server software automatically. Users can type any version.
 */
object VersionCatalog {

    val javaVersionsBySoftware: Map<ServerSoftware, List<String>> = mapOf(
        ServerSoftware.VANILLA to listOf(
            "1.21.4", "1.21.1", "1.20.6", "1.20.4", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.8.9",
        ),
        ServerSoftware.PAPER to listOf(
            "1.21.4", "1.21.1", "1.20.6", "1.20.4", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.8.8",
        ),
        ServerSoftware.SPIGOT to listOf(
            "1.21.4", "1.21.1", "1.20.6", "1.20.4", "1.19.4", "1.18.2", "1.16.5", "1.12.2",
        ),
        ServerSoftware.FABRIC to listOf(
            "1.21.4", "1.21.1", "1.20.6", "1.20.4", "1.19.4", "1.18.2", "1.16.5", "1.14.4",
        ),
        ServerSoftware.FORGE to listOf(
            "1.21.4", "1.21.1", "1.20.6", "1.20.1", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.7.10",
        ),
    )

    val bedrockVersions: List<String> = listOf(
        "1.21.51", "1.21.44", "1.21.2", "1.20.62", "1.20.15", "1.19.63",
    )

    fun versionsFor(edition: ServerEdition, software: ServerSoftware): List<String> =
        if (edition == ServerEdition.BEDROCK) {
            bedrockVersions
        } else {
            javaVersionsBySoftware[software].orEmpty()
        }

    /** Directory name for plugins/mods, or null when unsupported. */
    fun pluginDirName(software: ServerSoftware): String? = when (software) {
        ServerSoftware.PAPER, ServerSoftware.SPIGOT -> "plugins"
        ServerSoftware.FABRIC, ServerSoftware.FORGE -> "mods"
        ServerSoftware.VANILLA, ServerSoftware.BEDROCK_DEDICATED -> null
    }

    fun defaultPort(edition: ServerEdition): Int = when (edition) {
        ServerEdition.JAVA -> 25565
        ServerEdition.BEDROCK -> 19132
    }

    /** RCON only exists for Java servers; the same default port is kept for
     *  Bedrock configurations so validation stays consistent. */
    fun defaultRconPort(edition: ServerEdition): Int = 25575

    /** Standard world directories used when creating backups. */
    fun worldDirectories(edition: ServerEdition): List<String> = when (edition) {
        ServerEdition.JAVA -> listOf("world", "world_nether", "world_the_end")
        ServerEdition.BEDROCK -> listOf("worlds")
    }
}
