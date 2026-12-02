package com.mamadcraft.mobile.ui.screens.sections

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.core.model.ModFileInfo
import com.mamadcraft.mobile.core.model.VersionCatalog
import com.mamadcraft.mobile.ui.components.ConfirmDialog
import com.mamadcraft.mobile.ui.components.EmptyState
import com.mamadcraft.mobile.ui.components.InfoCard
import com.mamadcraft.mobile.ui.components.fileSizeLabel
import com.mamadcraft.mobile.ui.screens.DetailViewModel
import com.mamadcraft.mobile.ui.screens.UiNotice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ModsViewModel(private val detail: DetailViewModel) : ViewModel() {

    private val container = detail.container
    val notice = MutableStateFlow<UiNotice?>(null)
    val mods = MutableStateFlow<List<ModFileInfo>>(emptyList())
    val pluginDirMissing = MutableStateFlow(false)
    val compat = MutableStateFlow<Map<String, com.mamadcraft.mobile.core.mods.CompatibilityResult>>(emptyMap())

    private fun pluginDir(): java.io.File? {
        val server = detail.server.value ?: return null
        val dirName = VersionCatalog.pluginDirName(server.software) ?: return null
        return java.io.File(container.serverDir(server.id), dirName)
    }

    init {
        refresh()
    }

    fun refresh() {
        val server = detail.server.value ?: return
        val dir = pluginDir()
        if (dir == null) {
            pluginDirMissing.value = true
            mods.value = emptyList()
            return
        }
        pluginDirMissing.value = false
        viewModelScope.launch(Dispatchers.IO) {
            val list = container.mods.listMods(dir)
            mods.value = list
            compat.value = list.associate { info ->
                info.fileName to com.mamadcraft.mobile.core.mods.CompatibilityChecker.check(server.version, info.manifest)
            }
        }
    }

    fun import(uri: Uri) {
        val server = detail.server.value ?: return
        val dir = pluginDir() ?: return
        val context = detail.appContext()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = queryDisplayName(context, uri) ?: "imported-mod.jar"
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        container.mods.importMod(dir, stream, name)
                    } ?: error("Cannot open selected file")
                }
            }
            notice.value = if (result.isSuccess) {
                UiNotice(R.string.mods_imported)
            } else {
                UiNotice(R.string.mods_import_failed, isError = true)
            }
            refresh()
        }
    }

    fun delete(mod: ModFileInfo) {
        val server = detail.server.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            container.mods.deleteWithBackup(
                serverId = server.id,
                file = java.io.File(mod.absolutePath),
                serverDir = container.serverDir(server.id),
            )
            withContext(Dispatchers.Main) {
                notice.value = UiNotice(R.string.mods_deleted)
            }
            refresh()
        }
    }

    private fun queryDisplayName(context: android.content.Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
}

@Composable
fun ModsSection(detail: DetailViewModel) {
    val context = LocalContext.current
    val viewModel: ModsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        key = detail.serverId + "_mods",
        factory = com.mamadcraft.mobile.util.VmFactory { ModsViewModel(detail) },
    )
    val mods by viewModel.mods.collectAsState()
    val compat by viewModel.compat.collectAsState()
    val missing by viewModel.pluginDirMissing.collectAsState()
    val notice by viewModel.notice.collectAsState()
    var pendingDelete by remember { mutableStateOf<ModFileInfo?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.import(it) }
    }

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

        InfoCard {
            Text(
                stringResource(R.string.mods_note_safe),
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (missing) {
            EmptyState(
                title = stringResource(R.string.mods_plugin_dir_missing),
                body = stringResource(R.string.editor_software_note_vanilla),
            )
        } else if (mods.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.mods_empty),
                body = stringResource(R.string.mods_note_safe),
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(mods, key = { it.absolutePath }) { mod ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mod.fileName, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    buildString {
                                        append(stringResource(typeLabel(mod.manifest?.type)))
                                        append(" · ")
                                        append(fileSizeLabel(mod.sizeBytes))
                                        mod.manifest?.version?.let {
                                            append(" · ")
                                            append(it)
                                        }
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                compat[mod.fileName]?.let { result ->
                                    Text(
                                        stringResource(compatLabel(result.level)) + " · " + result.reason,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when (result.level) {
                                            com.mamadcraft.mobile.core.mods.CompatibilityLevel.OK -> MaterialTheme.colorScheme.primary
                                            com.mamadcraft.mobile.core.mods.CompatibilityLevel.REVIEW,
                                            com.mamadcraft.mobile.core.mods.CompatibilityLevel.UNKNOWN,
                                            -> MaterialTheme.colorScheme.tertiary
                                            com.mamadcraft.mobile.core.mods.CompatibilityLevel.INCOMPATIBLE -> MaterialTheme.colorScheme.error
                                        },
                                    )
                                }
                            }
                            IconButton(onClick = { pendingDelete = mod }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { importLauncher.launch(arrayOf("*/*")) },
            enabled = !missing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Upload, contentDescription = null)
            Text(stringResource(R.string.mods_import), modifier = Modifier.padding(start = 8.dp))
        }
    }

    pendingDelete?.let { mod ->
        ConfirmDialog(
            title = stringResource(R.string.delete),
            body = stringResource(R.string.mods_delete_confirm, mod.fileName),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                viewModel.delete(mod)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

private fun typeLabel(type: com.mamadcraft.mobile.core.model.ModType?): Int = when (type) {
    com.mamadcraft.mobile.core.model.ModType.FABRIC -> R.string.mods_type_fabric
    com.mamadcraft.mobile.core.model.ModType.FORGE, com.mamadcraft.mobile.core.model.ModType.NEOFORGE -> R.string.mods_type_forge
    com.mamadcraft.mobile.core.model.ModType.BUKKIT -> R.string.mods_type_bukkit
    else -> R.string.mods_type_unknown
}

private fun compatLabel(level: com.mamadcraft.mobile.core.mods.CompatibilityLevel): Int = when (level) {
    com.mamadcraft.mobile.core.mods.CompatibilityLevel.OK -> R.string.mods_compat_ok
    com.mamadcraft.mobile.core.mods.CompatibilityLevel.REVIEW -> R.string.mods_compat_review
    com.mamadcraft.mobile.core.mods.CompatibilityLevel.INCOMPATIBLE -> R.string.mods_compat_bad
    com.mamadcraft.mobile.core.mods.CompatibilityLevel.UNKNOWN -> R.string.mods_compat_unknown
}
