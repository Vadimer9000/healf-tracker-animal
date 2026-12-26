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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalPetPulseHazeState = staticCompositionLocalOf<HazeState?> { null }

private data class PawPrintSpec(
    val xFraction: Float,
    val yFraction: Float,
    val radiusFraction: Float,
    val rotationDeg: Float,
    val useWarmTint: Boolean = false
)

private val BACKGROUND_PAW_SPECS = listOf(
    PawPrintSpec(0.08f, 0.14f, 0.052f, -18f),
    PawPrintSpec(0.89f, 0.11f, 0.044f, 24f, useWarmTint = true),
    PawPrintSpec(0.93f, 0.34f, 0.056f, 12f),
    PawPrintSpec(0.05f, 0.44f, 0.042f, -32f, useWarmTint = true),
    PawPrintSpec(0.14f, 0.66f, 0.050f, 16f),
    PawPrintSpec(0.88f, 0.62f, 0.046f, -22f),
    PawPrintSpec(0.09f, 0.88f, 0.055f, 20f, useWarmTint = true),
    PawPrintSpec(0.82f, 0.86f, 0.048f, -14f)
)

private data class FestiveAccentSpec(
    val xFraction: Float,
    val yFraction: Float,
    val sizeFraction: Float,
    val rotationDeg: Float,
    val colorSlot: Int
)

private val SNOWFLAKE_SPECS = listOf(
    FestiveAccentSpec(0.18f, 0.06f, 0.022f, 10f, 0),
    FestiveAccentSpec(0.42f, 0.09f, 0.014f, 25f, 1),
    FestiveAccentSpec(0.73f, 0.05f, 0.020f, 0f, 0),
    FestiveAccentSpec(0.86f, 0.21f, 0.018f, 15f, 2),
    FestiveAccentSpec(0.15f, 0.27f, 0.015f, 30f, 1),
    FestiveAccentSpec(0.62f, 0.22f, 0.013f, 12f, 0),
    FestiveAccentSpec(0.92f, 0.48f, 0.019f, 8f, 1),
    FestiveAccentSpec(0.06f, 0.56f, 0.016f, 22f, 0),
    FestiveAccentSpec(0.78f, 0.46f, 0.013f, 0f, 2),
    FestiveAccentSpec(0.24f, 0.77f, 0.018f, 18f, 0),
    FestiveAccentSpec(0.74f, 0.73f, 0.016f, 6f, 2),
    FestiveAccentSpec(0.48f, 0.91f, 0.020f, 14f, 1),
    FestiveAccentSpec(0.93f, 0.90f, 0.014f, 28f, 0)
)

private val CONFETTI_SPECS = listOf(
    FestiveAccentSpec(0.14f, 0.07f, 0.018f, 22f, 0),
    FestiveAccentSpec(0.32f, 0.05f, 0.014f, -35f, 1),
    FestiveAccentSpec(0.66f, 0.08f, 0.016f, 40f, 2),
    FestiveAccentSpec(0.85f, 0.16f, 0.018f, -18f, 1),
    FestiveAccentSpec(0.22f, 0.22f, 0.013f, 52f, 2),
    FestiveAccentSpec(0.76f, 0.27f, 0.014f, -28f, 0),
    FestiveAccentSpec(0.06f, 0.34f, 0.016f, 16f, 1),
    FestiveAccentSpec(0.94f, 0.43f, 0.015f, -45f, 2),
    FestiveAccentSpec(0.12f, 0.54f, 0.013f, 32f, 0),
    FestiveAccentSpec(0.84f, 0.55f, 0.016f, -12f, 1),
    FestiveAccentSpec(0.20f, 0.74f, 0.015f, -38f, 2),
    FestiveAccentSpec(0.78f, 0.77f, 0.014f, 24f, 0),
    FestiveAccentSpec(0.46f, 0.89f, 0.017f, -20f, 1),
    FestiveAccentSpec(0.91f, 0.89f, 0.013f, 36f, 2)
)

@Composable
fun OrganicMeshBackground(
    modifier: Modifier = Modifier,
    accentColorIndex: Int? = null,
    hazeState: HazeState = rememberHazeState(),
    content: @Composable BoxScope.(HazeState) -> Unit
) {
    val colors = PetPulseTheme.colors
    val seasonalOverlay = LocalPetPulseSeasonalOverlay.current
    val showPaws = LocalPetPulseShowPaws.current
    val targetPrimary = if (accentColorIndex != null && seasonalOverlay == SeasonalThemeOverlay.NONE) {
        colors.accentAt(accentColorIndex).meshWash.copy(alpha = if (colors.isDark) 0.36f else 0.48f)
    } else {
        colors.blobPrimary.copy(alpha = if (colors.isDark) 0.30f else 0.46f)
    }
    val targetSecondary = if (accentColorIndex != null && seasonalOverlay == SeasonalThemeOverlay.NONE) {
        colors.blobSecondary.copy(alpha = if (colors.isDark) 0.18f else 0.30f)
    } else {
        colors.blobSecondary.copy(alpha = if (colors.isDark) 0.22f else 0.36f)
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

            // Soft paw prints along outer margins for warmth without hurting readability
            if (showPaws) {
                val mainPawColor = colors.primary.copy(alpha = if (colors.isDark) 0.068f else 0.058f)
                val warmPawColor = colors.honey.copy(alpha = if (colors.isDark) 0.065f else 0.072f)
                BACKGROUND_PAW_SPECS.forEach { spec ->
                    drawPawPrint(
                        center = Offset(w * spec.xFraction, h * spec.yFraction),
                        radius = w * spec.radiusFraction,
                        rotationDeg = spec.rotationDeg,
                        color = if (spec.useWarmTint) warmPawColor else mainPawColor
                    )
                }
            }

            // Seasonal overlays (subtle, non-distracting)
            when (seasonalOverlay) {
                SeasonalThemeOverlay.NEW_YEAR -> {
                    val palette = listOf(
                        colors.primary.copy(alpha = if (colors.isDark) 0.13f else 0.11f),
                        Color(0xFF9AC5DC).copy(alpha = if (colors.isDark) 0.14f else 0.22f),
                        colors.honey.copy(alpha = if (colors.isDark) 0.13f else 0.15f)
                    )
                    SNOWFLAKE_SPECS.forEach { spec ->
                        drawSnowflake(
                            center = Offset(w * spec.xFraction, h * spec.yFraction),
                            radius = w * spec.sizeFraction,
                            rotationDeg = spec.rotationDeg,
                            color = palette[spec.colorSlot % palette.size]
                        )
                    }
                }
                SeasonalThemeOverlay.BIRTHDAY -> {
                    val palette = listOf(
                        colors.primary.copy(alpha = if (colors.isDark) 0.15f else 0.13f),
                        colors.honey.copy(alpha = if (colors.isDark) 0.16f else 0.17f),
                        colors.terracotta.copy(alpha = if (colors.isDark) 0.13f else 0.11f)
                    )
                    CONFETTI_SPECS.forEachIndexed { idx, spec ->
                        val c = palette[spec.colorSlot % palette.size]
                        if (idx % 3 == 0) {
                            drawSparkle(
                                center = Offset(w * spec.xFraction, h * spec.yFraction),
                                radius = w * spec.sizeFraction,
                                color = c
                            )
                        } else {
                            val r = w * spec.sizeFraction
                            withTransform({
                                translate(w * spec.xFraction, h * spec.yFraction)
                                rotate(spec.rotationDeg, Offset.Zero)
                            }) {
                                drawRoundRect(
                                    color = c,
                                    topLeft = Offset(-r * 0.9f, -r * 0.34f),
                                    size = Size(r * 1.8f, r * 0.68f),
                                    cornerRadius = CornerRadius(r * 0.34f, r * 0.34f)
                                )
                            }
                        }
                    }
                }
                SeasonalThemeOverlay.NONE -> Unit
            }
        }

        CompositionLocalProvider(LocalPetPulseHazeState provides hazeState) {
            Box(modifier = Modifier.fillMaxSize()) {
                content(hazeState)
            }
        }
    }
}

private fun DrawScope.drawPawPrint(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color
) {
    withTransform({
        translate(center.x, center.y)
        rotate(rotationDeg, Offset.Zero)
    }) {
        // Main pad
        drawOval(
            color = color,
            topLeft = Offset(-radius * 0.56f, -radius * 0.08f),
            size = Size(radius * 1.12f, radius * 0.86f)
        )
        // 4 toes arranged in an arc above the pad
        val toes = listOf(
            Triple(-0.62f, -0.34f, 0.28f to 0.36f),
            Triple(-0.24f, -0.66f, 0.29f to 0.40f),
            Triple(0.24f, -0.66f, 0.29f to 0.40f),
            Triple(0.62f, -0.34f, 0.28f to 0.36f)
        )
        toes.forEach { (tx, ty, dims) ->
            val tw = radius * dims.first
            val th = radius * dims.second
            drawOval(
                color = color,
                topLeft = Offset(radius * tx - tw / 2f, radius * ty - th / 2f),
                size = Size(tw, th)
            )
        }
    }
}

private fun DrawScope.drawSnowflake(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color
) {
    val stroke = (radius * 0.14f).coerceAtLeast(1.5f)
    for (i in 0 until 3) {
        val angleRad = (rotationDeg + i * 60f) * PI / 180.0
        val dx = (cos(angleRad) * radius).toFloat()
        val dy = (sin(angleRad) * radius).toFloat()
        drawLine(
            color = color,
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    val stroke = (radius * 0.18f).coerceAtLeast(1.6f)
    drawLine(
        color = color,
        start = Offset(center.x - radius, center.y),
        end = Offset(center.x + radius, center.y),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - radius),
        end = Offset(center.x, center.y + radius),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
}
