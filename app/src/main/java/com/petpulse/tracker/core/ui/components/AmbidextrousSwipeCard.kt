package com.petpulse.tracker.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.preferences.HandednessMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Edge-Back Safe swipeable task card (minimum 16.dp horizontal padding).
 * Mirrors primary complete / secondary actions directions according to [handednessMode].
 * Long press expands a compact one-hand quick action bar directly under the card.
 */
@Composable
fun AmbidextrousSwipeCard(
    title: String,
    subtitle: String,
    timeBadge: String,
    completed: Boolean,
    handednessMode: HandednessMode,
    onComplete: () -> Unit,
    onSnoozeOneHour: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    accentDotColor: androidx.compose.ui.graphics.Color? = null,
    badgeText: String? = null,
    isCritical: Boolean = false,
    isOverdue: Boolean = false,
    isSkipped: Boolean = false,
    priorityIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onAdjustPortion: (() -> Unit)? = null
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val density = LocalDensity.current

    val thresholdDp = HandednessLogic.DEFAULT_THRESHOLD_DP
    val panelWidthDp = 168f
    val maxDragPx = with(density) { (panelWidthDp + 24f).dp.toPx() }
    val revealedOffsetPx = with(density) {
        HandednessLogic.revealedActionsOffsetDp(handednessMode, panelWidthDp).dp.toPx()
    }

    var targetOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isRevealed by remember { mutableStateOf(false) }
    var showQuickBar by remember { mutableStateOf(false) }
    var crossedThreshold by remember { mutableStateOf(false) }

    // Reset reveal offset cleanly if user toggles handedness mode
    LaunchedEffect(handednessMode) {
        isRevealed = false
        targetOffsetPx = 0f
    }

    val animatedOffsetPx by animateFloatAsState(
        targetValue = targetOffsetPx,
        animationSpec = if (isDragging) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "swipeCardOffset"
    )

    val completeSign = HandednessLogic.completeDirectionSign(handednessMode)
    val isSwipingToComplete = animatedOffsetPx * completeSign > 4f
    val orderedActions = remember(handednessMode) {
        HandednessLogic.orderedQuickActions(handednessMode)
    }
    val cardShape = RoundedCornerShape(PetPulseRadii.Card)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp) // Edge-Back Safe horizontal zone
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(cardShape)
        ) {
            // Background reveal layer
            if (isSwipingToComplete) {
                val align = if (completeSign > 0) Alignment.CenterStart else Alignment.CenterEnd
                val reached = abs(with(density) { animatedOffsetPx.toDp().value }) >= thresholdDp
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            if (reached) colors.primary else colors.primary.copy(alpha = 0.72f)
                        )
                        .padding(horizontal = 20.dp),
                    contentAlignment = align
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Выполнено",
                            tint = colors.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Выполнено",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimary
                        )
                    }
                }
            } else if (animatedOffsetPx != 0f || isRevealed) {
                val align = if (completeSign > 0) Alignment.CenterEnd else Alignment.CenterStart
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(colors.secondarySurface)
                        .padding(horizontal = 8.dp),
                    contentAlignment = align
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        orderedActions.forEach { action ->
                            val isSnooze = action == SwipeQuickAction.SNOOZE_1H
                            Column(
                                modifier = Modifier
                                    .width(72.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 8.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(
                                        if (isSnooze) colors.honeyBg else colors.terracotta.copy(alpha = 0.16f)
                                    )
                                    .clickable {
                                        if (isSnooze) {
                                            haptics.tick()
                                            onSnoozeOneHour()
                                        } else {
                                            haptics.warning()
                                            onSkip()
                                        }
                                        isRevealed = false
                                        targetOffsetPx = 0f
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isSnooze) Icons.Rounded.Schedule else Icons.Rounded.DoNotDisturbOn,
                                    contentDescription = action.labelRu,
                                    tint = if (isSnooze) colors.honeyText else colors.terracotta,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = action.labelRu,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSnooze) colors.honeyText else colors.terracotta,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Foreground draggable glass card
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                    .pointerInput(handednessMode, completed, revealedOffsetPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var horizontalLocked = false
                            var totalDx = 0f
                            var totalDy = 0f
                            val startOffset = targetOffsetPx
                            crossedThreshold = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (horizontalLocked) {
                                        isDragging = false
                                        val offsetDp = with(density) { targetOffsetPx.toDp().value }
                                        when (HandednessLogic.resolveSwipeOutcome(offsetDp, handednessMode, thresholdDp)) {
                                            SwipeOutcome.COMPLETE -> {
                                                haptics.confirm()
                                                isRevealed = false
                                                targetOffsetPx = 0f
                                                showQuickBar = false
                                                onComplete()
                                            }
                                            SwipeOutcome.REVEAL_ACTIONS -> {
                                                haptics.tick()
                                                isRevealed = true
                                                targetOffsetPx = revealedOffsetPx
                                                showQuickBar = false
                                            }
                                            SwipeOutcome.NONE -> {
                                                isRevealed = false
                                                targetOffsetPx = 0f
                                            }
                                        }
                                    }
                                    break
                                }

                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y

                                if (!horizontalLocked) {
                                    if (abs(totalDx) > viewConfiguration.touchSlop && abs(totalDx) > abs(totalDy) * 1.2f) {
                                        horizontalLocked = true
                                        isDragging = true
                                        showQuickBar = false
                                    } else if (abs(totalDy) > viewConfiguration.touchSlop) {
                                        // Yield to vertical scroll container
                                        break
                                    }
                                }

                                if (horizontalLocked) {
                                    change.consume()
                                    val next = (startOffset + totalDx).coerceIn(-maxDragPx, maxDragPx)
                                    targetOffsetPx = next
                                    val dpNow = with(density) { next.toDp().value }
                                    val outcome = HandednessLogic.resolveSwipeOutcome(dpNow, handednessMode, thresholdDp)
                                    if (outcome != SwipeOutcome.NONE && !crossedThreshold) {
                                        crossedThreshold = true
                                        haptics.tick()
                                    } else if (outcome == SwipeOutcome.NONE && crossedThreshold) {
                                        crossedThreshold = false
                                    }
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (isRevealed) {
                                    isRevealed = false
                                    targetOffsetPx = 0f
                                } else if (showQuickBar) {
                                    showQuickBar = false
                                }
                            },
                            onLongPress = {
                                haptics.heavyAction()
                                isRevealed = false
                                targetOffsetPx = 0f
                                showQuickBar = !showQuickBar
                            }
                        )
                    },
                shape = cardShape,
                borderColor = when {
                    completed -> colors.primary.copy(alpha = 0.45f)
                    isSkipped -> colors.textSecondary.copy(alpha = 0.35f)
                    isOverdue -> colors.terracotta.copy(alpha = 0.65f)
                    isCritical -> colors.terracotta.copy(alpha = 0.45f)
                    else -> colors.glassBorder
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    completed -> colors.primary
                                    isSkipped -> colors.textSecondary.copy(alpha = 0.2f)
                                    else -> colors.secondarySurface
                                }
                            )
                            .border(
                                width = 1.5.dp,
                                color = when {
                                    completed -> colors.primary
                                    isSkipped -> colors.textSecondary.copy(alpha = 0.55f)
                                    isCritical || isOverdue -> colors.terracotta.copy(alpha = 0.7f)
                                    else -> colors.primary.copy(alpha = 0.55f)
                                },
                                shape = CircleShape
                            )
                            .clickable {
                                haptics.confirm()
                                onComplete()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (completed) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Выполнено",
                                tint = colors.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        } else if (isSkipped) {
                            Icon(
                                imageVector = Icons.Rounded.DoNotDisturbOn,
                                contentDescription = "Пропущено",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (accentDotColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accentDotColor)
                                )
                            }
                            if (priorityIcon != null) {
                                Icon(
                                    imageVector = priorityIcon,
                                    contentDescription = null,
                                    tint = when {
                                        isCritical || isOverdue -> colors.terracotta
                                        else -> colors.honey
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    textDecoration = if (completed || isSkipped) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (completed || isSkipped) colors.textSecondary else colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(
                                        when {
                                            isCritical -> colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
                                            else -> colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isCritical) colors.terracotta else colors.primary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(
                                when {
                                    completed -> colors.primary.copy(alpha = 0.14f)
                                    isSkipped -> colors.secondarySurface
                                    isOverdue -> colors.terracotta.copy(alpha = if (colors.isDark) 0.26f else 0.15f)
                                    else -> colors.honeyBg
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = timeBadge,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = when {
                                completed -> colors.primary
                                isSkipped -> colors.textSecondary
                                isOverdue -> colors.terracotta
                                else -> colors.honeyText
                            }
                        )
                    }
                }
            }
        }

        // Long-press compact floating quick-actions bar directly beneath the card
        AnimatedVisibility(
            visible = showQuickBar,
            enter = expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)) + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                cornerRadius = PetPulseRadii.Medium,
                tintColor = colors.secondarySurface.copy(alpha = 0.94f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickActionPill(
                        label = "Готово",
                        icon = Icons.Rounded.Check,
                        isPrimary = true,
                        onClick = {
                            haptics.confirm()
                            showQuickBar = false
                            onComplete()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionPill(
                        label = "+1 ч",
                        icon = Icons.Rounded.Schedule,
                        isPrimary = false,
                        onClick = {
                            haptics.tick()
                            showQuickBar = false
                            onSnoozeOneHour()
                        },
                        modifier = Modifier.weight(0.85f)
                    )
                    QuickActionPill(
                        label = "Пропуск",
                        icon = Icons.Rounded.DoNotDisturbOn,
                        isDanger = true,
                        onClick = {
                            haptics.warning()
                            showQuickBar = false
                            onSkip()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (onAdjustPortion != null) {
                        QuickActionPill(
                            label = "Порция",
                            icon = Icons.Rounded.PieChart,
                            isPrimary = false,
                            onClick = {
                                haptics.tick()
                                showQuickBar = false
                                onAdjustPortion()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.canvas.copy(alpha = 0.6f))
                            .clickable { showQuickBar = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPrimary: Boolean = false,
    isDanger: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val bg = when {
        isPrimary -> colors.primary
        isDanger -> colors.terracotta.copy(alpha = 0.16f)
        else -> colors.honeyBg
    }
    val fg = when {
        isPrimary -> colors.onPrimary
        isDanger -> colors.terracotta
        else -> colors.honeyText
    }

    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
