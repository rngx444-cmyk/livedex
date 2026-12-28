package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DexDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianCanvas,
    primaryContainer = CyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = DeepSkyBlue,
    onSecondary = CoolWhite,
    secondaryContainer = ElevatedCard,
    onSecondaryContainer = CoolWhite,
    tertiary = EmeraldReady,
    onTertiary = ObsidianCanvas,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldReady,
    background = ObsidianCanvas,
    onBackground = CoolWhite,
    surface = MidnightSurface,
    onSurface = CoolWhite,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = SlateSecondary,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = ElevatedCard,
    outline = SurfaceStrokeStrong,
    outlineVariant = SurfaceStroke,
    error = CoralError,
    onError = ObsidianCanvas,
    errorContainer = CoralContainer,
    onErrorContainer = CoralError
)

private val DexShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun DexVideoWallpaperTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DexDarkColorScheme,
        typography = AppTypography,
        shapes = DexShapes,
        content = content
    )
}
