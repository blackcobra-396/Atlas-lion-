package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AtlasDarkColorScheme = darkColorScheme(
    primary = AtlasGold,
    onPrimary = AtlasBlack,
    primaryContainer = AtlasGoldDark,
    onPrimaryContainer = AtlasGoldLight,
    secondary = AtlasViolet,
    onSecondary = Color.White,
    secondaryContainer = AtlasVioletDark,
    onSecondaryContainer = AtlasVioletLight,
    tertiary = AtlasGold,
    onTertiary = AtlasBlack,
    background = AtlasBlack,
    onBackground = AtlasTextPrimary,
    surface = AtlasSurface,
    onSurface = AtlasTextPrimary,
    surfaceVariant = AtlasCardSurface,
    onSurfaceVariant = AtlasTextSecondary,
    outline = AtlasSurfaceBorder,
    outlineVariant = AtlasSurfaceBorderFocused,
    error = AtlasLiveRed,
    onError = Color.White
)

@Composable
fun AtlasLionTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AtlasDarkColorScheme,
        typography = Typography,
        content = content
    )
}

// Backward-compatible alias
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    AtlasLionTheme(content = content)
}
