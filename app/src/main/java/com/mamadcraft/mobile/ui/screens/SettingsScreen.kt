package com.mamadcraft.mobile.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mamadcraft.mobile.AppContainer
import com.mamadcraft.mobile.R
import com.mamadcraft.mobile.data.ThemeMode
import com.mamadcraft.mobile.ui.components.SectionHeader
import com.mamadcraft.mobile.util.VmFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val theme = MutableStateFlow(ThemeMode.SYSTEM)

    init {
        viewModelScope.launch {
            container.settings.themeModeFlow.collect { theme.value = it }
        }
    }

    fun setTheme(mode: ThemeMode) {
        theme.value = mode
        viewModelScope.launch { container.settings.setThemeMode(mode) }
    }

    fun setLanguage(tag: String?) {
        viewModelScope.launch { container.settings.setLanguageTag(tag) }
        // Per-app locale: on API 33+ the framework persists this; below 33
        // appcompat persists it via AppLocalesMetadataHolderService.
        val locales = when (tag) {
            "fa" -> LocaleListCompat.forLanguageTags("fa")
            "en" -> LocaleListCompat.forLanguageTags("en")
            else -> LocaleListCompat.getEmptyLocaleList()
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}

@Composable
fun SettingsScreen(container: AppContainer) {
    val viewModel: SettingsViewModel = viewModel(factory = VmFactory { SettingsViewModel(container) })
    val theme by viewModel.theme.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)

        SectionHeader(stringResource(R.string.settings_theme))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = theme == ThemeMode.SYSTEM,
                onClick = { viewModel.setTheme(ThemeMode.SYSTEM) },
                label = { Text(stringResource(R.string.settings_theme_system)) },
            )
            FilterChip(
                selected = theme == ThemeMode.LIGHT,
                onClick = { viewModel.setTheme(ThemeMode.LIGHT) },
                label = { Text(stringResource(R.string.settings_theme_light)) },
            )
            FilterChip(
                selected = theme == ThemeMode.DARK,
                onClick = { viewModel.setTheme(ThemeMode.DARK) },
                label = { Text(stringResource(R.string.settings_theme_dark)) },
            )
        }

        SectionHeader(stringResource(R.string.settings_language))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            FilterChip(
                selected = current.isEmpty() || current.startsWith("system"),
                onClick = { viewModel.setLanguage(null) },
                label = { Text(stringResource(R.string.settings_language_system)) },
            )
            FilterChip(
                selected = current.startsWith("fa"),
                onClick = { viewModel.setLanguage("fa") },
                label = { Text(stringResource(R.string.settings_language_persian)) },
            )
            FilterChip(
                selected = current.startsWith("en"),
                onClick = { viewModel.setLanguage("en") },
                label = { Text(stringResource(R.string.settings_language_english)) },
            )
        }

        SectionHeader(stringResource(R.string.settings_about))
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.label_value, stringResource(R.string.settings_version), "1.0.0"),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    stringResource(R.string.label_value, stringResource(R.string.settings_license), "MIT"),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    stringResource(R.string.settings_about_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    stringResource(R.string.settings_open_source_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
