package com.mamadcraft.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.mamadcraft.mobile.core.ping.MinecraftPing
import com.mamadcraft.mobile.ui.components.ConfirmDialog
import com.mamadcraft.mobile.ui.components.EmptyState
import com.mamadcraft.mobile.ui.components.StatusDot
import com.mamadcraft.mobile.util.VmFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class ServersViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val servers = container.servers.servers

    private val statuses = MutableStateFlow<Map<String, StatusInfo>>(emptyMap())
    val statusMap = statuses

    fun refreshStatuses() {
        viewModelScope.launch {
            val controller = container.remote
            val map = mutableMapOf<String, StatusInfo>()
            container.servers.servers.value.filter { it.runtime == ServerRuntime.REMOTE }.forEach { instance ->
                map[instance.id] = controller.fetchStatus(instance)
            }
            statuses.value = map
        }
    }
    fun delete(serverId: String) {
        viewModelScope.launch {
            container.servers.delete(serverId)
            // Keep the promise made in the confirm dialog: files and backups go too.
            container.serverDir(serverId).deleteRecursively()
            container.backupManager.deleteAllBackups(serverId)
        }
    }
}

@Composable
fun ServersScreen(
    container: AppContainer,
    onOpenServer: (String) -> Unit,
    onNewServer: () -> Unit,
) {
    val viewModel: ServersViewModel = viewModel(factory = VmFactory { ServersViewModel(container) })
    val servers by viewModel.servers.collectAsState()
    val statuses by viewModel.statusMap.collectAsState()
    var pendingDelete by remember { mutableStateOf<ServerInstance?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.servers_title), style = MaterialTheme.typography.headlineSmall)
            Row {
                IconButton(onClick = { viewModel.refreshStatuses() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.servers_refresh))
                }
            }
        }

        if (servers.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.servers_empty_title),
                body = stringResource(R.string.servers_empty_body),
            )
            TextButton(onClick = onNewServer, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.dash_action_new))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(servers, key = { it.id }) { server ->
                    ServerRow(
                        server = server,
                        status = statuses[server.id],
                        onOpen = { onOpenServer(server.id) },
                        onDelete = { pendingDelete = server },
                    )
                }
            }
        }
    }

    pendingDelete?.let { server ->
        ConfirmDialog(
            title = stringResource(R.string.servers_delete_confirm_title),
            body = stringResource(R.string.servers_delete_confirm_body),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                viewModel.delete(server.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun ServerRow(
    server: ServerInstance,
    status: StatusInfo?,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(online = status?.online, modifier = Modifier.padding(end = 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(server.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = listOf(
                        if (server.runtime == ServerRuntime.REMOTE) stringResource(R.string.servers_badge_remote)
                        else stringResource(R.string.servers_badge_local),
                        if (server.edition == com.mamadcraft.mobile.core.model.ServerEdition.JAVA)
                            stringResource(R.string.servers_badge_java)
                        else stringResource(R.string.servers_badge_bedrock),
                        server.software.name,
                        server.version,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
            }
            TextButton(onClick = onOpen) { Text(stringResource(R.string.dash_manage)) }
        }
    }
}
