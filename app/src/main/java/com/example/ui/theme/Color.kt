package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Warm Editorial Linen & Ink - Light Palette
val LightBackground = Color(0xFFFBF9F5)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF3EEE4)
val LightSurfaceContainer = Color(0xFFF6F2EA)
val LightPrimary = Color(0xFF212D3D)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFDCE3ED)
val LightOnPrimaryContainer = Color(0xFF151E29)
val LightSecondary = Color(0xFFC45D3E)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFFCE2DA)
val LightOnSecondaryContainer = Color(0xFF47180B)
val LightTertiary = Color(0xFF4B6B56)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFD8E8DD)
val LightOnTertiaryContainer = Color(0xFF14291C)
val LightOnBackground = Color(0xFF1B1C1E)
val LightOnSurface = Color(0xFF1B1C1E)
val LightOnSurfaceVariant = Color(0xFF63605B)
val LightOutline = Color(0xFFE3DDD2)
val LightOutlineVariant = Color(0xFFECE7DD)
val LightError = Color(0xFFBA1A1A)

// Warm Editorial Linen & Ink - Dark Palette
val DarkBackground = Color(0xFF121417)
val DarkSurface = Color(0xFF1B1F24)
val DarkSurfaceVariant = Color(0xFF252A31)
val DarkSurfaceContainer = Color(0xFF1F242B)
val DarkPrimary = Color(0xFFEDE7DD)
val DarkOnPrimary = Color(0xFF1A1E24)
val DarkPrimaryContainer = Color(0xFF2C3747)
val DarkOnPrimaryContainer = Color(0xFFE4E9F1)
val DarkSecondary = Color(0xFFE58265)
val DarkOnSecondary = Color(0xFF331107)
val DarkSecondaryContainer = Color(0xFF4C2519)
val DarkOnSecondaryContainer = Color(0xFFFCDFD6)
val DarkTertiary = Color(0xFF88B397)
val DarkOnTertiary = Color(0xFF112618)
val DarkTertiaryContainer = Color(0xFF233B2C)
val DarkOnTertiaryContainer = Color(0xFFD5EBD9)
val DarkOnBackground = Color(0xFFEBE8E2)
val DarkOnSurface = Color(0xFFEBE8E2)
val DarkOnSurfaceVariant = Color(0xFFA09C94)
val DarkOutline = Color(0xFF313740)
val DarkOutlineVariant = Color(0xFF272C34)
val DarkError = Color(0xFFFFB4AB)

enum class NotePaperTint(
    val index: Int,
    val label: String,
    val lightColor: Color,
    val darkColor: Color,
    val accentDot: Color
) {
    IVORY(
        index = 0,
        label = "Paper",
        lightColor = Color(0xFFFFFFFF),
        darkColor = Color(0xFF1B1F24),
        accentDot = Color(0xFFD8D2C5)
    ),
    SAND(
        index = 1,
        label = "Warm Sand",
        lightColor = Color(0xFFFBF3E4),
        darkColor = Color(0xFF26211A),
        accentDot = Color(0xFFE2B878)
    ),
    SAGE(
        index = 2,
        label = "Sage Mist",
        lightColor = Color(0xFFEEF4EF),
        darkColor = Color(0xFF1A251E),
        accentDot = Color(0xFF7CA389)
    ),
    SLATE(
        index = 3,
        label = "Slate Blue",
        lightColor = Color(0xFFEDF2F7),
        darkColor = Color(0xFF1A222C),
        accentDot = Color(0xFF7794B5)
    ),
    TERRACOTTA(
        index = 4,
        label = "Soft Clay",
        lightColor = Color(0xFFFAEEEB),
        darkColor = Color(0xFF2A1E1C),
        accentDot = Color(0xFFD47B63)
    );

    companion object {
        fun fromIndex(index: Int): NotePaperTint =
            entries.firstOrNull { it.index == index } ?: IVORY
    }
}

enum class TagColor(
    val index: Int,
    val label: String,
    val dotColor: Color,
    val lightBg: Color,
    val lightFg: Color,
    val darkBg: Color,
    val darkFg: Color
) {
    TERRACOTTA(
        index = 0,
        label = "Terracotta",
        dotColor = Color(0xFFC45D3E),
        lightBg = Color(0xFFFBE7E1),
        lightFg = Color(0xFF7D2E18),
        darkBg = Color(0xFF472319),
        darkFg = Color(0xFFF7B9A6)
    ),
    SAGE(
        index = 1,
        label = "Sage",
        dotColor = Color(0xFF4B6B56),
        lightBg = Color(0xFFE3EFE7),
        lightFg = Color(0xFF21422C),
        darkBg = Color(0xFF1E3626),
        darkFg = Color(0xFFABD2B8)
    ),
    COBALT(
        index = 2,
        label = "Cobalt",
        dotColor = Color(0xFF3E689C),
        lightBg = Color(0xFFE2ECF7),
        lightFg = Color(0xFF1B3C66),
        darkBg = Color(0xFF1D3047),
        darkFg = Color(0xFFA9CAEE)
    ),
    AMBER(
        index = 3,
        label = "Amber",
        dotColor = Color(0xFFB87A1E),
        lightBg = Color(0xFFF8ECD6),
        lightFg = Color(0xFF694208),
        darkBg = Color(0xFF402D10),
        darkFg = Color(0xFFF0CA8A)
    ),
    PLUM(
        index = 4,
        label = "Plum",
        dotColor = Color(0xFF7C4D8C),
        lightBg = Color(0xFFF0E6F5),
        lightFg = Color(0xFF4B2459),
        darkBg = Color(0xFF35213D),
        darkFg = Color(0xFFDAB7E8)
    ),
    TEAL(
        index = 5,
        label = "Teal",
        dotColor = Color(0xFF2D7A78),
        lightBg = Color(0xFFDFF1F0),
        lightFg = Color(0xFF134A48),
        darkBg = Color(0xFF183837),
        darkFg = Color(0xFF9AD9D7)
    ),
    ROSE(
        index = 6,
        label = "Rose",
        dotColor = Color(0xFFB54A6A),
        lightBg = Color(0xFFF8E4EB),
        lightFg = Color(0xFF6B1E36),
        darkBg = Color(0xFF421D29),
        darkFg = Color(0xFFF2AEC2)
    ),
    SLATE(
        index = 7,
        label = "Slate",
        dotColor = Color(0xFF5A6575),
        lightBg = Color(0xFFE8ECF1),
        lightFg = Color(0xFF2E3642),
        darkBg = Color(0xFF282F38),
        darkFg = Color(0xFFC4CCD6)
    );

    companion object {
        fun fromIndex(index: Int): TagColor =
            entries.firstOrNull { it.index == index } ?: TERRACOTTA
    }
}
