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

// High-brightness Grid View card action tokens
val LightGridActionTint = Color(0xFF000000)
val LightGridActionPinnedTint = Color(0xFFE04819)
val LightGridActionHalo = Color(0xFFF3EEE4)
val LightGridPinnedHalo = Color(0xFFFBE2DA)
val DarkGridActionTint = Color(0xFFFFFFFF)
val DarkGridActionPinnedTint = Color(0xFFFF9E80)
val DarkGridActionHalo = Color(0x33FFFFFF)
val DarkGridPinnedHalo = Color(0x40FF9E80)

enum class TagColor(
    val index: Int,
    val label: String,
    val isLite: Boolean,
    val dotColor: Color,
    val lightBg: Color,
    val lightFg: Color,
    val darkBg: Color,
    val darkFg: Color
) {
    TERRACOTTA(
        index = 0,
        label = "Terracotta",
        isLite = false,
        dotColor = Color(0xFFC45D3E),
        lightBg = Color(0xFFFBE7E1),
        lightFg = Color(0xFF7D2E18),
        darkBg = Color(0xFF472319),
        darkFg = Color(0xFFF7B9A6)
    ),
    TERRACOTTA_LITE(
        index = 10,
        label = "Terracotta Lite",
        isLite = true,
        dotColor = Color(0xFFE69A83),
        lightBg = Color(0xFFFDF2EE),
        lightFg = Color(0xFF9A4A32),
        darkBg = Color(0xFF38211B),
        darkFg = Color(0xFFFAD2C5)
    ),
    CRIMSON(
        index = 8,
        label = "Crimson",
        isLite = false,
        dotColor = Color(0xFFC93B3B),
        lightBg = Color(0xFFFCE4E4),
        lightFg = Color(0xFF7E1B1B),
        darkBg = Color(0xFF4A1B1B),
        darkFg = Color(0xFFF9B2B2)
    ),
    CRIMSON_LITE(
        index = 18,
        label = "Crimson Lite",
        isLite = true,
        dotColor = Color(0xFFEA8686),
        lightBg = Color(0xFFFEF1F1),
        lightFg = Color(0xFF9D3A3A),
        darkBg = Color(0xFF3A1D1D),
        darkFg = Color(0xFFFCCECE)
    ),
    AMBER(
        index = 3,
        label = "Amber",
        isLite = false,
        dotColor = Color(0xFFB87A1E),
        lightBg = Color(0xFFF8ECD6),
        lightFg = Color(0xFF694208),
        darkBg = Color(0xFF402D10),
        darkFg = Color(0xFFF0CA8A)
    ),
    AMBER_LITE(
        index = 13,
        label = "Amber Lite",
        isLite = true,
        dotColor = Color(0xFFE3B56B),
        lightBg = Color(0xFFFCF5E8),
        lightFg = Color(0xFF8A5E1A),
        darkBg = Color(0xFF332714),
        darkFg = Color(0xFFF7DFB5)
    ),
    SAGE(
        index = 1,
        label = "Sage",
        isLite = false,
        dotColor = Color(0xFF4B6B56),
        lightBg = Color(0xFFE3EFE7),
        lightFg = Color(0xFF21422C),
        darkBg = Color(0xFF1E3626),
        darkFg = Color(0xFFABD2B8)
    ),
    SAGE_LITE(
        index = 11,
        label = "Sage Lite",
        isLite = true,
        dotColor = Color(0xFF8BB098),
        lightBg = Color(0xFFEFF7F2),
        lightFg = Color(0xFF385E45),
        darkBg = Color(0xFF1B2B21),
        darkFg = Color(0xFFC9E5D2)
    ),
    EMERALD(
        index = 9,
        label = "Emerald",
        isLite = false,
        dotColor = Color(0xFF2E8B57),
        lightBg = Color(0xFFDFF4E8),
        lightFg = Color(0xFF145230),
        darkBg = Color(0xFF173B27),
        darkFg = Color(0xFF9AE0B8)
    ),
    EMERALD_LITE(
        index = 19,
        label = "Emerald Lite",
        isLite = true,
        dotColor = Color(0xFF7AC79B),
        lightBg = Color(0xFFEEF9F3),
        lightFg = Color(0xFF2A6E47),
        darkBg = Color(0xFF172E21),
        darkFg = Color(0xFFBEEBD1)
    ),
    TEAL(
        index = 5,
        label = "Teal",
        isLite = false,
        dotColor = Color(0xFF2D7A78),
        lightBg = Color(0xFFDFF1F0),
        lightFg = Color(0xFF134A48),
        darkBg = Color(0xFF183837),
        darkFg = Color(0xFF9AD9D7)
    ),
    TEAL_LITE(
        index = 15,
        label = "Teal Lite",
        isLite = true,
        dotColor = Color(0xFF75BDBC),
        lightBg = Color(0xFFEEF8F7),
        lightFg = Color(0xFF276866),
        darkBg = Color(0xFF172C2C),
        darkFg = Color(0xFFBCE8E7)
    ),
    COBALT(
        index = 2,
        label = "Cobalt",
        isLite = false,
        dotColor = Color(0xFF3E689C),
        lightBg = Color(0xFFE2ECF7),
        lightFg = Color(0xFF1B3C66),
        darkBg = Color(0xFF1D3047),
        darkFg = Color(0xFFA9CAEE)
    ),
    COBALT_LITE(
        index = 12,
        label = "Cobalt Lite",
        isLite = true,
        dotColor = Color(0xFF84A8D6),
        lightBg = Color(0xFFEFF5FC),
        lightFg = Color(0xFF355887),
        darkBg = Color(0xFF1B2838),
        darkFg = Color(0xFFC8DDF6)
    ),
    PLUM(
        index = 4,
        label = "Plum",
        isLite = false,
        dotColor = Color(0xFF7C4D8C),
        lightBg = Color(0xFFF0E6F5),
        lightFg = Color(0xFF4B2459),
        darkBg = Color(0xFF35213D),
        darkFg = Color(0xFFDAB7E8)
    ),
    PLUM_LITE(
        index = 14,
        label = "Plum Lite",
        isLite = true,
        dotColor = Color(0xFFB48BC2),
        lightBg = Color(0xFFF7F1FA),
        lightFg = Color(0xFF6A3D7A),
        darkBg = Color(0xFF2A1D30),
        darkFg = Color(0xFFE9D2F2)
    ),
    ROSE(
        index = 6,
        label = "Rose",
        isLite = false,
        dotColor = Color(0xFFB54A6A),
        lightBg = Color(0xFFF8E4EB),
        lightFg = Color(0xFF6B1E36),
        darkBg = Color(0xFF421D29),
        darkFg = Color(0xFFF2AEC2)
    ),
    ROSE_LITE(
        index = 16,
        label = "Rose Lite",
        isLite = true,
        dotColor = Color(0xFFDF8FA7),
        lightBg = Color(0xFFFCF0F4),
        lightFg = Color(0xFF8D3A54),
        darkBg = Color(0xFF331B23),
        darkFg = Color(0xFFF7CCD9)
    ),
    SLATE(
        index = 7,
        label = "Slate",
        isLite = false,
        dotColor = Color(0xFF5A6575),
        lightBg = Color(0xFFE8ECF1),
        lightFg = Color(0xFF2E3642),
        darkBg = Color(0xFF282F38),
        darkFg = Color(0xFFC4CCD6)
    ),
    SLATE_LITE(
        index = 17,
        label = "Slate Lite",
        isLite = true,
        dotColor = Color(0xFF9AA4B2),
        lightBg = Color(0xFFF3F5F8),
        lightFg = Color(0xFF4D5766),
        darkBg = Color(0xFF22272E),
        darkFg = Color(0xFFDCE1E8)
    );

    companion object {
        val pairedFamilies: List<Pair<TagColor, TagColor>> by lazy {
            listOf(
                TERRACOTTA to TERRACOTTA_LITE,
                CRIMSON to CRIMSON_LITE,
                AMBER to AMBER_LITE,
                SAGE to SAGE_LITE,
                EMERALD to EMERALD_LITE,
                TEAL to TEAL_LITE,
                COBALT to COBALT_LITE,
                PLUM to PLUM_LITE,
                ROSE to ROSE_LITE,
                SLATE to SLATE_LITE
            )
        }

        fun fromIndex(index: Int): TagColor =
            entries.firstOrNull { it.index == index } ?: TERRACOTTA
    }
}
