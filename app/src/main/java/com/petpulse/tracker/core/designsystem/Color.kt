package com.petpulse.tracker.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class PetAccentPalette(
    val index: Int,
    val labelRu: String,
    val tint: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val meshWash: Color
)

@Immutable
data class PetPulseColors(
    val isDark: Boolean,
    val canvas: Color,
    val blobPrimary: Color,
    val blobSecondary: Color,
    val glassSurface: Color,
    val glassSurfaceFallback: Color,
    val glassHighlight: Color,
    val glassBorder: Color,
    val secondarySurface: Color,
    val surfaceLevel3: Color,
    val primary: Color,
    val onPrimary: Color,
    val honey: Color,
    val honeyBg: Color,
    val honeyText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val terracotta: Color,
    val onTerracotta: Color,
    val scrim: Color,
    val dockShadow: Color,
    val petAccents: List<PetAccentPalette>
) {
    fun accentAt(index: Int): PetAccentPalette {
        val safeIdx = ((index % petAccents.size) + petAccents.size) % petAccents.size
        return petAccents[safeIdx]
    }
}

private val LightPetAccents: List<PetAccentPalette> = listOf(
    PetAccentPalette(
        index = 0,
        labelRu = "Шалфей",
        tint = Color(0xFF4A7C59),
        badgeBg = Color(0xFFE4EFE6),
        badgeText = Color(0xFF284D34),
        meshWash = Color(0xFFDDEDE0)
    ),
    PetAccentPalette(
        index = 1,
        labelRu = "Мёд",
        tint = Color(0xFFC9922C),
        badgeBg = Color(0xFFFBF0D2),
        badgeText = Color(0xFF5A3F0B),
        meshWash = Color(0xFFF7ECCD)
    ),
    PetAccentPalette(
        index = 2,
        labelRu = "Тёплый песок",
        tint = Color(0xFFB5865E),
        badgeBg = Color(0xFFF4E9DC),
        badgeText = Color(0xFF593B22),
        meshWash = Color(0xFFF0E3D4)
    ),
    PetAccentPalette(
        index = 3,
        labelRu = "Пыльная роза",
        tint = Color(0xFFB86B77),
        badgeBg = Color(0xFFF6E4E7),
        badgeText = Color(0xFF612B35),
        meshWash = Color(0xFFF2DFE3)
    ),
    PetAccentPalette(
        index = 4,
        labelRu = "Лаванда",
        tint = Color(0xFF7D6FA3),
        badgeBg = Color(0xFFECE8F5),
        badgeText = Color(0xFF3E345C),
        meshWash = Color(0xFFE8E3F2)
    ),
    PetAccentPalette(
        index = 5,
        labelRu = "Эвкалипт",
        tint = Color(0xFF548494),
        badgeBg = Color(0xFFE2EEF2),
        badgeText = Color(0xFF224754),
        meshWash = Color(0xFFDDEBF0)
    )
)

private val DarkPetAccents: List<PetAccentPalette> = listOf(
    PetAccentPalette(
        index = 0,
        labelRu = "Шалфей",
        tint = Color(0xFF72C28B),
        badgeBg = Color(0xFF1D2C22),
        badgeText = Color(0xFFC5E8CF),
        meshWash = Color(0xFF161C18)
    ),
    PetAccentPalette(
        index = 1,
        labelRu = "Мёд",
        tint = Color(0xFFF0C259),
        badgeBg = Color(0xFF332917),
        badgeText = Color(0xFFF8DFA2),
        meshWash = Color(0xFF1B1914)
    ),
    PetAccentPalette(
        index = 2,
        labelRu = "Персик",
        tint = Color(0xFFE6996A),
        badgeBg = Color(0xFF30221A),
        badgeText = Color(0xFFF7D4BE),
        meshWash = Color(0xFF1C1714)
    ),
    PetAccentPalette(
        index = 3,
        labelRu = "Пыльная роза",
        tint = Color(0xFFE38CA3),
        badgeBg = Color(0xFF311E25),
        badgeText = Color(0xFFF5CAD6),
        meshWash = Color(0xFF1C1518)
    ),
    PetAccentPalette(
        index = 4,
        labelRu = "Лаванда",
        tint = Color(0xFFB39EE8),
        badgeBg = Color(0xFF242032),
        badgeText = Color(0xFFE0D7F7),
        meshWash = Color(0xFF18161E)
    ),
    PetAccentPalette(
        index = 5,
        labelRu = "Бирюза",
        tint = Color(0xFF6CC0D4),
        badgeBg = Color(0xFF192A2F),
        badgeText = Color(0xFFC1E7F0),
        meshWash = Color(0xFF141B1D)
    )
)

// Warm Linen (Light) — tonal hierarchy with minimal hairline borders
val LightPetPulseColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFF6F5F1),
    blobPrimary = Color(0xFFEBF2EC),
    blobSecondary = Color(0xFFF5F1E6),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    glassSurfaceFallback = Color(0xFFFFFFFF),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.35f),
    glassBorder = Color(0xFF1E2420).copy(alpha = 0.07f),
    secondarySurface = Color(0xFFF0EEE8),
    surfaceLevel3 = Color(0xFFE6E3DB),
    primary = Color(0xFF3F7A54),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFD19A2E),
    honeyBg = Color(0xFFFCF2D6),
    honeyText = Color(0xFF5D4109),
    textPrimary = Color(0xFF1A201C),
    textSecondary = Color(0xFF646C66),
    terracotta = Color(0xFFC85442),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF121614).copy(alpha = 0.42f),
    dockShadow = Color(0xFF1A201C).copy(alpha = 0.09f),
    petAccents = LightPetAccents
)

// Deep Sage Slate (Dark) — clean elevated dark surfaces without muddy washes
val DarkPetPulseColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF101211),
    blobPrimary = Color(0xFF161D18),
    blobSecondary = Color(0xFF181A19),
    glassSurface = Color(0xFF191C1A).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFF191C1A),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.04f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.07f),
    secondarySurface = Color(0xFF222624),
    surfaceLevel3 = Color(0xFF2B302D),
    primary = Color(0xFF72C28B),
    onPrimary = Color(0xFF0E2115),
    honey = Color(0xFFE8BE5E),
    honeyBg = Color(0xFF2C2618),
    honeyText = Color(0xFFF5D893),
    textPrimary = Color(0xFFF1F0EC),
    textSecondary = Color(0xFF98A09B),
    terracotta = Color(0xFFE27A6A),
    onTerracotta = Color(0xFF20100D),
    scrim = Color(0xFF000000).copy(alpha = 0.68f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.42f),
    petAccents = DarkPetAccents
)
