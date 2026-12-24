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
        colors.accentAt(accentColorIndex).meshWash.copy(alpha = if (colors.isDark) 0.36f else 0.48f)
    } else {
        colors.blobPrimary.copy(alpha = if (colors.isDark) 0.28f else 0.42f)
    }
    val targetSecondary = if (accentColorIndex != null) {
        colors.blobSecondary.copy(alpha = if (colors.isDark) 0.18f else 0.30f)
    } else {
        colors.blobSecondary.copy(alpha = if (colors.isDark) 0.16f else 0.28f)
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

            // Subtle top-left wash for depth without reducing card contrast
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(animatedPrimary, Color.Transparent),
                    center = Offset(w * 0.12f, h * 0.08f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.12f, h * 0.08f)
            )

            // Whisper-subtle complementary corner wash
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(animatedSecondary, Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.24f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.92f, h * 0.24f)
            )
        }

        CompositionLocalProvider(LocalPetPulseHazeState provides hazeState) {
            Box(modifier = Modifier.fillMaxSize()) {
                content(hazeState)
            }
        }
    }
}
