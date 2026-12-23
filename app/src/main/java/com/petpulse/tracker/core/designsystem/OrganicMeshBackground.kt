package com.petpulse.tracker.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

val LocalPetPulseHazeState = staticCompositionLocalOf<HazeState?> { null }

@Composable
fun OrganicMeshBackground(
    modifier: Modifier = Modifier,
    accentColorIndex: Int? = null,
    hazeState: HazeState = rememberHazeState(),
    content: @Composable BoxScope.(HazeState) -> Unit
) {
    val colors = PetPulseTheme.colors
    val targetPrimary = if (accentColorIndex != null) {
        colors.accentAt(accentColorIndex).meshWash
    } else {
        colors.blobPrimary
    }
    val targetSecondary = if (accentColorIndex != null) {
        colors.accentAt(accentColorIndex).badgeBg.copy(alpha = if (colors.isDark) 0.9f else 0.78f)
    } else {
        colors.blobSecondary
    }

    val animatedPrimary by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = tween(durationMillis = 520),
        label = "meshPrimary"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(durationMillis = 520),
        label = "meshSecondary"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Background mesh rendered as a sibling layer so foreground glass surfaces
        // can sample it via Haze without recursion or self-blur artifacts.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .hazeSource(state = hazeState)
        ) {
            val w = size.width
            val h = size.height

            // Top-left organic wash reacting to active pet accent
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(animatedPrimary, Color.Transparent),
                    center = Offset(w * 0.16f, h * 0.14f),
                    radius = w * 0.92f
                ),
                radius = w * 0.92f,
                center = Offset(w * 0.16f, h * 0.14f)
            )

            // Right complementary wash
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(animatedSecondary, Color.Transparent),
                    center = Offset(w * 0.90f, h * 0.30f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.90f, h * 0.30f)
            )

            // Bottom-left gentle balance wash
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(animatedPrimary.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(w * 0.24f, h * 0.82f),
                    radius = w * 0.88f
                ),
                radius = w * 0.88f,
                center = Offset(w * 0.24f, h * 0.82f)
            )

            // Subtle warm accent glow near bottom-right for floating dock glass depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.blobSecondary.copy(alpha = 0.70f), Color.Transparent),
                    center = Offset(w * 0.82f, h * 0.92f),
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = Offset(w * 0.82f, h * 0.92f)
            )
        }

        CompositionLocalProvider(LocalPetPulseHazeState provides hazeState) {
            Box(modifier = Modifier.fillMaxSize()) {
                content(hazeState)
            }
        }
    }
}
