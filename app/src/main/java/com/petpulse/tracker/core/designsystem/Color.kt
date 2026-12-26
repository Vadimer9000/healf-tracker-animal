package com.petpulse.tracker.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.petpulse.tracker.core.preferences.ColorPalette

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

// 1. Mint & Teal (DEFAULT) — fresh airy eucalyptus/teal
val MintTealLightColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFF2F7F6),
    blobPrimary = Color(0xFFD9F0EC),
    blobSecondary = Color(0xFFE2F1F5),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    glassSurfaceFallback = Color(0xFFFFFFFF),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.40f),
    glassBorder = Color(0xFF10302C).copy(alpha = 0.08f),
    secondarySurface = Color(0xFFE7F0EE),
    surfaceLevel3 = Color(0xFFD9E6E3),
    primary = Color(0xFF0E8074),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFD19A2E),
    honeyBg = Color(0xFFFCF2D6),
    honeyText = Color(0xFF5D4109),
    textPrimary = Color(0xFF10211F),
    textSecondary = Color(0xFF495E5B),
    terracotta = Color(0xFFB03A2E),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF0B1716).copy(alpha = 0.42f),
    dockShadow = Color(0xFF0F2623).copy(alpha = 0.10f),
    petAccents = LightPetAccents
)

val MintTealDarkColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF0D1414),
    blobPrimary = Color(0xFF122625),
    blobSecondary = Color(0xFF122026),
    glassSurface = Color(0xFF141E1E).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFF141E1E),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.04f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    secondarySurface = Color(0xFF1C2828),
    surfaceLevel3 = Color(0xFF253434),
    primary = Color(0xFF4CD2C3),
    onPrimary = Color(0xFF062522),
    honey = Color(0xFFE8BE5E),
    honeyBg = Color(0xFF2C2618),
    honeyText = Color(0xFFF5D893),
    textPrimary = Color(0xFFEDF5F4),
    textSecondary = Color(0xFF8CA3A0),
    terracotta = Color(0xFFE57C6B),
    onTerracotta = Color(0xFF21100D),
    scrim = Color(0xFF000000).copy(alpha = 0.68f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.44f),
    petAccents = DarkPetAccents
)

// 2. Ocean / Scandinavian Blue
val OceanLightColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFF3F6FA),
    blobPrimary = Color(0xFFDCE8F8),
    blobSecondary = Color(0xFFE6EEF6),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    glassSurfaceFallback = Color(0xFFFFFFFF),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.40f),
    glassBorder = Color(0xFF14243B).copy(alpha = 0.08f),
    secondarySurface = Color(0xFFE8EEF5),
    surfaceLevel3 = Color(0xFFDCE4EE),
    primary = Color(0xFF2A669F),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFD19A2E),
    honeyBg = Color(0xFFFCF2D6),
    honeyText = Color(0xFF5D4109),
    textPrimary = Color(0xFF121D2B),
    textSecondary = Color(0xFF4C5C70),
    terracotta = Color(0xFFB03A2E),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF0D1520).copy(alpha = 0.42f),
    dockShadow = Color(0xFF121D2B).copy(alpha = 0.10f),
    petAccents = LightPetAccents
)

val OceanDarkColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF0E1218),
    blobPrimary = Color(0xFF152030),
    blobSecondary = Color(0xFF161D29),
    glassSurface = Color(0xFF161C24).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFF161C24),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.04f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    secondarySurface = Color(0xFF1F2732),
    surfaceLevel3 = Color(0xFF293341),
    primary = Color(0xFF6BB0F0),
    onPrimary = Color(0xFF091E33),
    honey = Color(0xFFE8BE5E),
    honeyBg = Color(0xFF2C2618),
    honeyText = Color(0xFFF5D893),
    textPrimary = Color(0xFFEEF2F7),
    textSecondary = Color(0xFF8E9EB3),
    terracotta = Color(0xFFE57C6B),
    onTerracotta = Color(0xFF21100D),
    scrim = Color(0xFF000000).copy(alpha = 0.68f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.44f),
    petAccents = DarkPetAccents
)

// 3. Lavender / Plum
val LavenderLightColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFF7F5FA),
    blobPrimary = Color(0xFFEBE4F7),
    blobSecondary = Color(0xFFF2E6F1),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    glassSurfaceFallback = Color(0xFFFFFFFF),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.38f),
    glassBorder = Color(0xFF271B3D).copy(alpha = 0.08f),
    secondarySurface = Color(0xFFEEEAF4),
    surfaceLevel3 = Color(0xFFE2DCEB),
    primary = Color(0xFF6D53A8),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFD19A2E),
    honeyBg = Color(0xFFFCF2D6),
    honeyText = Color(0xFF5D4109),
    textPrimary = Color(0xFF1E1829),
    textSecondary = Color(0xFF574F68),
    terracotta = Color(0xFFB03A2E),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF15101D).copy(alpha = 0.42f),
    dockShadow = Color(0xFF1E1829).copy(alpha = 0.10f),
    petAccents = LightPetAccents
)

val LavenderDarkColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF121017),
    blobPrimary = Color(0xFF201A30),
    blobSecondary = Color(0xFF221826),
    glassSurface = Color(0xFF1B1822).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFF1B1822),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.04f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    secondarySurface = Color(0xFF25212E),
    surfaceLevel3 = Color(0xFF312B3D),
    primary = Color(0xFFB39BF0),
    onPrimary = Color(0xFF1F1338),
    honey = Color(0xFFE8BE5E),
    honeyBg = Color(0xFF2C2618),
    honeyText = Color(0xFFF5D893),
    textPrimary = Color(0xFFF3F0F7),
    textSecondary = Color(0xFF9F96B0),
    terracotta = Color(0xFFE57C6B),
    onTerracotta = Color(0xFF21100D),
    scrim = Color(0xFF000000).copy(alpha = 0.68f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.44f),
    petAccents = DarkPetAccents
)

// 4. Terracotta / Warm Peach
val TerracottaLightColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFFAF5F2),
    blobPrimary = Color(0xFFF7E4DA),
    blobSecondary = Color(0xFFF8EDE0),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    glassSurfaceFallback = Color(0xFFFFFFFF),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.38f),
    glassBorder = Color(0xFF361E16).copy(alpha = 0.08f),
    secondarySurface = Color(0xFFF2EAE4),
    surfaceLevel3 = Color(0xFFE8DCD4),
    primary = Color(0xFFAE4A2D),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFD19A2E),
    honeyBg = Color(0xFFFCF2D6),
    honeyText = Color(0xFF5D4109),
    textPrimary = Color(0xFF251A16),
    textSecondary = Color(0xFF5E4E48),
    terracotta = Color(0xFFA93228),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF1A110E).copy(alpha = 0.42f),
    dockShadow = Color(0xFF251A16).copy(alpha = 0.10f),
    petAccents = LightPetAccents
)

val TerracottaDarkColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF16110F),
    blobPrimary = Color(0xFF2A1B16),
    blobSecondary = Color(0xFF271F17),
    glassSurface = Color(0xFF201916).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFF201916),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.04f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    secondarySurface = Color(0xFF2B221E),
    surfaceLevel3 = Color(0xFF382C27),
    primary = Color(0xFFEC9677),
    onPrimary = Color(0xFF311409),
    honey = Color(0xFFE8BE5E),
    honeyBg = Color(0xFF2C2618),
    honeyText = Color(0xFFF5D893),
    textPrimary = Color(0xFFF6F1EE),
    textSecondary = Color(0xFFAD9B93),
    terracotta = Color(0xFFEB7568),
    onTerracotta = Color(0xFF290F0C),
    scrim = Color(0xFF000000).copy(alpha = 0.68f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.44f),
    petAccents = DarkPetAccents
)

// 5. Graphite / Monochrome
val GraphiteLightColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFF5F5F7),
    blobPrimary = Color(0xFFE6E8EC),
    blobSecondary = Color(0xFFEDEDEF),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFFFFFFFF),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.40f),
    glassBorder = Color(0xFF18191B).copy(alpha = 0.09f),
    secondarySurface = Color(0xFFECECEE),
    surfaceLevel3 = Color(0xFFE0E1E4),
    primary = Color(0xFF24262A),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFC9922C),
    honeyBg = Color(0xFFFAF0D6),
    honeyText = Color(0xFF5A3F0B),
    textPrimary = Color(0xFF151618),
    textSecondary = Color(0xFF52555C),
    terracotta = Color(0xFFB03A2E),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF000000).copy(alpha = 0.44f),
    dockShadow = Color(0xFF151618).copy(alpha = 0.10f),
    petAccents = LightPetAccents
)

val GraphiteDarkColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF0E0F11),
    blobPrimary = Color(0xFF1B1D21),
    blobSecondary = Color(0xFF18191C),
    glassSurface = Color(0xFF17181B).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFF17181B),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.04f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.09f),
    secondarySurface = Color(0xFF222428),
    surfaceLevel3 = Color(0xFF2E3036),
    primary = Color(0xFFE2E4E8),
    onPrimary = Color(0xFF141517),
    honey = Color(0xFFE8BE5E),
    honeyBg = Color(0xFF2C2618),
    honeyText = Color(0xFFF5D893),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFF9A9DA4),
    terracotta = Color(0xFFE57C6B),
    onTerracotta = Color(0xFF21100D),
    scrim = Color(0xFF000000).copy(alpha = 0.72f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.48f),
    petAccents = DarkPetAccents
)

// 6. Warm Linen / Sage (former default)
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
    textSecondary = Color(0xFF515953),
    terracotta = Color(0xFFB03A2E),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF121614).copy(alpha = 0.42f),
    dockShadow = Color(0xFF1A201C).copy(alpha = 0.09f),
    petAccents = LightPetAccents
)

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

fun petPulseColorsFor(palette: ColorPalette, darkTheme: Boolean): PetPulseColors = when (palette) {
    ColorPalette.MINT_TEAL, ColorPalette.DYNAMIC -> if (darkTheme) MintTealDarkColors else MintTealLightColors
    ColorPalette.OCEAN -> if (darkTheme) OceanDarkColors else OceanLightColors
    ColorPalette.LAVENDER -> if (darkTheme) LavenderDarkColors else LavenderLightColors
    ColorPalette.TERRACOTTA -> if (darkTheme) TerracottaDarkColors else TerracottaLightColors
    ColorPalette.GRAPHITE -> if (darkTheme) GraphiteDarkColors else GraphiteLightColors
    ColorPalette.SAGE -> if (darkTheme) DarkPetPulseColors else LightPetPulseColors
}

fun dynamicPetPulseColors(scheme: ColorScheme, darkTheme: Boolean): PetPulseColors {
    val base = if (darkTheme) MintTealDarkColors else MintTealLightColors
    return base.copy(
        canvas = scheme.background,
        blobPrimary = scheme.primaryContainer.copy(alpha = if (darkTheme) 0.35f else 0.55f),
        blobSecondary = scheme.secondaryContainer.copy(alpha = if (darkTheme) 0.25f else 0.45f),
        glassSurface = scheme.surfaceContainerLow.copy(alpha = if (darkTheme) 0.94f else 0.92f),
        glassSurfaceFallback = scheme.surfaceContainerLow,
        secondarySurface = scheme.surfaceContainer,
        surfaceLevel3 = scheme.surfaceContainerHigh,
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        textPrimary = scheme.onSurface,
        textSecondary = scheme.onSurfaceVariant,
        glassBorder = scheme.outlineVariant.copy(alpha = if (darkTheme) 0.35f else 0.45f),
        terracotta = scheme.error,
        onTerracotta = scheme.onError
    )
}

// Seasonal: New Year (Dec 15 – Jan 15) — frosted winter spruce, muted cranberry, champagne gold
val NewYearLightColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFF2F6FA),
    blobPrimary = Color(0xFFD6EADF),
    blobSecondary = Color(0xFFF5E3E6),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    glassSurfaceFallback = Color(0xFFFFFFFF),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.44f),
    glassBorder = Color(0xFF15322A).copy(alpha = 0.08f),
    secondarySurface = Color(0xFFE7EFF3),
    surfaceLevel3 = Color(0xFFD8E4EA),
    primary = Color(0xFF1B6B52),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFC9962B),
    honeyBg = Color(0xFFFBF2D7),
    honeyText = Color(0xFF5A3F09),
    textPrimary = Color(0xFF112026),
    textSecondary = Color(0xFF4B5D66),
    terracotta = Color(0xFFA82E3B),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF0A161C).copy(alpha = 0.42f),
    dockShadow = Color(0xFF0E232B).copy(alpha = 0.10f),
    petAccents = LightPetAccents
)

val NewYearDarkColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF0B1416),
    blobPrimary = Color(0xFF122C24),
    blobSecondary = Color(0xFF2B171D),
    glassSurface = Color(0xFF121E21).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFF121E21),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.05f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.09f),
    secondarySurface = Color(0xFF1A292C),
    surfaceLevel3 = Color(0xFF24363A),
    primary = Color(0xFF58D0A8),
    onPrimary = Color(0xFF06241B),
    honey = Color(0xFFF0C665),
    honeyBg = Color(0xFF2E2716),
    honeyText = Color(0xFFF8DFA0),
    textPrimary = Color(0xFFEDF5F7),
    textSecondary = Color(0xFF8EA5AE),
    terracotta = Color(0xFFE87886),
    onTerracotta = Color(0xFF280D11),
    scrim = Color(0xFF000000).copy(alpha = 0.68f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.44f),
    petAccents = DarkPetAccents
)

// Seasonal: Birthday — warm ivory-blush, festive berry-plum, champagne gold
val BirthdayLightColors = PetPulseColors(
    isDark = false,
    canvas = Color(0xFFFBF5F6),
    blobPrimary = Color(0xFFF3DEF0),
    blobSecondary = Color(0xFFFAEBCE),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    glassSurfaceFallback = Color(0xFFFFFFFF),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.42f),
    glassBorder = Color(0xFF331B30).copy(alpha = 0.08f),
    secondarySurface = Color(0xFFF3EAF0),
    surfaceLevel3 = Color(0xFFE8DBE4),
    primary = Color(0xFF8E4182),
    onPrimary = Color(0xFFFFFFFF),
    honey = Color(0xFFC99220),
    honeyBg = Color(0xFFFDF2D3),
    honeyText = Color(0xFF5B3F06),
    textPrimary = Color(0xFF231722),
    textSecondary = Color(0xFF5F4E5D),
    terracotta = Color(0xFFB83E46),
    onTerracotta = Color(0xFFFFFFFF),
    scrim = Color(0xFF1A0E19).copy(alpha = 0.42f),
    dockShadow = Color(0xFF231722).copy(alpha = 0.10f),
    petAccents = LightPetAccents
)

val BirthdayDarkColors = PetPulseColors(
    isDark = true,
    canvas = Color(0xFF150F17),
    blobPrimary = Color(0xFF2D192B),
    blobSecondary = Color(0xFF2E2313),
    glassSurface = Color(0xFF1E1621).copy(alpha = 0.94f),
    glassSurfaceFallback = Color(0xFF1E1621),
    glassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.05f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.09f),
    secondarySurface = Color(0xFF281F2B),
    surfaceLevel3 = Color(0xFF35293A),
    primary = Color(0xFFDE9AD3),
    onPrimary = Color(0xFF2A0F26),
    honey = Color(0xFFF3C866),
    honeyBg = Color(0xFF312814),
    honeyText = Color(0xFFFBE19F),
    textPrimary = Color(0xFFF6F0F5),
    textSecondary = Color(0xFFAC9AA9),
    terracotta = Color(0xFFED8189),
    onTerracotta = Color(0xFF2A0F11),
    scrim = Color(0xFF000000).copy(alpha = 0.68f),
    dockShadow = Color(0xFF000000).copy(alpha = 0.44f),
    petAccents = DarkPetAccents
)

fun seasonalPetPulseColorsFor(overlay: SeasonalThemeOverlay, darkTheme: Boolean): PetPulseColors? = when (overlay) {
    SeasonalThemeOverlay.NONE -> null
    SeasonalThemeOverlay.NEW_YEAR -> if (darkTheme) NewYearDarkColors else NewYearLightColors
    SeasonalThemeOverlay.BIRTHDAY -> if (darkTheme) BirthdayDarkColors else BirthdayLightColors
}
