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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.model.ServerRuntime
import com.mamadcraft.mobile.core.ping.MinecraftPing
import com.mamadcraft.mobile.core.network.PortChecker
import com.mamadcraft.mobile.ui.components.InfoCard
import com.mamadcraft.mobile.ui.screens.DetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun NetworkSection(viewModel: DetailViewModel) {
    val server by viewModel.server.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = LocalContext.current
    val notice = remember { mutableStateOf<String?>(null) }

    val instance = server ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.network_address_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        InfoCard {
            Column(modifier = Modifier.padding(16.dp)) {
                val host = when (instance.runtime) {
                    ServerRuntime.REMOTE -> instance.hostAddress.orEmpty()
                    else -> com.mamadcraft.mobile.core.network.NetworkInterfaces.guessLanAddress().orEmpty()
                }
                Text(
                    stringResource(R.string.detail_address) + ": $host:${instance.port}",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (instance.edition == com.mamadcraft.mobile.core.model.ServerEdition.JAVA) {
                    Text(
                        stringResource(R.string.label_value, stringResource(R.string.editor_field_rcon_port), instance.rconPort.toString()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        val status = runCatching {
                            when (instance.edition) {
                                com.mamadcraft.mobile.core.model.ServerEdition.JAVA ->
                                    MinecraftPing.pingJava(instance.hostAddress ?: "127.0.0.1", instance.port)
                                else ->
                                    MinecraftPing.pingBedrock(instance.hostAddress ?: "127.0.0.1", instance.port)
                            }
                        }
                        scope.launch {
                            notice.value = status.getOrNull()?.let {
                                context.getString(R.string.network_reachable) + " · " +
                                    context.getString(R.string.detail_status_latency, it.latencyMs?.toInt() ?: 0)
                            } ?: context.getString(R.string.network_unreachable)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.network_ping_now))
            }
            OutlinedButton(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        val host = instance.hostAddress ?: "127.0.0.1"
                        val result = PortChecker.isOpen(host, instance.rconPort)
                        scope.launch {
                            notice.value = if (result.reachable) {
                                context.getString(R.string.network_rcon_open)
                            } else {
                                context.getString(R.string.network_rcon_closed)
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.network_check_rcon))
            }
        }

        notice.value?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }

        InfoCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.network_guide_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.diag_reco_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(stringResource(R.string.diag_reco_forwarding, instance.port, instance.rconPort), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_reco_tunnel), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_reco_vpn), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.diag_reco_vps), style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (instance.runtime == ServerRuntime.REMOTE) {
            InfoCard {
                Text(
                    stringResource(R.string.diag_caveat_same_lan),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
