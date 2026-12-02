package com.mamadcraft.mobile.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mamadcraft.mobile.AppContainer
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.model.ServerRuntime
import com.mamadcraft.mobile.ui.components.InfoCard

@Composable
fun DashboardScreen(
    container: AppContainer,
    onOpenServer: (String) -> Unit,
    onNewServer: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    val servers by container.servers.servers.collectAsState()
    val running by container.localServers.runningIds.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_brand_logo),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(stringResource(R.string.dash_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.dash_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(stringResource(R.string.dash_stat_servers), servers.size.toString(), Modifier.weight(1f))
            StatCard(
                stringResource(R.string.dash_stat_remote),
                servers.count { it.runtime == ServerRuntime.REMOTE }.toString(),
                Modifier.weight(1f),
            )
            StatCard(stringResource(R.string.dash_stat_running), running.size.toString(), Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onNewServer, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.dash_action_new))
            }
            OutlinedButton(onClick = onOpenServers, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.dash_action_servers))
            }
        }
        OutlinedButton(onClick = onOpenDiagnostics, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.dash_action_diagnostics))
        }

        InfoCard {
            Text(
                stringResource(R.string.dash_honest_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp),
            )
            Text(
                stringResource(R.string.dash_honest_body),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp, 0.dp, 16.dp, 16.dp),
            )
        }

        Text(stringResource(R.string.dash_recent), style = MaterialTheme.typography.titleMedium)
        if (servers.isEmpty()) {
            Text(
                stringResource(R.string.dash_no_recent),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            servers.take(3).forEach { server ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(server.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${server.software.name} · ${server.version}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onOpenServer(server.id) }) {
                            Text(stringResource(R.string.dash_manage))
                        }
                    }
                }
            }
        }

        Text(
            stringResource(R.string.dash_open_source_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
