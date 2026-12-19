package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core AMOLED & Obsidian neutral scale
val AmoledBlack = Color(0xFF000000)
val DeepObsidian = Color(0xFF090A0D)
val ObsidianSurface = Color(0xFF101218)
val ObsidianElevated = Color(0xFF171A22)
val ObsidianHigh = Color(0xFF212530)
val ObsidianBorder = Color(0xFF2A2F3D)

val TextPrimary = Color(0xFFF5F7FA)
val TextSecondary = Color(0xFFA0A8B8)
val TextTertiary = Color(0xFF6B7285)

val ErrorCoral = Color(0xFFFF5C6C)

enum class AccentPreset(
    val key: String,
    val label: String,
    val primary: Color,
    val secondary: Color,
    val glow: Color,
    val onPrimary: Color,
    val container: Color,
    val onContainer: Color,
) {
    EMERALD(
        key = "emerald",
        label = "Emerald",
        primary = Color(0xFF1DB954),
        secondary = Color(0xFF10E8C8),
        glow = Color(0xFF0B5C2F),
        onPrimary = Color(0xFF04140A),
        container = Color(0xFF0F2D1D),
        onContainer = Color(0xFF7CF0A8),
    ),
    SAPPHIRE(
        key = "sapphire",
        label = "Sapphire",
        primary = Color(0xFF3B82F6),
        secondary = Color(0xFF38BDF8),
        glow = Color(0xFF153673),
        onPrimary = Color(0xFF040D1E),
        container = Color(0xFF122342),
        onContainer = Color(0xFF93C5FD),
    ),
    CRIMSON(
        key = "crimson",
        label = "Crimson",
        primary = Color(0xFFF43F5E),
        secondary = Color(0xFFFB7185),
        glow = Color(0xFF6B1426),
        onPrimary = Color(0xFF1E040A),
        container = Color(0xFF38121B),
        onContainer = Color(0xFFFDA4AF),
    ),
    AMBER(
        key = "amber",
        label = "Amber",
        primary = Color(0xFFF59E0B),
        secondary = Color(0xFFFBBF24),
        glow = Color(0xFF693E04),
        onPrimary = Color(0xFF1A0F00),
        container = Color(0xFF332206),
        onContainer = Color(0xFFFCD34D),
    ),
    VIOLET(
        key = "violet",
        label = "Violet",
        primary = Color(0xFFA855F7),
        secondary = Color(0xFFC084FC),
        glow = Color(0xFF471B73),
        onPrimary = Color(0xFF140524),
        container = Color(0xFF28133D),
        onContainer = Color(0xFFD8B4FE),
    );

    companion object {
        fun fromKey(key: String?): AccentPreset =
            entries.firstOrNull { it.key == key } ?: EMERALD
    }
}
