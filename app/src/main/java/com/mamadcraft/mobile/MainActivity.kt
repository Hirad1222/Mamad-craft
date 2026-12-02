package com.mamadcraft.mobile

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.activity.enableEdgeToEdge
import com.mamadcraft.mobile.data.ThemeMode
import com.mamadcraft.mobile.ui.nav.MamadCraftRoot
import com.mamadcraft.mobile.ui.theme.MamadCraftTheme

/**
 * Single-activity Compose host. The product decision is Persian-first: on the
 * very first launch the app locale is set to Persian (full RTL); users can
 * switch to English or follow the system language in Settings.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("fa"))
        }

        val container = (application as MamadCraftApp).container
        setContent {
            val themeMode by container.settings.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
            val darkTheme = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            MamadCraftTheme(darkTheme = darkTheme) {
                MamadCraftRoot(container = container)
            }
        }
    }
}
