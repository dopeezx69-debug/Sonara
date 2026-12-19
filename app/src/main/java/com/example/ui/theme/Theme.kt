package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SonoraAccentColors(
    val accent: Color,
    val secondary: Color,
    val glow: Color,
    val surfaceDeep: Color,
    val borderSubtle: Color,
    val preset: AccentPreset,
)

val LocalSonoraAccent = staticCompositionLocalOf {
    SonoraAccentColors(
        accent = AccentPreset.EMERALD.primary,
        secondary = AccentPreset.EMERALD.secondary,
        glow = AccentPreset.EMERALD.glow,
        surfaceDeep = AmoledBlack,
        borderSubtle = ObsidianBorder,
        preset = AccentPreset.EMERALD,
    )
}

val SonoraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SonoraTheme(
    accentPreset: AccentPreset = AccentPreset.EMERALD,
    amoledTrueBlack: Boolean = true,
    content: @Composable () -> Unit,
) {
    val backgroundColor = if (amoledTrueBlack) AmoledBlack else DeepObsidian
    val surfaceColor = if (amoledTrueBlack) Color(0xFF0A0B0E) else ObsidianSurface
    val surfaceContainerLow = if (amoledTrueBlack) Color(0xFF0E1015) else Color(0xFF13161D)
    val surfaceContainer = if (amoledTrueBlack) Color(0xFF14171F) else ObsidianElevated
    val surfaceContainerHigh = if (amoledTrueBlack) Color(0xFF1D212C) else ObsidianHigh
    val surfaceContainerHighest = Color(0xFF282D3B)

    val colorScheme = darkColorScheme(
        primary = accentPreset.primary,
        onPrimary = accentPreset.onPrimary,
        primaryContainer = accentPreset.container,
        onPrimaryContainer = accentPreset.onContainer,
        secondary = accentPreset.secondary,
        onSecondary = accentPreset.onPrimary,
        secondaryContainer = ObsidianElevated,
        onSecondaryContainer = TextPrimary,
        tertiary = accentPreset.secondary,
        onTertiary = accentPreset.onPrimary,
        background = backgroundColor,
        onBackground = TextPrimary,
        surface = surfaceColor,
        onSurface = TextPrimary,
        surfaceVariant = surfaceContainer,
        onSurfaceVariant = TextSecondary,
        surfaceContainerLowest = backgroundColor,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = ObsidianBorder,
        outlineVariant = Color(0xFF1C202B),
        error = ErrorCoral,
        onError = Color(0xFF240307),
    )

    val accentColors = SonoraAccentColors(
        accent = accentPreset.primary,
        secondary = accentPreset.secondary,
        glow = accentPreset.glow,
        surfaceDeep = backgroundColor,
        borderSubtle = ObsidianBorder,
        preset = accentPreset,
    )

    CompositionLocalProvider(LocalSonoraAccent provides accentColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SonoraTypography,
            shapes = SonoraShapes,
            content = content,
        )
    }
}
