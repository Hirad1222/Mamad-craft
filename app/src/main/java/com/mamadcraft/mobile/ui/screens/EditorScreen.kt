package com.mamadcraft.mobile.ui.screens

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mamadcraft.mobile.AppContainer
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.model.RemoteCredentials
import com.mamadcraft.mobile.core.model.ServerConfigValidator
import com.mamadcraft.mobile.core.model.ServerEdition
import com.mamadcraft.mobile.core.model.ServerInstance
import com.mamadcraft.mobile.core.model.ServerRuntime
import com.mamadcraft.mobile.core.model.ServerSoftware
import com.mamadcraft.mobile.core.model.VersionCatalog
import com.mamadcraft.mobile.core.model.ValidationErrorField
import com.mamadcraft.mobile.ui.components.LabeledSlider
import com.mamadcraft.mobile.ui.components.NumberField
import com.mamadcraft.mobile.ui.components.SectionHeader
import com.mamadcraft.mobile.util.VmFactory
import java.util.UUID
import kotlinx.coroutines.launch

data class EditorUiState(
    val id: String = "",
    val name: String = "",
    val edition: ServerEdition = ServerEdition.JAVA,
    val software: ServerSoftware = ServerSoftware.VANILLA,
    val version: String = "",
    val portText: String = "25565",
    val rconPortText: String = "25575",
    val playersText: String = "10",
    val memoryMb: Int = 2048,
    val gameMode: String = "survival",
    val difficulty: String = "normal",
    val motd: String = "Mamad Craft",
    val pvp: Boolean = true,
    val onlineMode: Boolean = true,
    val runtime: ServerRuntime = ServerRuntime.LOCAL,
    val host: String = "",
    val sshPortText: String = "22",
    val sshUser: String = "root",
    val sshPassword: String = "",
    val rconPassword: String = "",
    val useTunnel: Boolean = false,
    val remoteWorkDir: String = "",
    val remoteJarName: String = "server.jar",
    val eulaAccepted: Boolean = false,
    val errors: List<com.mamadcraft.mobile.core.model.ValidationError> = emptyList(),
    val saved: Boolean = false,
)

class EditorViewModel(private val container: AppContainer) : ViewModel() {

    var state by mutableStateOf(EditorUiState())
        private set

    private var editing = false

    fun load(serverId: String?) {
        if (serverId == null || editing) return
        val server = container.servers.serverById(serverId) ?: return
        editing = true
        state = EditorUiState(
            id = server.id,
            name = server.name,
            edition = server.edition,
            software = server.software,
            version = server.version,
            portText = server.port.toString(),
            rconPortText = server.rconPort.toString(),
            playersText = server.maxPlayers.toString(),
            memoryMb = server.memoryMb,
            gameMode = server.gameMode,
            difficulty = server.difficulty,
            motd = server.motd,
            pvp = server.pvpEnabled,
            onlineMode = server.onlineMode,
            runtime = server.runtime,
            host = server.hostAddress.orEmpty(),
            sshPortText = server.sshPort.toString(),
            sshUser = server.sshUser ?: "root",
            useTunnel = server.useSshTunnel,
            remoteWorkDir = server.remoteWorkDir.orEmpty(),
            remoteJarName = server.remoteJarName ?: "server.jar",
        )
    }

    fun update(transform: (EditorUiState) -> EditorUiState) {
        state = transform(state)
    }

    fun save() {
        val s = state
        val instance = ServerInstance(
            id = s.id.ifBlank { UUID.randomUUID().toString() },
            name = s.name.trim(),
            edition = s.edition,
            software = s.software,
            version = s.version.trim(),
            port = s.portText.toIntOrNull() ?: -1,
            rconPort = s.rconPortText.toIntOrNull() ?: -1,
            maxPlayers = s.playersText.toIntOrNull() ?: -1,
            memoryMb = s.memoryMb,
            gameMode = s.gameMode,
            difficulty = s.difficulty,
            motd = s.motd,
            pvpEnabled = s.pvp,
            onlineMode = s.onlineMode,
            runtime = s.runtime,
            hostAddress = s.host.trim().ifBlank { null },
            sshPort = s.sshPortText.toIntOrNull() ?: 22,
            sshUser = s.sshUser.trim().ifBlank { null },
            useSshTunnel = s.useTunnel,
            remoteWorkDir = s.remoteWorkDir.trim().ifBlank { null },
            remoteJarName = s.remoteJarName.trim().ifBlank { null },
            createdAt = container.servers.serverById(s.id)?.createdAt ?: System.currentTimeMillis(),
        )
        val errors = ServerConfigValidator.validate(instance)
        if (errors.isNotEmpty()) {
            state = s.copy(errors = errors)
            return
        }
        viewModelScope.launch {
            container.servers.upsert(instance)
            if (s.runtime == ServerRuntime.REMOTE) {
                val existing = container.credentials.loadRemoteCredentials(instance.id)
                    ?: RemoteCredentials()
                val keepRcon = if (s.rconPassword.isBlank()) existing.rconPassword else s.rconPassword
                val keepSsh = if (s.sshPassword.isBlank()) existing.sshPassword else s.sshPassword
                container.credentials.saveRemoteCredentials(
                    instance.id,
                    RemoteCredentials(rconPassword = keepRcon, sshPassword = keepSsh),
                )
            } else {
                container.scaffoldLocalServer(instance, s.eulaAccepted)
            }
            state = state.copy(saved = true)
        }
    }
}

@Composable
fun EditorScreen(
    container: AppContainer,
    serverId: String?,
    onDone: () -> Unit,
) {
    val viewModel: EditorViewModel = viewModel(factory = VmFactory { EditorViewModel(container) })
    val state = viewModel.state
    var loaded by remember { mutableStateOf(false) }
    if (!loaded) {
        loaded = true
        viewModel.load(serverId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                if (serverId == null) stringResource(R.string.editor_new_title)
                else stringResource(R.string.editor_edit_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        SectionHeader(stringResource(R.string.editor_section_identity))
        OutlinedTextField(
            value = state.name,
            onValueChange = { text -> viewModel.update { it.copy(name = text) } },
            label = { Text(stringResource(R.string.editor_field_name)) },
            singleLine = true,
            isError = state.errors.any { it.field == ValidationErrorField.NAME },
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownSelector(
            label = stringResource(R.string.editor_field_edition),
            options = ServerEdition.entries.map { stringResource(editionLabel(it)) to it },
            selected = stringResource(editionLabel(state.edition)),
            onSelect = { edition ->
                val software = if (edition == ServerEdition.BEDROCK) ServerSoftware.BEDROCK_DEDICATED
                else ServerSoftware.VANILLA
                viewModel.update {
                    it.copy(
                        edition = edition,
                        software = software,
                        portText = VersionCatalog.defaultPort(edition).toString(),
                        rconPortText = VersionCatalog.defaultRconPort(edition).toString(),
                    )
                }
            },
        )
        if (state.edition == ServerEdition.JAVA) {
            DropdownSelector(
                label = stringResource(R.string.editor_field_software),
                options = ServerSoftware.entries
                    .filter { it != ServerSoftware.BEDROCK_DEDICATED }
                    .map { stringResource(softwareLabel(it)) to it },
                selected = stringResource(softwareLabel(state.software)),
                onSelect = { software -> viewModel.update { it.copy(software = software) } },
            )
        }

        SectionHeader(stringResource(R.string.editor_field_version))
        VersionPicker(state = state, viewModel = viewModel)
        Text(
            stringResource(R.string.editor_version_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.software == ServerSoftware.VANILLA) {
            Text(
                stringResource(R.string.editor_software_note_vanilla),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.software == ServerSoftware.BEDROCK_DEDICATED) {
            Text(
                stringResource(R.string.editor_software_note_bedrock),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionHeader(stringResource(R.string.editor_section_gameplay))
        NumberField(
            label = stringResource(R.string.editor_field_players),
            value = state.playersText.toIntOrNull() ?: 10,
            onValueChange = { value -> viewModel.update { it.copy(playersText = value.toString()) } },
        )
        DropdownSelector(
            label = stringResource(R.string.editor_field_gamemode),
            options = listOf("survival", "creative", "adventure", "spectator").map {
                stringResource(gamemodeLabel(it)) to it
            },
            selected = stringResource(gamemodeLabel(state.gameMode)),
            onSelect = { mode -> viewModel.update { it.copy(gameMode = mode) } },
        )
        DropdownSelector(
            label = stringResource(R.string.editor_field_difficulty),
            options = listOf("peaceful", "easy", "normal", "hard").map {
                stringResource(difficultyLabel(it)) to it
            },
            selected = stringResource(difficultyLabel(state.difficulty)),
            onSelect = { value -> viewModel.update { it.copy(difficulty = value) } },
        )
        OutlinedTextField(
            value = state.motd,
            onValueChange = { text -> viewModel.update { it.copy(motd = text) } },
            label = { Text(stringResource(R.string.editor_field_motd)) },
            singleLine = true,
            isError = state.errors.any { it.field == ValidationErrorField.MOTD },
            modifier = Modifier.fillMaxWidth(),
        )
        ToggleRow(stringResource(R.string.editor_field_pvp), state.pvp) {
            viewModel.update { it.copy(pvp = !it.pvp) }
        }
        ToggleRow(stringResource(R.string.editor_field_online_mode), state.onlineMode) {
            viewModel.update { it.copy(onlineMode = !it.onlineMode) }
        }

        SectionHeader(stringResource(R.string.editor_section_runtime))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.runtime == ServerRuntime.LOCAL,
                onClick = { viewModel.update { it.copy(runtime = ServerRuntime.LOCAL) } },
                label = { Text(stringResource(R.string.editor_runtime_local)) },
            )
            FilterChip(
                selected = state.runtime == ServerRuntime.REMOTE,
                onClick = { viewModel.update { it.copy(runtime = ServerRuntime.REMOTE) } },
                label = { Text(stringResource(R.string.editor_runtime_remote)) },
            )
        }
        Text(
            if (state.runtime == ServerRuntime.LOCAL) stringResource(R.string.editor_runtime_local_desc)
            else stringResource(R.string.editor_runtime_remote_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )

        SectionHeader(stringResource(R.string.editor_section_network))
        NumberField(
            label = stringResource(R.string.editor_field_port),
            value = state.portText.toIntOrNull() ?: 0,
            onValueChange = { value -> viewModel.update { it.copy(portText = value.toString()) } },
        )
        NumberField(
            label = stringResource(R.string.editor_field_rcon_port),
            value = state.rconPortText.toIntOrNull() ?: 0,
            onValueChange = { value -> viewModel.update { it.copy(rconPortText = value.toString()) } },
        )
        LabeledSlider(
            label = stringResource(R.string.editor_field_memory),
            valueText = stringResource(R.string.editor_memory_value, state.memoryMb),
            value = state.memoryMb.toFloat(),
            valueRange = 512f..16384f,
            steps = (16384 - 512) / 512 - 1,
            onValueChange = { value ->
                viewModel.update { it.copy(memoryMb = (value.toInt() / 512) * 512) }
            },
        )

        if (state.runtime == ServerRuntime.REMOTE) {
            SectionHeader(stringResource(R.string.editor_section_remote))
            OutlinedTextField(
                value = state.host,
                onValueChange = { text -> viewModel.update { it.copy(host = text) } },
                label = { Text(stringResource(R.string.editor_field_host)) },
                singleLine = true,
                isError = state.errors.any { it.field == ValidationErrorField.HOST },
                modifier = Modifier.fillMaxWidth(),
            )
            NumberField(
                label = stringResource(R.string.editor_field_ssh_port),
                value = state.sshPortText.toIntOrNull() ?: 22,
                onValueChange = { value -> viewModel.update { it.copy(sshPortText = value.toString()) } },
            )
            OutlinedTextField(
                value = state.sshUser,
                onValueChange = { text -> viewModel.update { it.copy(sshUser = text) } },
                label = { Text(stringResource(R.string.editor_field_ssh_user)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            PasswordField(
                label = stringResource(R.string.editor_field_ssh_password_saved),
                value = state.sshPassword,
                onValueChange = { text -> viewModel.update { it.copy(sshPassword = text) } },
            )
            if (state.edition == ServerEdition.JAVA) {
                PasswordField(
                    label = stringResource(R.string.editor_field_rcon_password_saved),
                    value = state.rconPassword,
                    onValueChange = { text -> viewModel.update { it.copy(rconPassword = text) } },
                )
            }
            ToggleRow(stringResource(R.string.editor_field_use_tunnel), state.useTunnel) {
                viewModel.update { it.copy(useTunnel = !it.useTunnel) }
            }
            Text(
                stringResource(R.string.editor_tunnel_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = state.remoteWorkDir,
                onValueChange = { text -> viewModel.update { it.copy(remoteWorkDir = text) } },
                label = { Text(stringResource(R.string.editor_field_remote_workdir)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.remoteJarName,
                onValueChange = { text -> viewModel.update { it.copy(remoteJarName = text) } },
                label = { Text(stringResource(R.string.editor_field_remote_jar)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = state.eulaAccepted,
                            onCheckedChange = { checked ->
                                viewModel.update { it.copy(eulaAccepted = checked) }
                            },
                        )
                        Text(stringResource(R.string.editor_field_eula))
                    }
                    Text(
                        stringResource(R.string.editor_eula_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (state.errors.isNotEmpty()) {
            Text(
                stringResource(R.string.editor_validation_errors),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
            state.errors.forEach { error ->
                Text(
                    text = stringResource(validationMessage(error.messageKey)),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(vertical = 16.dp),
        ) {
            Button(onClick = { viewModel.save() }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.save))
            }
            OutlinedButton(onClick = onDone) {
                Text(stringResource(R.string.cancel))
            }
        }
    }

    if (state.saved) {
        LaunchedEffect(state.saved) { onDone() }
    }
}

@Composable
private fun VersionPicker(state: EditorUiState, viewModel: EditorViewModel) {
    val versions = VersionCatalog.versionsFor(state.edition, state.software)
    DropdownSelector(
        label = stringResource(R.string.editor_field_version),
        options = versions.map { it to it },
        selected = state.version.ifBlank { versions.firstOrNull() ?: state.version },
        onSelect = { value -> viewModel.update { it.copy(version = value) } },
    )
    OutlinedTextField(
        value = state.version,
        onValueChange = { text -> viewModel.update { it.copy(version = text) } },
        label = { Text(stringResource(R.string.editor_field_version_custom)) },
        singleLine = true,
        isError = state.errors.any { it.field == ValidationErrorField.VERSION },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DropdownSelector(
    label: String,
    options: List<Pair<String, Any>>,
    selected: String?,
    onSelect: (Any) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                expanded = true
            }
        }
    }
    Column {
        OutlinedTextField(
            value = selected.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            },
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (text, value) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PasswordField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun editionLabel(edition: ServerEdition): Int = when (edition) {
    ServerEdition.JAVA -> R.string.edition_java
    ServerEdition.BEDROCK -> R.string.edition_bedrock
}

private fun softwareLabel(software: ServerSoftware): Int = when (software) {
    ServerSoftware.VANILLA -> R.string.software_vanilla
    ServerSoftware.PAPER -> R.string.software_paper
    ServerSoftware.SPIGOT -> R.string.software_spigot
    ServerSoftware.FABRIC -> R.string.software_fabric
    ServerSoftware.FORGE -> R.string.software_forge
    ServerSoftware.BEDROCK_DEDICATED -> R.string.software_bedrock_dedicated
}

private fun gamemodeLabel(mode: String): Int = when (mode) {
    "creative" -> R.string.gamemode_creative
    "adventure" -> R.string.gamemode_adventure
    "spectator" -> R.string.gamemode_spectator
    else -> R.string.gamemode_survival
}

private fun difficultyLabel(value: String): Int = when (value) {
    "peaceful" -> R.string.difficulty_peaceful
    "easy" -> R.string.difficulty_easy
    "hard" -> R.string.difficulty_hard
    else -> R.string.difficulty_normal
}

private fun validationMessage(key: String): Int = when (key) {
    "vname_required" -> R.string.vname_required
    "vname_too_long" -> R.string.vname_too_long
    "vport_range" -> R.string.vport_range
    "vrcon_range" -> R.string.vrcon_range
    "vport_conflict" -> R.string.vport_conflict
    "vplayers_range" -> R.string.vplayers_range
    "vmemory_range" -> R.string.vmemory_range
    "vhost_required" -> R.string.vhost_required
    "vversion_required" -> R.string.vversion_required
    "vmotd_too_long" -> R.string.vmotd_too_long
    else -> R.string.error
}
