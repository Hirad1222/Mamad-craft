package com.mamadcraft.mobile.ui.screens.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.model.ServerRuntime
import com.mamadcraft.mobile.ui.components.CopyableField
import com.mamadcraft.mobile.ui.components.InfoCard
import com.mamadcraft.mobile.ui.components.NoticeRow
import com.mamadcraft.mobile.ui.components.StatusDot
import com.mamadcraft.mobile.ui.screens.DetailViewModel

@Composable
fun OverviewSection(viewModel: DetailViewModel, onBack: () -> Unit) {
    val server by viewModel.server.collectAsState()
    val status by viewModel.status.collectAsState()
    val running by viewModel.running.collectAsState()
    val notice by viewModel.notice.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val javaPath by viewModel.javaPath.collectAsState()
    val localDirPath by viewModel.localDirPath.collectAsState()

    val instance = server ?: return
    val isRunningLocal = running.contains(instance.id)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        notice?.let { n ->
            NoticeRow(
                text = if (n.args.isEmpty()) stringResource(n.resId) else stringResource(n.resId, *n.args.toTypedArray()),
                isError = n.isError,
            )
        }

        InfoCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Row {
                    StatusDot(
                        online = when {
                            isRunningLocal -> true
                            else -> status?.online
                        },
                        modifier = Modifier.padding(top = 6.dp, end = 10.dp),
                    )
                    Column {
                        Text(
                            when {
                                isRunningLocal -> stringResource(R.string.detail_running)
                                status?.online == true -> stringResource(R.string.servers_status_online)
                                else -> stringResource(R.string.detail_not_running)
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        status?.playersOnline?.let { online ->
                            status?.playersMax?.let { max ->
                                Text(
                                    stringResource(R.string.detail_players_value, online, max),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        status?.versionName?.let { version ->
                            Text(
                                stringResource(R.string.detail_status_version, version),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        status?.latencyMs?.let { latency ->
                            Text(
                                stringResource(R.string.detail_status_latency, latency.toInt()),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        status?.error?.let { error ->
                            Text(
                                stringResource(R.string.detail_status_offline_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { viewModel.refreshStatus() },
                    modifier = Modifier.padding(top = 8.dp),
                    enabled = !busy,
                ) {
                    Text(stringResource(R.string.detail_refresh_status))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.start() },
                enabled = !busy && !(instance.runtime == ServerRuntime.LOCAL && isRunningLocal),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.detail_start))
            }
            OutlinedButton(
                onClick = { viewModel.stop() },
                enabled = !busy && (instance.runtime == ServerRuntime.REMOTE || isRunningLocal),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.detail_stop))
            }
            OutlinedButton(
                onClick = { viewModel.restart() },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.detail_restart))
            }
        }

        val address = when (instance.runtime) {
            ServerRuntime.REMOTE -> "${instance.hostAddress}:${instance.port}"
            else -> com.mamadcraft.mobile.core.network.NetworkInterfaces.guessLanAddress()
                ?.let { "$it:${instance.port}" } ?: "127.0.0.1:${instance.port}"
        }
        InfoCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(stringResource(R.string.detail_address), style = MaterialTheme.typography.titleMedium)
                CopyableField(label = stringResource(R.string.detail_address), value = address)
                CopyableField(
                    label = stringResource(R.string.editor_field_port),
                    value = instance.port.toString(),
                )
                if (instance.edition == com.mamadcraft.mobile.core.model.ServerEdition.JAVA) {
                    CopyableField(
                        label = stringResource(R.string.editor_field_rcon_port),
                        value = instance.rconPort.toString(),
                    )
                }
            }
        }

        InfoCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.label_value, stringResource(R.string.editor_field_software), instance.software.name),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.label_value, stringResource(R.string.editor_field_gamemode), instance.gameMode),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.label_value, stringResource(R.string.editor_field_difficulty), instance.difficulty),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(
                        R.string.label_value,
                        stringResource(R.string.editor_field_players),
                        instance.maxPlayers.toString(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(
                        R.string.label_value,
                        stringResource(R.string.editor_field_memory),
                        stringResource(R.string.editor_memory_value, instance.memoryMb),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.label_value, stringResource(R.string.editor_field_pvp), instance.pvpEnabled.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(
                        R.string.label_value,
                        stringResource(R.string.editor_field_online_mode),
                        instance.onlineMode.toString(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        if (instance.runtime == ServerRuntime.LOCAL) {
            InfoCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        if (javaPath != null) stringResource(R.string.detail_jvm_found)
                        else stringResource(R.string.detail_jvm_missing),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (javaPath != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    if (javaPath == null) {
                        Text(
                            stringResource(R.string.detail_jvm_missing_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        stringResource(R.string.detail_local_dir) + ": " + localDirPath,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.detail_local_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            InfoCard {
                Text(
                    stringResource(R.string.detail_remote_note),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
