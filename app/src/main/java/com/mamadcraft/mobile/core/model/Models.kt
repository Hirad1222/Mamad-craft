package com.mamadcraft.mobile.core.model

import kotlinx.serialization.Serializable

/** Minecraft platform the server targets. */
enum class ServerEdition { JAVA, BEDROCK }

/**
 * Where the server actually runs.
 *
 * LOCAL  = configuration + files live on this device; running a real Java
 *          server on-device additionally requires a JVM (e.g. Termux+OpenJDK).
 * REMOTE = the game runs on a PC or VPS; this app manages it over RCON/SSH/SFTP.
 */
enum class ServerRuntime { LOCAL, REMOTE }

/** Compatible server software flavors supported by configuration management. */
enum class ServerSoftware { VANILLA, PAPER, SPIGOT, FABRIC, FORGE, BEDROCK_DEDICATED }

/** Detected type of a mod/plugin jar based on the manifests inside it. */
enum class ModType { FABRIC, FORGE, NEOFORGE, BUKKIT, UNKNOWN }

/**
 * A managed Minecraft server configuration.
 *
 * Secret values (RCON/SSH passwords) are never stored here; they live in
 * [com.mamadcraft.mobile.core.security.CredentialStore] backed by
 * Android Keystore-encrypted storage.
 */
@Serializable
data class ServerInstance(
    val id: String,
    val name: String,
    val edition: ServerEdition = ServerEdition.JAVA,
    val software: ServerSoftware = ServerSoftware.VANILLA,
    val version: String = "",
    val port: Int = 25565,
    val rconPort: Int = 25575,
    val maxPlayers: Int = 10,
    val memoryMb: Int = 2048,
    val gameMode: String = "survival",
    val difficulty: String = "normal",
    val motd: String = "Mamad Craft",
    val pvpEnabled: Boolean = true,
    val onlineMode: Boolean = true,
    val runtime: ServerRuntime = ServerRuntime.LOCAL,
    val hostAddress: String? = null,
    val sshPort: Int = 22,
    val sshUser: String? = null,
    val useSshTunnel: Boolean = false,
    val remoteWorkDir: String? = null,
    val remoteJarName: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/** Passwords kept in encrypted storage, keyed by server id. */
@Serializable
data class RemoteCredentials(
    val rconPassword: String? = null,
    val sshPassword: String? = null,
)

/** Result of a live server status probe (Server List Ping). */
data class StatusInfo(
    val online: Boolean,
    val versionName: String? = null,
    val protocolVersion: Int? = null,
    val motd: String? = null,
    val playersOnline: Int? = null,
    val playersMax: Int? = null,
    val latencyMs: Long? = null,
    val source: String = "ping",
    val error: String? = null,
)

/** Result of a plain TCP reachability probe. */
data class ReachResult(val reachable: Boolean, val latencyMs: Long? = null)

/** One entry in a server file browser (local directory or SFTP host). */
data class FileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0,
)

/** One backup archive on disk. */
data class BackupEntry(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val timestampMs: Long,
)

/** Metadata parsed out of a mod/plugin jar (never executed). */
@Serializable
data class ModManifest(
    val type: ModType,
    val modId: String? = null,
    val name: String? = null,
    val version: String? = null,
    val mcVersionConstraint: String? = null,
)

/** A mod/plugin jar on disk together with its parsed metadata. */
data class ModFileInfo(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val manifest: ModManifest?,
)
