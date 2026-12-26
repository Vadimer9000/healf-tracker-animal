package com.petpulse.tracker.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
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

private data class FallingFlakeSpec(
    val xFraction: Float,
    val yOffset: Float,
    val speedFactor: Float,
    val radiusFraction: Float,
    val swayAmplitude: Float,
    val phaseOffset: Float,
    val colorSlot: Int
)

private val FALLING_SNOW_SPECS = listOf(
    FallingFlakeSpec(0.08f, 0.02f, 1.0f, 0.015f, 0.025f, 0.0f, 0),
    FallingFlakeSpec(0.17f, 0.31f, 2.0f, 0.010f, 0.018f, 1.2f, 1),
    FallingFlakeSpec(0.24f, 0.67f, 1.0f, 0.013f, 0.022f, 2.5f, 2),
    FallingFlakeSpec(0.31f, 0.14f, 1.0f, 0.009f, 0.015f, 0.7f, 1),
    FallingFlakeSpec(0.39f, 0.52f, 2.0f, 0.012f, 0.020f, 3.8f, 0),
    FallingFlakeSpec(0.46f, 0.85f, 1.0f, 0.016f, 0.026f, 4.4f, 1),
    FallingFlakeSpec(0.54f, 0.23f, 2.0f, 0.011f, 0.018f, 2.1f, 2),
    FallingFlakeSpec(0.62f, 0.71f, 1.0f, 0.014f, 0.024f, 5.2f, 1),
    FallingFlakeSpec(0.69f, 0.08f, 2.0f, 0.010f, 0.016f, 1.7f, 0),
    FallingFlakeSpec(0.76f, 0.44f, 1.0f, 0.015f, 0.022f, 3.0f, 1),
    FallingFlakeSpec(0.83f, 0.79f, 2.0f, 0.011f, 0.018f, 4.9f, 2),
    FallingFlakeSpec(0.90f, 0.19f, 1.0f, 0.013f, 0.020f, 0.4f, 1),
    FallingFlakeSpec(0.95f, 0.58f, 2.0f, 0.009f, 0.014f, 2.9f, 0),
    FallingFlakeSpec(0.12f, 0.89f, 2.0f, 0.012f, 0.020f, 5.6f, 1),
    FallingFlakeSpec(0.42f, 0.36f, 1.0f, 0.010f, 0.016f, 1.9f, 1),
    FallingFlakeSpec(0.79f, 0.62f, 1.0f, 0.011f, 0.018f, 4.1f, 0)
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

            // Soft paw prints along outer margins — always visible for warmth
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

            // Birthday overlay (static confetti & sparkles; New Year animates in its own composable)
            if (seasonalOverlay == SeasonalThemeOverlay.BIRTHDAY) {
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
        }

        if (seasonalOverlay == SeasonalThemeOverlay.NEW_YEAR) {
            NewYearSnowAndGarlandBackground(colors = colors)
        }

        CompositionLocalProvider(LocalPetPulseHazeState provides hazeState) {
            Box(modifier = Modifier.fillMaxSize()) {
                content(hazeState)
            }
        }
    }
}

@Composable
private fun NewYearSnowAndGarlandBackground(colors: PetPulseColors) {
    val transition = rememberInfiniteTransition(label = "newYearAmbient")
    val snowProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snowDrift"
    )
    val twinkle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "garlandTwinkle"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Gentle falling snowflakes across the background canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val snowColors = listOf(
                if (colors.isDark) Color(0xFFDCEFF8).copy(alpha = 0.22f) else colors.primary.copy(alpha = 0.14f),
                if (colors.isDark) Color(0xFF9AC5DC).copy(alpha = 0.20f) else Color(0xFF6DA6C9).copy(alpha = 0.24f),
                colors.honey.copy(alpha = if (colors.isDark) 0.18f else 0.18f)
            )
            FALLING_SNOW_SPECS.forEach { spec ->
                val yFrac = (spec.yOffset + snowProgress * spec.speedFactor) % 1f
                val sway = sin((snowProgress * 2.0 * PI * spec.speedFactor) + spec.phaseOffset).toFloat()
                val x = w * (spec.xFraction + sway * spec.swayAmplitude)
                val y = h * (yFrac * 1.08f - 0.04f)
                val r = w * spec.radiusFraction
                val rot = (snowProgress * 180f * spec.speedFactor) + spec.phaseOffset * 25f
                if (r > w * 0.0115f) {
                    drawSnowflake(
                        center = Offset(x, y),
                        radius = r,
                        rotationDeg = rot,
                        color = snowColors[spec.colorSlot % snowColors.size]
                    )
                } else {
                    drawCircle(
                        color = snowColors[spec.colorSlot % snowColors.size],
                        radius = r * 0.58f,
                        center = Offset(x, y)
                    )
                }
            }
        }

        // Delicate twinkling fairy-light garland along the very top edge
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(34.dp)
                .align(Alignment.TopCenter)
        ) {
            val w = size.width
            val h = size.height
            val wireColor = if (colors.isDark) {
                Color(0xFF6E8E85).copy(alpha = 0.55f)
            } else {
                Color(0xFF28594A).copy(alpha = 0.42f)
            }
            val segments = 3
            val segW = w / segments
            val wirePath = Path().apply {
                moveTo(0f, 4f)
                for (i in 0 until segments) {
                    val x0 = i * segW
                    val x1 = (i + 1) * segW
                    quadraticTo((x0 + x1) / 2f, h * 0.62f, x1, 4f)
                }
            }
            drawPath(
                path = wirePath,
                color = wireColor,
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )

            val bulbColors = listOf(
                Color(0xFFF5B841), // warm gold
                Color(0xFFD94A56), // cranberry
                Color(0xFF47B892), // spruce emerald
                Color(0xFF7BC4E8)  // ice blue
            )
            val bulbCount = 12
            for (i in 0 until bulbCount) {
                val u = (i + 0.5f) / bulbCount
                val segIdx = (u * segments).toInt().coerceIn(0, segments - 1)
                val localT = (u * segments) - segIdx
                val x = u * w
                // Quadratic Bezier Y matching wirePath (p0=4, p1=h*0.62, p2=4)
                val inv = 1f - localT
                val wireY = inv * inv * 4f + 2f * inv * localT * (h * 0.62f) + localT * localT * 4f
                val pulse = 0.55f + 0.45f * sin(twinkle + i * 1.15f).toFloat()
                val baseColor = bulbColors[i % bulbColors.size]
                val bulbCenter = Offset(x, wireY + 7f)
                // Cap
                drawLine(
                    color = wireColor,
                    start = Offset(x, wireY),
                    end = Offset(x, wireY + 4f),
                    strokeWidth = 2f
                )
                // Soft glow halo
                drawCircle(
                    color = baseColor.copy(alpha = (if (colors.isDark) 0.34f else 0.24f) * pulse),
                    radius = 12f,
                    center = bulbCenter
                )
                // Bulb core
                drawCircle(
                    color = baseColor.copy(alpha = (if (colors.isDark) 0.92f else 0.80f) * (0.72f + 0.28f * pulse)),
                    radius = 4.6f,
                    center = bulbCenter
                )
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
