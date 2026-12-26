package com.petpulse.tracker.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.petpulse.tracker.core.preferences.ColorPalette

val LocalPetPulseColors = staticCompositionLocalOf<PetPulseColors> { MintTealLightColors }
val LocalPetPulseSeasonalOverlay = staticCompositionLocalOf { SeasonalThemeOverlay.NONE }
val LocalPetPulseShowPaws = staticCompositionLocalOf { true }

private fun PetPulseColors.toMaterialColorScheme() = if (isDark) {
    darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        secondary = honey,
        onSecondary = Color(0xFF261A00),
        background = canvas,
        onBackground = textPrimary,
        surface = glassSurfaceFallback,
        onSurface = textPrimary,
        surfaceVariant = secondarySurface,
        onSurfaceVariant = textSecondary,
        error = terracotta,
        onError = onTerracotta,
        outline = textSecondary.copy(alpha = 0.32f)
    )
} else {
    lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        secondary = honey,
        onSecondary = Color(0xFF2D1E00),
        background = canvas,
        onBackground = textPrimary,
        surface = glassSurfaceFallback,
        onSurface = textPrimary,
        surfaceVariant = secondarySurface,
        onSurfaceVariant = textSecondary,
        error = terracotta,
        onError = onTerracotta,
        outline = textSecondary.copy(alpha = 0.32f)
    )
}

object PetPulseTheme {
    val colors: PetPulseColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPetPulseColors.current
}

@Composable
fun PetPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorPalette: ColorPalette = ColorPalette.MINT_TEAL,
    hapticsEnabled: Boolean = true,
    seasonalOverlay: SeasonalThemeOverlay = SeasonalThemeOverlay.NONE,
    showBackgroundPaws: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val seasonalPalette = seasonalPetPulseColorsFor(seasonalOverlay, darkTheme)
    val palette = when {
        seasonalPalette != null -> seasonalPalette
        colorPalette == ColorPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val dynScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            dynamicPetPulseColors(dynScheme, darkTheme)
        }
        else -> petPulseColorsFor(colorPalette, darkTheme)
    }
    val haptics = rememberAppHaptics(enabled = hapticsEnabled)

    val colorScheme = remember(palette) { palette.toMaterialColorScheme() }

    CompositionLocalProvider(
        LocalPetPulseColors provides palette,
        LocalPetPulseSeasonalOverlay provides seasonalOverlay,
        LocalPetPulseShowPaws provides showBackgroundPaws,
        LocalAppHaptics provides haptics
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PetPulseTypography,
            shapes = PetPulseShapes,
            content = content
        )
    }
}
