package com.mamadcraft.mobile.ui.screens.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.ui.components.LogConsoleView
import com.mamadcraft.mobile.ui.screens.DetailViewModel

@Composable
fun ConsoleSection(viewModel: DetailViewModel) {
    val lines by viewModel.console.linesFlow.collectAsState()
    val connected by viewModel.consoleConnected.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val server by viewModel.server.collectAsState()
    var command by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { if (connected) viewModel.disconnectConsole() else viewModel.connectConsole() },
                enabled = !busy,
            ) {
                Icon(
                    if (connected) Icons.Filled.Close else Icons.Filled.PowerSettingsNew,
                    contentDescription = if (connected) stringResource(R.string.console_disconnect)
                    else stringResource(R.string.console_connect),
                    tint = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                if (connected) stringResource(R.string.console_connected)
                else stringResource(R.string.console_not_connected_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LogConsoleView(
            lines = lines,
            emptyText = stringResource(R.string.console_empty),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = { Text(stringResource(R.string.console_hint_command)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    viewModel.sendCommand(command)
                    command = ""
                },
                enabled = command.isNotBlank(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.confirm))
            }
        }
        server?.let { instance ->
            Text(
                if (instance.useSshTunnel && instance.runtime == com.mamadcraft.mobile.core.model.ServerRuntime.REMOTE) {
                    stringResource(R.string.editor_tunnel_desc)
                } else {
                    ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 0.dp),
            )
        }
    }
}
