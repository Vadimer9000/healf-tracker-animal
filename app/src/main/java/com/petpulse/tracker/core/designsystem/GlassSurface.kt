package com.petpulse.tracker.core.designsystem

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = PetPulseRadii.Card,
    shape: Shape = RoundedCornerShape(cornerRadius),
    hazeState: HazeState? = LocalPetPulseHazeState.current,
    blurRadius: Dp = 20.dp,
    tintColor: Color? = null,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = PetPulseTheme.colors
    val resolvedTint = tintColor ?: colors.glassSurface
    val resolvedBorder = borderColor ?: colors.glassBorder
    val useNativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null

    val glassModifier = if (useNativeBlur && hazeState != null) {
        modifier
            .clip(shape)
            .hazeEffect(state = hazeState) {
                this.blurRadius = blurRadius
                tints = listOf(HazeTint(color = resolvedTint))
                noiseFactor = if (colors.isDark) 0.04f else 0.025f
            }
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.glassHighlight.copy(alpha = colors.glassHighlight.alpha * 0.45f), Color.Transparent)
                )
            )
            .border(BorderStroke(borderWidth, resolvedBorder), shape)
    } else {
        val fallbackTint = tintColor ?: colors.glassSurfaceFallback
        modifier
            .clip(shape)
            .background(fallbackTint)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.glassHighlight.copy(alpha = colors.glassHighlight.alpha * 0.55f), Color.Transparent)
                )
            )
            .border(BorderStroke(borderWidth, resolvedBorder), shape)
    }

    Box(
        modifier = glassModifier,
        content = content
    )
}
