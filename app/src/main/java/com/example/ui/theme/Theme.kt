package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AdventureDarkColorScheme = darkColorScheme(
    primary = GoldenCrown,
    onPrimary = ObsidianVoid,
    primaryContainer = GoldenAmber,
    onPrimaryContainer = ObsidianVoid,
    secondary = ElectricCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = CyanDeep,
    onSecondaryContainer = HudTextPrimary,
    tertiary = MazeViolet,
    onTertiary = HudTextPrimary,
    background = ObsidianVoid,
    onBackground = HudTextPrimary,
    surface = ObsidianSurface,
    onSurface = HudTextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = HudTextSecondary,
    outline = ObsidianBorder,
    error = CrimsonEmber,
    onError = HudTextPrimary,
)

@Composable
fun AdventureRechargedTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AdventureDarkColorScheme,
        typography = AdventureTypography,
        content = content,
    )
}
