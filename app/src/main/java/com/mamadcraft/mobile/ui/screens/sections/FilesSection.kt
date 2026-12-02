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
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.files.FilePaths
import com.mamadcraft.mobile.core.model.FileEntry
import com.mamadcraft.mobile.core.model.ServerRuntime
import com.mamadcraft.mobile.ui.components.EmptyState
import com.mamadcraft.mobile.ui.components.InfoCard
import com.mamadcraft.mobile.ui.screens.DetailViewModel
import com.mamadcraft.mobile.ui.screens.UiNotice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class FilesViewModel(private val detail: DetailViewModel) : ViewModel() {

    private val container = detail.container
    private val instance get() = detail.server.value

    val currentPath = MutableStateFlow("")
    val entries = MutableStateFlow<List<FileEntry>>(emptyList())
    val noteRes = MutableStateFlow(R.string.files_local_note)
    val notice = MutableStateFlow<UiNotice?>(null)

    var editingFile by mutableStateOf<String?>(null)
        private set
    var editingContent by mutableStateOf("")
        private set
    var editingError by mutableStateOf<Int?>(null)
        private set

    init {
        refresh()
    }

    fun refresh() {
        val server = instance ?: return
        viewModelScope.launch {
            val repo = container.fileRepository(server, null)
            noteRes.value = if (server.runtime == ServerRuntime.REMOTE) {
                R.string.files_remote_note
            } else {
                R.string.files_local_note
            }
            entries.value = try {
                repo.list(currentPath.value)
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    fun open(entry: FileEntry) {
        if (entry.isDirectory) {
            currentPath.value = entry.path
            refresh()
        } else {
            openTextFile(entry.path)
        }
    }

    fun up() {
        currentPath.value = FilePaths.normalize(currentPath.value).substringBeforeLast('/')
        refresh()
    }

    fun openTextFile(path: String) {
        val server = instance ?: return
        viewModelScope.launch {
            val repo = container.fileRepository(server, null)
            val content = repo.readText(path)
            if (content == null) {
                editingError = R.string.files_file_too_large
            } else {
                editingFile = path
                editingContent = content
                editingError = null
            }
        }
    }

    fun saveEditing() {
        val path = editingFile ?: return
        val server = instance ?: return
        viewModelScope.launch {
            val repo = container.fileRepository(server, null)
            val ok = repo.writeText(path, editingContent)
            notice.value = if (ok) {
                UiNotice(R.string.files_saved)
            } else {
                UiNotice(R.string.files_read_error, isError = true)
            }
            editingFile = null
            refresh()
        }
    }

    fun closeEditing() {
        editingFile = null
        editingContent = ""
    }

    fun mkdir(name: String) {
        val server = instance ?: return
        viewModelScope.launch {
            val repo = container.fileRepository(server, null)
            repo.mkdir(FilePaths.join(currentPath.value, name))
            refresh()
        }
    }

    fun delete(entry: FileEntry) {
        val server = instance ?: return
        viewModelScope.launch {
            val repo = container.fileRepository(server, null)
            repo.delete(entry.path)
            refresh()
        }
    }
}

@Composable
fun FilesSection(detail: DetailViewModel) {
    val viewModel: FilesViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        key = detail.serverId + "_files",
        factory = com.mamadcraft.mobile.util.VmFactory { FilesViewModel(detail) },
    )
    val entries by viewModel.entries.collectAsState()
    val path by viewModel.currentPath.collectAsState()
    val noteRes by viewModel.noteRes.collectAsState()
    var pendingCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<FileEntry?>(null) }
    var folderName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = { viewModel.up() }) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.files_parent_dir))
            }
            Text(
                "/" + path,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { pendingCreate = true }) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = stringResource(R.string.files_new_folder))
            }
        }
        Text(
            stringResource(noteRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (entries.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.files_empty),
                body = if (detail.server.value?.runtime == ServerRuntime.LOCAL) {
                    stringResource(R.string.detail_local_note)
                } else {
                    stringResource(R.string.detail_remote_note)
                },
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(entries, key = { it.path }) { entry ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp),
                        ) {
                            Icon(
                                if (entry.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp),
                            ) {
                                Text(entry.name, style = MaterialTheme.typography.bodyLarge)
                                if (!entry.isDirectory) {
                                    Text(
                                        com.mamadcraft.mobile.util.Format.bytes(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (entry.isDirectory) {
                                TextButton(onClick = { viewModel.open(entry) }) {
                                    Text(stringResource(R.string.dash_manage))
                                }
                            } else {
                                TextButton(onClick = { viewModel.open(entry) }) {
                                    Text(stringResource(R.string.edit))
                                }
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

    if (pendingCreate) {
        AlertDialog(
            onDismissRequest = { pendingCreate = false },
            title = { Text(stringResource(R.string.files_new_folder)) },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text(stringResource(R.string.files_name_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.mkdir(folderName)
                        folderName = ""
                        pendingCreate = false
                    },
                    enabled = folderName.isNotBlank(),
                ) { Text(stringResource(R.string.files_create)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCreate = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    pendingDelete?.let { entry ->
        com.mamadcraft.mobile.ui.components.ConfirmDialog(
            title = stringResource(R.string.delete),
            body = stringResource(R.string.files_delete_confirm, entry.name),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                viewModel.delete(entry)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }

    viewModel.editingFile?.let { path ->
        AlertDialog(
            onDismissRequest = { viewModel.closeEditing() },
            title = { Text(path.substringAfterLast('/')) },
            text = {
                Column {
                    if (viewModel.editingError != null) {
                        Text(stringResource(viewModel.editingError ?: R.string.files_read_error))
                    }
                    OutlinedTextField(
                        value = viewModel.editingContent,
                        onValueChange = { viewModel.editingContent = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        minLines = 6,
                        maxLines = 14,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.saveEditing() }) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Text(stringResource(R.string.files_save_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.closeEditing() }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
