package com.mamadcraft.mobile.data

import com.mamadcraft.mobile.core.model.ServerInstance
import com.mamadcraft.mobile.core.security.CredentialStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Source of truth for server configurations, persisted as JSON in DataStore.
 */
class ServerRepository(
    private val settings: SettingsRepository,
    private val credentials: CredentialStore,
) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _servers = MutableStateFlow<List<ServerInstance>>(emptyList())
    val servers: StateFlow<List<ServerInstance>> = _servers.asStateFlow()

    init {
        scope.launch {
            settings.serversJsonFlow.collect { raw ->
                _servers.value = if (raw.isNullOrBlank()) {
                    emptyList()
                } else {
                    runCatching { json.decodeFromString<List<ServerInstance>>(raw) }.getOrDefault(emptyList())
                }
            }
        }
    }

    fun serverById(id: String): ServerInstance? = _servers.value.firstOrNull { it.id == id }

    suspend fun upsert(instance: ServerInstance) {
        val stamped = instance.copy(updatedAt = System.currentTimeMillis())
        val current = _servers.value.toMutableList()
        val index = current.indexOfFirst { it.id == stamped.id }
        if (index >= 0) {
            current[index] = stamped
        } else {
            current.add(stamped)
        }
        persist(current)
    }

    suspend fun delete(id: String) {
        persist(_servers.value.filterNot { it.id == id })
        credentials.clearRemoteCredentials(id)
    }

    private suspend fun persist(list: List<ServerInstance>) {
        _servers.value = list
        settings.setServersJson(json.encodeToString(list))
    }
}
