package com.mamadcraft.mobile.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

private val Context.mamadDataStore by preferencesDataStore(name = "mamad_settings")

/**
 * App-wide settings persisted in Jetpack DataStore: theme, language and the
 * serialized server list. Secrets deliberately live elsewhere
 * (CredentialStore).
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val SERVERS_JSON = stringPreferencesKey("servers_json")
    }

    val themeModeFlow: Flow<ThemeMode> = context.mamadDataStore.data.map { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val languageTagFlow: Flow<String?> = context.mamadDataStore.data.map { prefs ->
        prefs[Keys.LANGUAGE_TAG]
    }

    val serversJsonFlow: Flow<String?> = context.mamadDataStore.data.map { prefs ->
        prefs[Keys.SERVERS_JSON]
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.mamadDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setLanguageTag(tag: String?) {
        context.mamadDataStore.edit { prefs ->
            if (tag == null) prefs.remove(Keys.LANGUAGE_TAG) else prefs[Keys.LANGUAGE_TAG] = tag
        }
    }

    suspend fun setServersJson(json: String) {
        context.mamadDataStore.edit { prefs ->
            prefs[Keys.SERVERS_JSON] = json
        }
    }
}
