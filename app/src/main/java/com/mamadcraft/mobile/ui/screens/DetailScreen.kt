package com.mamadcraft.mobile.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mamadcraft.mobile.AppContainer
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.model.ServerInstance
import com.mamadcraft.mobile.core.model.ServerRuntime
import com.mamadcraft.mobile.core.model.StatusInfo
import com.mamadcraft.mobile.core.rcon.RconAuthException
import com.mamadcraft.mobile.core.server.RemoteServerController
import com.mamadcraft.mobile.core.ssh.SshSecurityException
import com.mamadcraft.mobile.ui.components.ConfirmDialog
import com.mamadcraft.mobile.ui.screens.sections.BackupsSection
import com.mamadcraft.mobile.ui.screens.sections.ConsoleSection
import com.mamadcraft.mobile.ui.screens.sections.FilesSection
import com.mamadcraft.mobile.ui.screens.sections.ModsSection
import com.mamadcraft.mobile.ui.screens.sections.NetworkSection
import com.mamadcraft.mobile.ui.screens.sections.OverviewSection
import com.mamadcraft.mobile.util.VmFactory
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

data class UiNotice(
    @StringRes val resId: Int,
    val args: List<String> = emptyList(),
    val isError: Boolean = false,
)

class DetailViewModel(
    val container: AppContainer,
    val serverId: String,
) : ViewModel() {

    fun appContext(): android.content.Context = container.appContext

    val server = MutableStateFlow<ServerInstance?>(null)
    val console = container.consoleBuffer(serverId)
    val running = container.localServers.runningIds

    val status = MutableStateFlow<StatusInfo?>(null)
    val notice = MutableStateFlow<UiNotice?>(null)
    val busy = MutableStateFlow(false)
    val javaPath = MutableStateFlow<String?>(null)
    val localDirPath = MutableStateFlow("")

    private var consoleSession: RemoteServerController.RconSession? = null
    val consoleConnected = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            container.servers.servers.collect { list ->
                server.value = list.firstOrNull { it.id == serverId }
            }
        }
        javaPath.value = container.localServers.findJavaExecutable()
        localDirPath.value = container.serverDir(serverId).absolutePath
        refreshStatus()
    }

    fun refreshStatus() {
        val instance = server.value ?: container.servers.serverById(serverId) ?: return
        viewModelScope.launch {
            status.value = container.remote.fetchStatus(instance)
        }
    }

    fun start() {
        val instance = server.value ?: return
        viewModelScope.launch {
            busy.value = true
            when (instance.runtime) {
                ServerRuntime.LOCAL -> {
                    val java = javaPath.value
                        ?: container.localServers.findJavaExecutable()
                    if (java == null) {
                        notice.value = UiNotice(R.string.err_no_jvm, isError = true)
                    } else {
                        val result = container.localServers.start(
                            instance,
                            container.serverDir(instance.id),
                            java,
                            console,
                        )
                        notice.value = if (result.isSuccess) {
                            UiNotice(R.string.detail_notice_started)
                        } else {
                            UiNotice(
                                R.string.detail_notice_start_failed,
                                isError = true,
                            )
                        }
                    }
                }

                ServerRuntime.REMOTE -> {
                    val credentials = container.credentials.loadRemoteCredentials(instance.id)
                    if (credentials == null) {
                        notice.value = UiNotice(R.string.err_no_credentials, isError = true)
                    } else {
                        val result = container.remote.startViaSsh(instance, credentials, eulaAccepted = true)
                        notice.value = if (result.isSuccess) {
                            UiNotice(R.string.detail_notice_started)
                        } else {
                            UiNotice(R.string.detail_notice_start_failed, isError = true)
                        }
                    }
                }
            }
            refreshStatus()
            busy.value = false
        }
    }

    fun stop() {
        val instance = server.value ?: return
        viewModelScope.launch {
            busy.value = true
            val result = when (instance.runtime) {
                ServerRuntime.LOCAL -> container.localServers.stop(instance.id, console)
                ServerRuntime.REMOTE -> {
                    val credentials = container.credentials.loadRemoteCredentials(instance.id)
                    if (credentials == null) {
                        Result.failure(IllegalStateException("no credentials"))
                    } else {
                        container.remote.stop(instance, credentials)
                    }
                }
            }
            notice.value = if (result.isSuccess) {
                UiNotice(R.string.detail_notice_stopped)
            } else {
                UiNotice(R.string.detail_notice_stop_failed, isError = true)
            }
            refreshStatus()
            busy.value = false
        }
    }

    fun restart() {
        stop()
        viewModelScope.launch {
            kotlinx.coroutines.delay(3000)
            start()
        }
    }

    fun connectConsole() {
        val instance = server.value ?: return
        viewModelScope.launch {
            busy.value = true
            when (instance.runtime) {
                ServerRuntime.LOCAL -> {
                    // Local consoles are fed directly by the running process.
                    consoleConnected.value = true
                }

                ServerRuntime.REMOTE -> {
                    val credentials = container.credentials.loadRemoteCredentials(instance.id)
                    if (credentials == null) {
                        notice.value = UiNotice(R.string.err_no_credentials, isError = true)
                    } else {
                        val result = container.remote.openConsoleSession(instance, credentials, instance.useSshTunnel)
                        result.onSuccess { session ->
                            consoleSession = session
                            consoleConnected.value = true
                            console.append("[Mamad Craft] RCON connected")
                        }.onFailure { error ->
                            notice.value = when (error) {
                                is RconAuthException -> UiNotice(R.string.err_auth_failed, isError = true)
                                is SshSecurityException -> UiNotice(R.string.err_host_key_changed, isError = true)
                                is UnsupportedOperationException -> UiNotice(R.string.editor_software_note_bedrock, isError = true)
                                else -> UiNotice(R.string.err_connection_failed, listOf(error.message.orEmpty()), true)
                            }
                        }
                    }
                }
            }
            busy.value = false
        }
    }

    fun disconnectConsole() {
        consoleSession?.close()
        consoleSession = null
        container.sshOperations.close()
        consoleConnected.value = false
        console.append("[Mamad Craft] Console disconnected")
    }

    fun sendCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            console.append("» $trimmed")
            val instance = server.value ?: return@launch
            when (instance.runtime) {
                ServerRuntime.LOCAL -> {
                    val ok = container.localServers.sendCommand(instance.id, trimmed)
                    if (!ok) console.append("[Mamad Craft] Server is not running — command not sent")
                }

                ServerRuntime.REMOTE -> {
                    val session = consoleSession
                    if (session == null) {
                        console.append("[Mamad Craft] Not connected")
                    } else {
                        session.send(trimmed).onSuccess { response ->
                            if (response.isNotBlank()) console.append(response)
                        }.onFailure { error ->
                            console.append("[Mamad Craft] ${error.message}")
                            consoleConnected.value = false
                            consoleSession = null
                        }
                    }
                }
            }
        }
    }

    fun deleteServer(onDeleted: () -> Unit) {
        viewModelScope.launch {
            consoleSession?.close()
            container.sshOperations.close()
            container.servers.delete(serverId)
            File(container.serverDir(serverId).path).deleteRecursively()
            onDeleted()
        }
    }

    override fun onCleared() {
        super.onCleared()
        consoleSession?.close()
    }
}

private enum class DetailTab { OVERVIEW, CONSOLE, FILES, MODS, BACKUPS, NETWORK }

@Composable
fun DetailScreen(
    container: AppContainer,
    serverId: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
) {
    val viewModel: DetailViewModel = viewModel(
        key = serverId,
        factory = VmFactory { DetailViewModel(container, serverId) },
    )
    val server by viewModel.server.collectAsState()
    var tab by remember { mutableStateOf(DetailTab.OVERVIEW) }
    var showDelete by remember { mutableStateOf(false) }

    LaunchedEffect(server?.id) {
        if (server != null) viewModel.refreshStatus()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    server?.name.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    server?.version.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { server?.let { onEdit(it.id) } }) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit))
            }
            IconButton(onClick = { showDelete = true }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.detail_delete))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            val tabs = listOf(
                DetailTab.OVERVIEW to R.string.detail_overview,
                DetailTab.CONSOLE to R.string.detail_console,
                DetailTab.FILES to R.string.detail_files,
                DetailTab.MODS to R.string.detail_mods,
                DetailTab.BACKUPS to R.string.detail_backups,
                DetailTab.NETWORK to R.string.detail_network,
            )
            tabs.forEach { (tabValue, label) ->
                FilterChip(
                    selected = tab == tabValue,
                    onClick = { tab = tabValue },
                    label = { Text(stringResource(label)) },
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
        }

        when (tab) {
            DetailTab.OVERVIEW -> OverviewSection(viewModel, onBack)
            DetailTab.CONSOLE -> ConsoleSection(viewModel)
            DetailTab.FILES -> FilesSection(viewModel)
            DetailTab.MODS -> ModsSection(viewModel)
            DetailTab.BACKUPS -> BackupsSection(viewModel)
            DetailTab.NETWORK -> NetworkSection(viewModel)
        }
    }

    if (showDelete) {
        ConfirmDialog(
            title = stringResource(R.string.servers_delete_confirm_title),
            body = stringResource(R.string.servers_delete_confirm_body),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                showDelete = false
                viewModel.deleteServer(onDeleted)
            },
            onDismiss = { showDelete = false },
        )
    }
}
