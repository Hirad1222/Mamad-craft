package com.mamadcraft.mobile.ui.screens.sections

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
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.backup.BackupManager
import com.mamadcraft.mobile.core.model.BackupEntry
import com.mamadcraft.mobile.core.model.ServerEdition
import com.mamadcraft.mobile.core.model.VersionCatalog
import com.mamadcraft.mobile.ui.components.ConfirmDialog
import com.mamadcraft.mobile.ui.components.EmptyState
import com.mamadcraft.mobile.ui.components.fileSizeLabel
import com.mamadcraft.mobile.ui.screens.DetailViewModel
import com.mamadcraft.mobile.ui.screens.UiNotice
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BackupsViewModel(private val detail: DetailViewModel) : ViewModel() {

    private val container = detail.container
    val backups = MutableStateFlow<List<BackupEntry>>(emptyList())
    val notice = MutableStateFlow<UiNotice?>(null)

    init {
        refresh()
    }

    fun refresh() {
        backups.value = container.backupManager.listBackups(detail.serverId)
    }

    fun create(label: String) {
        val server = detail.server.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val include = buildList {
                addAll(VersionCatalog.worldDirectories(server.edition))
                add("server.properties")
            }
            val result = runCatching {
                container.backupManager.createBackup(
                    serverDir = container.serverDir(server.id),
                    serverId = server.id,
                    includePaths = include,
                    label = label.ifBlank { null },
                )
            }
            withContext(Dispatchers.Main) {
                notice.value = if (result.isSuccess) {
                    UiNotice(R.string.backups_created)
                } else {
                    UiNotice(R.string.backups_create_failed, isError = true)
                }
                refresh()
            }
        }
    }

    fun restore(entry: BackupEntry) {
        val server = detail.server.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                container.backupManager.restore(File(entry.absolutePath), container.serverDir(server.id))
            }
            withContext(Dispatchers.Main) {
                notice.value = if (result.isSuccess) {
                    UiNotice(R.string.backups_restored)
                } else {
                    UiNotice(R.string.backups_restore_failed, isError = true)
                }
            }
        }
    }

    fun delete(entry: BackupEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = container.backupManager.delete(File(entry.absolutePath))
            withContext(Dispatchers.Main) {
                notice.value = if (ok) UiNotice(R.string.backups_deleted) else UiNotice(R.string.backups_delete_failed, isError = true)
                refresh()
            }
        }
    }
}

@Composable
fun BackupsSection(detail: DetailViewModel) {
    val viewModel: BackupsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        key = detail.serverId + "_backups",
        factory = com.mamadcraft.mobile.util.VmFactory { BackupsViewModel(detail) },
    )
    val backups by viewModel.backups.collectAsState()
    val notice by viewModel.notice.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var backupName by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<BackupEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<BackupEntry?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        notice?.let { n ->
            Text(
                if (n.args.isEmpty()) stringResource(n.resId) else stringResource(n.resId, *n.args.toTypedArray()),
                color = if (n.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Text(
            stringResource(R.string.backups_include_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Save, contentDescription = null)
            Text(stringResource(R.string.backups_create), modifier = Modifier.padding(start = 8.dp))
        }

        if (backups.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.backups_empty),
                body = stringResource(R.string.backups_include_note),
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(backups, key = { it.absolutePath }) { entry ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.fileName, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    fileSizeLabel(entry.sizeBytes) + " · " +
                                        com.mamadcraft.mobile.util.Format.date(entry.timestampMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { pendingRestore = entry }) {
                                Icon(Icons.Filled.Restore, contentDescription = stringResource(R.string.backups_restore))
                            }
                            IconButton(onClick = { pendingDelete = entry }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(stringResource(R.string.backups_create)) },
            text = {
                OutlinedTextField(
                    value = backupName,
                    onValueChange = { backupName = it },
                    label = { Text(stringResource(R.string.backups_name_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.create(backupName)
                        backupName = ""
                        showCreate = false
                    },
                ) { Text(stringResource(R.string.backups_create)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    pendingRestore?.let { entry ->
        ConfirmDialog(
            title = stringResource(R.string.backups_restore_confirm_title),
            body = stringResource(R.string.backups_restore_confirm_body),
            confirmLabel = stringResource(R.string.backups_restore),
            onConfirm = {
                viewModel.restore(entry)
                pendingRestore = null
            },
            onDismiss = { pendingRestore = null },
        )
    }

    pendingDelete?.let { entry ->
        ConfirmDialog(
            title = stringResource(R.string.delete),
            body = stringResource(R.string.backups_delete_confirm, entry.fileName),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                viewModel.delete(entry)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
