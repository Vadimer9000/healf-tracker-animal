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
        tint = Color(0xFF7FB88F),
        badgeBg = Color(0xFF1E2D22),
        badgeText = Color(0xFFC5E5CE),
        meshWash = Color(0xFF1B2B20)
    ),
    PetAccentPalette(
        index = 1,
        labelRu = "Мёд",
        tint = Color(0xFFE6BD6A),
        badgeBg = Color(0xFF332917),
        badgeText = Color(0xFFF5DDA6),
        meshWash = Color(0xFF2E2516)
    ),
    PetAccentPalette(
        index = 2,
        labelRu = "Тёплый песок",
        tint = Color(0xFFD4AC87),
        badgeBg = Color(0xFF2E241C),
        badgeText = Color(0xFFF0D7C0),
        meshWash = Color(0xFF2B221B)
    ),
    PetAccentPalette(
        index = 3,
        labelRu = "Пыльная роза",
        tint = Color(0xFFDB96A2),
        badgeBg = Color(0xFF302024),
        badgeText = Color(0xFFF2CCD3),
        meshWash = Color(0xFF2D1E22)
    ),
    PetAccentPalette(
        index = 4,
        labelRu = "Лаванда",
        tint = Color(0xFFB3A6D9),
        badgeBg = Color(0xFF252130),
        badgeText = Color(0xFFDDD5F2),
        meshWash = Color(0xFF231F2E)
    ),
    PetAccentPalette(
        index = 5,
        labelRu = "Эвкалипт",
        tint = Color(0xFF88BACB),
        badgeBg = Color(0xFF1C292E),
        badgeText = Color(0xFFC6E3ED),
        meshWash = Color(0xFF1A272D)
    )
)

// Warm Linen (Light)
val LightPetPulseColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFFBF9F5),
    blobPrimary = Color(0xFFE7F0E6),
    blobSecondary = Color(0xFFFCF3D9),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.74f),
    glassSurfaceFallback = Color(0xFFFFFFFF).copy(alpha = 0.90f),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.48f),
    glassBorder = Color(0xFFEAE3D5),
    secondarySurface = Color(0xFFF3EDE2),
    primary = Color(0xFF4A7C59),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFD8A23B),
    honeyBg = Color(0xFFFDF3D7),
    honeyText = Color(0xFF5B420F),
    textPrimary = Color(0xFF1E2420),
    textSecondary = Color(0xFF666D67),
    terracotta = Color(0xFFC85A48),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF1E2420).copy(alpha = 0.34f),
    dockShadow = Color(0xFF1E2420).copy(alpha = 0.10f),
    petAccents = LightPetAccents
)

// Deep Sage Slate (Dark)
val DarkPetPulseColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF121412),
    blobPrimary = Color(0xFF1D2820),
    blobSecondary = Color(0xFF2A2418),
    glassSurface = Color(0xFF1F221F).copy(alpha = 0.76f),
    glassSurfaceFallback = Color(0xFF1F221F).copy(alpha = 0.92f),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.10f),
    secondarySurface = Color(0xFF26241F),
    primary = Color(0xFF7FB88F),
    onPrimary = Color(0xFF112116),
    honey = Color(0xFFE6BD6A),
    honeyBg = Color(0xFF332B1A),
    honeyText = Color(0xFFF5DCA3),
    textPrimary = Color(0xFFF2EFE9),
    textSecondary = Color(0xFF9FA29B),
    terracotta = Color(0xFFE07A68),
    onTerracotta = Color(0xFF1F110E),
    scrim = Color(0xFF000000).copy(alpha = 0.56f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.38f),
    petAccents = DarkPetAccents
)
