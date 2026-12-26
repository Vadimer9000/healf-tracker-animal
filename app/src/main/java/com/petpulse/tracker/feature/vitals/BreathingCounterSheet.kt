package com.petpulse.tracker.feature.vitals

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.vitals.BreathingCounterLogic
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil

@Composable
fun BreathingCounterSheet(
    visible: Boolean,
    pet: Pet?,
    onDismiss: () -> Unit,
    onSave: (
        breathsPerMinute: Int,
        durationSeconds: Int,
        tapCount: Int,
        isSleeping: Boolean,
        recordedAt: Long,
        note: String?
    ) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val scope = rememberCoroutineScope()

    if (pet == null) return

    val sessionKey = "${pet.uuid}_$visible"
    val preset = remember(pet.species) { SpeciesPresets.forSpecies(pet.species) }

    var targetDurationSec by remember(visible, sessionKey) {
        mutableIntStateOf(BreathingCounterLogic.DURATION_SHORT_SECONDS)
    }
    var isSleeping by remember(visible, sessionKey) { mutableStateOf(true) }
    var isRunning by remember(visible, sessionKey) { mutableStateOf(false) }
    var isFinished by remember(visible, sessionKey) { mutableStateOf(false) }
    var tapCount by remember(visible, sessionKey) { mutableIntStateOf(0) }
    var elapsedMillis by remember(visible, sessionKey) { mutableLongStateOf(0L) }
    var note by remember(visible, sessionKey) { mutableStateOf("") }

    val pulseScale = remember { Animatable(1f) }

    LaunchedEffect(isRunning, targetDurationSec, visible) {
        if (!visible || !isRunning) return@LaunchedEffect
        val startElapsed = android.os.SystemClock.elapsedRealtime() - elapsedMillis
        val targetMillis = targetDurationSec * 1000L
        while (isRunning) {
            val nowElapsed = (android.os.SystemClock.elapsedRealtime() - startElapsed).coerceAtMost(targetMillis)
            elapsedMillis = nowElapsed
            if (nowElapsed >= targetMillis) {
                isRunning = false
                isFinished = true
                haptics.confirm()
                break
            }
            delay(50L)
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(visible, isRunning) {
        val window = (context as? android.app.Activity)?.window
        if (visible && isRunning) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val elapsedSeconds = (elapsedMillis / 1000.0).let { kotlin.math.round(it).toInt() }
    val remainingSeconds = ceil(((targetDurationSec * 1000L - elapsedMillis).coerceAtLeast(0L)) / 1000.0).toInt()
    val progress = (elapsedMillis.toFloat() / (targetDurationSec * 1000f)).coerceIn(0f, 1f)
    val liveBpm = if (elapsedMillis >= 2000L && tapCount > 0) {
        ((tapCount.toDouble() / (elapsedMillis / 1000.0)) * 60.0).toInt()
    } else {
        0
    }
    val canFinishEarly = isRunning && BreathingCounterLogic.canFinishEarly(elapsedSeconds, tapCount)

    val resetAll = {
        isRunning = false
        isFinished = false
        tapCount = 0
        elapsedMillis = 0L
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Счётчик ЧДД",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${pet.name} · норма во сне ${preset.sleepingRrMin}–${preset.sleepingRrMax}/мин",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.secondarySurface)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (!isFinished) {
                // Duration & State toggles (disabled while running)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentedToggleChip(
                        options = listOf(
                            BreathingCounterLogic.DURATION_SHORT_SECONDS to "30 сек",
                            BreathingCounterLogic.DURATION_LONG_SECONDS to "60 сек"
                        ),
                        selected = targetDurationSec,
                        enabled = !isRunning,
                        onSelect = {
                            haptics.tick()
                            targetDurationSec = it
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentedToggleChip(
                        options = listOf(
                            true to "Во сне",
                            false to "В покое"
                        ),
                        selected = isSleeping,
                        enabled = !isRunning,
                        onSelect = {
                            haptics.tick()
                            isSleeping = it
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Live status readout above button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface.copy(alpha = 0.72f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Вдохи",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = tapCount.toString(),
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = colors.textPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Осталось",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "${remainingSeconds}с",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = if (isRunning) colors.primary else colors.textPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Оценка ЧДД",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = if (liveBpm > 0) "$liveBpm/мин" else "—",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = colors.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Central 176.dp pulsing glass tap button with circular countdown arc
                Box(
                    modifier = Modifier.size(204.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = colors.glassBorder
                    val arcColor = colors.primary
                    Canvas(modifier = Modifier.size(198.dp)) {
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = arcColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    GlassSurface(
                        modifier = Modifier
                            .size(176.dp)
                            .scale(pulseScale.value)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptics.tick()
                                if (!isRunning) {
                                    isRunning = true
                                    elapsedMillis = 0L
                                    tapCount = 1
                                } else {
                                    tapCount += 1
                                }
                                scope.launch {
                                    pulseScale.snapTo(0.92f)
                                    pulseScale.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            },
                        shape = CircleShape,
                        tintColor = if (isRunning) {
                            colors.primary.copy(alpha = if (colors.isDark) 0.30f else 0.20f)
                        } else {
                            colors.secondarySurface
                        },
                        borderColor = if (isRunning) colors.primary else colors.glassBorder,
                        borderWidth = if (isRunning) 2.dp else 1.dp,
                        blurRadius = 24.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Air,
                                contentDescription = "Нажать на вдох",
                                tint = colors.primary,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isRunning) tapCount.toString() else "СТАРТ",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = if (isRunning) 42.sp else 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isRunning) "тап = 1 вдох" else "нажмите на вдох",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Bottom action row while measuring
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassSecondaryButton(
                        text = "Сброс",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = {
                            haptics.tick()
                            resetAll()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassPrimaryButton(
                        text = if (canFinishEarly) "Готово" else "Готово (от 15с)",
                        enabled = canFinishEarly,
                        onClick = {
                            haptics.confirm()
                            isRunning = false
                            isFinished = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                // Result summary card
                val effectiveDuration = elapsedSeconds.coerceAtLeast(BreathingCounterLogic.MIN_VALID_SECONDS)
                val result = remember(tapCount, effectiveDuration, isSleeping, preset) {
                    BreathingCounterLogic.buildResult(
                        tapCount = tapCount,
                        elapsedSeconds = effectiveDuration,
                        isSleeping = isSleeping,
                        preset = preset
                    )
                }
                val sColor = breathingStatusColor(result.status, colors)
                val sBg = breathingStatusBg(result.status, colors)
                val sText = breathingStatusText(result.status, colors)

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PetPulseRadii.Card,
                    tintColor = sBg,
                    borderColor = sColor.copy(alpha = 0.55f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isSleeping) "Во сне" else "В покое",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "${result.breathsPerMinute}",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 52.sp,
                                lineHeight = 56.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = sText
                        )
                        Text(
                            text = "вдохов в минуту",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.canvas.copy(alpha = if (colors.isDark) 0.4f else 0.7f))
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = result.status.labelRu,
                                style = MaterialTheme.typography.labelLarge,
                                color = sText
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Норма вида: ${result.normalMin}–${result.normalMax} /мин · $tapCount вдох. за ${effectiveDuration}с",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                GlassInputField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Заметка (необязательно)",
                    placeholder = "Спал спокойно, на боку…",
                    singleLine = false,
                    maxLines = 2
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassSecondaryButton(
                        text = "Заново",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = {
                            haptics.tick()
                            resetAll()
                        },
                        modifier = Modifier.weight(0.9f)
                    )
                    GlassPrimaryButton(
                        text = "Сохранить замер",
                        onClick = {
                            haptics.confirm()
                            onSave(
                                result.breathsPerMinute,
                                effectiveDuration,
                                tapCount,
                                isSleeping,
                                System.currentTimeMillis(),
                                note.trim().takeIf { it.isNotEmpty() }
                            )
                        },
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> SegmentedToggleChip(
    options: List<Pair<T, String>>,
    selected: T,
    enabled: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(colors.secondarySurface)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
            .padding(3.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(if (isSelected) colors.primary else colors.canvas.copy(alpha = 0f))
                    .clickable(enabled = enabled) { onSelect(value) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = when {
                        isSelected -> colors.onPrimary
                        enabled -> colors.textSecondary
                        else -> colors.textSecondary.copy(alpha = 0.5f)
                    },
                    maxLines = 1
                )
            }
        }
    }
}
