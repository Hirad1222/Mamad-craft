package com.mamadcraft.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = Emerald,
    onPrimary = OnEmerald,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = OnGraphiteVariant,
    onSecondary = GraphiteBackground,
    tertiary = TertiaryGold,
    background = GraphiteBackground,
    onBackground = OnGraphite,
    surface = GraphiteSurface,
    onSurface = OnGraphite,
    surfaceVariant = GraphiteSurfaceVariant,
    onSurfaceVariant = OnGraphiteVariant,
    outline = GraphiteOutline,
    error = DangerRedDark,
)

private val LightPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFC9F2D8)
private val LightOnPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF0A2E1A)

private val LightColors = lightColorScheme(
    primary = EmeraldDark,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = OnPaperVariant,
    onSecondary = PaperSurface,
    tertiary = TertiaryGoldDark,
    background = PaperBackground,
    onBackground = OnPaper,
    surface = PaperSurface,
    onSurface = OnPaper,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = OnPaperVariant,
    outline = PaperOutline,
    error = DangerRed,
)

@Composable
fun MamadCraftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MamadTypography,
        content = content,
    )
}
