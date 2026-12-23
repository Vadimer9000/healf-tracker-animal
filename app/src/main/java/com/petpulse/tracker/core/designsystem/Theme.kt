package com.petpulse.tracker.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalPetPulseColors = staticCompositionLocalOf<PetPulseColors> { LightPetPulseColors }

private fun PetPulseColors.toMaterialColorScheme() = if (isDark) {
    darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        secondary = honey,
        onSecondary = honeyText,
        background = canvas,
        onBackground = textPrimary,
        surface = glassSurfaceFallback,
        onSurface = textPrimary,
        surfaceVariant = secondarySurface,
        onSurfaceVariant = textSecondary,
        error = terracotta,
        onError = onTerracotta,
        outline = glassBorder
    )
} else {
    lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        secondary = honey,
        onSecondary = honeyText,
        background = canvas,
        onBackground = textPrimary,
        surface = glassSurfaceFallback,
        onSurface = textPrimary,
        surfaceVariant = secondarySurface,
        onSurfaceVariant = textSecondary,
        error = terracotta,
        onError = onTerracotta,
        outline = glassBorder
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
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPetPulseColors else LightPetPulseColors
    val haptics = rememberAppHaptics()

    CompositionLocalProvider(
        LocalPetPulseColors provides palette,
        LocalAppHaptics provides haptics
    ) {
        MaterialTheme(
            colorScheme = palette.toMaterialColorScheme(),
            typography = PetPulseTypography,
            shapes = PetPulseShapes,
            content = content
        )
    }
}
