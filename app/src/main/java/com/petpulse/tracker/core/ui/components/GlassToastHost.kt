package com.petpulse.tracker.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import kotlinx.coroutines.delay

@Immutable
data class GlassToastMessage(
    val id: Long,
    val text: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val durationMillis: Long = DEFAULT_TOAST_DURATION_MS
) {
    companion object {
        const val DEFAULT_TOAST_DURATION_MS = 5000L
    }
}

@Stable
class GlassToastState {
    private var nextId = 1L

    var currentToast by mutableStateOf<GlassToastMessage?>(null)
        private set

    fun show(
        text: String,
        actionLabel: String? = null,
        durationMillis: Long = GlassToastMessage.DEFAULT_TOAST_DURATION_MS,
        onAction: (() -> Unit)? = null
    ) {
        currentToast = GlassToastMessage(
            id = nextId++,
            text = text,
            actionLabel = actionLabel,
            onAction = onAction,
            durationMillis = durationMillis
        )
    }

    fun dismiss() {
        currentToast = null
    }
}

@Composable
fun rememberGlassToastState(): GlassToastState = remember { GlassToastState() }

@Composable
fun GlassToastHost(
    toastState: GlassToastState,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val message = toastState.currentToast
    var lastRendered by remember { mutableStateOf<GlassToastMessage?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(message?.id) {
        if (message != null) {
            lastRendered = message
            progress.snapTo(1f)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = message.durationMillis.toInt(),
                    easing = LinearEasing
                )
            )
            delay(40)
            if (toastState.currentToast?.id == message.id) {
                toastState.dismiss()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = message != null,
            enter = slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ) + fadeOut()
        ) {
            val active = message ?: lastRendered ?: return@AnimatedVisibility
            val shape = RoundedCornerShape(PetPulseRadii.Card)

            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 10.dp, shape = shape, ambientColor = colors.dockShadow, spotColor = colors.dockShadow),
                shape = shape,
                blurRadius = 24.dp,
                tintColor = colors.glassSurfaceFallback.copy(alpha = if (colors.isDark) 0.90f else 0.92f),
                borderColor = colors.glassBorder
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = active.text,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        if (active.actionLabel != null && active.onAction != null) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                                    .clickable {
                                        haptics.confirm()
                                        active.onAction.invoke()
                                        toastState.dismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = active.actionLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primary
                                )
                            }
                        }
                    }

                    // Remaining time hairline indicator
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(colors.glassBorder.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = progress.value.coerceIn(0f, 1f))
                                .height(2.dp)
                                .background(colors.primary.copy(alpha = 0.78f))
                        )
                    }
                }
            }
        }
    }
}
