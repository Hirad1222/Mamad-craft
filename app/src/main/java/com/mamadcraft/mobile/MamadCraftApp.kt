package com.mamadcraft.mobile

import android.app.Application
import com.mamadcraft.mobile.core.backup.BackupManager
import com.mamadcraft.mobile.core.files.LocalFileRepository
import com.mamadcraft.mobile.core.files.SftpFileRepository
import com.mamadcraft.mobile.core.files.ServerFileRepository
import com.mamadcraft.mobile.core.mods.ModManager
import com.mamadcraft.mobile.core.model.ServerInstance
import com.mamadcraft.mobile.core.model.ServerRuntime
import com.mamadcraft.mobile.core.network.DiagnosticsRunner
import com.mamadcraft.mobile.core.network.PublicIpService
import com.mamadcraft.mobile.core.security.CredentialStore
import com.mamadcraft.mobile.core.server.ConsoleLogBuffer
import com.mamadcraft.mobile.core.server.LocalServerManager
import com.mamadcraft.mobile.core.server.RemoteServerController
import com.mamadcraft.mobile.core.ssh.SshOperations
import com.mamadcraft.mobile.data.ServerRepository
import com.mamadcraft.mobile.data.SettingsRepository
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container. Kept intentionally small and explicit.
 */
class AppContainer(app: Application) {

    val appContext: android.content.Context = app.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settings = SettingsRepository(app)
    val credentials = CredentialStore(app)
    val servers = ServerRepository(settings, credentials)

    val sshOperations = SshOperations(credentials)
    val remote = RemoteServerController(sshOperations)
    val localServers = LocalServerManager(appScope)
    val publicIpService = PublicIpService()
    val diagnostics = DiagnosticsRunner(publicIpService)

    private val backupsRoot = File(app.filesDir, "backups")
    private val serversRoot = File(app.filesDir, "servers")
    val backupManager = BackupManager(backupsRoot)
    val mods = ModManager(backupManager)

    private val consoleBuffers = ConcurrentHashMap<String, ConsoleLogBuffer>()
    fun consoleBuffer(serverId: String): ConsoleLogBuffer =
        consoleBuffers.computeIfAbsent(serverId) { ConsoleLogBuffer() }

    fun serverDir(serverId: String): File = File(serversRoot, serverId)

    fun fileRepository(instance: ServerInstance, credentialsForRemote: RemoteSecrets?): ServerFileRepository =
        when (instance.runtime) {
            ServerRuntime.LOCAL -> LocalFileRepository(serverDir(instance.id))
            ServerRuntime.REMOTE -> {
                val secrets = credentialsForRemote
                    ?: credentials.loadRemoteCredentials(instance.id)
                SftpFileRepository(
                    host = instance.hostAddress.orEmpty(),
                    port = instance.sshPort,
                    user = instance.sshUser ?: "root",
                    password = secrets?.sshPassword.orEmpty(),
                    basePath = instance.remoteWorkDir ?: ".",
                )
            }
        }

    /** Creates the on-device file skeleton for a local server configuration. */
    fun scaffoldLocalServer(instance: ServerInstance, eulaAccepted: Boolean): File {
        val dir = serverDir(instance.id)
        dir.mkdirs()
        if (instance.edition == com.mamadcraft.mobile.core.model.ServerEdition.JAVA) {
            File(dir, "server.properties").writeText(
                com.mamadcraft.mobile.core.properties.ServerPropertiesGenerator.generate(instance),
            )
            val eula = File(dir, "eula.txt")
            eula.writeText(
                if (eulaAccepted) {
                    com.mamadcraft.mobile.core.properties.ServerPropertiesGenerator.generateEula()
                } else {
                    "# eula=false — accept the Minecraft EULA in the app before starting.\neula=false\n"
                },
            )
            for (name in listOf("world", "world_nether", "world_the_end", "logs")) {
                File(dir, name).mkdirs()
            }
            val pluginDir = com.mamadcraft.mobile.core.model.VersionCatalog.pluginDirName(instance.software)
            if (pluginDir != null) File(dir, pluginDir).mkdirs()
        } else {
            File(dir, "server.properties").writeText(
                com.mamadcraft.mobile.core.properties.ServerPropertiesGenerator.generateBedrock(instance),
            )
            File(dir, "worlds").mkdirs()
        }
        return dir
    }
}

/** Alias used by UI code when passing credentials explicitly. */
typealias RemoteSecrets = com.mamadcraft.mobile.core.model.RemoteCredentials

class MamadCraftApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
