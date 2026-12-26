package com.petpulse.tracker.feature.vitals

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import java.io.File
import kotlin.math.roundToInt

/**
 * Custom full-screen photo viewer overlay with pinch-to-zoom, pan, double-tap zoom,
 * and swipe-down to dismiss (no system Dialog).
 */
@Composable
fun PhotoViewerSheet(
    photoPath: String?,
    onDismiss: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val visible = !photoPath.isNullOrBlank()
    val latestOnDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)

    var scale by remember(photoPath) { mutableFloatStateOf(1f) }
    var offset by remember(photoPath) { mutableStateOf(Offset.Zero) }
    var dismissDragY by remember(photoPath) { mutableFloatStateOf(0f) }
    val animatedDismissY by androidx.compose.animation.core.animateFloatAsState(
        targetValue = dismissDragY,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "photoDismissY"
    )

    LaunchedEffect(photoPath) {
        scale = 1f
        offset = Offset.Zero
        dismissDragY = 0f
    }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val file = remember(photoPath) { photoPath?.let(::File) }
        val scrimAlpha = (1f - (dismissDragY / (dismissThresholdPx * 3f))).coerceIn(0.45f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim.copy(alpha = (0.94f * scrimAlpha).coerceIn(0.35f, 0.96f)))
                .pointerInput(dismissThresholdPx) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                                scale = nextScale
                                dismissDragY = 0f
                                offset = if (nextScale > 1.02f) {
                                    Offset(
                                        x = (offset.x + panChange.x).coerceIn(-600f, 600f),
                                        y = (offset.y + panChange.y).coerceIn(-800f, 800f)
                                    )
                                } else {
                                    Offset.Zero
                                }
                                event.changes.forEach { it.consume() }
                            } else if (pressedCount == 1) {
                                val panChange = event.calculatePan()
                                if (scale > 1.05f) {
                                    offset = Offset(
                                        x = (offset.x + panChange.x).coerceIn(-600f, 600f),
                                        y = (offset.y + panChange.y).coerceIn(-800f, 800f)
                                    )
                                    event.changes.forEach { it.consume() }
                                } else if (panChange.y > 0f || dismissDragY > 0f) {
                                    dismissDragY = (dismissDragY + panChange.y).coerceAtLeast(0f)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (scale <= 1.05f && dismissDragY > dismissThresholdPx) {
                            dismissDragY = 0f
                            latestOnDismiss()
                        } else {
                            dismissDragY = 0f
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (file != null && file.exists()) {
                AsyncImage(
                    model = file,
                    contentDescription = "Фото",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(0, animatedDismissY.roundToInt()) }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                )
            } else {
                androidx.compose.material3.Text(
                    text = "Файл недоступен или был удалён",
                    color = colors.textSecondary
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.glassSurfaceFallback.copy(alpha = 0.85f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть просмотр",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
